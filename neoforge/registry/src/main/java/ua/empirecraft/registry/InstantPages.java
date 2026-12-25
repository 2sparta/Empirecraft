package ua.empirecraft.registry;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import ua.empirecraft.registry.Menus.Page;
import ua.empirecraft.registry.Menus.RegistryMenu;
import ua.empirecraft.registry.Menus.Session;
import ua.empirecraft.registry.core.Catalog;
import ua.empirecraft.townyforge.api.Countries;

/** «Миттєві будівлі» of the admin panel: any building of any country at one click, to try what it gives. */
final class InstantPages {
    private InstantPages() {}

    private static Countries.Country chosen(ServerPlayer player, Session session) {
        return Countries.byId(session.country).or(() -> Countries.of(player.getUUID())).or(() -> Countries.all().stream().findFirst()).orElse(null);
    }

    private static List<Catalog.BuildingType> types(Countries.Country country) {
        boolean bandit = EmpireRegistry.rules().bandit(country.name());
        return EmpireRegistry.catalog().buildings.values().stream().filter(b -> {
            Catalog.SettlementType at = EmpireRegistry.catalog().settlements.get(b.settlement());
            return at != null && at.bandit() == bandit;
        }).toList();
    }

    private static long count(Countries.Country country, Catalog.BuildingType type) {
        return EmpireRegistry.ledger().settlements(country.id()).stream()
                .flatMap(place -> EmpireRegistry.ledger().buildings(place.id).stream()).filter(b -> type.id().equals(b.buildingType)).count();
    }

    static void page(ServerPlayer player, Session session, RegistryMenu menu) {
        Countries.Country country = chosen(player, session);
        menu.put(45, Menus.icon("back", Items.ARROW, "Назад", "До панелі адміністратора"), () -> {
            session.offset = 0;
            Menus.open(player, session, Page.ADMIN);
        });
        menu.put(49, Menus.icon("close", Items.BARRIER, "Закрити", "Повернутися до гри"), player::closeContainer);
        if (country == null) {
            menu.put(22, Menus.icon("help", Items.OAK_SIGN, "Держав ще немає", "Заснуйте свою: /town new <назва>"), null);
            return;
        }
        Menus.list(player, session, menu, types(country), type -> {
            long stands = count(country, type);
            List<String> lore = new ArrayList<>();
            lore.add(EmpireRegistry.catalog().settlements.get(type.settlement()).name() + ": " + Menus.groupName(type.group()));
            if (!type.once().empty()) lore.addAll(Menus.wrap("Дає: " + type.once().describe(" (разово)")));
            if (!type.daily().empty()) lore.addAll(Menus.wrap("Дає: " + type.daily().describe(" на добу")));
            if (stands > 0) lore.add("✔ Стоїть: " + stands);
            lore.add(session.removing ? "Натисніть, щоб прибрати поставлене тут" : stands == 0 ? "Натисніть, щоб поставити" : "Натисніть, щоб поставити ще одну");
            return Menus.glint(Menus.buildingIcon(type, type.name(), lore), stands > 0);
        }, type -> {
            int gone = session.removing ? TestDesk.instantAway(player, country, type) : 0;
            String told = !session.removing ? TestDesk.instant(player, country, type) : gone > 0 ? "Прибрано: «" + type.name() + "», " + gone + "."
                    : "§cПоставлених із цієї панелі тут немає. Справжні будівлі гравців вона не чіпає.";
            player.sendSystemMessage(told.startsWith("§c") ? Component.literal(told) : EmpireRegistry.header(told));
            Menus.open(player, session, Page.INSTANT);
        }, "Каталог будівель порожній.");
        List<Countries.Country> all = Countries.all();
        menu.put(47, Menus.icon("crown", Items.GOLDEN_HELMET, "Держава: " + country.name(), "Кому з'явиться будівля. Усього держав: " + all.size() + ".", "Натисніть, щоб узяти наступну."), () -> {
            int at = 0;
            for (int i = 0; i < all.size(); i++) if (all.get(i).id().equals(country.id())) at = i;
            session.country = all.get((at + 1) % all.size()).id();
            session.offset = 0;
            Menus.open(player, session, Page.INSTANT);
        });
        menu.put(51, Menus.icon(session.removing ? "remove" : "castle", session.removing ? Items.BARRIER : Items.BRICKS, session.removing ? "Зараз: прибирати" : "Зараз: ставити",
                "Натисніть, щоб перемкнути."), () -> {
            session.removing = !session.removing;
            Menus.open(player, session, Page.INSTANT);
        });
    }

    /** {@code /emc buildings admin instant <будівля> [держава]}. */
    static String command(CommandContext<CommandSourceStack> c, String name) throws CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        Catalog.BuildingType type = EmpireRegistry.catalog().buildings.get(StringArgumentType.getString(c, "building"));
        Countries.Country country = name.isBlank() ? Countries.of(player.getUUID()).orElse(null) : Countries.byName(name.trim()).orElse(null);
        if (type == null) return "Такої будівлі в каталозі немає.";
        if (country == null) return name.isBlank() ? "Ви не в державі: допишіть її назву в кінці команди." : "Такої держави немає: " + name;
        String told = TestDesk.instant(player, country, type);
        return told.startsWith("§c") ? told.substring(2) : told;
    }
}
