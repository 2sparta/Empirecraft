package ua.empirecraft.registry;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import ua.empirecraft.registry.core.Application;
import ua.empirecraft.registry.core.Ledger;
import ua.empirecraft.registry.core.Raids;
import ua.empirecraft.registry.core.Raids.Raid;
import ua.empirecraft.registry.core.VillageEconomy;
import ua.empirecraft.townyforge.TownyForge;
import ua.empirecraft.townyforge.api.Battlefields;
import ua.empirecraft.townyforge.api.Countries;
import ua.empirecraft.townyforge.api.Treaties;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

/**
 * Raids on villages and on bandit lairs, declared by players from {@code /t menu}. Rules live in {@link Raids}; this
 * class reads players, recruits and treaties, hands out the loot and tells people. What they see on the screen is
 * {@link RaidShow}, what happens to a lair is {@link Lairs}, the menu is {@link RaidPages}.
 */
final class Raiding {
    static final String FILE = "empirecraft-raids.json";
    static final String TABLE = "diplomacy_table", LOOKOUT = "lookout_tower", WATCHTOWER = "watchtower";
    private static final Random RANDOM = new Random();
    private static Raids.Config config = new Raids.Config();
    private static int ticks;

    private Raiding() {}

    static Raids.Config config() {
        return config;
    }

    static void reload(Path dir, StringBuilder problems) {
        Path file = dir.resolve(FILE);
        try {
            if (Files.exists(file)) config = Raids.Config.parse(Files.readString(file, StandardCharsets.UTF_8));
            Files.writeString(file, config.write(), StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException ex) {
            problems.append("рейди: ").append(ex.getMessage()).append("; ");
            EmpireRegistry.LOG.error("Could not read {}: {}", file, ex.toString());
        }
    }

    // ---- ticking ----

    static void onTick(ServerTickEvent.Post event) {
        MinecraftServer server = EmpireRegistry.server();
        if (server == null || ++ticks % 20 != 0) return;
        if (!Countries.ready() || EmpireRegistry.frozen() != null) return;
        try {
            stepAll(server, System.currentTimeMillis());
            RaidShow.borders(server, ticks);
            Lairs.watch(server, System.currentTimeMillis());
        } catch (RuntimeException ex) {
            EmpireRegistry.LOG.error("Raid step failed", ex);
        }
    }

    static void reset() {
        ticks = 0;
        Battlefields.publish(List.of());
        RaidShow.clear();
        Lairs.clear();
    }

    static void stepAll(MinecraftServer server, long now) {
        List<Battlefields.Field> fields = new ArrayList<>();
        boolean changed = false;
        for (Raid r : List.copyOf(EmpireRegistry.ledger().raids)) {
            if (!r.phase.live()) continue;
            changed = true;
            Application place = EmpireRegistry.ledger().get(r.village);
            String broken = broken(r, place);
            if (broken != null) {
                r.finish(Raids.Phase.CANCELLED, now, broken);
                tellBoth(server, r, "Рейд на " + target(r) + " скасовано: " + broken + ".");
                RaidShow.end(r);
                continue;
            }
            Side attack = side(server, r, place, r.attacker), defend = side(server, r, place, r.defender);
            int ghosts = r.ghosts > 0 ? 1 : 0;
            Raids.Event event = Raids.step(config, r, now, attack.players.size() + ghosts, attack.strength() + r.ghosts, defend.strength());
            switch (event) {
                case SCOUTED -> scouted(server, r, place, defend);
                case ACTIVE -> began(server, r);
                case WON -> won(server, r, place, attack.players, now);
                case FAILED -> failed(server, r, place, defend.players);
                default -> {}
            }
            if (r.phase == Raids.Phase.ACTIVE)
                fields.add(new Battlefields.Field(place.dimension, place.x + 0.5, place.y, place.z + 0.5, radius(r), config.fieldHeight, r.attacker, r.defender));
            if (r.phase.live()) RaidShow.update(server, r, place, attack.players.isEmpty() && ghosts == 0 ? 0 : attack.strength() + r.ghosts, defend.strength());
            else RaidShow.end(r);
        }
        Battlefields.publish(fields);
        if (changed) EmpireRegistry.dirty();
    }

    /** Why a live raid makes no sense any more, or null. */
    private static String broken(Raid r, Application place) {
        if (place == null || place.status != Application.Status.ACCEPTED) return r.lair ? "лігва більше немає" : "села більше немає в реєстрі";
        if (!Objects.equals(place.holder(), r.defender)) return "село змінило власника";
        if (Countries.byId(r.attacker).isEmpty()) return "нападників більше немає";
        return null;
    }

    static int radius(Raid r) {
        return r.lair ? config.lairRadius : config.villageRadius;
    }

    /** «село «Вишгород»» or «лігво банди «Вовки»». */
    static String target(Raid r) {
        return r.lair ? "лігво банди «" + r.defenderName + "»" : "село «" + r.villageName + "»";
    }

    /** Who stands in the place for one side: its players and its recruits; allies of its alliance fight along. */
    record Side(List<ServerPlayer> players, int recruits) {
        int strength() {
            return players.size() * config.playerStrength + recruits * config.recruitStrength;
        }
    }

    static Side side(MinecraftServer server, Raid r, Application place, UUID country) {
        List<ServerPlayer> players = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!p.isAlive() || p.isSpectator() || p.isCreative() && !r.test) continue;
            if (!inside(p, place, radius(r))) continue;
            if (Countries.of(p.getUUID()).filter(c -> Battlefields.sameSide(c.id(), country)).isPresent()) players.add(p);
        }
        return new Side(players, recruits(server, place, radius(r), country));
    }

    static boolean inside(net.minecraft.world.entity.Entity e, Application place, int radius) {
        if (!e.level().dimension().location().toString().equals(place.dimension)) return false;
        double dx = e.getX() - place.x - 0.5, dz = e.getZ() - place.z - 0.5;
        return dx * dx + dz * dz <= (double) radius * radius && Math.abs(e.getY() - place.y) <= config.fieldHeight;
    }

    /** Standing recruits of this country or its alliance in the loaded part of the place. */
    static int recruits(MinecraftServer server, Application place, int radius, UUID country) {
        ServerLevel level = Villages.level(server, place.dimension);
        if (level == null || country == null) return 0;
        AABB box = new AABB(place.x - radius, place.y - config.fieldHeight, place.z - radius, place.x + radius + 1, place.y + config.fieldHeight, place.z + radius + 1);
        int n = 0;
        for (Mob mob : level.getEntitiesOfClass(Mob.class, box, m -> m.isAlive() && !m.getPersistentData().contains(Hospitals.DOWNED)
                && "recruits".equals(BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).getNamespace()))) {
            if (!inside(mob, place, radius)) continue;
            UUID owner = Hospitals.owner(mob);
            if (owner != null && Countries.of(owner).filter(c -> Battlefields.sameSide(c.id(), country)).isPresent()) n++;
        }
        return n;
    }

    // ---- what happens ----

    private static void scouted(MinecraftServer server, Raid r, Application village, Side defend) {
        VillageEconomy.State state = EmpireRegistry.ledger().village(village.id);
        VillageEconomy.Resource resource = Villages.config().resources.get(state.resource);
        ServerLevel level = Villages.level(server, village.dimension);
        boolean seen = level != null && level.isLoaded(new net.minecraft.core.BlockPos(village.x, village.y, village.z));
        tellCountry(server, r.attacker, "Розвідка повернулась із села «" + r.villageName + "». Рівень: " + Villages.level(village)
                + ". Видобуток: " + (resource == null ? "немає" : resource.name) + ". Військо: "
                + (!seen ? "у селі нікого не видно" : defend.recruits == 0 ? "рекрутів немає" : "рекрутів " + defend.recruits) + ".");
        RaidShow.title(server, r.attacker, "Розвідка повернулась", "Рівень села " + Villages.level(village) + ", рекрутів " + defend.recruits, false);
    }

    private static void began(MinecraftServer server, Raid r) {
        RaidShow.title(server, r.attacker, "В атаку!", "Тримайте " + target(r), true);
        RaidShow.title(server, r.defender, "До бою!", r.lair ? "На ваше лігво напали" : "На село «" + r.villageName + "» напали", true);
        String rules = " Щосекунди очко отримує сильніша сторона (гравець " + config.playerStrength + ", рекрут " + config.recruitStrength
                + "). Перемагає той, хто набере " + r.goal + ".";
        tellCountry(server, r.attacker, "Рейд на " + target(r) + " почався! Стійте всередині межі." + rules);
        tellCountry(server, r.defender, "Рейд на " + (r.lair ? "ваше лігво" : target(r)) + " почався! Виженіть нападників." + rules);
    }

    private static void won(MinecraftServer server, Raid r, Application place, List<ServerPlayer> attackers, long now) {
        Raids.add(r.loot, Raids.roll(config.loot, RANDOM::nextInt));
        Raids.add(r.loot, Raids.rare(config, RANDOM::nextInt));
        if (r.lair) {
            Lairs.fallen(server, r, place, attackers, now);
            return;
        }
        VillageEconomy.State state = EmpireRegistry.ledger().village(place.id);
        int level = Villages.level(place);
        if (level >= config.goodsFromLevel) Raids.add(r.loot, goods(server, place, config.lootCycles));
        int given = give(attackers, r.loot);
        state.skipCycles += config.skipCycles;
        state.note(TownyForge.calendarDay(), "Рейд «" + r.attackerName + "»: забрано " + given + " предметів, " + config.skipCycles + " цикли без видобутку");
        tellCountry(server, r.attacker, line("Рейд на «" + r.villageName + "» вдався! Здобич: ", text(r.loot), "."));
        tellCountry(server, r.defender, "«" + r.attackerName + "» пограбувала село «" + r.villageName + "». Наступні " + config.skipCycles
                + " цикли село нічого не дасть.");
        RaidShow.title(server, r.attacker, "Село пограбовано!", text(r.loot), true);
        RaidShow.title(server, r.defender, "Село пограбували", "«" + r.villageName + "»: " + config.skipCycles + " цикли без видобутку", false);
        Lairs.rumour(server, r, place);
        discord(server, "Рейд удався", r);
    }

    private static void failed(MinecraftServer server, Raid r, Application place, List<ServerPlayer> defenders) {
        if (r.lair) {
            if (r.came) Raids.repelled(EmpireRegistry.ledger().band(r.defender));
        } else if (r.came) {
            Map<String, Integer> goods = goods(server, place, config.repelCycles);
            if (!goods.isEmpty()) {
                if (defenders.isEmpty()) {
                    VillageEconomy.State state = EmpireRegistry.ledger().village(place.id);
                    goods.forEach((item, n) -> state.buffer.merge(item, n, Integer::sum));
                } else give(defenders, goods);
                tellCountry(server, r.defender, line("Селяни дякують захисникам: ", text(goods), (defenders.isEmpty() ? " (на складі села)" : "") + "."));
            }
            Lairs.rumour(server, r, place);
        }
        tellCountry(server, r.defender, "Рейд на " + (r.lair ? "ваше лігво" : target(r)) + " відбито: " + r.note + ".");
        tellCountry(server, r.attacker, "Рейд на " + target(r) + " провалився: " + r.note + ".");
        RaidShow.title(server, r.defender, "Рейд відбито!", r.note, true);
        RaidShow.title(server, r.attacker, "Рейд провалився", r.note, false);
        discord(server, "Рейд відбито", r);
    }

    /** What the village makes in this many cycles at its own rate; its store is not touched. */
    private static Map<String, Integer> goods(MinecraftServer server, Application village, int cycles) {
        return VillageEconomy.loot(Villages.config(), EmpireRegistry.ledger().village(village.id), Villages.season(server), Villages.level(village),
                key -> Villages.buildings(village, key), Villages.holding(village), cycles);
    }

    static Map<String, Integer> roll(List<Raids.Loot> table) {
        return Raids.roll(table, RANDOM::nextInt);
    }

    /** «Хліб ×5, Шкіра ×2»: the client writes the names in its own language. */
    static MutableComponent text(Map<String, Integer> loot) {
        MutableComponent out = Component.empty();
        loot.forEach((id, n) -> {
            if (!out.getSiblings().isEmpty()) out.append(", ");
            out.append(Villages.item(id).map(Item::getDescription).orElseGet(() -> Component.literal(id))).append(" ×" + n);
        });
        return loot.isEmpty() ? Component.literal("нічого") : out;
    }

    static MutableComponent line(String before, Component middle, String after) {
        return Component.literal(before).append(middle).append(after);
    }

    /** Spreads the loot over the players' inventories; what does not fit drops at their feet. */
    static int give(List<ServerPlayer> players, Map<String, Integer> loot) {
        if (players.isEmpty()) return 0;
        int total = 0, turn = 0;
        for (Map.Entry<String, Integer> entry : loot.entrySet()) {
            Optional<Item> item = Villages.item(entry.getKey());
            if (item.isEmpty()) {
                EmpireRegistry.LOG.warn("Raid loot: unknown item {}", entry.getKey());
                continue;
            }
            int left = entry.getValue();
            int stackSize = new ItemStack(item.get()).getMaxStackSize();
            while (left > 0) {
                int n = Math.min(left, stackSize);
                ServerPlayer p = players.get(turn++ % players.size());
                ItemStack stack = new ItemStack(item.get(), n);
                if (!p.getInventory().add(stack) && !stack.isEmpty()) p.drop(stack, false);
                left -= n;
                total += n;
            }
        }
        return total;
    }

    // ---- declaring ----

    static boolean has(UUID country, String building) {
        Ledger ledger = EmpireRegistry.ledger();
        for (Application s : ledger.settlements(country))
            for (Application b : ledger.buildings(s.id)) if (building.equals(b.buildingType)) return true;
        return false;
    }

    static boolean bandit(Countries.Country country) {
        return country != null && EmpireRegistry.rules().bandit(country.name());
    }

    /** The treaty or alliance that keeps the two countries from raiding each other, or null. */
    private static String pact(Countries.Country one, Countries.Country other, long now) {
        UUID a = one.nation(), b = other.nation();
        if (a == null || b == null) return null;
        if (a.equals(b)) return "ви в одному альянсі";
        if (Treaties.active(a, b, "ALLIANCE")) return "між вами союзний договір";
        if (Treaties.active(a, b, "NONAGGRESSION")) return "між вами договір про ненапад";
        long until = Treaties.peaceSince(a, b) + config.peaceTreatyDays * 86_400_000L;
        return until > now ? "мирний договір забороняє рейди ще " + Raids.span(until - now) : null;
    }

    /** What keeps this country from raiding anybody at all right now; empty when it may choose a village. */
    static List<String> unready(Countries.Country attacker, long now) {
        Raids.Ask ask = new Raids.Ask();
        ask.now = now;
        ask.accepted = true;
        ask.defendersOnline = 1;
        attacker(ask, attacker, now);
        return Raids.refuse(config, ask);
    }

    private static void attacker(Raids.Ask ask, Countries.Country attacker, long now) {
        Ledger ledger = EmpireRegistry.ledger();
        ask.attackerBand = bandit(attacker);
        ask.season = Raids.afterWipe(config, LocalDate.now());
        String building = ask.attackerBand ? LOOKOUT : TABLE;
        if (!has(attacker.id(), building)) ask.missingBuilding = EmpireRegistry.catalog().buildings.get(building).name();
        ask.attackerBusy = ledger.liveRaidBy(attacker.id()) != null;
        ask.attackerReadyAt = Raids.attackerReadyAt(config, ledger.raids, attacker.id());
        Raids.Band band = ledger.bands.get(attacker.id());
        if (band != null) ask.bandRestUntil = band.restUntil;
    }

    /** Why {@code attacker} cannot raid the place now; empty when it can. */
    static List<String> check(MinecraftServer server, Countries.Country attacker, Application place, boolean admin, long now) {
        Ledger ledger = EmpireRegistry.ledger();
        Raids.Ask ask = new Raids.Ask();
        ask.now = now;
        ask.lair = "lair".equals(place.settlementType);
        ask.accepted = place.status == Application.Status.ACCEPTED;
        ask.attackerNone = attacker == null;
        Countries.Country defender = Countries.byId(place.holder()).orElse(null);
        ask.defenderNone = defender == null;
        if (attacker != null && defender != null) {
            ask.same = attacker.id().equals(defender.id());
            ask.attackerBand = bandit(attacker);
            ask.defenderBand = bandit(defender);
            ask.found = admin || !ask.lair || Lairs.found(defender.id(), attacker.id());
            ask.season = Raids.afterWipe(config, LocalDate.now());
            ask.defendersOnline = online(server, defender.id());
            ask.placeBusy = ledger.liveRaid(place.id) != null;
            ask.attackerBusy = ledger.liveRaidBy(attacker.id()) != null;
            if (!admin) {
                attacker(ask, attacker, now);
                ask.pact = pact(attacker, defender, now);
                ask.placeReadyAt = Raids.placeReadyAt(config, ledger.raids, place.id);
            }
        }
        return Raids.refuse(config, ask);
    }

    /** Declares the raid; the caller has checked it. */
    static Raid declare(MinecraftServer server, Countries.Country attacker, Application place, String by, boolean scouts) {
        return declare(server, attacker, place, by, scouts, r -> {});
    }

    /** {@code change} may alter the raid before anybody hears of it (/emc test raid makes it short). */
    static Raid declare(MinecraftServer server, Countries.Country attacker, Application place, String by, boolean scouts, java.util.function.Consumer<Raid> change) {
        Countries.Country defender = Countries.byId(place.holder()).orElseThrow();
        boolean lair = "lair".equals(place.settlementType), tower = !lair && EmpireRegistry.ledger().buildings(place.id).stream().anyMatch(b -> WATCHTOWER.equals(b.buildingType));
        Raid r = Raids.start(config, place.id, place.name, lair, attacker.id(), attacker.name(), bandit(attacker), defender.id(), defender.name(),
                by, scouts && !lair, tower, System.currentTimeMillis());
        change.accept(r);
        EmpireRegistry.ledger().raids.add(r);
        EmpireRegistry.dirty();
        announce(server, r, place);
        return r;
    }

    static void announce(MinecraftServer server, Raid r, Application place) {
        String who = (r.band ? "Банда «" : "Держава «") + r.attackerName + "»", in = Raids.clock(r.prepareMs);
        if (r.lair) {
            RaidShow.title(server, r.defender, "Ваше лігво знайшли!", who + " йде по вас", true);
            tellCountry(server, r.defender, who + " нападе на ваше лігво через " + in + ". Відбийте напад, інакше лігво впаде.");
            tellCountry(server, r.attacker, "Рейд на " + target(r) + " оголошено, бій почнеться через " + in + ". Ведіть людей до лігва.");
        } else {
            RaidShow.title(server, r.defender, "Вам оголосили рейд!", who + " йде на село «" + r.villageName + "»", true);
            tellCountry(server, r.defender, who + " нападе на село «" + r.villageName + "» (" + place.coords() + ") через " + in + ". Збирайте людей!");
            tellCountry(server, r.attacker, "Рейд на " + target(r) + " (" + place.coords() + ") оголошено, бій почнеться через " + in + "."
                    + (r.scouts ? " Розвідка повернеться через " + Raids.clock(r.scoutMs) + "." : ""));
        }
        discord(server, "Рейд оголошено", r);
    }

    /** The attackers call it off before the battle. Null on success, otherwise why not. */
    static String cancel(MinecraftServer server, UUID attacker, String by) {
        Raid r = EmpireRegistry.ledger().liveRaidBy(attacker);
        if (r == null) return "Ви не ведете рейду.";
        if (r.phase != Raids.Phase.WARNING) return "Бій уже почався, відступити можна лише пішки.";
        stop(server, r, "нападники передумали (" + by + ")");
        return null;
    }

    private static void stop(MinecraftServer server, Raid r, String why) {
        r.finish(Raids.Phase.CANCELLED, System.currentTimeMillis(), why);
        RaidShow.end(r);
        EmpireRegistry.dirty();
        tellBoth(server, r, "Рейд на " + target(r) + " скасовано: " + why + ".");
    }

    // ---- notices ----

    private static void tellBoth(MinecraftServer server, Raid r, String text) {
        tellCountry(server, r.defender, text);
        tellCountry(server, r.attacker, text);
    }

    /** Online residents now; the leader also gets a login notice if offline. */
    static void tellCountry(MinecraftServer server, UUID country, String text) {
        tellCountry(server, country, Component.literal(text));
    }

    static void tellCountry(MinecraftServer server, UUID country, Component text) {
        if (country == null) return;
        Optional<Countries.Country> found = Countries.byId(country);
        if (found.isEmpty()) return;
        boolean leaderOnline = false;
        for (UUID id : found.get().residents()) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null) continue;
            p.sendSystemMessage(Component.literal("[Рейд] ").append(text).withStyle(ChatFormatting.RED));
            if (id.equals(found.get().leader())) leaderOnline = true;
        }
        if (!leaderOnline && found.get().leader() != null && !EmpireRegistry.ledger().testPeople.containsKey(found.get().leader())) {
            EmpireRegistry.ledger().notice(found.get().leader(), "[Рейд] " + text.getString());
            EmpireRegistry.dirty();
        }
    }

    static int online(MinecraftServer server, UUID country) {
        if (country == null) return 0;
        int n = 0;
        for (UUID id : Countries.byId(country).map(Countries.Country::residents).orElse(List.of()))
            if (server.getPlayerList().getPlayer(id) != null) n++;
        return n;
    }

    /** No coordinates: the channel may be public. Raids of /emc test stay off it. */
    private static void discord(MinecraftServer server, String title, Raid r) {
        if (r.test) return;
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put(r.lair ? "Банда" : "Село", r.lair ? r.defenderName : r.villageName);
        fields.put("Нападники", r.attackerName);
        if (!r.lair) fields.put("Держава села", r.defenderName);
        fields.put("Стан", r.phase.label + (r.note.isBlank() ? "" : ": " + r.note));
        Discord.send(server, EmpireRegistry.settings().discordChannel, title, r.lair ? "Рейд на лігво" : "Рейд на село", fields);
    }

    // ---- commands ----

    /** /emc raid ... */
    static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("raid")
                .executes(Raiding::help)
                .then(Commands.literal("status").then(Commands.argument("village", StringArgumentType.string()).executes(Raiding::status)))
                .then(Commands.literal("list").requires(EmpireRegistry::admin).executes(Raiding::list))
                .then(Commands.literal("start").requires(EmpireRegistry::admin)
                        .then(Commands.argument("village", StringArgumentType.string())
                                .then(Commands.argument("attacker", StringArgumentType.greedyString())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(Countries.all().stream().map(Countries.Country::name), b))
                                        .executes(Raiding::start))))
                .then(Commands.literal("stop").requires(EmpireRegistry::admin)
                        .then(Commands.argument("village", StringArgumentType.string()).executes(Raiding::stop)));
    }

    private static int help(CommandContext<CommandSourceStack> c) {
        say(c, "Рейд: напад на село або на знайдене лігво банди. Оголошує глава держави чи довірена особа: /t menu → «Дипломатія» → «Рейд».");
        say(c, "Підготовка " + config.prepareMinutes + " хв (з розвідкою " + (config.prepareMinutes + config.scoutMinutes) + "), потім бій до "
                + config.battleMinutes + " хв: очко щосекунди отримує сильніша в селі сторона, перемога за " + config.pointsToWin + " очок.");
        say(c, "Після вайпу: " + season(LocalDate.now()) + ". /emc raid status <село>");
        if (EmpireRegistry.admin(c.getSource())) say(c, "Адмін: /emc raid start <село або №> <держава>, stop <село>, list. Перевірка наодинці: /emc test raid");
        return 1;
    }

    static String season(LocalDate today) {
        return switch (Raids.afterWipe(config, today)) {
            case PEACE -> "мир (рейди й захоплення заборонені)";
            case RAIDS_ONLY -> "лише рейди (захоплення з " + config.captureFromDay + "-го дня)";
            case OPEN -> "рейди й захоплення дозволені";
        };
    }

    /** A village or a lair by application number or name. */
    private static Application place(CommandContext<CommandSourceStack> c) {
        Application a = Capturing.settlement(StringArgumentType.getString(c, "village"));
        return a != null && (Villages.isVillage(a) || "lair".equals(a.settlementType) && EmpireRegistry.admin(c.getSource())) ? a : null;
    }

    private static int start(CommandContext<CommandSourceStack> c) {
        if (EmpireRegistry.frozen() != null) return fail(c, EmpireRegistry.frozen());
        Application place = place(c);
        if (place == null) return fail(c, "Села не знайдено. Вкажіть номер заявки або назву в лапках.");
        String name = StringArgumentType.getString(c, "attacker").trim();
        Optional<Countries.Country> attacker = Countries.byName(name);
        if (attacker.isEmpty()) return fail(c, "Держави «" + name + "» немає.");
        MinecraftServer server = c.getSource().getServer();
        List<String> why = check(server, attacker.get(), place, true, System.currentTimeMillis());
        if (!why.isEmpty()) return fail(c, "Рейд не можна почати: " + String.join("; ", why) + ".");
        Raid r = declare(server, attacker.get(), place, c.getSource().getTextName(), false);
        return say(c, "Рейд «" + r.attackerName + "» на " + target(r) + " оголошено, бій через " + Raids.clock(r.prepareMs) + ".");
    }

    private static int stop(CommandContext<CommandSourceStack> c) {
        Application place = place(c);
        Raid r = place == null ? null : EmpireRegistry.ledger().liveRaid(place.id);
        if (r == null) return fail(c, "На це село зараз немає рейду.");
        stop(c.getSource().getServer(), r, "рішення адміністрації (" + c.getSource().getTextName() + ")");
        return say(c, "Рейд скасовано.");
    }

    static String describe(Raid r) {
        String state = switch (r.phase) {
            case WARNING -> "бій через " + Raids.clock(r.leftMs());
            case ACTIVE -> "бій, очки " + r.attackPoints() + " : " + r.defendPoints() + " з " + r.goal + ", лишилось " + Raids.clock(r.leftMs());
            default -> r.phase.label + (r.note.isBlank() ? "" : ": " + r.note);
        };
        return "«" + r.attackerName + "» → " + target(r) + (r.lair ? "" : " (" + r.defenderName + ")") + ": " + state;
    }

    private static int status(CommandContext<CommandSourceStack> c) {
        Application village = Villages.find(StringArgumentType.getString(c, "village"));
        if (village == null) return fail(c, "Села не знайдено.");
        Raid live = EmpireRegistry.ledger().liveRaid(village.id);
        if (live != null) return say(c, "Рейд: " + describe(live));
        VillageEconomy.State state = EmpireRegistry.ledger().villages.get(village.id);
        return say(c, "На «" + village.name + "» зараз немає рейду." + (state != null && state.skipCycles > 0
                ? " Після рейду село ще " + state.skipCycles + " цикли нічого не дасть." : ""));
    }

    private static int list(CommandContext<CommandSourceStack> c) {
        List<Raid> raids = EmpireRegistry.ledger().raids;
        say(c, "Після вайпу: " + season(LocalDate.now()) + ".");
        if (raids.isEmpty()) return say(c, "Рейдів ще не було.");
        int from = Math.max(0, raids.size() - 10);
        for (Raid r : raids.subList(from, raids.size())) say(c, (r.phase.live() ? "● " : "  ") + describe(r));
        return raids.size();
    }

    private static int say(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static int fail(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendFailure(Component.literal(text).withStyle(ChatFormatting.RED));
        return 0;
    }
}
