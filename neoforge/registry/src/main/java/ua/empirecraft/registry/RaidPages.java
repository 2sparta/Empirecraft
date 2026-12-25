package ua.empirecraft.registry;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import ua.empirecraft.diplomacy.Breaking;
import ua.empirecraft.diplomacy.Papers;
import ua.empirecraft.registry.Menus.Page;
import ua.empirecraft.registry.Menus.RegistryMenu;
import ua.empirecraft.registry.Menus.Session;
import ua.empirecraft.registry.core.Application;
import ua.empirecraft.registry.core.Raids;
import ua.empirecraft.registry.core.Raids.Raid;
import ua.empirecraft.townyforge.api.Countries;
import ua.empirecraft.townyforge.api.Treaties;

/** «Дипломатія» in {@code /t menu}: the treaty sheet, raids on villages, and the bandit lairs that have been found. */
final class RaidPages {
    private RaidPages() {}

    private static Countries.Country frame(ServerPlayer player, Session session, RegistryMenu menu, Page back, String where) {
        menu.put(45, Menus.icon("back", Items.ARROW, "Назад", where), () -> {
            session.offset = 0;
            Menus.open(player, session, back);
        });
        menu.put(49, Menus.icon("close", Items.BARRIER, "Закрити", "Повернутися до гри"), player::closeContainer);
        Countries.Country country = Countries.of(player.getUUID()).orElse(null);
        if (country == null) menu.put(22, Menus.icon("help", Items.OAK_SIGN, "Ви не в державі"), null);
        return country;
    }

    static void diplomacy(ServerPlayer player, Session session, RegistryMenu menu) {
        Countries.Country country = frame(player, session, menu, Page.TOWN, "До меню держави");
        if (country == null) return;
        Raid mine = EmpireRegistry.ledger().liveRaidBy(country.id());
        List<String> live = new ArrayList<>();
        for (Raid r : EmpireRegistry.ledger().raids)
            if (r.phase.live() && country.id().equals(r.defender)) live.addAll(Menus.wrap("⚠ «" + r.attackerName + "» іде на " + (r.lair ? "ваше лігво" : Raiding.target(r)) + ": " + state(r)));
        if (mine != null) live.addAll(Menus.wrap("Ваш рейд на " + Raiding.target(mine) + ": " + state(mine)));
        menu.put(4, Menus.icon("treaty", Items.WRITABLE_BOOK, country.name(), live.isEmpty() ? new String[] {"Рейдів зараз немає."} : live.toArray(String[]::new)), null);
        menu.put(20, PaperPages.icon("document/treaty", "union", Items.PAPER, "Аркуш договору",
                "Чистий пергамент для договору з іншою державою:", "ненапад, торгівля, прохід, мир, альянс чи вільний.",
                "Складають і підписують глава держави", "та довірена особа. Потрібні «Стіл дипломатії»", "й державна печатка («Налаштування держави»)."), () -> {
            Papers.giveBlank(player);
            player.closeContainer();
        });
        int pacts = Breaking.rows(player).size();
        boolean alliance = Treaties.alliance(country.nation());
        menu.put(29, PaperPages.icon("document/break", "document/treaty", Items.BOOK, "Чинні договори: " + (pacts + (alliance ? 1 : 0)),
                "З ким і про що домовлено.", "Тут договір можна розірвати."), () -> {
            session.offset = 0;
            Menus.open(player, session, Page.TREATIES);
        });
        menu.put(22, Menus.icon("garrison", Items.IRON_SWORD, "Рейд на село", "Оберіть державу й село.",
                "Захисники дізнаються відразу й матимуть", Raiding.config().prepareMinutes + " хв, щоб зібратися.",
                "Потрібна будівля «" + EmpireRegistry.catalog().buildings.get(Raiding.TABLE).name() + "»."), () -> {
            session.offset = 0;
            Menus.open(player, session, Page.RAID_COUNTRY);
        });
        menu.put(24, Menus.icon("settlement/lair", Items.CAMPFIRE, "Лігва банд", "Знайдені лігва й чутки від селян.",
                "Лігва немає на мапі: його шукають пішки."), () -> {
            session.offset = 0;
            Menus.open(player, session, Page.LAIRS);
        });
        if (mine != null && mine.phase == Raids.Phase.WARNING)
            menu.put(31, Menus.icon("remove", Items.BARRIER, "Скасувати рейд", mine.scouts ? "Розвідку вже вислано: спробу буде втрачено." : "Бій ще не почався."), () -> {
                String error = Raiding.cancel(player.server, country.id(), player.getGameProfile().getName());
                if (error != null) player.sendSystemMessage(EmpireRegistry.header(error));
                Menus.open(player, session, Page.DIPLOMACY);
            });
    }

    /** Every treaty in force; two clicks on one tear it up. The alliance, if there is one, comes first. */
    static void treaties(ServerPlayer player, Session session, RegistryMenu menu) {
        Countries.Country country = frame(player, session, menu, Page.DIPLOMACY, "До дипломатії");
        if (country == null) return;
        List<Breaking.Row> rows = new ArrayList<>(Breaking.rows(player));
        Treaties.Nation nation = Treaties.nation(country.nation()).orElse(null);
        boolean capital = nation != null && country.id().equals(nation.capital()), head = country.isLeader(player.getUUID());
        if (nation != null && Treaties.alliance(nation.id())) rows.add(0, new Breaking.Row(nation.id(), "ALLIANCE", "Альянс «" + nation.nationName() + "»", "", ""));
        Menus.list(player, session, menu, rows, row -> {
            boolean union = row.kind().equals("ALLIANCE"), sure = session.pending.equals("break:" + row.id());
            List<String> lore = new ArrayList<>();
            if (union) lore.addAll(Menus.wrap("Держави: " + String.join(", ", Countries.all().stream().filter(c -> nation.id().equals(c.nation())).map(Countries.Country::name).toList())));
            else lore.add("Друга сторона: " + row.other());
            if (!row.ends().isEmpty()) lore.add("Розірвано, діє до " + row.ends());
            else if (union && !head) lore.add("Вийти може лише глава держави.");
            else {
                String what = union ? capital ? "розпустити альянс" : "вийти з альянсу" : "розірвати";
                lore.add(sure ? "⚠ Натисніть ще раз, щоб " + what : "Натисніть двічі, щоб " + what);
                if (row.kind().equals("NONAGGRESSION")) lore.add("Ненапад діятиме ще добу після розриву.");
            }
            return Menus.glint(PaperPages.icon(union ? "union" : "document/treaty", "union", Items.PAPER, row.title(), lore.toArray(String[]::new)), sure);
        }, row -> {
            boolean union = row.kind().equals("ALLIANCE");
            if (!row.ends().isEmpty() || union && !head) return;
            if (!session.pending.equals("break:" + row.id())) {
                session.pending = "break:" + row.id();
                Menus.open(player, session, Page.TREATIES);
                return;
            }
            session.pending = "";
            LandPages.done(player, session, union ? Breaking.alliance(player, LandPages::tell) : Breaking.treaty(player, row.id(), LandPages::tell), Page.TREATIES);
        }, "Чинних договорів немає. Скласти новий: «Аркуш договору».");
    }

    static String state(Raid r) {
        return r.phase == Raids.Phase.WARNING ? "бій через " + Raids.clock(r.leftMs()) : "бій, " + r.attackPoints() + " : " + r.defendPoints() + " з " + r.goal;
    }

    /** Villages this country may think of raiding: those of other ordinary countries. */
    private static List<Application> villages(UUID country) {
        return EmpireRegistry.ledger().settlements(country, "village");
    }

    static void countries(ServerPlayer player, Session session, RegistryMenu menu) {
        Countries.Country mine = BandPages.member(player) ? frame(player, session, menu, Page.BAND, "До меню банди")
                : frame(player, session, menu, Page.DIPLOMACY, "До дипломатії");
        if (mine == null) return;
        List<Countries.Country> options = Countries.all().stream()
                .filter(c -> !c.id().equals(mine.id()) && !Raiding.bandit(c) && !villages(c.id()).isEmpty()).toList();
        Menus.list(player, session, menu, options, c -> Menus.icon("crown", Items.GOLDEN_HELMET, c.name(), "Сіл: " + villages(c.id()).size(),
                Raiding.online(player.server, c.id()) > 0 ? "Захисники онлайн." : "Зараз нікого немає: рейд не оголосити.", "Натисніть, щоб обрати село"), c -> {
            session.country = c.id();
            session.offset = 0;
            Menus.open(player, session, Page.RAID_VILLAGE);
        }, "Немає жодної іншої держави, у якої є село.");
    }

    static void pickVillage(ServerPlayer player, Session session, RegistryMenu menu) {
        Countries.Country mine = frame(player, session, menu, Page.RAID_COUNTRY, "До списку держав");
        if (mine == null) return;
        long now = System.currentTimeMillis();
        Menus.list(player, session, menu, session.country == null ? List.<Application>of() : villages(session.country), a -> {
            List<String> why = Raiding.check(player.server, mine, a, false, now), lore = new ArrayList<>();
            for (String w : why) lore.addAll(Menus.wrap("✖ " + w));
            lore.add(why.isEmpty() ? Raiding.bandit(mine) ? "Можна йти в набіг." : "Можна оголосити рейд." : "Натисніть, щоб побачити подробиці.");
            return Menus.settlementIcon("village", "Село «" + a.name + "»", lore.toArray(String[]::new));
        }, a -> plan(player, session, a, Page.RAID_VILLAGE), "У цієї держави більше немає сіл.");
    }

    private static void plan(ServerPlayer player, Session session, Application place, Page from) {
        session.view = place.id;
        session.back = from;
        Menus.open(player, session, Page.RAID_PLAN);
    }

    static void plan(ServerPlayer player, Session session, RegistryMenu menu) {
        Page back = session.back == Page.LAIRS ? Page.LAIRS : Page.RAID_VILLAGE;
        Countries.Country mine = frame(player, session, menu, back, back == Page.LAIRS ? "До лігв" : "До списку сіл");
        Application place = EmpireRegistry.ledger().get(session.view);
        if (mine == null || place == null) return;
        boolean lair = "lair".equals(place.settlementType);
        Raids.Config config = Raiding.config();
        String owner = Countries.byId(place.holder()).map(Countries.Country::name).orElse("немає");
        if (lair && !Lairs.found(place.holder(), mine.id())) {
            menu.put(22, Menus.icon("help", Items.OAK_SIGN, "Це лігво ще не знайдено"), null);
            return;
        }
        Raids.Band known = EmpireRegistry.ledger().bands.get(place.holder());
        menu.put(4, lair ? Menus.settlementIcon("lair", "Лігво банди «" + owner + "»", "Поразок: " + (known == null ? 0 : known.defeats) + " з " + config.lairDefeats + ".",
                "Після останньої лігво зникне назавжди.") : Menus.settlementIcon("village", "Село «" + place.name + "»", "Держава: " + owner), null);
        List<String> why = Raiding.check(player.server, mine, place, false, System.currentTimeMillis());
        if (why.isEmpty()) {
            String raid = Raiding.bandit(mine) ? "Набіг" : "Рейд";
            menu.put(lair ? 22 : 20, Menus.glint(Menus.icon("garrison", Items.IRON_SWORD, raid + " (" + config.prepareMinutes + " хв)", "Бій почнеться через " + config.prepareMinutes + " хв.",
                    lair ? "Банда дізнається про напад відразу." : "Село з «Вартовою вежею» виграє ще " + config.watchtowerMinutes + " хв."), true), () -> declare(player, session, mine, place, false));
            if (!lair) menu.put(24, Menus.icon("map", Items.SPYGLASS, "Розвідка й " + raid.toLowerCase(java.util.Locale.ROOT) + " (" + (config.prepareMinutes + config.scoutMinutes) + " хв)",
                    "Через " + config.scoutMinutes + " хв розвідка скаже рівень села,", "видобуток і скільки там рекрутів.",
                    "Захисники матимуть більше часу.", "Якщо скасуєте, спробу буде втрачено."), () -> declare(player, session, mine, place, true));
        } else {
            List<String> lore = new ArrayList<>();
            for (String w : why) lore.addAll(Menus.wrap("✖ " + w));
            menu.put(22, Menus.icon("locked", Items.GRAY_DYE, "Зараз не можна", lore.toArray(String[]::new)), null);
        }
        menu.put(40, Menus.icon("help", Items.OAK_SIGN, "Як іде бій",
                "Межа: коло " + (lair ? config.lairRadius : config.villageRadius) + " блоків від центру.", "Щосекунди очко бере сильніша сторона:",
                "гравець " + config.playerStrength + ", рекрут " + config.recruitStrength + ", без гравця нападники не набирають.",
                "Перемога: " + config.pointsToWin + " очок, найдовше " + config.battleMinutes + " хв.", "Час вийшов: перемогли захисники.",
                "Двері відчиняються, стіни не ламаються."), null);
    }

    private static void declare(ServerPlayer player, Session session, Countries.Country mine, Application place, boolean scouts) {
        String frozen = EmpireRegistry.frozen();
        List<String> why = frozen != null ? List.of(frozen) : Raiding.check(player.server, mine, place, false, System.currentTimeMillis());
        if (!why.isEmpty() || !ua.empirecraft.townyforge.api.Ranks.rules(mine.id(), player.getUUID())) {
            for (String w : why) player.sendSystemMessage(EmpireRegistry.header("✖ " + w));
            Menus.open(player, session, Page.RAID_PLAN);
            return;
        }
        Raiding.declare(player.server, mine, place, player.getGameProfile().getName(), scouts);
        player.closeContainer();
    }

    private record Row(ItemStack icon, Runnable action) {}

    static void lairs(ServerPlayer player, Session session, RegistryMenu menu) {
        Countries.Country mine = frame(player, session, menu, Page.DIPLOMACY, "До дипломатії");
        if (mine == null) return;
        List<Row> rows = new ArrayList<>();
        EmpireRegistry.ledger().bands.forEach((id, band) -> {
            Countries.Country who = Countries.byId(id).orElse(null);
            Application lair = who == null ? null : Lairs.of(id);
            if (lair == null || id.equals(mine.id())) return;
            if (band.foundBy.contains(mine.id())) {
                rows.add(new Row(Menus.settlementIcon("lair", "Лігво банди «" + who.name() + "»", "Знайдено. На мапі його немає.",
                        "Поразок: " + band.defeats + " з " + Raiding.config().lairDefeats + ".", "Натисніть, щоб готувати рейд"), () -> plan(player, session, lair, Page.LAIRS)));
            } else if (band.rumours.containsKey(mine.id())) {
                List<String> lore = Menus.wrap(band.rumours.get(mine.id()));
                lore.add("Підійдіть до лігва пішки, щоб знайти його.");
                rows.add(new Row(Menus.icon("compass", Items.COMPASS, "Чутки: «" + who.name() + "»", lore.toArray(String[]::new)), () -> {}));
            }
        });
        Menus.list(player, session, menu, rows, Row::icon, r -> r.action.run(),
                "Лігв ще не знайдено. Після кожного рейду банди селяни підказують, куди вона пішла. Підійдіть до лігва пішки й постійте поруч.");
    }
}
