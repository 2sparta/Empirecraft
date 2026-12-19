package ua.empirecraft.registry;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import ua.empirecraft.registry.core.Application;
import ua.empirecraft.registry.core.Raids;
import ua.empirecraft.registry.core.Raids.Raid;
import ua.empirecraft.registry.core.VillageEconomy;
import ua.empirecraft.townyforge.TownyForge;
import ua.empirecraft.townyforge.api.Countries;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Stage 5: bandit raids on villages. An admin starts a raid after the ticket; the village's country is warned, the band
 * has to hold the village, and on success it takes the goods of a few cycles while the village pays its country nothing
 * for a while. Rules live in {@link Raids}; this class reads players and positions and talks to people.
 */
final class Raiding {
    static final String FILE = "empirecraft-raids.json";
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
        } catch (RuntimeException ex) {
            EmpireRegistry.LOG.error("Raid step failed", ex);
        }
    }

    static void stepAll(MinecraftServer server, long now) {
        boolean changed = false;
        for (Raid r : EmpireRegistry.ledger().raids) {
            if (!r.phase.live()) continue;
            Application village = EmpireRegistry.ledger().get(r.village);
            if (village == null || village.status != Application.Status.ACCEPTED) {
                Raids.finish(r, Raids.Phase.CANCELLED, now, "села більше немає в реєстрі");
                changed = true;
                continue;
            }
            List<ServerPlayer> raiders = raiders(server, r, village);
            Raids.Event event = Raids.step(config, r, now, raiders.size());
            changed = true;
            switch (event) {
                case ACTIVE -> {
                    tellCountry(server, r.defender, "Рейд на село «" + r.villageName + "» почався! Банда «" + r.banditName
                            + "» має простояти в селі " + config.holdMinutes + " хв. Виженіть її або розбийте загін.");
                    tellCountry(server, r.bandit, "Рейд на «" + r.villageName + "» почався: стійте в селі (" + village.coords()
                            + ", радіус " + config.radius + ") " + config.holdMinutes + " хв.");
                }
                case PROGRESS -> {
                    String left = "лишилось " + Raids.minutesLeft(config, r) + " хв";
                    for (ServerPlayer p : raiders) p.displayClientMessage(Component.literal("Рейд на «" + r.villageName + "»: " + left).withStyle(ChatFormatting.GOLD), true);
                    if (r.announced % 5 == 0)
                        tellCountry(server, r.defender, "Банда «" + r.banditName + "» досі в селі «" + r.villageName + "»: " + left + ".");
                }
                case WON -> won(server, r, village, raiders);
                case FAILED -> {
                    tellCountry(server, r.defender, "Рейд на «" + r.villageName + "» відбито: " + r.note + ".");
                    tellCountry(server, r.bandit, "Рейд на «" + r.villageName + "» провалився: " + r.note + ".");
                    Villages.tellAdmins(server, "Рейд на «" + r.villageName + "» провалився (" + r.banditName + ").");
                    discord(server, "Рейд відбито", r, village);
                }
                default -> {}
            }
        }
        if (changed) EmpireRegistry.dirty();
    }

    /** Online band members standing in the village. */
    static List<ServerPlayer> raiders(MinecraftServer server, Raid r, Application village) {
        List<ServerPlayer> out = new ArrayList<>();
        Optional<Countries.Country> band = Countries.byId(r.bandit);
        if (band.isEmpty()) return out;
        for (UUID id : band.get().residents()) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null || !p.isAlive() || p.isSpectator()) continue;
            if (!p.level().dimension().location().toString().equals(village.dimension)) continue;
            double dx = p.getX() - village.x, dz = p.getZ() - village.z;
            if (dx * dx + dz * dz <= (double) config.radius * config.radius) out.add(p);
        }
        return out;
    }

    private static void won(MinecraftServer server, Raid r, Application village, List<ServerPlayer> raiders) {
        VillageEconomy.State state = EmpireRegistry.ledger().village(village.id);
        Map<String, Integer> loot = VillageEconomy.loot(Villages.config(), state, Villages.season(server), Villages.level(village),
                key -> Villages.buildings(village, key), Villages.holding(village), config.lootCycles);
        int given = give(raiders, loot);
        state.skipCycles += config.skipCycles;
        state.note(TownyForge.calendarDay(), "Рейд банди «" + r.banditName + "»: забрано " + given + " предметів, " + config.skipCycles + " цикли без видобутку");
        r.note = r.note + "; здобич " + given + " (" + Villages.itemsText(loot) + ")";
        tellCountry(server, r.bandit, "Рейд на «" + r.villageName + "» вдався! Здобич: " + (loot.isEmpty() ? "нічого (у села не вибрано ресурс)" : Villages.itemsText(loot)) + ".");
        tellCountry(server, r.defender, "Банда «" + r.banditName + "» пограбувала село «" + r.villageName + "». Наступні " + config.skipCycles
                + " цикли село нічого не дасть.");
        Villages.tellAdmins(server, "Рейд на «" + r.villageName + "» вдався (" + r.banditName + "), здобич " + given + ".");
        discord(server, "Рейд удався", r, village);
    }

    /** Spreads the loot over the raiders' inventories; what does not fit drops at their feet. */
    static int give(List<ServerPlayer> raiders, Map<String, Integer> loot) {
        if (raiders.isEmpty()) return 0;
        int total = 0, turn = 0;
        for (Map.Entry<String, Integer> entry : loot.entrySet()) {
            Optional<Item> item = Villages.item(entry.getKey());
            if (item.isEmpty()) continue;
            int left = entry.getValue();
            int stackSize = new ItemStack(item.get()).getMaxStackSize();
            while (left > 0) {
                int n = Math.min(left, stackSize);
                ServerPlayer p = raiders.get(turn++ % raiders.size());
                ItemStack stack = new ItemStack(item.get(), n);
                if (!p.getInventory().add(stack) && !stack.isEmpty()) p.drop(stack, false);
                left -= n;
                total += n;
            }
        }
        return total;
    }

    // ---- notices ----

    /** Online residents now; the leader also gets a login notice if offline. */
    static void tellCountry(MinecraftServer server, UUID country, String text) {
        if (country == null) return;
        Optional<Countries.Country> found = Countries.byId(country);
        if (found.isEmpty()) return;
        boolean leaderOnline = false;
        for (UUID id : found.get().residents()) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null) continue;
            p.sendSystemMessage(Component.literal("[Рейд] " + text).withStyle(ChatFormatting.RED));
            if (id.equals(found.get().leader())) leaderOnline = true;
        }
        if (!leaderOnline && found.get().leader() != null) {
            EmpireRegistry.ledger().notice(found.get().leader(), "[Рейд] " + text);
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

    private static void discord(MinecraftServer server, String title, Raid r, Application village) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("Село", r.villageName + " (#" + r.village + ", " + village.coords() + ")");
        fields.put("Банда", r.banditName);
        fields.put("Країна села", r.defenderName);
        fields.put("Підсумок", r.phase.label + (r.note.isBlank() ? "" : ": " + r.note));
        Discord.send(server, EmpireRegistry.settings().discordChannel, title, "Рейд розбійників на село", fields);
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
                                .then(Commands.argument("band", StringArgumentType.greedyString())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(Countries.all().stream().map(Countries.Country::name)
                                                .filter(n -> EmpireRegistry.rules().bandit(n)), b))
                                        .executes(Raiding::start))))
                .then(Commands.literal("stop").requires(EmpireRegistry::admin)
                        .then(Commands.argument("village", StringArgumentType.string()).executes(Raiding::stop)));
    }

    private static int help(CommandContext<CommandSourceStack> c) {
        say(c, "Рейд — набіг банди на село. Спершу тікет у «реєстрація конфлікту», потім адміністрація запускає рейд.");
        say(c, "Країну села попереджають за " + config.warnMinutes + " хв; банда має простояти в селі " + config.holdMinutes
                + " хв; потрібен хоча б один житель країни села онлайн. Успіх: здобич за " + config.lootCycles
                + " цикли, село " + config.skipCycles + " цикли нічого не дає своїй країні.");
        say(c, "Після вайпу: " + season(LocalDate.now()) + ". /emc raid status <село>");
        if (EmpireRegistry.admin(c.getSource())) say(c, "Адмін: /emc raid start <село> <банда>, stop <село>, list");
        return 1;
    }

    static String season(LocalDate today) {
        return switch (Raids.afterWipe(config, today)) {
            case PEACE -> "мир (рейди й захоплення заборонені)";
            case RAIDS_ONLY -> "лише рейди (захоплення з " + config.captureFromDay + "-го дня)";
            case OPEN -> "рейди й захоплення дозволені";
        };
    }

    private static int start(CommandContext<CommandSourceStack> c) {
        if (EmpireRegistry.frozen() != null) return fail(c, EmpireRegistry.frozen());
        Application village = Villages.find(StringArgumentType.getString(c, "village"));
        if (village == null) return fail(c, "Села не знайдено. Вкажіть номер заявки або назву в лапках.");
        String bandName = StringArgumentType.getString(c, "band").trim();
        Optional<Countries.Country> band = Countries.byName(bandName);
        if (band.isEmpty()) return fail(c, "Країни «" + bandName + "» немає.");
        MinecraftServer server = c.getSource().getServer();
        UUID defender = village.holder();
        String defenderName = defender == null ? "" : Countries.byId(defender).map(Countries.Country::name).orElse("");
        String why = Raids.refuse(config, Raids.afterWipe(config, LocalDate.now()), EmpireRegistry.rules().bandit(band.get().name()),
                village.status == Application.Status.ACCEPTED, online(server, defender),
                EmpireRegistry.ledger().liveRaid(village.id) != null, !defenderName.isEmpty() && EmpireRegistry.rules().bandit(defenderName));
        if (why != null) return fail(c, "Рейд не можна почати: " + why + ".");
        if (defender != null && defender.equals(band.get().id())) return fail(c, "Село вже належить цій банді.");
        long now = System.currentTimeMillis();
        Raid r = Raids.start(config, village.id, village.name, band.get().id(), band.get().name(), defender, defenderName,
                c.getSource().getTextName(), now);
        EmpireRegistry.ledger().raids.add(r);
        EmpireRegistry.dirty();
        tellCountry(server, defender, "Увага! Банда «" + r.banditName + "» нападе на село «" + r.villageName + "» (" + village.coords()
                + ") через " + config.warnMinutes + " хв. Їй треба простояти в селі " + config.holdMinutes + " хв.");
        tellCountry(server, r.bandit, "Адміністрація дозволила рейд на «" + r.villageName + "» (" + village.coords() + "). Початок через "
                + config.warnMinutes + " хв, потім стійте в селі " + config.holdMinutes + " хв.");
        discord(server, "Рейд оголошено", r, village);
        return say(c, "Рейд «" + r.banditName + "» на «" + r.villageName + "» оголошено, початок через " + config.warnMinutes + " хв.");
    }

    private static int stop(CommandContext<CommandSourceStack> c) {
        Application village = Villages.find(StringArgumentType.getString(c, "village"));
        Raid r = village == null ? null : EmpireRegistry.ledger().liveRaid(village.id);
        if (r == null) return fail(c, "На це село зараз немає рейду.");
        Raids.finish(r, Raids.Phase.CANCELLED, System.currentTimeMillis(), "скасовано адміністрацією (" + c.getSource().getTextName() + ")");
        EmpireRegistry.dirty();
        MinecraftServer server = c.getSource().getServer();
        tellCountry(server, r.defender, "Рейд на «" + r.villageName + "» скасовано адміністрацією.");
        tellCountry(server, r.bandit, "Рейд на «" + r.villageName + "» скасовано адміністрацією.");
        return say(c, "Рейд скасовано.");
    }

    static String describe(Raid r) {
        String state = switch (r.phase) {
            case WARNING -> "почнеться через " + Math.max(0, (r.activeAt - System.currentTimeMillis() + 59_999) / 60_000) + " хв";
            case ACTIVE -> "триває, лишилось " + Raids.minutesLeft(config, r) + " хв утримання";
            default -> r.phase.label + (r.note.isBlank() ? "" : ": " + r.note);
        };
        return "«" + r.banditName + "» → «" + r.villageName + "» (" + r.defenderName + "): " + state;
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
