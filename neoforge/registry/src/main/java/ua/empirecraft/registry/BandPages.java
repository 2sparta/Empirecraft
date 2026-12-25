package ua.empirecraft.registry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import ua.empirecraft.diplomacy.Papers;
import ua.empirecraft.registry.Menus.Page;
import ua.empirecraft.registry.Menus.RegistryMenu;
import ua.empirecraft.registry.Menus.Session;
import ua.empirecraft.registry.core.Application;
import ua.empirecraft.registry.core.Ledger;
import ua.empirecraft.registry.core.Raids;
import ua.empirecraft.registry.core.Raids.Raid;
import ua.empirecraft.townyforge.api.Countries;
import ua.empirecraft.townyforge.api.Ranks;
import ua.empirecraft.townyforge.api.Stats;
import ua.empirecraft.townyforge.api.Treaties;

/**
 * {@code /t menu} of a bandit country. A band is no state: it has no seal, passports, titles, faith or archive. It has a
 * raid, loot, cutthroats, a gang, a lair and at most one paper, the clan. Pages shared with ordinary countries (the
 * registry's forms, choosing a village) get a title that starts with «Банда»: menu-art draws those on charred paper.
 */
final class BandPages {
    private BandPages() {}

    /** The player lives in a bandit country. */
    static boolean member(ServerPlayer player) {
        return Countries.of(player.getUUID()).filter(Raiding::bandit).isPresent();
    }

    static boolean own(Page page) {
        return page == Page.BAND || page == Page.LOOT || page == Page.CLAN;
    }

    /** Pages a band has. The rest belongs to a state. */
    static boolean open(Page page) {
        return switch (page) {
            case TOWN, STATE, CULTURE, RELIGION, GOVERNMENT, TITLES, LORD, PERMITS, GRANT, APPOINT, PAPERS, FORMS, ARCHIVE, DIPLOMACY, TREATIES, LAIRS, ESTATE -> false;
            default -> true;
        };
    }

    static String title(Page page) {
        String own = switch (page) {
            case HOME -> "Лігво";
            case SETTLEMENT -> "Реєстрація лігва";
            case BUILDING -> "Будівля лігва";
            case RECRUITS -> "Головорізи";
            case RESIDENTS -> "Ватага";
            case RESIDENT -> "Розбійник";
            case RIGHTS -> "Права ватаги";
            case PERSON_RIGHTS -> "Права розбійника";
            case WELCOME -> "Прийняти до банди";
            case HOLDINGS -> "Захоплені землі";
            case HOLDING -> "Захоплене";
            case RAID_COUNTRY -> "Набіг: чиє село";
            case RAID_VILLAGE -> "Набіг: яке село";
            case RAID_PLAN -> "Набіг";
            default -> page.title;
        };
        return page == Page.BAND ? own : "Банда: " + own;
    }

    /** Where «Назад» leads from the first page of anything. */
    static String home(ServerPlayer player) {
        return member(player) ? "До меню банди" : "До меню держави";
    }

    // ---- the band's flag ----

    static void band(ServerPlayer player, Session session, RegistryMenu menu) {
        menu.put(49, Menus.icon("close", Items.BARRIER, "Закрити", "Повернутися до гри"), player::closeContainer);
        Countries.Country band = Countries.of(player.getUUID()).orElseThrow();
        Ledger ledger = EmpireRegistry.ledger();
        UUID deputy = Ranks.deputy(band.id()).orElse(null);
        menu.put(4, Menus.icon("red_flag", Items.RED_BANNER, band.name(), Ranks.name(band.id(), Ranks.Title.TSAR) + ": " + LandPages.name(band.leader()),
                Ranks.name(band.id(), Ranks.Title.DEPUTY) + ": " + (deputy == null ? "немає" : LandPages.name(deputy))), null);
        boolean signed = Papers.hasSignature(player.getUUID()), named = ua.empirecraft.diplomacy.People.named(player.getUUID()), start = !signed || !named;
        if (start) TownPages.nameButton(player, menu, 21);
        menu.put(start ? 23 : 42, Menus.glint(Menus.icon("quill", Items.FEATHER, signed ? "Мітка" : "Мітка: намалюйте її",
                signed ? new String[] {"Ваш підпис для союзу банд.", "Натисніть, щоб змінити."}
                        : new String[] {"Меню банди відкриється після цього.", "Це ваш підпис: намалюйте його мишкою."}), !signed), () -> Papers.openSignature(player));
        if (start) return;
        // Below the raid, in pairs: 28 30 who fights and what they brought, 32 34 the lair and its food, 36 38 the gang and
        // its clan, 40 42 the player himself.
        boolean rules = Ranks.rules(band.id(), player.getUUID());
        Stats.View v = Stats.view(band.id());
        Raids.Config config = Raiding.config();
        Raids.Band fate = ledger.bands.get(band.id());
        int people = Stats.bandLimit();
        menu.put(10, Menus.icon("people", Items.PLAYER_HEAD, "Ватага: " + band.residents().size() + (people > 0 ? " / " + people : ""),
                "Розбійників у банді / найбільше.", "Приймає отаман: «Ватага» → «Прийняти»."), null);
        menu.put(12, Menus.icon("garrison", Items.IRON_SWORD, "Головорізи: " + v.armyUsed() + " / " + v.armyLimit(),
                "Рекрутів у банди / ліміт.", "Ліміт збільшують будівлі лігва."), null);
        menu.put(14, Menus.icon("wheat", Items.BREAD, Stats.lines(band.id()).get(1),
                "Поточний запас / приріст за добу.", "Дають будівлі лігва: разово або щодоби.", "Витрачається на найм головорізів."), null);
        menu.put(16, Menus.icon("settlement/lair", Items.CAMPFIRE, "Поразки: " + (fate == null ? 0 : fate.defeats) + " / " + config.lairDefeats,
                "Скільки разів брали ваше лігво.", "Після останньої поразки воно зникне.", "Відбитий рейд знімає одну поразку."), null);
        Raid mine = ledger.liveRaidBy(band.id());
        if (rules) {
            raid(player, session, menu, band, mine);
            menu.put(28, Menus.icon("recruit/recruit", Items.IRON_HELMET, "Головорізи", "Найм і місце, де вони з'являються."),
                    () -> Menus.open(player, session, Page.RECRUITS));
            boolean clan = Treaties.alliance(band.nation());
            menu.put(38, Menus.icon("union", Items.PAPER, "Клан", clan ? "Банд у клані: " + clan(band).size() + "." : "Клану немає.", "Союз кількох банд."),
                    () -> Menus.open(player, session, Page.CLAN));
        }
        long won = spoils(band.id()).stream().filter(r -> r.phase == Raids.Phase.WON).count();
        menu.put(30, Menus.icon("building/loot_cache", Items.CHEST, "Награбоване", "Вдалих набігів: " + won + ".", "Що й де ви взяли."), () -> {
            session.offset = 0;
            Menus.open(player, session, Page.LOOT);
        });
        menu.put(36, Menus.icon("title/ataman", Items.PLAYER_HEAD, "Ватага", "Отаман, осавул і розбійники."), () -> {
            session.offset = 0;
            Menus.open(player, session, Page.RESIDENTS);
        });
        Raid hunt = ledger.raids.stream().filter(r -> r.phase.live() && r.lair && band.id().equals(r.defender)).findFirst().orElse(null);
        Application lair = Lairs.of(band.id());
        menu.put(32, Menus.glint(Menus.icon("settlement/lair", Items.CAMPFIRE, "Лігво", hunt != null ? "⚠ Іде «" + hunt.attackerName + "»: " + RaidPages.state(hunt)
                        : lair == null ? "Лігва ще немає: зареєструйте його." : "«" + lair.name + "», будівель: " + ledger.buildings(lair.id).size() + ".",
                "Реєстрація лігва і його будівель."), hunt != null || lair == null), () -> Menus.open(player, session, Page.HOME));
        menu.put(34, Menus.icon("provisions", Items.BREAD, "Припаси", "Комора банди: /t provision"), () -> TownPages.run(player, "town provision"));
        boolean warned = rules && mine != null && mine.phase == Raids.Phase.WARNING;
        if (!warned) TownPages.nameButton(player, menu, 40); // the sheet has room for eight buttons
        if (warned)
            menu.put(44, Menus.icon("remove", Items.BARRIER, "Скасувати набіг", mine.scouts ? "Розвідку вже вислано: спробу буде втрачено." : "Бій ще не почався."), () -> {
                String error = Raiding.cancel(player.server, band.id(), player.getGameProfile().getName());
                if (error != null) player.sendSystemMessage(EmpireRegistry.header(error));
                Menus.open(player, session, Page.BAND);
            });
    }

    /** The one big button: what the raid is doing now, or whether one can be declared. */
    private static void raid(ServerPlayer player, Session session, RegistryMenu menu, Countries.Country band, Raid mine) {
        if (mine != null) {
            menu.put(22, Menus.glint(Menus.icon("garrison", Items.IRON_SWORD, "Набіг на " + Raiding.target(mine), RaidPages.state(mine), "Натисніть, щоб оновити."), true),
                    () -> Menus.open(player, session, Page.BAND));
            return;
        }
        List<String> why = Raiding.unready(band, System.currentTimeMillis()), lore = new ArrayList<>();
        for (String w : why) lore.addAll(Menus.wrap("✖ " + w));
        if (why.isEmpty()) lore.add("Банда готова: оберіть державу й село.");
        lore.add("Захисники дізнаються відразу й матимуть");
        lore.add(Raiding.config().prepareMinutes + " хв, щоб зібратися.");
        menu.put(22, Menus.icon("garrison", Items.IRON_SWORD, "Набіг", lore.toArray(String[]::new)), () -> {
            session.offset = 0;
            Menus.open(player, session, Page.RAID_COUNTRY);
        });
    }

    // ---- loot ----

    /** The band's finished raids on villages, the last one first. */
    private static List<Raid> spoils(UUID band) {
        return EmpireRegistry.ledger().raids.stream().filter(r -> band.equals(r.attacker) && !r.lair && !r.phase.live() && r.phase != Raids.Phase.CANCELLED)
                .sorted(Comparator.comparingLong((Raid r) -> r.endedAt).reversed()).toList();
    }

    static void loot(ServerPlayer player, Session session, RegistryMenu menu) {
        back(player, session, menu, Page.BAND, "До меню банди");
        Countries.Country band = Countries.of(player.getUUID()).orElseThrow();
        List<Raid> raids = spoils(band.id());
        long won = raids.stream().filter(r -> r.phase == Raids.Phase.WON).count(), now = System.currentTimeMillis();
        menu.put(4, Menus.icon("building/loot_cache", Items.CHEST, "Набігів: " + raids.size() + ", вдалих: " + won), null);
        Menus.list(player, session, menu, raids, r -> spoil(r, now), r -> {}, "Ще нічого не награбовано. Почніть із набігу на село.");
    }

    private static ItemStack spoil(Raid r, long now) {
        boolean won = r.phase == Raids.Phase.WON;
        ItemStack icon = won ? Menus.settlementIcon("village", "Село «" + r.villageName + "»") : Menus.icon("reject", Items.BARRIER, "Село «" + r.villageName + "»: відбито");
        List<Component> lore = new ArrayList<>();
        if (won) {
            Map<String, Integer> part = new LinkedHashMap<>();
            for (var one : r.loot.entrySet()) { // three to a line: the names are as long as the client's language makes them
                part.put(one.getKey(), one.getValue());
                if (part.size() == 3) {
                    lore.add(Raiding.text(part));
                    part.clear();
                }
            }
            if (!part.isEmpty() || lore.isEmpty()) lore.add(Raiding.text(part));
        } else if (!r.note.isEmpty()) lore.add(Component.literal(Character.toUpperCase(r.note.charAt(0)) + r.note.substring(1) + "."));
        lore.add(Component.literal("Держава: " + r.defenderName));
        lore.add(Component.literal("Коли: " + EmpireRegistry.time(r.endedAt)));
        if (won && r.lootBack) lore.add(Component.literal("Половину забрали разом із лігвом."));
        else if (won && now - r.endedAt < Raiding.config().lootBackHours * 3_600_000L) {
            lore.add(Component.literal("Ще свіже: хто візьме ваше лігво,"));
            lore.add(Component.literal("забере половину цієї здобичі."));
        }
        icon.set(DataComponents.LORE, new ItemLore(lore.stream()
                .map(line -> (Component) line.copy().withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GRAY))).toList()));
        return icon;
    }

    // ---- cutthroats ----

    static void cutthroats(ServerPlayer player, Session session, RegistryMenu menu) {
        back(player, session, menu, Page.BAND, "До меню банди");
        Countries.Country band = Countries.of(player.getUUID()).orElseThrow();
        Stats.View v = Stats.view(band.id());
        Stats.Cost cost = Stats.cost("recruit");
        menu.put(4, Menus.icon("garrison", Items.IRON_SWORD, "Головорізи: " + v.armyUsed() + " / " + v.armyLimit(),
                Stats.lines(band.id()).get(0), Stats.lines(band.id()).get(1)), null);
        menu.put(18, Menus.icon("recruit/recruit", Items.IRON_SWORD, "Найняти головоріза", "Ціна: " + TownPages.gold("RecruitCost") + ", людський ресурс "
                        + TownPages.num(cost.manpower()) + ", розвиток " + TownPages.num(cost.development()),
                TownPages.afford(v, cost) ? "Вистачає на найм." : "Зараз не вистачає людей або розвитку.", RecruitHire.where(player, band)),
                () -> TownPages.hire(player, session, "recruit"));
        List<Application> options = RecruitHire.options(band);
        Integer chosen = RecruitHire.chosen(player);
        Application main = ua.empirecraft.registry.core.RecruitPoints.pick(options, chosen);
        int slot = 19;
        for (Application a : options) {
            if (slot > 35) break;
            boolean here = a == main;
            menu.put(slot++, Menus.glint(Menus.settlementIcon(a.settlementType, Capturing.typeName(a) + " «" + a.name + "»",
                    here ? "Головорізи з'являються тут." : "Натисніть, щоб вони з'являлися тут.", a.x + " " + a.y + " " + a.z), here && options.size() > 1),
                    options.size() == 1 ? null : () -> TownPages.spawnExec(player, session, String.valueOf(a.id)));
        }
        if (options.isEmpty()) menu.put(19, Menus.icon("help", Items.OAK_SIGN, "Немає лігва", "Головорізи з'являються в лігві: зареєструйте його."), null);
    }

    // ---- the lair ----

    static void lair(ServerPlayer player, Session session, RegistryMenu menu) {
        back(player, session, menu, Page.BAND, "До меню банди");
        Countries.Country band = Countries.of(player.getUUID()).orElseThrow();
        Ledger ledger = EmpireRegistry.ledger();
        Application lair = Lairs.of(band.id());
        if (lair == null) {
            menu.put(4, Menus.icon("help", Items.OAK_SIGN, "Лігва ще немає"), null);
            menu.put(18, Menus.glint(Menus.icon("settlement/lair", Items.CAMPFIRE, "Зареєструвати лігво", "Назва й координати місця, де сховалася банда."), true),
                    () -> Menus.open(player, session, Page.SETTLEMENT));
        } else {
            menu.put(4, Menus.settlementIcon("lair", "Лігво «" + lair.name + "»", lair.coords(), "На мапі його немає.", "Держави шукають його пішки."), null);
            menu.put(18, Menus.icon("castle", Items.STONE_BRICKS, "Зареєструвати будівлю", "Нова будівля лігва: тип, вимоги, координати."), () -> {
                if (session.buildingDraft.settlement == 0) {
                    session.buildingDraft.settlementType = lair.settlementType;
                    session.buildingDraft.settlement = lair.id;
                }
                Menus.open(player, session, Page.BUILDING);
            });
        }
        long open = ledger.find(a -> player.getUUID().equals(a.player) && a.status.open()).size();
        menu.put(19, Menus.icon("parchment", Items.PAPER, "Мої заявки", "На розгляді: " + open + ".", "Рішення адміністрації й причини відмов."), () -> {
            session.offset = 0;
            Menus.open(player, session, Page.MINE);
        });
        long taken = ledger.settlements(band.id()).stream().filter(a -> !a.settlementType.equals("lair")).count();
        if (taken > 0 && Ranks.rules(band.id(), player.getUUID()))
            menu.put(20, Menus.icon("land", Items.MAP, "Захоплені землі: " + taken, "Села й фортеці, які взяла банда."), () -> {
                session.offset = 0;
                Menus.open(player, session, Page.HOLDINGS);
            });
        if (EmpireRegistry.admin(player)) {
            long waiting = ledger.find(a -> a.status.open()).size();
            menu.put(21, Menus.glint(Menus.icon("council", Items.LECTERN, "Панель адміністратора", "Нових заявок: " + waiting), waiting > 0), () -> {
                session.offset = 0;
                Menus.open(player, session, Page.ADMIN);
            });
        }
        if (lair == null) return;
        int slot = 22;
        for (Application a : ledger.buildings(lair.id)) {
            var type = EmpireRegistry.catalog().buildings.get(a.buildingType);
            if (type == null || slot > 44) continue;
            menu.put(slot++, Menus.buildingIcon(type, type.name(), Menus.buildingLore(type, lair)), null);
        }
    }

    // ---- the clan ----

    /** The bands of this band's clan, itself included. */
    private static List<Countries.Country> clan(Countries.Country band) {
        return !Treaties.alliance(band.nation()) ? List.of(band)
                : Countries.all().stream().filter(c -> band.nation().equals(c.nation())).toList();
    }

    static void clan(ServerPlayer player, Session session, RegistryMenu menu) {
        back(player, session, menu, Page.BAND, "До меню банди");
        Countries.Country band = Countries.of(player.getUUID()).orElseThrow();
        Treaties.Nation clan = Treaties.alliance(band.nation()) ? Treaties.nation(band.nation()).orElse(null) : null;
        List<Countries.Country> bands = clan(band);
        int storm = Raiding.config().clanBands;
        menu.put(4, Menus.icon("union", Items.PAPER, clan == null ? "Клану немає" : "Клан «" + clan.name() + "»", "Банд: " + bands.size() + ".",
                "Клан із " + storm + " банд може штурмувати фортецю", "(штурм призначає адміністрація)."), null);
        menu.put(18, PaperPages.icon("document/treaty", "treaty", Items.PAPER, "Союз банд", "Аркуш, що робить дві банди одним кланом.",
                "Оберіть банду, підпишіть і передайте аркуш", "її отаманові. Печатка не потрібна.", "Якщо клан уже є, підписують усі його отамани."), () -> {
            Papers.giveBlank(player);
            player.closeContainer();
        });
        int slot = 19;
        if (clan != null) for (Countries.Country one : bands) {
            if (slot > 43) break;
            boolean head = one.id().equals(clan.capital());
            menu.put(slot++, Menus.icon("red_flag", Items.RED_BANNER, one.name(), Ranks.name(one.id(), Ranks.Title.TSAR) + ": " + LandPages.name(one.leader())
                    + (head ? ". Очолює клан." : "."), "Розбійників: " + one.residents().size()), null);
        }
        if (clan == null || band.id().equals(clan.capital()) || !band.isLeader(player.getUUID())) return;
        boolean sure = session.pending.equals("leave");
        menu.put(44, Menus.glint(Menus.icon("depart", Items.OAK_DOOR, sure ? "Точно вийти?" : "Вийти з клану",
                sure ? "Натисніть ще раз, щоб вийти." : "Банда знову буде сама за себе."), sure), () -> {
            if (sure) player.server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), "nation leave");
            session.pending = sure ? "" : "leave";
            Menus.open(player, session, Page.CLAN);
        });
    }

    private static void back(ServerPlayer player, Session session, RegistryMenu menu, Page page, String where) {
        menu.put(45, Menus.icon("back", Items.ARROW, "Назад", where), () -> {
            session.offset = 0;
            Menus.open(player, session, page);
        });
        menu.put(49, Menus.icon("close", Items.BARRIER, "Закрити", "Повернутися до гри"), player::closeContainer);
    }
}
