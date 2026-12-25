package ua.empirecraft.registry;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.server.permission.PermissionAPI;
import net.neoforged.neoforge.server.permission.events.PermissionGatherEvent;
import net.neoforged.neoforge.server.permission.nodes.PermissionNode;
import net.neoforged.neoforge.server.permission.nodes.PermissionTypes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.empirecraft.registry.core.Application;
import ua.empirecraft.registry.core.Catalog;
import ua.empirecraft.registry.core.Ledger;
import ua.empirecraft.registry.core.Rules;
import ua.empirecraft.registry.core.Settings;
import ua.empirecraft.townyforge.api.Countries;
import ua.empirecraft.townyforge.api.Ranks;

/**
 * Building and settlement registry: {@code /emc buildings}. Players file forms, administrators accept or reject them
 * with a reason, decisions reach the player in game (or at the next login) and the Discord channel.
 */
@Mod(EmpireRegistry.ID)
public final class EmpireRegistry {
    public static final String ID = "empirecraft_registry";
    static final Logger LOG = LoggerFactory.getLogger("EmpireCraft/registry");
    static final PermissionNode<Boolean> ADMIN = new PermissionNode<>(ID, "admin", PermissionTypes.BOOLEAN,
            (player, uuid, context) -> player != null && player.hasPermissions(settings().adminPermissionLevel));
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(ZoneId.systemDefault());

    private static Settings settings = new Settings();
    private static Catalog catalog;
    private static String loadError = "";
    private static MinecraftServer server;
    private static final Map<UUID, Long> LAST_SUBMIT = new HashMap<>();

    public EmpireRegistry(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(EmpireRegistry::onCommands);
        NeoForge.EVENT_BUS.addListener(EmpireRegistry::onStarting);
        NeoForge.EVENT_BUS.addListener(EmpireRegistry::onStopped);
        NeoForge.EVENT_BUS.addListener(EmpireRegistry::onLogin);
        NeoForge.EVENT_BUS.addListener(EmpireRegistry::onChat);
        NeoForge.EVENT_BUS.addListener(EmpireRegistry::onPermissions);
        NeoForge.EVENT_BUS.addListener(StatsSync::onTick);
        NeoForge.EVENT_BUS.addListener(Villages::onTick);
        NeoForge.EVENT_BUS.addListener(Hospitals::onTick);
        NeoForge.EVENT_BUS.addListener(PaperPages::onUse);
        ua.empirecraft.diplomacy.Deeds.lands(PaperPages.LANDS);
        NeoForge.EVENT_BUS.addListener(Raiding::onTick);
        NeoForge.EVENT_BUS.addListener(Capturing::onTick);
        if (atlas()) Realms.init();
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> Menus.forget(e.getEntity().getUUID()));
    }

    /** The world map of the atlas shows countries only when the server has the atlas mod too. */
    static boolean atlas() {
        return net.neoforged.fml.ModList.get().isLoaded("empirecraft_atlas");
    }

    // ---- lifecycle ----

    private static void onCommands(RegisterCommandsEvent event) {
        RegistryCommands.register(event.getDispatcher());
    }

    private static void onPermissions(PermissionGatherEvent.Nodes event) {
        event.addNodes(ADMIN);
    }

    private static void onStarting(ServerStartingEvent event) {
        server = event.getServer();
        Ranks.lords(LandPages::title);
        reload();
        List<String> unknown = new java.util.ArrayList<>();
        for (Catalog.SettlementType s : catalog().settlements.values()) if (Menus.item(s.icon()) == net.minecraft.world.item.Items.PAPER) unknown.add(s.icon());
        for (Catalog.BuildingType b : catalog().buildings.values()) if (Menus.item(b.icon()) == net.minecraft.world.item.Items.PAPER) unknown.add(b.icon());
        if (!unknown.isEmpty()) LOG.warn("Catalog icons not found, shown as paper: {}", unknown);
        Ledger ledger = ledger();
        LOG.info("Registry ready: {} applications ({} waiting), catalog {} settlement types / {} buildings{}",
                ledger.applications.size(), ledger.find(a -> a.status.open()).size(),
                catalog.settlements.size(), catalog.buildings.size(), loadError.isEmpty() ? "" : "; " + loadError);
        if (RegistryData.get(server).frozen != null) LOG.error("{}", frozen());
        else TestDesk.names();
    }

    private static void onStopped(ServerStoppedEvent event) {
        server = null;
        StatsSync.reset();
        Raiding.reset();
        LAST_SUBMIT.clear();
        Menus.clear();
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || server == null) return;
        RegistryData data = RegistryData.get(server);
        List<String> notices = data.ledger.takeNotices(player.getUUID());
        if (!notices.isEmpty()) {
            data.setDirty();
            player.sendSystemMessage(header("Поки вас не було, розглянуто ваші заявки:"));
            for (String text : notices) player.sendSystemMessage(Component.literal(" • " + text).withStyle(ChatFormatting.WHITE));
            player.sendSystemMessage(link("[Мої заявки]", "/emc buildings mine", "Відкрити список заявок"));
        }
        if (admin(player)) {
            if (data.frozen != null) player.sendSystemMessage(Component.literal("[Реєстр] " + frozen()).withStyle(ChatFormatting.RED));
            long waiting = data.ledger.find(a -> a.status.open()).size();
            if (waiting > 0) player.sendSystemMessage(header("Заявок на розгляді: " + waiting + " ")
                    .append(link("[Панель]", "/emc buildings admin", "Відкрити панель адміністратора")));
        }
    }

    private static void onChat(ServerChatEvent event) {
        if (Prompts.capture(event.getPlayer(), event.getRawText())) event.setCanceled(true);
    }

    /** Reads both config files; a broken file keeps the previous values and is reported in /emc debug and the log. */
    static String reload() {
        Path dir = FMLPaths.CONFIGDIR.get();
        StringBuilder problems = new StringBuilder();
        Path settingsFile = dir.resolve("empirecraft-registry.json");
        try {
            if (Files.exists(settingsFile)) settings = Settings.parse(Files.readString(settingsFile, StandardCharsets.UTF_8));
            Files.writeString(settingsFile, settings.write(), StandardCharsets.UTF_8); // adds keys new in this version
        } catch (IOException | RuntimeException ex) {
            problems.append("налаштування: ").append(ex.getMessage()).append("; ");
            LOG.error("Could not read {}: {}", settingsFile, ex.toString());
        }
        Path catalogFile = dir.resolve("empirecraft-registry-catalog.json");
        try {
            if (!Files.exists(catalogFile)) Files.writeString(catalogFile, defaultCatalog(), StandardCharsets.UTF_8);
            String text = Files.readString(catalogFile, StandardCharsets.UTF_8);
            String upgraded = Catalog.upgrade(text, defaultCatalog());
            if (upgraded != null) {
                Path backup = dir.resolve("empirecraft-registry-catalog.before-upgrade.json");
                if (!Files.exists(backup)) Files.writeString(backup, text, StandardCharsets.UTF_8);
                Files.writeString(catalogFile, upgraded, StandardCharsets.UTF_8);
                LOG.info("Catalog upgraded: new built-in buildings added, existing entries kept (backup {})", backup.getFileName());
                text = upgraded;
            }
            catalog = Catalog.parse(text);
        } catch (IOException | RuntimeException ex) {
            problems.append("каталог: ").append(ex.getMessage());
            LOG.error("Could not read {}, using the built-in catalog: {}", catalogFile, ex.toString());
            if (catalog == null) catalog = Catalog.parse(defaultCatalog());
        }
        Villages.reload(dir, problems);
        Raiding.reload(dir, problems);
        loadError = problems.toString();
        return loadError;
    }

    static String defaultCatalog() {
        try (InputStream in = EmpireRegistry.class.getResourceAsStream("/empirecraft_registry/default-catalog.json")) {
            if (in == null) throw new IllegalStateException("default-catalog.json is missing from the jar");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    // ---- state ----

    static Settings settings() {
        return settings;
    }

    static Catalog catalog() {
        if (catalog == null) catalog = Catalog.parse(defaultCatalog());
        return catalog;
    }

    static Rules rules() {
        return new Rules(catalog(), settings);
    }

    static Ledger ledger() {
        return RegistryData.get(server).ledger;
    }

    /** Non-null when the saved registry could not be read: every change is refused so nothing is overwritten. */
    static String frozen() {
        String error = RegistryData.get(server).frozen;
        return error == null ? null : "Реєстр лише для читання: збережені дані не вдалося прочитати (" + error
                + "). Зміни заблоковано, щоб нічого не перезаписати. Поверніть версію мода, якою збережено світ.";
    }

    static void dirty() {
        RegistryData.get(server).setDirty();
    }

    static MinecraftServer server() {
        return server;
    }

    public static String status() {
        if (server == null) return "сервер не запущений";
        Ledger ledger = ledger();
        return "заявок " + ledger.applications.size() + ", на розгляді " + ledger.find(a -> a.status.open()).size()
                + ", каталог " + catalog().buildings.size() + " будівель" + (loadError.isEmpty() ? "" : "; ПОМИЛКА " + loadError)
                + (RegistryData.get(server).frozen == null ? "" : "; ПОМИЛКА дані не прочитано, реєстр лише для читання");
    }

    static boolean admin(ServerPlayer player) {
        try {
            return PermissionAPI.getPermission(player, ADMIN);
        } catch (RuntimeException notRegistered) {
            return player.hasPermissions(settings.adminPermissionLevel);
        }
    }

    static boolean admin(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        return player == null ? source.hasPermission(settings.adminPermissionLevel) : admin(player);
    }

    static Rules.Who who(ServerPlayer player) {
        Optional<Countries.Country> country = Countries.of(player.getUUID());
        return new Rules.Who(player.getUUID(), player.getGameProfile().getName(),
                country.map(Countries.Country::id).orElse(null), country.map(Countries.Country::name).orElse(""),
                country.map(c -> Ranks.rules(c.id(), player.getUUID())).orElse(false));
    }

    // ---- actions ----

    /** Files a form. Returns the new application, or the reasons it was refused. */
    static Object submit(ServerPlayer player, Rules.Form form) {
        String frozen = frozen();
        if (frozen != null) return List.of(frozen);
        Rules.Who who = who(player);
        Ledger ledger = ledger();
        long now = System.currentTimeMillis();
        Rules.Result result = rules().check(ledger, who, form, now, LAST_SUBMIT.getOrDefault(player.getUUID(), 0L));
        if (!result.ok()) return result.errors();
        Application a = new Application();
        a.id = ledger.nextId++;
        a.kind = form.kind();
        a.player = who.player();
        a.playerName = who.playerName();
        a.country = who.country();
        a.countryName = who.countryName();
        a.bandit = rules().bandit(who.countryName());
        a.settlementType = form.settlementType();
        a.parent = form.parent();
        a.settlement = form.settlement();
        a.buildingType = form.buildingType() == null ? "" : form.buildingType();
        Application settlement = form.kind() == Application.Kind.BUILDING ? ledger.get(form.settlement()) : null;
        a.name = settlement != null ? settlement.name : form.name().trim();
        a.dimension = form.dimension();
        a.x = form.x();
        a.y = form.y();
        a.z = form.z();
        a.createdAt = now;
        if (a.kind == Application.Kind.SETTLEMENT) a.owner = a.country;
        a.warnings.addAll(result.warnings());
        a.history.add(new Application.Event(now, a.playerName, "подано"));
        ledger.applications.add(a);
        LAST_SUBMIT.put(player.getUUID(), now);
        dirty();
        LOG.info("Application #{} filed by {} ({}): {}", a.id, a.playerName, a.countryName, title(a));
        for (ServerPlayer online : server.getPlayerList().getPlayers())
            if (admin(online) && !online.getUUID().equals(player.getUUID()))
                online.sendSystemMessage(header("Нова заявка #" + a.id + ": " + title(a) + " від " + a.playerName + " ")
                        .append(link("[Переглянути]", "/emc buildings admin show " + a.id, "Відкрити заявку")));
        discord("Нова заявка #" + a.id, title(a), a, Map.of());
        return a;
    }

    static String accept(String actor, int id, boolean force) {
        String frozen = frozen();
        if (frozen != null) return frozen;
        Ledger ledger = ledger();
        Application a = ledger.get(id);
        if (a == null) return "Заявки #" + id + " немає.";
        if (!a.status.open()) return "Заявка #" + id + " уже " + a.status.label + ".";
        Rules.Result check = rules().checkAccept(ledger, a);
        if (!check.ok() && !force)
            return "Не можна прийняти #" + id + ": " + String.join(" ", check.errors()) + " Щоб прийняти попри це: /emc buildings admin accept " + id + " force";
        decide(a, Application.Status.ACCEPTED, actor, force && !check.ok() ? "примусово: " + String.join(" ", check.errors()) : "");
        tell(a, "Заявку #" + a.id + " (" + title(a) + ") прийнято.");
        discord("Заявку #" + a.id + " прийнято", title(a), a, Map.of("Рішення", actor));
        return "Заявку #" + id + " прийнято.";
    }

    /** A settlement or a building of /emc test: accepted at once, without a word to Discord. */
    static void acceptTest(Application a, String actor) {
        decide(a, Application.Status.ACCEPTED, actor, "для перевірки, без будівництва");
    }

    static void withdrawTest(Application a, String actor) {
        decide(a, Application.Status.WITHDRAWN, actor, "перевірку закінчено");
    }

    /** Destroyed in a raid: it stays in the history, but counts and gives nothing any more. */
    static void raze(Application a, String actor, String why) {
        a.reason = why;
        decide(a, Application.Status.WITHDRAWN, actor, why);
    }

    static String reject(String actor, int id, String reason) {
        String frozen = frozen();
        if (frozen != null) return frozen;
        Ledger ledger = ledger();
        Application a = ledger.get(id);
        if (a == null) return "Заявки #" + id + " немає.";
        if (!a.status.open()) return "Заявка #" + id + " уже " + a.status.label + ".";
        String why = reason == null ? "" : reason.trim();
        if (why.length() < settings.reasonMin) return "Вкажіть причину відмови (від " + settings.reasonMin + " символів).";
        a.reason = why;
        decide(a, Application.Status.REJECTED, actor, why);
        tell(a, "Заявку #" + a.id + " (" + title(a) + ") відхилено. Причина: " + why);
        discord("Заявку #" + a.id + " відхилено", title(a), a, Map.of("Рішення", actor, "Причина", why));
        return "Заявку #" + id + " відхилено.";
    }

    static String withdraw(ServerPlayer player, int id) {
        String frozen = frozen();
        if (frozen != null) return frozen;
        Application a = ledger().get(id);
        if (a == null || !player.getUUID().equals(a.player)) return "Це не ваша заявка.";
        if (!a.status.open()) return "Заявка #" + id + " уже " + a.status.label + ".";
        decide(a, Application.Status.WITHDRAWN, player.getGameProfile().getName(), "");
        return "Заявку #" + id + " відкликано.";
    }

    private static void decide(Application a, Application.Status status, String actor, String note) {
        long now = System.currentTimeMillis();
        a.status = status;
        a.decidedAt = now;
        a.decidedBy = actor;
        a.history.add(new Application.Event(now, actor, status.label + (note.isEmpty() ? "" : ": " + note)));
        dirty();
        StatsSync.request();
        if (status == Application.Status.ACCEPTED) Villages.accepted(a, actor);
        LOG.info("Application #{} {} by {}{}", a.id, status, actor, note.isEmpty() ? "" : " (" + note + ")");
    }

    /** Online: a chat message now. Offline: kept in the ledger until the next login. */
    private static void tell(Application a, String text) {
        ServerPlayer online = server.getPlayerList().getPlayer(a.player);
        if (online != null) {
            online.sendSystemMessage(header(text + " ").append(link("[Мої заявки]", "/emc buildings mine", "Відкрити список заявок")));
        } else {
            ledger().notice(a.player, text);
            dirty();
        }
    }

    private static void discord(String title, String text, Application a, Map<String, String> more) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("Країна", a.countryName + (a.bandit ? " (розбійники)" : ""));
        fields.put("Гравець", a.playerName);
        fields.put("Координати", a.bandit ? "приховано: лігво" : a.coords()); // the channel may be public
        fields.putAll(more);
        Discord.send(server, settings.discordChannel, title, text, fields);
    }

    // ---- text ----

    static String title(Application a) {
        Catalog.SettlementType type = catalog().settlements.get(a.settlementType);
        String settlement = type == null ? a.settlementType : type.name();
        if (a.kind == Application.Kind.SETTLEMENT) return settlement + " «" + a.name + "»";
        Catalog.BuildingType building = catalog().buildings.get(a.buildingType);
        return (building == null ? a.buildingType : building.name()) + " у «" + a.name + "»";
    }

    static String time(long millis) {
        return millis <= 0 ? "—" : TIME.format(Instant.ofEpochMilli(millis));
    }

    static MutableComponent header(String text) {
        return Component.literal("[Реєстр] ").withStyle(ChatFormatting.GOLD).append(Component.literal(text).withStyle(ChatFormatting.YELLOW));
    }

    static MutableComponent link(String label, String command, String hover) {
        return Component.literal(label).withStyle(Style.EMPTY.withColor(ChatFormatting.AQUA).withUnderlined(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(hover))));
    }

    static MutableComponent suggest(String label, String command, String hover) {
        return Component.literal(label).withStyle(Style.EMPTY.withColor(ChatFormatting.AQUA).withUnderlined(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, command))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(hover))));
    }
}
