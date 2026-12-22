package ua.empirecraft.registry;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import ua.empirecraft.registry.core.Application;
import ua.empirecraft.registry.core.Catalog;
import ua.empirecraft.registry.core.Growth;
import ua.empirecraft.registry.core.Ledger;
import ua.empirecraft.registry.core.VillageEconomy;
import ua.empirecraft.registry.core.VillageEconomy.Chest;
import ua.empirecraft.registry.core.VillageEconomy.State;
import ua.empirecraft.townyforge.TownyForge;
import ua.empirecraft.townyforge.api.Countries;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Stage 4: villages make goods every few TFC days and put them into the village's own chests.
 * The arithmetic lives in {@link VillageEconomy}; this class reads the world (calendar, chests, claims) and talks to players.
 */
final class Villages {
    static final String FILE = "empirecraft-villages.json";
    private static VillageEconomy.Config config = new VillageEconomy.Config();
    private static int ticks;

    private Villages() {}

    static VillageEconomy.Config config() {
        return config;
    }

    static void reload(Path dir, StringBuilder problems) {
        Path file = dir.resolve(FILE);
        try {
            if (Files.exists(file)) config = VillageEconomy.Config.parse(Files.readString(file, StandardCharsets.UTF_8));
            Files.writeString(file, config.write(), StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException ex) {
            problems.append("економіка сіл: ").append(ex.getMessage()).append("; ");
            EmpireRegistry.LOG.error("Could not read {}: {}", file, ex.toString());
        }
    }

    // ---- production ----

    static void onTick(ServerTickEvent.Post event) {
        MinecraftServer server = EmpireRegistry.server();
        if (server == null || ++ticks % 100 != 0) return;
        if (!Countries.ready() || EmpireRegistry.frozen() != null) return;
        try {
            runAll(server);
        } catch (RuntimeException ex) {
            EmpireRegistry.LOG.error("Village production failed", ex);
        }
    }

    static boolean isVillage(Application a) {
        return a != null && a.kind == Application.Kind.SETTLEMENT && "village".equals(a.settlementType);
    }

    static void runAll(MinecraftServer server) {
        Ledger ledger = EmpireRegistry.ledger();
        long day = TownyForge.calendarDay();
        String season = season(server);
        Map<UUID, Growth.Result> growth = new HashMap<>();
        boolean changed = false;
        for (Application a : ledger.find(a -> isVillage(a) && a.status == Application.Status.ACCEPTED)) {
            State state = ledger.village(a.id);
            changed |= produce(server, a, state, day, season, growth);
            changed |= deliver(server, a, state);
        }
        if (changed) EmpireRegistry.dirty();
    }

    private static boolean produce(MinecraftServer server, Application a, State state, long day, String season, Map<UUID, Growth.Result> growth) {
        long before = state.lastCycleDay;
        UUID holder = a.holder();
        int level = 1;
        if (holder != null) {
            Growth.Result result = growth.computeIfAbsent(holder,
                    h -> Growth.of(EmpireRegistry.ledger(), EmpireRegistry.catalog(), EmpireRegistry.settings(), h));
            for (Growth.Village v : result.villages()) if (v.id() == a.id) level = v.level();
        }
        VillageEconomy.Output out = VillageEconomy.cycle(config, state, day, season, level, key -> buildings(a, key), holding(a));
        if (out.dropped() > 0) {
            String text = "Склад села «" + a.name + "» повний: " + out.dropped() + " предметів утрачено. Звільніть скрині села.";
            tellMayor(server, a, text);
        }
        return before != state.lastCycleDay || out.cycles() > 0;
    }

    /** Accepted buildings of the village that boost a catalog resource key (sawmill = wood, ...). */
    static int buildings(Application village, String key) {
        Catalog catalog = EmpireRegistry.catalog();
        int count = 0;
        for (Application b : EmpireRegistry.ledger().buildings(village.id)) {
            Catalog.BuildingType type = catalog.buildings.get(b.buildingType);
            if (type != null && key.equals(type.resource())) count++;
        }
        return count;
    }

    static VillageEconomy.Holding holding(Application a) {
        UUID holder = a.holder();
        if (holder == null) return VillageEconomy.Holding.OWN;
        String name = Countries.byId(holder).map(Countries.Country::name).orElse("");
        if (!name.isEmpty() && EmpireRegistry.rules().bandit(name)) return VillageEconomy.Holding.BANDITS;
        return holder.equals(a.country) ? VillageEconomy.Holding.OWN : VillageEconomy.Holding.OTHER_COUNTRY;
    }

    static String season(MinecraftServer server) {
        try {
            return net.dries007.tfc.util.calendar.Calendars.get(server.overworld()).getAbsoluteCalendarMonthOfYear().getSeason().name();
        } catch (RuntimeException | LinkageError ex) {
            return "SUMMER";
        }
    }

    /** Moves the buffer into confirmed chests whose chunks are loaded. Unloaded chests wait; nothing is lost. */
    static boolean deliver(MinecraftServer server, Application a, State state) {
        boolean changed = false;
        for (int i = 0; i < state.chests.size(); i++) {
            Chest chest = state.chests.get(i);
            if (!chest.confirmed) continue;
            ServerLevel level = level(server, chest.dimension);
            BlockPos pos = new BlockPos(chest.x, chest.y, chest.z);
            if (level == null || !level.isLoaded(pos)) continue;
            BlockEntity entity = level.getBlockEntity(pos);
            if (!(entity instanceof Container container)) {
                if (!chest.missing) {
                    String text = "Скриню №" + (i + 1) + " села «" + a.name + "» (" + chest.where() + ") не знайдено. Видобуток у неї призупинено, товар чекає на складі села.";
                    chest.missing = true;
                    changed = true;
                    state.note(TownyForge.calendarDay(), text);
                    tellMayor(server, a, text);
                    tellAdmins(server, text + " Заявка #" + a.id + ".");
                }
                continue;
            }
            if (chest.missing) {
                chest.missing = false;
                changed = true;
                state.note(TownyForge.calendarDay(), "Скриню №" + (i + 1) + " знову знайдено, видача відновлена.");
            }
            if (state.buffer.isEmpty()) continue;
            boolean put = false;
            for (var it = state.buffer.entrySet().iterator(); it.hasNext(); ) {
                Map.Entry<String, Integer> entry = it.next();
                Optional<Item> item = item(entry.getKey());
                if (item.isEmpty()) {
                    EmpireRegistry.LOG.warn("Village #{}: unknown item {} removed from the buffer", a.id, entry.getKey());
                    it.remove();
                    changed = true;
                    continue;
                }
                int left = insert(container, item.get(), entry.getValue());
                if (left != entry.getValue()) put = true;
                if (left <= 0) it.remove();
                else entry.setValue(left);
            }
            if (put) {
                container.setChanged();
                changed = true;
            }
        }
        return changed;
    }

    static Optional<Item> item(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        if (key == null) return Optional.empty();
        return BuiltInRegistries.ITEM.getOptional(key);
    }

    /** Puts up to {@code count} items into the container, merging first. Returns what did not fit. */
    static int insert(Container container, Item item, int count) {
        int limit = Math.min(container.getMaxStackSize(), new ItemStack(item).getMaxStackSize());
        for (int pass = 0; pass < 2 && count > 0; pass++) {
            for (int slot = 0; slot < container.getContainerSize() && count > 0; slot++) {
                ItemStack present = container.getItem(slot);
                ItemStack probe = new ItemStack(item, 1);
                if (pass == 0 ? present.isEmpty() || !ItemStack.isSameItemSameComponents(present, probe) : !present.isEmpty()) continue;
                if (!container.canPlaceItem(slot, probe)) continue;
                int room = limit - present.getCount();
                if (room <= 0) continue;
                int move = Math.min(room, count);
                if (present.isEmpty()) container.setItem(slot, new ItemStack(item, move));
                else present.grow(move);
                count -= move;
            }
        }
        return count;
    }

    static ServerLevel level(MinecraftServer server, String dimension) {
        ResourceLocation id = ResourceLocation.tryParse(dimension);
        return id == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }

    // ---- registry hooks ----

    /** On acceptance of a village, chests given with the application are confirmed with it. */
    static void accepted(Application a, String actor) {
        if (!isVillage(a)) return;
        State state = EmpireRegistry.ledger().villages.get(a.id);
        if (state == null) return;
        int confirmed = 0;
        for (Chest chest : state.chests) if (!chest.confirmed) {
            chest.confirmed = true;
            confirmed++;
        }
        if (confirmed > 0) state.note(TownyForge.calendarDay(), "Скрині підтверджено разом із заявкою (" + actor + "): " + confirmed);
    }

    // ---- notices ----

    static void tellMayor(MinecraftServer server, Application a, String text) {
        UUID holder = a.holder();
        UUID mayor = holder == null ? a.player : Countries.byId(holder).map(Countries.Country::leader).orElse(a.player);
        if (mayor == null) return;
        ServerPlayer online = server.getPlayerList().getPlayer(mayor);
        if (online != null) online.sendSystemMessage(EmpireRegistry.header(text));
        else EmpireRegistry.ledger().notice(mayor, text);
        EmpireRegistry.dirty();
    }

    static void tellAdmins(MinecraftServer server, String text) {
        EmpireRegistry.LOG.warn("{}", text);
        for (ServerPlayer player : server.getPlayerList().getPlayers())
            if (EmpireRegistry.admin(player)) player.sendSystemMessage(EmpireRegistry.header("[Адмін] " + text));
    }

    // ---- commands ----

    /** /emc village ... */
    static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("village")
                .executes(Villages::help)
                .then(Commands.literal("help").executes(Villages::help))
                .then(Commands.literal("types").executes(Villages::types))
                .then(Commands.literal("info").then(village().executes(c -> info(c))))
                .then(Commands.literal("resource").then(village().then(resource().executes(c -> setResource(c, false)))))
                .then(Commands.literal("resource2").then(village()
                        .then(Commands.literal("none").executes(c -> clearSecond(c)))
                        .then(resource().executes(c -> setResource(c, true)))))
                .then(Commands.literal("chest")
                        .then(Commands.literal("add").then(village().executes(Villages::addChest)))
                        .then(Commands.literal("remove").then(village().then(Commands.argument("n", IntegerArgumentType.integer(1))
                                .executes(Villages::removeChest))))
                        .then(Commands.literal("confirm").requires(EmpireRegistry::admin).then(village()
                                .then(Commands.argument("n", IntegerArgumentType.integer(1)).executes(Villages::confirmChest)))))
                .then(Commands.literal("list").requires(EmpireRegistry::admin).executes(Villages::list))
                .then(Commands.literal("debuff").requires(EmpireRegistry::admin).then(village()
                        .then(Commands.literal("auto").executes(c -> debuff(c, null)))
                        .then(Commands.argument("percent", IntegerArgumentType.integer(0, 100))
                                .executes(c -> debuff(c, IntegerArgumentType.getInteger(c, "percent"))))))
                .then(Commands.literal("produce").requires(EmpireRegistry::admin).then(village().executes(Villages::produceNow)))
                .then(Commands.literal("reload").requires(EmpireRegistry::admin).executes(c -> {
                    String error = EmpireRegistry.reload();
                    return say(c, error.isEmpty() ? "Налаштування перечитано, типів ресурсів: " + config.resources.size() + "." : "Перечитано з помилками: " + error);
                }));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String> village() {
        return Commands.argument("village", StringArgumentType.string()).suggests((c, b) -> SharedSuggestionProvider.suggest(
                EmpireRegistry.ledger().find(Villages::isVillage).stream().map(a -> String.valueOf(a.id)), b));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String> resource() {
        return Commands.argument("type", StringArgumentType.word())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(config.resources.keySet(), b));
    }

    /** A village by application number or by name (names in Cyrillic go in quotes). */
    static Application find(String text) {
        Ledger ledger = EmpireRegistry.ledger();
        try {
            Application a = ledger.get(Integer.parseInt(text.trim()));
            if (isVillage(a)) return a;
        } catch (NumberFormatException notNumber) {
            String key = text.trim().toLowerCase(java.util.Locale.ROOT);
            for (Application a : ledger.applications)
                if (isVillage(a) && (a.status == Application.Status.ACCEPTED || a.status.open()) && a.name.toLowerCase(java.util.Locale.ROOT).equals(key))
                    return a;
        }
        return null;
    }

    private static Application village(CommandContext<CommandSourceStack> c) {
        Application a = find(StringArgumentType.getString(c, "village"));
        if (a == null) fail(c, "Села «" + StringArgumentType.getString(c, "village") + "» не знайдено. Вкажіть номер заявки або назву в лапках.");
        return a;
    }

    /** Head or deputy of the holder country, the lord of the village (or of the applicant country while the application is open), or an admin. */
    static boolean mayor(CommandSourceStack source, Application a) {
        if (EmpireRegistry.admin(source)) return true;
        ServerPlayer player = source.getPlayer();
        if (player == null) return false;
        UUID country = a.status == Application.Status.ACCEPTED ? a.holder() : a.country;
        return country != null && Countries.byId(country).map(k -> ua.empirecraft.townyforge.api.Ranks.rules(k.id(), player.getUUID())).orElse(false)
                || a.status == Application.Status.ACCEPTED && ua.empirecraft.registry.core.Lands.holds(EmpireRegistry.ledger(), a, player.getUUID());
    }

    private static boolean editable(CommandContext<CommandSourceStack> c, Application a) {
        if (EmpireRegistry.frozen() != null) {
            fail(c, EmpireRegistry.frozen());
            return false;
        }
        if (!mayor(c.getSource(), a)) {
            fail(c, "Це може лише мер країни, якій належить село, або адміністрація.");
            return false;
        }
        return true;
    }

    private static int help(CommandContext<CommandSourceStack> c) {
        say(c, "Економіка сіл: кожні " + config.intervalDays + " дні TFC (взимку " + config.winterIntervalDays
                + ") село кладе ресурси у свої скрині. Команди (село: номер заявки або «назва» в лапках):");
        say(c, "/emc village info <село>, /emc village types");
        say(c, "/emc village resource <село> <тип>, /emc village resource2 <село> <тип>|none (з рівня " + config.secondResourceLevel + ")");
        say(c, "/emc village chest add <село> (дивіться на скриню), /emc village chest remove <село> <№>");
        if (EmpireRegistry.admin(c.getSource()))
            say(c, "Адмін: list, chest confirm <село> <№>, debuff <село> <відсоток>|auto, produce <село>, reload");
        return 1;
    }

    private static int types(CommandContext<CommandSourceStack> c) {
        config.resources.forEach((key, r) -> say(c, key + ": " + r.name + " — " + itemsText(r.items)));
        return config.resources.size();
    }

    static String itemsText(Map<String, ?> items) {
        List<String> parts = new ArrayList<>();
        items.forEach((id, n) -> parts.add(id + " ×" + (n instanceof Double d ? trim(d) : n)));
        return parts.isEmpty() ? "порожньо" : String.join(", ", parts);
    }

    private static String trim(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.format(java.util.Locale.ROOT, "%.2f", d);
    }

    static List<String> describe(Application a) {
        State state = EmpireRegistry.ledger().villages.get(a.id);
        List<String> out = new ArrayList<>();
        out.add("Село «" + a.name + "» (#" + a.id + ", " + a.status.label + ")");
        if (state == null || state.resource.isBlank()) {
            out.add("Тип ресурсу не вибрано: /emc village resource " + a.id + " <тип>");
        } else {
            VillageEconomy.Resource r = config.resources.get(state.resource);
            out.add("Ресурс: " + (r == null ? state.resource + " (немає в налаштуваннях)" : r.name)
                    + (state.resource2.isBlank() ? "" : "; другий: " + Optional.ofNullable(config.resources.get(state.resource2)).map(x -> x.name).orElse(state.resource2)));
        }
        out.add("Володіння: " + switch (holding(a)) {
            case OWN -> "своє";
            case BANDITS -> "у розбійників";
            case OTHER_COUNTRY -> "захоплене іншою країною";
        } + ", множник " + Math.round(VillageEconomy.holding(config, state == null ? new State() : state, holding(a)) * 100) + "%"
                + (state != null && state.debuff != null ? " (встановлено адміністрацією)" : ""));
        if (state != null) {
            out.add("Скрині (" + state.chests.size() + "/" + config.maxChests + "):");
            for (int i = 0; i < state.chests.size(); i++) {
                Chest chest = state.chests.get(i);
                out.add("  №" + (i + 1) + " " + chest.coords() + " — " + (chest.missing ? "НЕ ЗНАЙДЕНО, призупинено" : chest.confirmed ? "підтверджено" : "чекає підтвердження адміністрації"));
            }
            out.add("Склад села: " + state.buffered() + "/" + config.bufferCap + (state.buffer.isEmpty() ? "" : " (" + itemsText(state.buffer) + ")"));
            if (state.lastCycleDay != Long.MIN_VALUE) out.add("Останній цикл: день " + state.lastCycleDay);
            int from = Math.max(0, state.log.size() - 3);
            for (String line : state.log.subList(from, state.log.size())) out.add("  " + line);
        }
        return out;
    }

    private static int info(CommandContext<CommandSourceStack> c) {
        Application a = village(c);
        if (a == null) return 0;
        for (String line : describe(a)) say(c, line);
        return 1;
    }

    private static int setResource(CommandContext<CommandSourceStack> c, boolean second) {
        Application a = village(c);
        if (a == null || !editable(c, a)) return 0;
        String type = StringArgumentType.getString(c, "type");
        if (!config.resources.containsKey(type)) return fail(c, "Немає типу «" + type + "». Список: /emc village types");
        State state = EmpireRegistry.ledger().village(a.id);
        boolean admin = EmpireRegistry.admin(c.getSource());
        String current = second ? state.resource2 : state.resource;
        if (!admin && !current.isBlank() && a.status == Application.Status.ACCEPTED)
            return fail(c, "Тип ресурсу вже вибрано. Змінити його може лише адміністрація (відкрийте тікет).");
        if (second) {
            if (state.resource.isBlank()) return fail(c, "Спершу виберіть основний тип ресурсу.");
            if (type.equals(state.resource)) return fail(c, "Другий тип має відрізнятися від основного.");
            int level = level(a);
            if (!admin && level < config.secondResourceLevel)
                return fail(c, "Другий тип ресурсу відкривається на рівні села " + config.secondResourceLevel + " (зараз " + level + ").");
            state.resource2 = type;
        } else {
            state.resource = type;
            if (type.equals(state.resource2)) state.resource2 = "";
        }
        state.note(TownyForge.calendarDay(), (second ? "Другий" : "Основний") + " тип: " + type + " (" + c.getSource().getTextName() + ")");
        EmpireRegistry.dirty();
        return say(c, "Селу «" + a.name + "» встановлено " + (second ? "другий " : "") + "тип ресурсу: " + config.resources.get(type).name + ".");
    }

    private static int clearSecond(CommandContext<CommandSourceStack> c) {
        Application a = village(c);
        if (a == null || !editable(c, a)) return 0;
        State state = EmpireRegistry.ledger().village(a.id);
        state.resource2 = "";
        EmpireRegistry.dirty();
        return say(c, "Другий тип ресурсу прибрано.");
    }

    static int level(Application a) {
        UUID holder = a.holder();
        if (holder == null) return 1;
        for (Growth.Village v : Growth.of(EmpireRegistry.ledger(), EmpireRegistry.catalog(), EmpireRegistry.settings(), holder).villages())
            if (v.id() == a.id) return v.level();
        return 1;
    }

    private static int addChest(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        Application a = village(c);
        if (a == null || !editable(c, a)) return 0;
        ServerPlayer player = c.getSource().getPlayerOrException();
        String error = addLookedAt(player, a);
        return error == null ? 1 : fail(c, error);
    }

    /** Adds the container the player looks at. Returns null on success, or why it was refused. */
    static String addLookedAt(ServerPlayer player, Application a) {
        if (a.status != Application.Status.ACCEPTED && !a.status.open()) return "Заявку на це село закрито.";
        HitResult hit = player.pick(6.0, 1f, false); // 1f: the current rotation, not the previous tick's
        if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK) return "Подивіться на скриню (до 6 блоків) і повторіть.";
        ServerLevel level = player.serverLevel();
        BlockPos pos = block.getBlockPos();
        if (!(level.getBlockEntity(pos) instanceof Container)) return "Це не скриня і не інше сховище.";
        String dimension = level.dimension().location().toString();
        if (!dimension.equals(a.dimension)) return "Скриня має бути у тому ж світі, що й село.";
        double dx = pos.getX() - a.x, dz = pos.getZ() - a.z;
        if (Math.sqrt(dx * dx + dz * dz) > config.chestRadius) return "Скриня далі ніж " + config.chestRadius + " блоків від села (" + a.coords() + ").";
        UUID country = a.status == Application.Status.ACCEPTED ? a.holder() : a.country;
        Optional<Countries.Country> claim = Countries.at(level, pos);
        if (claim.isEmpty() || !Objects.equals(claim.get().id(), country))
            return "Скриня має стояти на землі (у клеймі) країни, якій належить село: так її захищає приват міста.";
        State state = EmpireRegistry.ledger().village(a.id);
        for (Chest chest : state.chests)
            if (chest.dimension.equals(dimension) && chest.x == pos.getX() && chest.y == pos.getY() && chest.z == pos.getZ())
                return "Цю скриню вже додано.";
        if (state.chests.size() >= config.maxChests) return "У села вже " + config.maxChests + " скрині: приберіть одну, щоб додати нову.";
        Chest chest = new Chest(dimension, pos.getX(), pos.getY(), pos.getZ());
        state.chests.add(chest);
        int n = state.chests.size();
        state.note(TownyForge.calendarDay(), "Додано скриню №" + n + " " + chest.where() + " (" + player.getGameProfile().getName() + ")");
        EmpireRegistry.dirty();
        boolean admin = EmpireRegistry.admin(player);
        if (admin && a.status == Application.Status.ACCEPTED) chest.confirmed = true;
        if (a.status == Application.Status.ACCEPTED && !admin) {
            tellAdmins(player.server, "Мер додав скриню №" + n + " селу «" + a.name + "» " + chest.where() + ". Підтвердіть: /emc village chest confirm " + a.id + " " + n);
            player.sendSystemMessage(EmpireRegistry.header("Скриню №" + n + " додано. Видача почнеться, коли адміністрація її підтвердить."));
        } else if (!chest.confirmed) {
            player.sendSystemMessage(EmpireRegistry.header("Скриню №" + n + " додано до заявки. Її підтвердять разом із селом."));
        } else {
            player.sendSystemMessage(EmpireRegistry.header("Скриню №" + n + " додано й підтверджено."));
        }
        return null;
    }

    private static int removeChest(CommandContext<CommandSourceStack> c) {
        Application a = village(c);
        if (a == null || !editable(c, a)) return 0;
        String error = remove(a, IntegerArgumentType.getInteger(c, "n"), c.getSource().getTextName());
        return error == null ? say(c, "Скриню прибрано зі списку села. Товар у ній лишився вашим.") : fail(c, error);
    }

    static String remove(Application a, int n, String actor) {
        State state = EmpireRegistry.ledger().village(a.id);
        if (n < 1 || n > state.chests.size()) return "У села немає скрині №" + n + ".";
        Chest chest = state.chests.remove(n - 1);
        state.note(TownyForge.calendarDay(), "Прибрано скриню " + chest.where() + " (" + actor + ")");
        EmpireRegistry.dirty();
        return null;
    }

    private static int confirmChest(CommandContext<CommandSourceStack> c) {
        Application a = village(c);
        if (a == null || !editable(c, a)) return 0;
        State state = EmpireRegistry.ledger().village(a.id);
        int n = IntegerArgumentType.getInteger(c, "n");
        if (n > state.chests.size()) return fail(c, "У села немає скрині №" + n + ".");
        Chest chest = state.chests.get(n - 1);
        chest.confirmed = true;
        state.note(TownyForge.calendarDay(), "Скриню №" + n + " підтверджено (" + c.getSource().getTextName() + ")");
        EmpireRegistry.dirty();
        tellMayor(c.getSource().getServer(), a, "Адміністрація підтвердила скриню №" + n + " села «" + a.name + "».");
        return say(c, "Скриню №" + n + " села «" + a.name + "» підтверджено.");
    }

    private static int list(CommandContext<CommandSourceStack> c) {
        List<Application> villages = EmpireRegistry.ledger().find(a -> isVillage(a) && (a.status == Application.Status.ACCEPTED || a.status.open()));
        if (villages.isEmpty()) return say(c, "Сіл ще немає.");
        for (Application a : villages) {
            State state = EmpireRegistry.ledger().villages.get(a.id);
            long waiting = state == null ? 0 : state.chests.stream().filter(ch -> !ch.confirmed).count();
            long missing = state == null ? 0 : state.chests.stream().filter(ch -> ch.missing).count();
            say(c, "#" + a.id + " «" + a.name + "» (" + a.countryName + ", " + a.status.label + "): "
                    + (state == null || state.resource.isBlank() ? "тип не вибрано" : state.resource + (state.resource2.isBlank() ? "" : "+" + state.resource2))
                    + ", скринь " + (state == null ? 0 : state.chests.size())
                    + (waiting > 0 ? ", чекають підтвердження " + waiting : "") + (missing > 0 ? ", НЕ ЗНАЙДЕНО " + missing : "")
                    + ", склад " + (state == null ? 0 : state.buffered()) + (state != null && state.debuff != null ? ", дебаф " + state.debuff + "%" : ""));
        }
        return villages.size();
    }

    private static int debuff(CommandContext<CommandSourceStack> c, Integer percent) {
        Application a = village(c);
        if (a == null || !editable(c, a)) return 0;
        State state = EmpireRegistry.ledger().village(a.id);
        state.debuff = percent;
        state.note(TownyForge.calendarDay(), (percent == null ? "Дебаф знято" : "Множник видобутку " + percent + "%") + " (" + c.getSource().getTextName() + ")");
        EmpireRegistry.dirty();
        return say(c, percent == null ? "Село «" + a.name + "» знову рахує множник за володінням." : "Видобуток села «" + a.name + "»: " + percent + "% від звичайного, доки не скинете (auto).");
    }

    private static int produceNow(CommandContext<CommandSourceStack> c) {
        Application a = village(c);
        if (a == null || !editable(c, a)) return 0;
        if (a.status != Application.Status.ACCEPTED) return fail(c, "Село ще не прийняте.");
        State state = EmpireRegistry.ledger().village(a.id);
        if (state.resource.isBlank()) return fail(c, "У села не вибрано тип ресурсу.");
        MinecraftServer server = c.getSource().getServer();
        long day = TownyForge.calendarDay();
        String season = season(server);
        state.lastCycleDay = day - (VillageEconomy.winter(season) ? config.winterIntervalDays : config.intervalDays);
        produce(server, a, state, day, season, new HashMap<>());
        deliver(server, a, state);
        EmpireRegistry.dirty();
        say(c, "Позачерговий цикл для «" + a.name + "» виконано (сезон " + season + ").");
        return say(c, "Склад після доставки: " + state.buffered() + (state.buffer.isEmpty() ? "" : " (" + itemsText(state.buffer) + ")"));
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
