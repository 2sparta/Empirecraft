package ua.empirecraft.townymap;

import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.minecraft.commands.Commands;

/** Native /market and /fleet screens when the Bukkit market plugin is not present. */
@EventBusSubscriber(modid = EmpireTownyMap.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public final class NativeMarket {
    private static final Map<UUID, String> MARKET = new HashMap<>();
    private static final Map<UUID, String> FLEET = new HashMap<>();
    private static final String[] SECTION_LABELS = {"goods", "fx", "jobs", "credit", "assets", "mine", "mail", "manage", "admin"};

    private NativeMarket() {
    }

    @SubscribeEvent public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("market").executes(ctx -> {
            openMarket(ctx.getSource().getPlayerOrException());
            return 1;
        }));
        event.getDispatcher().register(Commands.literal("fleet").executes(ctx -> {
            openFleet(ctx.getSource().getPlayerOrException());
            return 1;
        }));
    }

    public static void openMarket(ServerPlayer player) {
        String session = UUID.randomUUID().toString();
        MARKET.put(player.getUUID(), session);
        if (!Net.present(player)) { player.sendSystemMessage(Component.literal("Для екрана ринку встановіть міст Empirecraft на клієнті.")); return; }
        MarketNetwork.send(player, marketState(player, session, "view", "fx"), true, "");
    }

    public static void openFleet(ServerPlayer player) {
        String session = UUID.randomUUID().toString();
        FLEET.put(player.getUUID(), session);
        if (!Net.present(player)) { player.sendSystemMessage(Component.literal("Для меню флоту встановіть міст Empirecraft на клієнті.")); return; }
        FleetNetwork.sendNative(player, fleetState(player, session, "view", "fleet"), true, "");
    }

    static Map<String, Object> market(ServerPlayer player, String session, String action, String section) {
        String known = MARKET.get(player.getUUID());
        if (known == null || !known.equals(session)) session = known == null ? rememberMarket(player) : known;
        return marketState(player, session, action == null ? "view" : action, section == null || section.isBlank() ? "fx" : section);
    }

    private static String rememberMarket(ServerPlayer player) {
        String session = UUID.randomUUID().toString();
        MARKET.put(player.getUUID(), session);
        return session;
    }

    static Map<String, Object> fleet(ServerPlayer player, String session, String action, String section) {
        String known = FLEET.get(player.getUUID());
        if (known == null || !known.equals(session)) {
            session = UUID.randomUUID().toString();
            FLEET.put(player.getUUID(), session);
        }
        return fleetState(player, session, action == null ? "view" : action, section == null || section.isBlank() ? "fleet" : section);
    }

    private static Map<String, Object> marketState(ServerPlayer player, String session, String action, String section) {
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("session", session);
        state.put("marketName", "Держава");
        state.put("locale", "uk");
        state.put("section", section);
        List<Map<String, Object>> departments = new ArrayList<>();
        for (String id : SECTION_LABELS) {
            Map<String, Object> dep = new LinkedHashMap<>();
            dep.put("id", id);
            dep.put("open", id.equals("fx") || id.equals("manage"));
            dep.put("reason", "Відділ ще не перенесено на NeoForge.");
            departments.add(dep);
        }
        state.put("departments", departments);
        state.put("forms", List.of());
        state.put("rows", List.of());
        List<String> messages = new ArrayList<>();
        if (!"view".equals(action) && !"refresh".equals(action)) {
            state.put("error", "Ця дія ринку поки доступна лише через команди /market.");
        }
        if ("fx".equals(section)) {
            messages.add("Обмін валюти доступний через /currency або команди /market.");
            messages.add("Товарний, кредитний та інші відділи ще не перенесені в NeoForge-збірку.");
        } else {
            messages.add("Цей відділ ще не перенесено на NeoForge; відкрийте «Валюти» або «Керування».");
        }
        state.put("messages", messages);
        return state;
    }

    private static Map<String, Object> fleetState(ServerPlayer player, String session, String action, String section) {
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("session", session);
        state.put("city", "Держава");
        state.put("locale", "uk");
        state.put("section", section);
        state.put("pages", 1);
        state.put("page", 1);
        state.put("rows", List.of());
        state.put("forms", List.of());
        if (!"view".equals(action)) state.put("error", "Ця дія флоту поки доступна лише через команди /fleet.");
        List<String> messages = new ArrayList<>();
        messages.add("Флот: кораблі й екіпажі ще не перенесені в NeoForge-збірку.");
        messages.add("Доступні команди: /fleet list, /fleet info, /fleet name, /fleet captain.");
        state.put("messages", messages);
        return state;
    }
}
