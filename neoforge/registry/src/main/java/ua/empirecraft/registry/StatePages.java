package ua.empirecraft.registry;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import ua.empirecraft.diplomacy.Papers;
import ua.empirecraft.registry.Menus.Page;
import ua.empirecraft.registry.Menus.RegistryMenu;
import ua.empirecraft.registry.Menus.Session;
import ua.empirecraft.townyforge.api.Countries;
import ua.empirecraft.townyforge.api.States;

/**
 * «Налаштування держави»: the head chooses culture, religion and form of government. The first choice of each is
 * free; changing culture or religion later costs gold coins. Until the head has chosen all three (and drawn a
 * signature) the country menu shows only those two buttons.
 */
final class StatePages {
    private StatePages() {}

    static boolean isSetup(Page page) {
        return page == Page.STATE || page == Page.CULTURE || page == Page.RELIGION || page == Page.GOVERNMENT;
    }

    /** What still closes the menu for this player, or null when it is open. Only the head answers for the choices. */
    static String missing(ServerPlayer player) {
        if (!Papers.hasSignature(player.getUUID())) return "Спершу створіть свій підпис: «Підпис» у меню держави.";
        Optional<Countries.Country> country = Countries.of(player.getUUID());
        if (country.isPresent() && country.get().isLeader(player.getUUID()) && !States.of(country.get().id()).complete())
            return "Спершу завершіть «Налаштування держави»: культура, віра й тип правління.";
        return null;
    }

    static States.Field field(Page page) {
        return switch (page) {
            case CULTURE -> States.Field.CULTURE;
            case RELIGION -> States.Field.RELIGION;
            case GOVERNMENT -> States.Field.GOVERNMENT;
            default -> null;
        };
    }

    static String art(States.Field field, String id) {
        return "state/" + field.name().toLowerCase(Locale.ROOT) + "_" + id;
    }

    /** The button on the country page. */
    static void button(ServerPlayer player, Session session, RegistryMenu menu, Countries.Country country) {
        States.State state = States.of(country.id());
        List<String> lore = new ArrayList<>();
        for (States.Field field : States.Field.values()) lore.add(field.title + ": " + state.title(field));
        boolean head = country.isLeader(player.getUUID());
        lore.add(head ? state.complete() ? "Натисніть, щоб переглянути або змінити." : "Оберіть усе, щоб відкрити меню держави."
                : "Обирає глава держави.");
        menu.put(36, Menus.glint(Menus.icon("settings", Items.COMPARATOR, "Налаштування держави", lore.toArray(String[]::new)),
                head && !state.complete()), () -> Menus.open(player, session, Page.STATE));
    }

    static void state(ServerPlayer player, Session session, RegistryMenu menu) {
        back(player, session, menu, Page.TOWN, "До меню держави");
        Countries.Country country = Countries.of(player.getUUID()).orElse(null);
        if (country == null) {
            menu.put(22, Menus.icon("help", Items.OAK_SIGN, "Ви не в державі"), null);
            return;
        }
        States.State state = States.of(country.id());
        boolean head = country.isLeader(player.getUUID());
        menu.put(4, Menus.icon("crown", Items.GOLDEN_HELMET, country.name(),
                head ? "Ви - глава держави." : "Змінює лише глава держави."), null);
        int slot = 20;
        for (Page page : List.of(Page.CULTURE, Page.RELIGION, Page.GOVERNMENT)) {
            States.Field field = field(page);
            States.Option chosen = field.option(state.get(field));
            List<String> lore = new ArrayList<>();
            lore.add(field.title + ": " + state.title(field));
            if (chosen != null) lore.addAll(Menus.wrap(chosen.about()));
            if (field == States.Field.CULTURE) lore.add("Від культури залежить вигляд нових рекрутів.");
            lore.add(!head ? "Обирає глава держави." : chosen == null ? "Натисніть, щоб обрати." : "Натисніть, щоб змінити.");
            menu.put(slot, Menus.glint(Menus.icon(chosen == null ? "help" : art(field, chosen.id()), Items.PAPER,
                    chosen == null ? field.title + ": оберіть" : name(field, chosen), lore.toArray(String[]::new)), head && chosen == null),
                    () -> Menus.open(player, session, page));
            slot += 2;
        }
        if (state.complete())
            menu.put(31, Menus.icon("name", Items.NAME_TAG, "Титули", "Як у вашій державі звуть царя, князів,", "графів, довірену особу й простих людей."),
                    () -> Menus.open(player, session, Page.TITLES));
        if (head && ua.empirecraft.diplomacy.Seals.seat(country.id())) {
            boolean has = ua.empirecraft.diplomacy.Seals.has(country.id());
            menu.put(33, Menus.glint(PaperPages.icon("document/seal", "confirm", Items.RED_DYE, "Печатка держави", has ? "Вирізати нову: стара втратить силу." : "Намалюйте знак своєї держави на воску.",
                    "Ви отримаєте печатку в руки.", "Без її відбитка договори не діють."), !has), () -> ua.empirecraft.diplomacy.Seals.open(player, true));
        }
    }

    private static String name(States.Field field, States.Option option) {
        return field == States.Field.CULTURE ? option.title() + " культура" : option.title();
    }

    static void choose(ServerPlayer player, Session session, RegistryMenu menu) {
        States.Field field = field(session.page);
        back(player, session, menu, Page.STATE, "До налаштувань держави");
        Countries.Country country = Countries.of(player.getUUID()).orElse(null);
        if (country == null || field == null) {
            menu.put(22, Menus.icon("help", Items.OAK_SIGN, "Ви не в державі"), null);
            return;
        }
        States.State state = States.of(country.id());
        String now = state.get(field);
        boolean head = country.isLeader(player.getUUID());
        int cost = cost(field, now);
        menu.put(4, Menus.icon(now.isEmpty() ? "help" : art(field, now), Items.PAPER, "Зараз: " + state.title(field),
                cost == 0 ? "Вибір безкоштовний." : "Зміна коштує " + cost + " " + currency() + "."), null);
        int slot = 18;
        for (States.Option option : field.options) {
            boolean chosen = option.id().equals(now), pending = option.id().equals(session.pending);
            List<String> lore = new ArrayList<>(Menus.wrap(option.about()));
            lore.add(chosen ? "✔ Обрано" : !head ? "Обирає глава держави."
                    : cost == 0 ? "Натисніть, щоб обрати." : pending ? "Натисніть ще раз, щоб заплатити " + cost + " " + currency()
                    : "Натисніть двічі: зміна коштує " + cost + " " + currency());
            menu.put(slot++, Menus.glint(Menus.icon(art(field, option.id()), Items.PAPER, option.title(), lore.toArray(String[]::new)),
                    chosen || pending), chosen ? null : () -> {
                if (cost > 0 && head && !option.id().equals(session.pending)) {
                    session.pending = option.id();
                    player.sendSystemMessage(EmpireRegistry.header("Змінити на «" + option.title() + "» за " + cost + " " + currency()
                            + "? Натисніть ще раз, щоб підтвердити."));
                    Menus.open(player, session, session.page);
                    return;
                }
                session.pending = "";
                String error = pick(player, field, option.id());
                if (error != null) player.sendSystemMessage(Component.literal(error).withStyle(ChatFormatting.RED));
                // choosing the last of the three opens the country menu
                boolean done = error == null && cost == 0 && !state.complete() && States.of(country.id()).complete();
                Menus.open(player, session, error != null ? session.page : done ? Page.TOWN : Page.STATE);
            });
        }
    }

    private static void back(ServerPlayer player, Session session, RegistryMenu menu, Page page, String where) {
        menu.put(45, Menus.icon("back", Items.ARROW, "Назад", where), () -> Menus.open(player, session, page));
        menu.put(49, Menus.icon("close", Items.BARRIER, "Закрити", "Повернутися до гри"), player::closeContainer);
    }

    static int cost(States.Field field, String now) {
        return now.isEmpty() || field == States.Field.GOVERNMENT ? 0 : Math.max(0, EmpireRegistry.settings().stateChangeCost);
    }

    private static String currency() {
        return RecruitHire.price("recruit").name();
    }

    /** The head picks an option, paying for a change. Returns null on success, or why not. */
    static String pick(ServerPlayer player, States.Field field, String id) {
        Countries.Country country = Countries.of(player.getUUID()).orElse(null);
        if (country == null) return "Ви не в державі.";
        if (!country.isLeader(player.getUUID())) return "Це обирає лише глава держави.";
        States.Option option = field.option(id);
        if (option == null) return "Такого вибору немає: " + id;
        String now = States.of(country.id()).get(field);
        if (now.equals(id)) return "Це вже обрано.";
        int cost = cost(field, now);
        if (cost > 0) {
            String error = RecruitHire.pay(player, cost);
            if (error != null) return error;
        }
        States.set(country.id(), field, id);
        EmpireRegistry.LOG.info("{} of {}: {} -> {} by {} (cost {})", field, country.name(), now, id, player.getGameProfile().getName(), cost);
        tell(country, field.title + " держави: " + option.title() + (cost > 0 ? " (сплачено " + cost + " " + currency() + ")" : "") + ".");
        return null;
    }

    private static void tell(Countries.Country country, String text) {
        for (UUID resident : country.residents()) {
            ServerPlayer online = EmpireRegistry.server().getPlayerList().getPlayer(resident);
            if (online != null) online.sendSystemMessage(EmpireRegistry.header(text));
        }
    }

    // ---- /emc state ----

    /** /emc state [країна]; for administrators: /emc state set|clear culture|religion|government ... */
    static LiteralArgumentBuilder<CommandSourceStack> node() {
        var set = Commands.literal("set").requires(EmpireRegistry::admin);
        var clear = Commands.literal("clear").requires(EmpireRegistry::admin);
        for (States.Field field : States.Field.values()) {
            String key = field.name().toLowerCase(Locale.ROOT);
            set.then(Commands.literal(key).then(Commands.argument("id", StringArgumentType.word())
                    .suggests((c, b) -> SharedSuggestionProvider.suggest(field.options.stream().map(States.Option::id), b))
                    .then(Commands.argument("country", StringArgumentType.greedyString())
                            .executes(c -> admin(c, field, StringArgumentType.getString(c, "id"))))));
            clear.then(Commands.literal(key).then(Commands.argument("country", StringArgumentType.greedyString()).executes(c -> admin(c, field, ""))));
        }
        return Commands.literal("state").executes(c -> show(c, Countries.of(c.getSource().getPlayerOrException().getUUID())))
                .then(set).then(clear)
                .then(Commands.literal("show").then(Commands.argument("country", StringArgumentType.greedyString())
                        .executes(c -> show(c, Countries.byName(StringArgumentType.getString(c, "country"))))));
    }

    private static int show(CommandContext<CommandSourceStack> c, Optional<Countries.Country> country) {
        if (country.isEmpty()) {
            c.getSource().sendFailure(Component.literal("Країну не знайдено."));
            return 0;
        }
        States.State state = States.of(country.get().id());
        StringBuilder text = new StringBuilder(country.get().name());
        for (States.Field field : States.Field.values()) text.append(" · ").append(field.title).append(": ").append(state.title(field));
        c.getSource().sendSuccess(() -> Component.literal(text.toString()), false);
        return 1;
    }

    private static int admin(CommandContext<CommandSourceStack> c, States.Field field, String id) {
        Optional<Countries.Country> country = Countries.byName(StringArgumentType.getString(c, "country"));
        if (country.isEmpty() || !States.set(country.get().id(), field, id)) {
            c.getSource().sendFailure(Component.literal(country.isEmpty() ? "Країну не знайдено." : "Такого вибору немає: " + id));
            return 0;
        }
        EmpireRegistry.LOG.info("{} of {} set to '{}' by administrator {}", field, country.get().name(), id, c.getSource().getTextName());
        return show(c, country);
    }
}
