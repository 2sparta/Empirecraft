package ua.empirecraft.itest;

import ua.empirecraft.atlas.realm.AtlasNet;
import ua.empirecraft.atlas.realm.Desk;
import ua.empirecraft.atlas.realm.Realm;
import ua.empirecraft.atlas.realm.Topic;
import ua.empirecraft.diplomacy.Deeds;
import ua.empirecraft.diplomacy.Diplomacy;
import ua.empirecraft.diplomacy.DocView;
import ua.empirecraft.diplomacy.Ink;
import ua.empirecraft.diplomacy.Breaking;
import ua.empirecraft.diplomacy.Forms;
import ua.empirecraft.diplomacy.Papers;
import ua.empirecraft.diplomacy.Showing;
import ua.empirecraft.diplomacy.People;
import ua.empirecraft.diplomacy.Seal;
import ua.empirecraft.diplomacy.Seals;
import ua.empirecraft.townyforge.api.Battlefields;
import ua.empirecraft.townyforge.api.Countries;
import ua.empirecraft.townyforge.api.Treaties;
import ua.empirecraft.townyforge.api.Ranks;
import ua.empirecraft.townyforge.api.Rights;
import ua.empirecraft.townyforge.api.States;
import ua.empirecraft.townyforge.api.Stats;

import com.mojang.authlib.GameProfile;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Plays the registry through real commands and the real chest menu with fake players, inside a running server.
 * Not shipped: neoforge/tests/run_server_itest.py installs it into a throwaway copy of server/.
 * Steps run one every few ticks (the menu rate-limits clicks). Ends with ITEST_PASS or ITEST_FAIL in the log.
 */
@Mod("empirecraft_itest")
public final class InGameTest {
    static final Logger LOG = LoggerFactory.getLogger("EmpireCraft/itest");
    private static final List<Runnable> STEPS = new ArrayList<>();
    private static MinecraftServer server;
    private static int step, wait, checks;
    private static boolean done;

    public InGameTest() {
        NeoForge.EVENT_BUS.addListener(InGameTest::started);
        NeoForge.EVENT_BUS.addListener(InGameTest::tick);
    }

    /** A fake player whose chat we can read and whose menus really open. */
    static final class Probe extends FakePlayer {
        final List<String> heard = new ArrayList<>();
        private int counter;

        Probe(ServerLevel level, String name) {
            super(level, new GameProfile(UUID.nameUUIDFromBytes(("itest:" + name).getBytes(StandardCharsets.UTF_8)), name));
        }

        /** Title of the last menu opened: the client's ledger layout keys on it. */
        String menuTitle = "";

        @Override
        public void sendSystemMessage(Component message, boolean overlay) {
            heard.add(message.getString());
            LOG.info("[{}] {}", getGameProfile().getName(), message.getString());
        }

        @Override
        public OptionalInt openMenu(MenuProvider provider, Consumer<RegistryFriendlyByteBuf> extra) {
            if (containerMenu != inventoryMenu) closeContainer(); // as ServerPlayer.openMenu does
            AbstractContainerMenu menu = provider.createMenu(++counter, getInventory(), this);
            if (menu == null) return OptionalInt.empty();
            containerMenu = menu;
            menuTitle = provider.getDisplayName().getString();
            return OptionalInt.of(menu.containerId);
        }

        @Override
        public OptionalInt openMenu(MenuProvider provider) {
            return openMenu(provider, (Consumer<RegistryFriendlyByteBuf>) null);
        }

        /** How many times the client was told to close a menu: every time it grabs the mouse and centres the cursor. */
        int closed;

        @Override
        public void closeContainer() {
            closed++;
            super.closeContainer();
        }

        String last() {
            return heard.isEmpty() ? "" : heard.get(heard.size() - 1);
        }

        boolean heardText(String fragment) {
            return heard.stream().anyMatch(h -> h.contains(fragment));
        }
    }

    static final class Console implements CommandSource {
        final List<String> heard = new ArrayList<>();

        @Override
        public void sendSystemMessage(Component message) {
            heard.add(message.getString());
            LOG.info("[console] {}", message.getString());
        }

        @Override
        public boolean acceptsSuccess() {
            return true;
        }

        @Override
        public boolean acceptsFailure() {
            return true;
        }

        @Override
        public boolean shouldInformAdmins() {
            return false;
        }

        boolean heardText(String fragment) {
            return heard.stream().anyMatch(h -> h.contains(fragment));
        }
    }

    private static void started(ServerStartedEvent event) {
        server = event.getServer();
        Path marker = server.getServerDirectory().resolve("itest-phase1.done");
        if (Files.exists(marker)) persistence();
        else scenario(marker);
    }

    private static final List<String> FAILURES = new ArrayList<>();

    private static void tick(ServerTickEvent.Post event) {
        if (done || STEPS.isEmpty()) return;
        if (wait-- > 0) return;
        wait = 4;
        try {
            STEPS.get(step++).run();
        } catch (Throwable failure) {
            // the other steps still run, so one boot shows everything that is wrong; the run fails at the end
            FAILURES.add("step " + step + ": " + failure);
            LOG.error("ITEST_MISS step {}", step, failure);
            for (net.minecraft.server.level.ServerPlayer left : List.copyOf(server.getPlayerList().getPlayers())) if (left instanceof Probe probe) online(probe, false);
        }
        if (step >= STEPS.size() && !FAILURES.isEmpty()) {
            fail(FAILURES.size() + " failed: " + String.join(" | ", FAILURES));
        } else if (step >= STEPS.size()) {
            done = true;
            LOG.info("ITEST_PASS checks={}", checks);
            server.halt(false);
        }
    }

    // ---- scenario ----

    private static void scenario(Path marker) {
        ServerLevel level = server.overworld();
        Probe mayor = probe(level, "itest_mayor", 1000, 70, 1000);
        Probe chief = probe(level, "itest_chief", -4000, 70, 4000);
        Probe tramp = probe(level, "itest_tramp", 9000, 70, 9000);
        Probe admin = probe(level, "itest_admin", 0, 70, 0);
        Console console = new Console();
        int[] ids = new int[10];

        if ("protection".equals(System.getenv("ITEST_ONLY"))) { // the third-party mods alone, a minute instead of five
            blockLog(tramp, mayor);
            backup(console);
            return;
        }
        if ("cavalry".equals(System.getenv("ITEST_ONLY"))) {
            STEPS.add(() -> {
                run(mayor, "town new Тестова_Русь");
                run(chief, "town new Розбійники_Вовки");
                run(mayor, "nation new Русь_Тестова");
                run(chief, "nation new Вовча_Зграя");
                runConsole(console, "townyrecruits setlimit \"Тестова_Русь\" 100");
                runConsole(console, "townyrecruits setlimit \"Розбійники_Вовки\" 100");
            });
            cavalry(mayor, chief, console);
            physics(tramp, console);
            return;
        }
        if ("residents".equals(System.getenv("ITEST_ONLY"))) {
            STEPS.add(() -> {
                run(mayor, "town new Тестова_Русь");
                run(chief, "town new Розбійники_Вовки");
            });
            STEPS.add(() -> signatures(mayor, chief, tramp, admin));
            residents(mayor, console);
            pockets(mayor);
            return;
        }
        if ("map".equals(System.getenv("ITEST_ONLY"))) {
            STEPS.add(() -> run(chief, "town new Розбійники_Вовки"));
            worldMap(level, admin, chief);
            return;
        }
        if ("physics".equals(System.getenv("ITEST_ONLY"))) {
            physics(tramp, console);
            return;
        }
        STEPS.add(() -> {
            run(mayor, "town new Тестова_Русь");
            check(mayor.heardText("засновано"), "Cyrillic country name accepted by /town new");
            run(chief, "town new Розбійники_Вовки");
            check(chief.heardText("засновано"), "bandit country created");
        });
        STEPS.add(() -> signatures(mayor, chief, tramp, admin));
        STEPS.add(() -> creative(mayor));
        STEPS.add(() -> seats(mayor));
        STEPS.add(() -> provisions(mayor));
        STEPS.add(() -> coins(mayor, console));
        STEPS.add(() -> {
            run(tramp, "emc buildings settlement city here Нікуди");
            check(tramp.heardText("не належите"), "no country, no application");
            run(tramp, "emc buildings admin list");
            check(!tramp.heardText("Заявки ("), "admin commands are hidden from players");
        });
        STEPS.add(() -> {
            run(mayor, "emc buildings settlement city here Київ");
            ids[0] = idFrom(mayor.last());
            check(ids[0] > 0, "city application filed: " + mayor.last());
            run(mayor, "emc buildings settlement city at 9000 70 9000 Галич");
            check(mayor.heardText("Зачекайте"), "cooldown between applications");
            clearCooldown();
            run(chief, "emc buildings settlement city here Притон");
            check(chief.heardText("Лігво"), "bandits cannot register a city");
            run(chief, "emc buildings settlement lair here Барліг");
            ids[1] = idFrom(chief.last());
            check(ids[1] > 0, "lair application filed");
        });
        STEPS.add(() -> {
            runConsole(console, "emc buildings admin list");
            check(console.heardText("Київ") && console.heardText("Барліг"), "console lists new applications");
            runConsole(console, "emc buildings admin reject " + ids[0] + " ой");
            check(console.heardText("причину"), "a reason of two letters is refused");
            runConsole(console, "emc buildings admin accept " + ids[0]);
            runConsole(console, "emc buildings admin accept " + ids[1]);
            check(console.heardText("#" + ids[0] + " прийнято") && console.heardText("#" + ids[1] + " прийнято"), "accepted from the console");
            check(notices(mayor).stream().anyMatch(n -> n.contains("прийнято")), "offline mayor gets a stored notice");
        });
        STEPS.add(() -> {
            clearCooldown();
            run(mayor, "emc buildings settlement fortress under " + ids[0] + " at 1400 70 1000 Застава");
            ids[2] = idFrom(mayor.last());
            check(ids[2] > 0, "fortress filed under Kyiv: " + mayor.last());
            runConsole(console, "emc buildings admin reject " + ids[2] + " Частокіл нижчий за 3 блоки");
            check(notices(mayor).stream().anyMatch(n -> n.contains("Частокіл")), "rejection reason reaches the player");
            clearCooldown();
            run(chief, "emc buildings building " + ids[1] + " barracks_tent here");
            ids[3] = idFrom(chief.last());
            check(ids[3] > 0, "lair building filed");
            clearCooldown();
            run(chief, "emc buildings building " + ids[1] + " hut here");
            check(chief.heardText("не будується"), "village building refused in a lair");
        });
        // The chest menu: a settlement's form with a chat prompt for the name, then submit.
        STEPS.add(() -> {
            clearCooldown();
            call("ua.empirecraft.registry.Menus", "openHome", mayor);
            check(name(mayor, 20).equals("Зареєструвати поселення") && name(mayor, 22).equals("Зареєструвати будівлю"), "home page shows both forms");
            click(mayor, 20);
        });
        STEPS.add(() -> {
            check(lore(mayor, 40).contains("Вкажіть координати"), "submit explains what is missing");
            check(name(mayor, 4).contains("Тестова_Русь"), "country filled in automatically");
            click(mayor, 31);
        });
        STEPS.add(() -> {
            check(lore(mayor, 31).contains("1000 70 1000"), "my location recorded");
            check(lore(mayor, 40).contains("ліміту міст") || lore(mayor, 40).contains("Назва") || lore(mayor, 40).contains("Ближче"),
                    "live validation shown on the submit button: " + lore(mayor, 40));
            click(mayor, 29);
        });
        STEPS.add(() -> {
            check(mayor.heardText("Назва поселення"), "name prompt asked in chat");
            check(capture(mayor, "Чернігів"), "chat answer captured, not broadcast");
        });
        STEPS.add(() -> {
            check(name(mayor, 29).contains("Чернігів"), "name filled from chat");
            mayor.setPos(5000, 70, 1000);
            click(mayor, 31);
        });
        STEPS.add(() -> {
            check(lore(mayor, 40).contains("Натисніть, щоб подати") || lore(mayor, 40).contains("Усе заповнено"), "form complete: " + lore(mayor, 40));
            click(mayor, 40);
        });
        STEPS.add(() -> {
            check(mayor.heardText("подано: Місто «Чернігів»"), "submitted from the menu");
            ids[4] = ledgerSize();
            check(name(mayor, 0).contains("Чернігів"), "lands on «Мої заявки»");
        });
        // Admin panel: open, view the newest, reject through the chat prompt.
        STEPS.add(() -> {
            server.getPlayerList().op(admin.getGameProfile());
            call("ua.empirecraft.registry.Menus", "openAdmin", admin);
            check(name(admin, 46).contains("Нові"), "admin filters shown");
            check(name(admin, 0).startsWith("#"), "admin list has rows");
            click(admin, 0);
        });
        STEPS.add(() -> {
            check(name(admin, 13).startsWith("Заявка #"), "application view opened");
            check(name(admin, 29).contains("Прийняти") && name(admin, 33).contains("Відхилити") && name(admin, 31).contains("Телепорт"), "admin buttons");
            click(admin, 33);
        });
        STEPS.add(() -> {
            check(admin.heardText("Причина відмови"), "reason asked");
            check(capture(admin, "Заявка для перевірки меню"), "reason captured");
        });
        STEPS.add(() -> {
            check(lore(admin, 13).contains("відхилена") || lore(admin, 13).contains("Заявка для перевірки меню"), "rejected through the menu: " + lore(admin, 13));
            click(admin, 31);
        });
        STEPS.add(() -> {
            check(admin.heardText("Телепорт до заявки"), "teleport works");
            // Only the registry's handler: other mods' login handlers need a real network channel.
            call("ua.empirecraft.registry.EmpireRegistry", "onLogin", new PlayerEvent.PlayerLoggedInEvent(mayor));
            check(mayor.heardText("Поки вас не було"), "stored notices delivered at login");
            check(notices(mayor).isEmpty(), "and delivered only once");
            runConsole(console, "emc debug");
            check(console.heardText("Реєстр будівель: заявок"), "/emc debug reports the registry");
            check(console.heardText("Показники міст: міст із показниками"), "/emc debug reports town stats");
            server.getPlayerList().deop(admin.getGameProfile());
        });
        corpses(mayor);
        interactions(mayor);
        stage3(mayor, chief, console, ids);
        hospital(mayor, chief, console, ids);
        stage4(mayor, tramp, console, ids);
        stage5(mayor, chief, console, ids);
        captures(mayor, chief, console, ids);
        recruitSpawn(mayor, chief, console, ids);
        weapons(mayor, chief, console);
        knockout(mayor, chief);
        orders(mayor);
        shooters(mayor, chief, console);
        cavalry(mayor, chief, console);
        physics(tramp, console);
        blasts(mayor, chief, tramp, true);
        siege(mayor, chief, tramp, console);
        blasts(mayor, chief, tramp, false);
        battlefield(mayor, chief);
        papers(mayor, chief, tramp, console);
        mirror(console);
        bandMenu(chief);
        lands(mayor, chief, console, ids);
        residents(mayor, console);
        pockets(mayor);
        testDesk(tramp, mayor);
        worldMap(level, admin, chief);
        if (net.neoforged.fml.ModList.get().isLoaded("modlog")) blockLog(tramp, mayor);
        if (net.neoforged.fml.ModList.get().isLoaded("advancedbackups")) backup(console);
        STEPS.add(() -> {
            // left for the check after the restart
            var rus = Countries.of(mayor.getUUID()).orElseThrow();
            UUID judge = rus.residents().stream().filter(one -> !rus.isLeader(one)).findFirst().orElseGet(() -> {
                var town = ua.empirecraft.townyforge.TownyForge.store().towns.get(rus.id());
                UUID one = UUID.nameUUIDFromBytes("itest:judge".getBytes(StandardCharsets.UTF_8));
                town.residents.add(one);
                return one;
            });
            check(Ranks.honour(rus.id(), judge, "Суддя") == null, "a title to keep");
            People.show(mayor.getUUID(), 0);
            server.overworld().getDataStorage().save();
            try {
                Files.writeString(marker, String.valueOf(ledgerSize()));
            } catch (java.io.IOException ex) {
                throw new IllegalStateException(ex);
            }
        });
    }

    // ---- stage 3: town stats ----

    private static void stage3(Probe mayor, Probe chief, Console console, int[] ids) {
        UUID[] town = new UUID[2];
        double[] before = new double[3];
        Object[] recruit = new Object[1];
        STEPS.add(() -> {
            town[0] = Countries.of(mayor.getUUID()).orElseThrow().id();
            town[1] = Countries.of(chief.getUUID()).orElseThrow().id();
            call("ua.empirecraft.registry.StatsSync", "syncAll");
            Stats.View v = Stats.view(town[0]);
            check(v.armyLimit() == 15 && v.manpower() == 0 && v.development() == 0, "a city alone: army 15, no stocks: " + v);
            check(!v.shieldmen(), "shieldmen locked at the start");
            Stats.View band = Stats.view(town[1]);
            check(band.bandit() && band.armyLimit() == 6 && !band.shieldmen(), "bandits: army 6, no shieldmen: " + band);
            clearCooldown();
            run(mayor, "emc buildings settlement village under " + ids[0] + " at 1200 70 1050 Вишгород");
            ids[5] = idFrom(mayor.last());
            check(ids[5] > 0, "village filed under Kyiv: " + mayor.last());
            runConsole(console, "emc buildings admin accept " + ids[5]);
            clearCooldown();
            run(mayor, "emc buildings building " + ids[5] + " hut at 1210 70 1060");
            check(idFrom(mayor.last()) == 0 && mayor.heardText("у місті «Київ»"), "a village building waits for the city's town hall: " + mayor.last());
            run(mayor, "emc buildings building " + ids[0] + " shieldmen_school at 1000 70 1060");
            check(idFrom(mayor.last()) == 0 && mayor.heardText("Спершу має бути прийнята «Ратуша»"), "a city building needs the town hall first: " + mayor.last());
            clearCooldown();
            run(mayor, "emc buildings building " + ids[0] + " town_hall at 1000 70 1030");
            ids[8] = idFrom(mayor.last());
            runConsole(console, "emc buildings admin accept " + ids[8]);
            pickers(mayor);
            clearCooldown();
            run(mayor, "emc buildings building " + ids[5] + " hut at 1210 70 1060");
            ids[6] = idFrom(mayor.last());
            clearCooldown();
            run(mayor, "emc buildings building " + ids[0] + " shieldmen_school at 1000 70 1060");
            ids[7] = idFrom(mayor.last());
            check(ids[6] > 0 && ids[7] > 0 && ids[8] > 0, "hut, town hall and shieldmen school filed");
            runConsole(console, "emc buildings admin accept " + ids[6]);
            runConsole(console, "emc buildings admin accept " + ids[7]);
        });
        STEPS.add(() -> {
            // The decision asked for a publish; it runs on the next second, so wait for it here.
            call("ua.empirecraft.registry.StatsSync", "syncAll");
            Stats.View v = Stats.view(town[0]);
            check(v.armyLimit() == 15 + 3 + 2, "army limit 15 + village 3 + school 2: " + v.armyLimit());
            check(v.manpower() == 2 && v.development() == 3.5, "one-off: hut 1/0.5, town hall 1/2, school 0/1: " + v);
            check(Math.abs(v.manpowerDaily() - 4.0 / 3) < 1e-9 && Math.abs(v.developmentDaily() - 0.1) < 1e-9, "daily: +4 people per 3 days, town hall +0.1 development");
            check(v.shieldmen(), "the shieldmen school opens shieldmen");
            call("ua.empirecraft.registry.StatsSync", "syncAll");
            check(Stats.view(town[0]).development() == 3.5, "publishing again credits nothing twice");
            run(mayor, "t info");
            check(mayor.heardText("Розвиток: 3,5 / +0,1") && mayor.heardText("Людський ресурс: 2 / +1,33"), "/t info shows development and manpower");
            check(mayor.heardText("Ліміт армії: 0 / 20") && mayor.heardText("Ополчення: 0 / 0"), "/t info shows army and militia");
            run(mayor, "t menu");
            check(name(mayor, 10).startsWith("Розвиток: 3,5") && name(mayor, 14).startsWith("Ліміт армії"), "/t menu shows the stats");
            click(mayor, 32);
        });
        STEPS.add(() -> {
            check(name(mayor, 20).equals("Рекрут") && lore(mayor, 20).contains("5 золотих монет"), "recruit price from Villager Recruits: " + lore(mayor, 20));
            check(lore(mayor, 24).contains("Відкрито"), "shieldmen shown as open");
            click(mayor, 45);
        });
        STEPS.add(() -> {
            click(mayor, 30);
        });
        STEPS.add(() -> {
            int village = buttons(mayor).stream().filter(slot -> name(mayor, slot).equals("Вишгород")).findFirst().orElse(-1);
            check(village >= 0 && lore(mayor, village).contains("Рівень 1") && lore(mayor, village).contains("до наступного 3"),
                    "the holdings show the village's level: " + (village < 0 ? buttons(mayor) : lore(mayor, village)));
            mayor.closeContainer();
            runConsole(console, "emc stats show Тестова_Русь");
            check(console.heardText("Розвиток: 3,5"), "admin sees the stats");
            runConsole(console, "emc stats log Тестова_Русь");
            check(console.heardText("заявка #" + ids[6]), "the log names the application that paid");
            run(mayor, "emc stats add 100 100 Тестова_Русь");
            check(Stats.view(town[0]).development() == 3.5, "players cannot change stats");
            runConsole(console, "emc stats add 0 -3.5 Тестова_Русь");
            check(Stats.view(town[0]).development() == 0, "admin correction applied");
            // Villager Recruits hires only for towns in a nation (rule from before stage 3).
            run(mayor, "nation new Русь_Тестова");
            check(mayor.heardText("Націю Русь_Тестова засновано"), "Cyrillic nation name accepted: " + mayor.last());
            run(chief, "nation new Вовча_Зграя");
            run(mayor, "diplo war \"Вовча_Зграя\"");
            check(mayor.heardText("Війну оголошує лише адміністрація"), "players cannot declare war: " + mayor.last());
            run(mayor, "diplo offer \"Вовча_Зграя\" alliance 7");
            check(mayor.heardText("Договори укладають на папері"), "treaties are made on paper only: " + mayor.last());
            runConsole(console, "emc diplo war Русь_Тестова Вовча_Зграя");
            check(console.heardText("Війна: Русь_Тестова — Вовча_Зграя"), "admin declares war");
            runConsole(console, "emc diplo peace Русь_Тестова Вовча_Зграя");
            check(console.heardText("Мир: Русь_Тестова — Вовча_Зграя"), "admin makes peace");
            wait = 60; // townyrecruits refreshes its index every 40 ticks
        });
        STEPS.add(() -> {
            check(Stats.view(town[0]).armyLimit() == 20, "nation limit still from stats");
            recruit[0] = spawn("recruits:recruit", mayor);
            before[0] = Stats.view(town[0]).manpower();
            boolean hired = hire(recruit[0], mayor);
            check(!hired && mayor.heardText("Не вистачає розвитку"), "no development: hire refused with a reason: hired=" + hired + " heard=" + mayor.last() + " " + Stats.view(town[0]));
            check(Stats.view(town[0]).manpower() == before[0], "a refused hire takes nothing");
            Object shieldman = spawn("recruits:recruit_shieldman", chief);
            check(!hire(shieldman, chief) && chief.heardText("немає щитоносців"), "bandits cannot hire shieldmen");
            runConsole(console, "emc stats add 0 2 Тестова_Русь");
        });
        STEPS.add(() -> {
            before[0] = Stats.view(town[0]).manpower();
            before[1] = Stats.view(town[0]).development();
            mayor.getInventory().add(new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                    net.minecraft.resources.ResourceLocation.parse(currency())), 5));
            boolean hired = hire(recruit[0], mayor);
            Stats.View v = Stats.view(town[0]);
            if (hired) check(v.manpower() == before[0] - 1 && v.development() == before[1] - 1, "a hire pays 1 manpower and 1 development: " + v);
            else check(v.manpower() == before[0] && v.development() == before[1], "a hire that did not happen is refunded: " + v + " " + mayor.last());
            before[2] = net.dries007.tfc.util.calendar.Calendars.get(server.overworld()).getTotalCalendarDays();
            before[0] = v.manpower();
            runConsole(console, "time add 24000");
            wait = 30; // town stats accrue on a 20-tick timer
        });
        STEPS.add(() -> {
            long day = net.dries007.tfc.util.calendar.Calendars.get(server.overworld()).getTotalCalendarDays();
            if (day == (long) before[2]) {
                LOG.info("skip daily accrual: /time add did not move the TFC calendar");
                return;
            }
            double expected = before[0] + 4.0 / 3 * Math.min(day - (long) before[2], 7);
            check(Math.abs(Stats.view(town[0]).manpower() - expected) < 1e-6,
                    "a TFC day passed: +4/3 people (" + Stats.view(town[0]).manpower() + " vs " + expected + ")");
        });
        STEPS.add(() -> {
            clearCooldown();
            run(mayor, "emc buildings building " + ids[0] + " diplomacy_table at 1000 70 1090");
            ids[9] = idFrom(mayor.last());
            check(ids[9] > 0, "diplomacy table filed after the town hall: " + mayor.last());
            runConsole(console, "emc buildings admin accept " + ids[9]);
            call("ua.empirecraft.registry.StatsSync", "syncAll");
            check(Stats.unlocked(town[0], "diplomacy"), "the diplomacy table unlocks treaties");
            run(mayor, "diplo offer \"Вовча_Зграя\" alliance 7");
            check(mayor.heardText("Договори укладають на папері"), "also with the table: " + mayor.last());
        });
    }

    // ---- an accepted hospital heals recruits ----

    private static void hospital(Probe mayor, Probe chief, Console console, int[] ids) {
        var units = new net.minecraft.world.entity.Mob[4]; // ours, the enemy's, knocked out, far away
        int[] id = new int[1];
        STEPS.add(() -> {
            around(mayor, true);
            wait = 20;
        });
        for (int i = 0; i < 20; i++) STEPS.add(() -> wait = entitiesLoaded(mayor) ? 0 : 20); // nobody is found in a half-loaded chunk
        STEPS.add(() -> {
            clearCooldown();
            var at = aloft(mayor, 0);
            run(mayor, "emc buildings building " + ids[0] + " hospital at " + at.getX() + " " + at.getY() + " " + at.getZ());
            id[0] = mayor.heard.stream().mapToInt(InGameTest::idFrom).max().orElse(0); // a warning about the distance comes after it
            check(id[0] > ids[9], "hospital filed: " + mayor.last());
            for (int i = 0; i < units.length; i++) {
                units[i] = (net.minecraft.world.entity.Mob) spawn("recruits:recruit", mayor);
                units[i].moveTo(at.getX() + 0.5 + i, at.getY() + (i == 3 ? 40 : 0), at.getZ() + 0.5, 0, 0);
                units[i].setNoAi(true);
                invoke(units[i], "setOwnerUUID", java.util.Optional.of((i == 1 ? chief : mayor).getUUID())); // no hire: it would cost the country's people
                invoke(units[i], "setIsOwned", true);
                units[i].setHealth(5);
            }
            units[2].getPersistentData().putInt("TRDowned", 100000);
            check((int) call("ua.empirecraft.registry.Hospitals", "heal", server) == 0, "a hospital nobody accepted heals nobody");
            runConsole(console, "emc buildings admin accept " + id[0]);
            check((int) call("ua.empirecraft.registry.Hospitals", "heal", server) == 1, "one patient at the hospital");
            check(units[0].getHealth() == 6, "our recruit gets better: " + units[0].getHealth());
            var foe = (net.minecraft.world.entity.Mob) spawn("minecraft:zombie", mayor); // in peace a recruit takes no other recruit for a target
            units[0].setTarget(foe);
            check(units[0].getTarget() == foe, "it has a target");
            check((int) call("ua.empirecraft.registry.Hospitals", "heal", server) == 0, "not while it fights");
            units[0].setTarget(null);
            foe.discard();
            wait = 420;
        });
        STEPS.add(() -> {
            check(units[0].getHealth() >= 8, "it gets better by itself with time: " + units[0].getHealth());
            for (int i = 1; i < units.length; i++) check(units[i].getHealth() == 5, "nobody heals " + List.of("ours", "the enemy's recruit", "a knocked out one", "one far away").get(i) + ": " + units[i].getHealth());
            for (var unit : units) unit.discard();
            around(mayor, false);
        });
    }

    // ---- stage 4: village economy ----

    private static void stage4(Probe mayor, Probe tramp, Console console, int[] ids) {
        BlockPos[] at = new BlockPos[2];
        STEPS.add(() -> {
            ServerLevel level = server.overworld();
            // high in the air, clear of TFC terrain, so the mayor sees the chest; the chunks stay loaded for delivery
            at[0] = new BlockPos(1205, 200, 1055);
            at[1] = new BlockPos(1250, 200, 1100);
            for (BlockPos p : at) level.setChunkForced(p.getX() >> 4, p.getZ() >> 4, true);
            BlockPos chest = at[0], outside = at[1];
            level.setBlockAndUpdate(chest, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
            level.setBlockAndUpdate(outside, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
            // the village land is part of the town (a claim test outside of this stage)
            ua.empirecraft.townyforge.TownStore store = ua.empirecraft.townyforge.TownyForge.store();
            store.townOf(mayor.getUUID()).claims.add(ua.empirecraft.townyforge.TownStore.claimKey("minecraft:overworld", chest.getX() >> 4, chest.getZ() >> 4));
            run(tramp, "emc village resource " + ids[5] + " wood");
            check(!tramp.heardText("встановлено"), "a stranger cannot pick the resource: " + tramp.last());
            run(mayor, "emc village resource " + ids[5] + " wood");
            check(mayor.heardText("встановлено тип ресурсу: Дерево"), "the mayor picks wood: " + mayor.last());
            run(mayor, "emc village resource " + ids[5] + " fish");
            check(mayor.last().contains("лише адміністрація"), "after that only an admin changes it: " + mayor.last());
            run(mayor, "emc village resource2 " + ids[5] + " stone");
            check(mayor.last().contains("рівні села 5"), "second type waits for level 5: " + mayor.last());
            run(tramp, "emc village list");
            check(!tramp.heardText("Вишгород"), "admin village list is hidden from players");
        });
        STEPS.add(() -> {
            BlockPos chest = at[0], outside = at[1];
            mayor.setPos(outside.getX() + 0.5, outside.getY() + 1, outside.getZ() + 0.5);
            mayor.setXRot(90);
            mayor.xRotO = 90;
            run(mayor, "emc village chest add " + ids[5]);
            check(mayor.last().contains("клеймі"), "a chest outside the town land is refused: " + mayor.last());
            mayor.setPos(chest.getX() + 0.5, chest.getY() + 1, chest.getZ() + 0.5);
            mayor.setXRot(90);
            mayor.xRotO = 90;
            run(mayor, "emc village chest add " + ids[5]);
            check(mayor.heardText("Скриню №1 додано") && mayor.last().contains("підтвердить"), "the mayor adds the chest he looks at: " + mayor.last());
            runConsole(console, "emc village produce " + ids[5]);
            check(stock(chest, "tfc:wood/log/oak") == 0 && state(ids[5]).buffered() >= 12, "an unconfirmed chest gets nothing, goods wait in the village store");
            runConsole(console, "emc village chest confirm " + ids[5] + " 1");
            check(console.heardText("підтверджено"), "admin confirms the chest");
            call("ua.empirecraft.registry.Villages", "runAll", server);
            check(stock(chest, "tfc:wood/log/oak") >= 12 && state(ids[5]).buffer.isEmpty(), "logs delivered into the village chest: " + stock(chest, "tfc:wood/log/oak"));
        });
        STEPS.add(() -> {
            BlockPos chest = at[0];
            int before = stock(chest, "tfc:wood/log/oak");
            runConsole(console, "emc village debuff " + ids[5] + " 0");
            runConsole(console, "emc village produce " + ids[5]);
            check(stock(chest, "tfc:wood/log/oak") == before, "debuff 0% stops the payout");
            runConsole(console, "emc village debuff " + ids[5] + " auto");
            check(state(ids[5]).debuff == null, "debuff auto goes back to the holding factor");
            server.overworld().setBlockAndUpdate(chest, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            call("ua.empirecraft.registry.Villages", "runAll", server);
            check(state(ids[5]).chests.get(0).missing && (mayor.heardText("не знайдено") || notices(mayor).stream().anyMatch(n -> n.contains("не знайдено"))),
                    "a destroyed chest is paused and the mayor is told (the probe is offline: a login notice)");
            runConsole(console, "emc village produce " + ids[5]);
            check(state(ids[5]).buffered() >= 12, "while the chest is missing, goods wait in the store");
            server.overworld().setBlockAndUpdate(chest, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
            call("ua.empirecraft.registry.Villages", "runAll", server);
            check(!state(ids[5]).chests.get(0).missing && stock(chest, "tfc:wood/log/oak") >= 12, "a rebuilt chest gets the waiting goods");
            run(mayor, "emc village info " + ids[5]);
            check(mayor.heardText("Ресурс: Дерево") && mayor.heardText("№1"), "village info for the mayor");
        });
    }

    // ---- stage 5: bandit raids ----

    private static void stage5(Probe mayor, Probe chief, Console console, int[] ids) {
        long[] t = new long[1];
        Probe[] band = new Probe[8];
        STEPS.add(() -> {
            var c = (ua.empirecraft.registry.core.Raids.Config) call(RAIDING, "config");
            c.goodsFromLevel = 1; // the test village is a small one
            runConsole(console, "emc raid start " + ids[5] + " Розбійники_Вовки");
            check(console.heardText("ніхто не онлайн"), "no resident of the village country online: no raid");
            runConsole(console, "emc raid start " + ids[5] + " Тестова_Русь");
            check(console.heardText("ваша власна земля"), "a country does not raid its own village: " + console.heard.get(console.heard.size() - 1));
            online(mayor, true);
            online(chief, true);
            runConsole(console, "emc raid start " + ids[5] + " Розбійники_Вовки");
            check(console.heardText("оголошено"), "with the mayor online the raid is declared");
            check(mayor.heardText("Банда «Розбійники_Вовки» нападе на село «Вишгород»") && mayor.heardText("через 7:00"), "the village country is warned, 7 minutes ahead");
            check(chief.heardText("Рейд на село «Вишгород»"), "the band is told");
            call(RAIDING, "stepAll", server, raid().lastStep + 1000);
            check(call("ua.empirecraft.registry.RaidShow", "bars", raid()).toString().contains("бій через 6:5"), "one bar counts the preparation down: " + call("ua.empirecraft.registry.RaidShow", "bars", raid()));
            runConsole(console, "emc raid start " + ids[5] + " Розбійники_Вовки");
            check(console.heardText("вже йде"), "one raid per village at a time");
            check(!Battlefields.fights("minecraft:overworld", 1200, 70, 1050, raid().attacker), "nobody fights during the preparation");
            online(mayor, false);
            online(chief, false);
        });
        STEPS.add(() -> {
            online(mayor, true);
            online(chief, true);
            chief.setPos(1203, 71, 1052);
            var r = raid();
            r.spentMs = r.prepareMs;
            call(RAIDING, "stepAll", server, r.lastStep + 1000);
            check(r.phase == ua.empirecraft.registry.core.Raids.Phase.ACTIVE && mayor.heardText("Рейд на село «Вишгород» почався"), "after the preparation the battle starts");
            check(Battlefields.fighting("minecraft:overworld", 1200, 70, 1050, r.attacker, r.defender) && !Battlefields.fights("minecraft:overworld", 1270, 70, 1050, r.attacker),
                    "the two countries fight inside the border of the village and nowhere else");
            var target = ((ua.empirecraft.registry.core.Ledger) ledger()).get(ids[5]);
            check(hint(chief, r, target, 1).equals("Ви в колі: очки йдуть вам") && hint(chief, r, target, -1).contains("ворог тут сильніший") && hint(chief, r, target, 0).contains("сили рівні"),
                    "in the circle a raider reads whose the points are: " + hint(chief, r, target, 1));
            var fought = chief.position();
            chief.setPos(1200.5, 71, 1050.5 - 84);
            check(hint(chief, r, target, 1).equals("Станьте в коло рейду: ще 20 бл. на південь"), "outside they read where to go: " + hint(chief, r, target, 1));
            chief.setPos(1200.5, 71, 1050.5 - 500);
            check(hint(chief, r, target, 1) == null, "far away nothing is shown");
            chief.setPos(fought);
            battle(r, 100);
            check(r.attackPoints() == 100 && r.defendPoints() == 0, "a point a second for the only side there: " + r.attackPoints() + " : " + r.defendPoints());
            var home = mayor.position();
            mayor.setPos(1190, 71, 1050);
            battle(r, 20);
            check(r.attackPoints() == 100 && r.defendPoints() == 0, "one against one: nobody scores");
            mayor.setPos(home);
            var bars = call("ua.empirecraft.registry.RaidShow", "bars", r).toString();
            check(bars.contains("Нападники «Розбійники_Вовки»: 100 / 300") && bars.contains("Захисники «Тестова_Русь»: 0 / 300"), "two bars show the points: " + bars);
            int before = logs(chief);
            battle(r, 200);
            check(r.phase == ua.empirecraft.registry.core.Raids.Phase.WON && chief.heardText("вдався"), "300 points win the raid: " + r.phase + " " + r.attackPoints());
            check(logs(chief) - before >= 36 && count(chief, "tfc:food/barley_bread") >= 2, "the band takes 3 cycles of logs and random loot: " + (logs(chief) - before) + " " + r.loot);
            check(state(ids[5]).skipCycles == 4, "the village gives its country nothing for 4 cycles");
            check(mayor.heardText("пограбувала село «Вишгород»"), "the village country is told");
            check(mayor.heardText("Селяни з «Вишгород» кажуть: банда відійшла на південний захід"), "the villagers say where the band went: " + mayor.last());
            check(Battlefields.all().isEmpty() && call("ua.empirecraft.registry.RaidShow", "bars", r).toString().equals("[]"), "after the raid the field and the bars are gone");
            online(mayor, false);
            online(chief, false);
        });
        STEPS.add(() -> {
            online(mayor, true);
            online(chief, true);
            runConsole(console, "emc raid start " + ids[5] + " Розбійники_Вовки");
            chief.setPos(5000, 71, 5000);
            var r = raid();
            r.spentMs = r.prepareMs;
            call(RAIDING, "stepAll", server, r.lastStep + 1000);
            battle(r, 121);
            check(mayor.heardText("відбито: нападники не прийшли"), "no raider in the village for 2 minutes: the raid fails: " + r.phase + " " + r.note);
            run(mayor, "emc raid status " + ids[5]);
            check(mayor.heardText("немає рейду") && mayor.last().contains("4 цикли"), "raid status for players: " + mayor.last());
            runConsole(console, "emc raid list");
            check(console.heardText("вдався") && console.heardText("відбито"), "admin raid history");
            // the lair: no map and no list, only one's own feet
            UUID rus = Countries.of(mayor.getUUID()).orElseThrow().id(), wolves = Countries.of(chief.getUUID()).orElseThrow().id();
            fresh(mayor, "town list");
            check(mayor.heardText("Тестова_Русь") && !mayor.heardText("Розбійники_Вовки"), "/town list does not name the band");
            fresh(mayor, "emc capture status " + ids[1]);
            check(mayor.heardText("не знайдено") && !mayor.heardText("Барліг"), "a lair is not looked up by its number: " + mayor.last());
            var home = mayor.position();
            mayor.setPos(-4000 + 60, 70, 4000);
            for (int i = 0; i < 12; i++) call(LAIRS, "watch", server, System.currentTimeMillis());
            check(!(boolean) call(LAIRS, "found", wolves, rus), "60 blocks away nothing is found");
            mayor.setPos(-4000 + 40, 70, 4000);
            for (int i = 0; i < 9; i++) call(LAIRS, "watch", server, System.currentTimeMillis());
            check(!(boolean) call(LAIRS, "found", wolves, rus), "nor in 9 seconds");
            call(LAIRS, "watch", server, System.currentTimeMillis());
            check((boolean) call(LAIRS, "found", wolves, rus) && mayor.heardText("знаходить лігво банди «Розбійники_Вовки»"), "10 seconds near the lair find it");
            mayor.setPos(home);
            online(mayor, false);
            online(chief, false);
        });
        STEPS.add(() -> {
            ServerLevel level = server.overworld();
            for (int i = 0; i < band.length; i++) {
                band[i] = probe(level, "itest_bandit" + i, -4000, 70, 4000);
                online(band[i], true);
            }
            for (int i = 0; i < 7; i++) run(chief, "town add itest_bandit" + i);
            check(Countries.of(band[6].getUUID()).isPresent(), "a band takes up to 8 members");
            run(chief, "town add itest_bandit7");
            check(chief.last().contains("не більше 8") && Countries.of(band[7].getUUID()).isEmpty(), "the 9th is refused: " + chief.last());
            for (Probe p : band) online(p, false);
        });
    }

    private static final String RAIDING = "ua.empirecraft.registry.Raiding", LAIRS = "ua.empirecraft.registry.Lairs";

    /** The raid declared last. */
    private static ua.empirecraft.registry.core.Raids.Raid raid() {
        var raids = ((ua.empirecraft.registry.core.Ledger) ledger()).raids;
        return raids.get(raids.size() - 1);
    }

    /** So many seconds of the battle. */
    private static void battle(ua.empirecraft.registry.core.Raids.Raid r, int seconds) {
        for (int i = 0; i < seconds && r.phase.live(); i++) call(RAIDING, "stepAll", server, r.lastStep + 1000);
    }

    private static int count(Probe p, String id) {
        return p.getInventory().items.stream().filter(s -> s.is(item(id))).mapToInt(ItemStack::getCount).sum();
    }

    /** A raid without a war: recruits, doors, bows and food on somebody else's land. */
    private static void battlefield(Probe mayor, Probe chief) {
        var units = new net.minecraft.world.entity.Mob[2];
        STEPS.add(() -> {
            around(mayor, true);
            wait = 20;
        });
        for (int i = 0; i < 20; i++) STEPS.add(() -> wait = entitiesLoaded(mayor) ? 0 : 20);
        STEPS.add(() -> {
            var level = mayor.serverLevel();
            UUID rus = Countries.of(mayor.getUUID()).orElseThrow().id(), wolves = Countries.of(chief.getUUID()).orElseThrow().id();
            check(!Treaties.atWar(Treaties.of(mayor.getUUID()).orElseThrow().id(), Treaties.of(chief.getUUID()).orElseThrow().id()), "the two countries are at peace");
            var at = new BlockPos((mayor.getBlockX() & ~15) + 3, 262, (mayor.getBlockZ() & ~15) + 3); // all of it in one chunk
            for (int i = 0; i < 2; i++) {
                units[i] = (net.minecraft.world.entity.Mob) spawn("recruits:recruit", mayor);
                units[i].setNoAi(true);
                units[i].setNoGravity(true);
                units[i].moveTo(at.getX() + 0.5 + i * 2, at.getY(), at.getZ() + 0.5, 0, 0);
                check(hire(units[i], i == 0 ? mayor : chief), "battlefield: recruit " + i + " hired: " + mayor.last() + " " + chief.last());
            }
            wait = 5;
        });
        STEPS.add(() -> {
            var level = mayor.serverLevel();
            UUID rus = Countries.of(mayor.getUUID()).orElseThrow().id(), wolves = Countries.of(chief.getUUID()).orElseThrow().id();
            var at = new BlockPos((mayor.getBlockX() & ~15) + 3, 262, (mayor.getBlockZ() & ~15) + 3); // all of it in one chunk
            var place = new ua.empirecraft.registry.core.Application();
            place.dimension = "minecraft:overworld";
            place.x = at.getX();
            place.y = at.getY();
            place.z = at.getZ();
            check((int) call(RAIDING, "recruits", server, place, 8, rus) == 1 && (int) call(RAIDING, "recruits", server, place, 8, wolves) == 1, "one standing recruit on each side");
            units[1].getPersistentData().putBoolean("TRDowned", true);
            check((int) call(RAIDING, "recruits", server, place, 8, wolves) == 0, "a knocked out one does not count");
            units[1].getPersistentData().remove("TRDowned");
            check(!combat(units[0], units[1]), "at peace the recruits do not touch each other");
            var claims = ua.empirecraft.townyforge.TownyForge.store().townOf(mayor.getUUID()).claims;
            String key = ua.empirecraft.townyforge.TownStore.claimKey("minecraft:overworld", at.getX() >> 4, at.getZ() >> 4);
            boolean lent = claims.add(key);
            var stood = chief.position();
            chief.setPos(at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5);
            var door = at.offset(0, 1, 2);
            level.setBlockAndUpdate(door.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(door, net.minecraft.world.level.block.Blocks.OAK_FENCE_GATE.defaultBlockState());
            var chest = at.offset(1, 1, 2);
            level.setBlockAndUpdate(chest, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
            check(!uses(chief, "minecraft:bow") && !uses(chief, "minecraft:ender_pearl"), "on foreign land in peace no bow");
            // TFC takes the food out of vanilla bread: it is not eaten anywhere
            for (String id : new String[] {"tfc:food/barley_bread", "tfc:food/cooked_beef", "minecraft:potion", "minecraft:shield", "minecraft:spyglass"})
                check(uses(chief, id), "but always allowed: " + id + " " + new ItemStack(item(id)).getUseAnimation() + " " + new ItemStack(item(id)).getComponents().has(DataComponents.FOOD));
            check(!opens(chief, door), "and the gate stays shut");
            Battlefields.publish(List.of(new Battlefields.Field("minecraft:overworld", at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 8, 16, wolves, rus)));
            check(combat(units[0], units[1]) && combat(units[1], units[0]) && combat(units[0], chief), "in a raid the recruits of both sides fight");
            check(uses(chief, "minecraft:bow") && !uses(chief, "minecraft:ender_eye"), "a raider shoots, but does nothing else");
            check(opens(chief, door) && !opens(chief, chest), "a raider opens the gate, but no chest");
            units[1].moveTo(at.getX() + 12.5, at.getY(), at.getZ() + 0.5, 0, 0);
            check(!combat(units[0], units[1]), "outside the border nobody fights");
            Battlefields.publish(List.of());
            check(!combat(units[0], chief) && !uses(chief, "minecraft:bow"), "after the raid there is peace again");
            for (var pos : new BlockPos[] {chest, door, door.below()}) level.setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            if (lent) claims.remove(key);
            for (var unit : units) unit.discard();
            chief.setPos(stood);
            around(mayor, false);
        });
    }

    private static boolean combat(net.minecraft.world.entity.LivingEntity one, net.minecraft.world.entity.LivingEntity other) {
        return Boolean.TRUE.equals(call("ua.townyrecruits.Bridge", "combat", one, other));
    }

    /** The claims let the player use this thing in the air where he stands. */
    private static boolean uses(Probe player, String id) {
        player.setItemInHand(HAND, new ItemStack(item(id)));
        var event = new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem(player, HAND);
        call("ua.empirecraft.townyforge.ClaimGuard", "rightClickItem", event);
        player.setItemInHand(HAND, ItemStack.EMPTY);
        return !event.isCanceled();
    }

    private static boolean breaks(Probe player, BlockPos pos) {
        var level = player.serverLevel();
        var event = new net.neoforged.neoforge.event.level.BlockEvent.BreakEvent(level, pos, level.getBlockState(pos), player);
        call("ua.empirecraft.townyforge.ClaimGuard", "breakBlock", event);
        return !event.isCanceled();
    }

    private static boolean strikes(Probe player, net.minecraft.world.entity.Entity beast) {
        var event = new net.neoforged.neoforge.event.entity.player.AttackEntityEvent(player, beast);
        call("ua.empirecraft.townyforge.ClaimGuard", "attack", event);
        return !event.isCanceled();
    }

    /** A block or a bucket in the hand, used on a block. */
    private static net.neoforged.neoforge.common.util.TriState places(Probe player, BlockPos on, String id) {
        player.setItemInHand(HAND, new ItemStack(item(id)));
        var event = new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock(player, HAND, on, top(on));
        call("ua.empirecraft.townyforge.ClaimGuard", "rightClick", event);
        player.setItemInHand(HAND, ItemStack.EMPTY);
        return event.isCanceled() ? net.neoforged.neoforge.common.util.TriState.FALSE : event.getUseItem();
    }

    private static boolean opens(Probe player, BlockPos pos) {
        var event = new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock(player, HAND, pos, top(pos));
        call("ua.empirecraft.townyforge.ClaimGuard", "rightClick", event);
        return !event.isCanceled();
    }

    // ---- stage 5: captures ----

    private static void captures(Probe mayor, Probe chief, Console console, int[] ids) {
        int[] fort = new int[2];
        STEPS.add(() -> {
            ua.empirecraft.registry.core.Raids.Config c = (ua.empirecraft.registry.core.Raids.Config) call("ua.empirecraft.registry.Raiding", "config");
            c.captureVillageWarnMinutes = 0;
            c.captureFortressWarnMinutes = 0;
            c.lairAttackWarnMinutes = 0;
            online(mayor, true);
            online(chief, true);
            runConsole(console, "emc capture start " + ids[0] + " Розбійники_Вовки");
            check(console.heardText("міста не захоплюються"), "cities are never captured");
            c.wipeDate = java.time.LocalDate.now().toString();
            runConsole(console, "emc capture start " + ids[5] + " Розбійники_Вовки");
            check(console.heardText("мир"), "peace right after a wipe");
            c.wipeDate = "";
            runConsole(console, "emc capture start " + ids[5] + " Розбійники_Вовки");
            check(console.heardText("відкрито") && mayor.heardText("Увага! Захоплення села «Вишгород»"), "a band's capture of a village is opened, the owner warned");
            runConsole(console, "emc capture win " + ids[5]);
            check(console.heardText("ще не скінчилося"), "no result before the warning is over");
            call("ua.empirecraft.registry.Capturing", "stepAll", server, System.currentTimeMillis() + 1000);
            check(chief.heardText("можна починати штурм"), "after the warning the assault may start");
            runConsole(console, "emc capture win " + ids[5]);
            UUID band = Countries.of(chief.getUUID()).orElseThrow().id();
            check(holder(ids[5]).equals(band), "a won capture gives the village to the band");
            check(!state(ids[5]).chests.get(0).confirmed, "the village chests on the old owner's land are paused");
            check(mayor.heardText("тепер належить «Розбійники_Вовки»"), "the old owner is told");
            runConsole(console, "emc capture start " + ids[5] + " Тестова_Русь");
            call("ua.empirecraft.registry.Capturing", "stepAll", server, System.currentTimeMillis() + 1000);
            runConsole(console, "emc capture win " + ids[5]);
            check(holder(ids[5]).equals(Countries.of(mayor.getUUID()).orElseThrow().id()), "a country takes its village back from the band");
            online(mayor, false);
            online(chief, false);
        });
        STEPS.add(() -> {
            clearCooldown();
            run(mayor, "emc buildings settlement fortress under " + ids[0] + " at 1600 70 1000 Острог");
            fort[0] = idFrom(mayor.last());
            runConsole(console, "emc buildings admin accept " + fort[0]);
            clearCooldown();
            run(mayor, "emc buildings settlement village under " + fort[0] + " at 1750 70 1000 Слобода");
            fort[1] = idFrom(mayor.last());
            runConsole(console, "emc buildings admin accept " + fort[1]);
            check(fort[0] > 0 && fort[1] > 0, "a fortress with a village under it: " + mayor.last());
            online(mayor, true);
            online(chief, true);
            runConsole(console, "emc capture start " + fort[0] + " Розбійники_Вовки");
            check(console.heardText("лише клан") && console.heardText("зараз 1"), "a band without a clan cannot storm a fortress");
            runConsole(console, "emc capture give " + fort[0] + " Розбійники_Вовки");
            UUID band = Countries.of(chief.getUUID()).orElseThrow().id();
            check(holder(fort[0]).equals(band) && holder(fort[1]).equals(band), "the fortress goes with its village");
            runConsole(console, "emc capture start " + fort[0] + " Тестова_Русь");
            call("ua.empirecraft.registry.Capturing", "stepAll", server, System.currentTimeMillis() + 1000);
            runConsole(console, "emc capture win " + fort[0]);
            UUID rus = Countries.of(mayor.getUUID()).orElseThrow().id();
            check(holder(fort[0]).equals(rus) && holder(fort[1]).equals(rus) && console.heardText("разом із 1 селами"),
                    "a country storms the bandits' fortress and gets its village back");
            runConsole(console, "emc capture start " + ids[1] + " Тестова_Русь");
            call("ua.empirecraft.registry.Capturing", "stepAll", server, System.currentTimeMillis() + 1000);
            runConsole(console, "emc capture win " + ids[1]);
            check(console.heardText("Лігво не захоплюється") && holder(ids[1]).equals(band), "a lair attack never changes the owner");
            run(mayor, "emc capture status " + fort[0]);
            check(mayor.heardText("власник: Тестова_Русь"), "capture status for players");
            run(mayor, "emc capture give " + ids[5] + " Розбійники_Вовки");
            check(holder(ids[5]).equals(rus), "players cannot give settlements away");
            online(mayor, false);
            online(chief, false);
        });
    }

    /** Stage 6: the player picks the city or fortress where hired recruits appear; otherwise the capital. */
    private static void recruitSpawn(Probe mayor, Probe chief, Console console, int[] ids) {
        int[] counted = new int[1];
        STEPS.add(() -> {
            var ledger = (ua.empirecraft.registry.core.Ledger) ledger();
            fresh(mayor, "emc recruit spawn");
            check(mayor.heardText("Рекрути з'являються") && mayor.heardText("Київ") && mayor.heardText("головне поселення"), "nothing picked: the capital: " + mayor.last());
            fresh(mayor, "emc recruit spawn " + ids[5]);
            check(mayor.heardText("лише в містах і фортецях") && !ledger.recruitSpawn.containsKey(mayor.getUUID()), "a village cannot be picked: " + mayor.last());
            fresh(mayor, "emc recruit spawn " + ids[1]);
            check(mayor.heardText("лише в містах і фортецях"), "someone else's lair cannot be picked");
            fresh(mayor, "emc recruit spawn Острог");
            check(mayor.heardText("Острог") && mayor.heardText("ваш вибір"), "a fortress picked by name: " + mayor.last());
            fresh(chief, "emc recruit spawn");
            check(chief.heardText("Барліг"), "a band's recruits appear in its lair: " + chief.last());
            // the hire itself: spawn in Ostrog, the gold goes only if Villager Recruits accepted the hire
            runConsole(console, "emc stats add 5 5 Тестова_Русь");
            // the currency in force: townyrecruits sets it at server start, whatever recruits-server.toml says
            var gold = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(currency()));
            check(currency().equals("empirecraft_coins:gold_coin"), "recruits are paid in gold coins: " + currency());
            mayor.getInventory().clearContent();
            fresh(mayor, "emc recruit hire recruit");
            check(mayor.heardText("Не вистачає"), "no gold, no hire: " + mayor.last());
            mayor.getInventory().add(new ItemStack(gold, 7));
            fresh(mayor, "t menu");
            click(mayor, 32);
        });
        STEPS.add(() -> {
            var ledger = (ua.empirecraft.registry.core.Ledger) ledger();
            var gold = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(currency()));
            var app = ledger.get(ledger.recruitSpawn.get(mayor.getUUID()));
            var area = new net.minecraft.world.phys.AABB(app.x - 3, -64, app.z - 3, app.x + 4, 320, app.z + 4);
            int before = server.overworld().getEntities((net.minecraft.world.entity.Entity) null, area, e -> net.minecraft.world.entity.EntityType.getKey(e.getType()).getNamespace().equals("recruits")).size();
            mayor.heard.clear();
            click(mayor, 20);
            mayor.closeContainer();
            int left = mayor.getInventory().countItem(gold);
            check(mayor.heardText("Найнято") && mayor.heardText("Острог"), "hired by menu click: " + mayor.last());
            check(left == 2, "5 gold is paid: " + left);
            counted[0] = before;
            wait = 5;
        });
        STEPS.add(() -> {
            var ledger = (ua.empirecraft.registry.core.Ledger) ledger();
            var app = ledger.get(ledger.recruitSpawn.get(mayor.getUUID()));
            var area = new net.minecraft.world.phys.AABB(app.x - 3, -64, app.z - 3, app.x + 4, 320, app.z + 4);
            net.minecraft.world.entity.Entity hired;
            try {
                Field f = Class.forName("ua.empirecraft.registry.RecruitHire").getDeclaredField("lastHired");
                f.setAccessible(true);
                hired = (net.minecraft.world.entity.Entity) f.get(null);
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException(ex);
            }
            check(hired != null && !hired.isRemoved() && area.contains(hired.position()),
                    "the hired recruit stands in Ostrog: " + hired + (hired == null ? "" : " removed=" + hired.getRemovalReason()));
            Object owner;
            try {
                owner = hired.getClass().getMethod("getOwnerUUID").invoke(hired);
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException(ex);
            }
            check(String.valueOf(owner).contains(mayor.getUUID().toString()), "the recruit belongs to the player who hired it: " + owner);
            fresh(mayor, "emc recruit spawn auto");
            check(!ledger.recruitSpawn.containsKey(mayor.getUUID()) && mayor.heardText("головне поселення"), "back to the capital");
            ledger.recruitSpawn.put(mayor.getUUID(), 99999);
            fresh(mayor, "emc recruit spawn");
            check(mayor.heardText("недоступне") && mayor.heardText("Київ"), "a lost pick falls back to the capital: " + mayor.last());
        });
    }

    /** Recruits with Thirty Years War firearms and polearms, and Siegeworks' siege engineers. */
    private static void weapons(Probe mayor, Probe chief, Console console) {
        Object[] unit = new Object[3]; // musketeer, target, pikeman
        boolean musket = has(MUSKET); // the pack may switch the TYW guns off in guns.json5: then a crossbow stands in
        if (!musket) LOG.info("the TYW musket is switched off in this pack: a crossbow is tested instead");
        float[] health = new float[1];
        STEPS.add(() -> {
            // fake players hold no chunks: keep the firing line loaded first, or the units unload and drop out of the army
            for (int dx = -1; dx <= 1; dx++) mayor.serverLevel().setChunkForced((mayor.getBlockX() >> 4) + dx, mayor.getBlockZ() >> 4, true);
            wait = 40;
        });
        STEPS.add(() -> {
            runConsole(console, "emc stats add 5 5 Тестова_Русь");
            var level = mayor.serverLevel();
            var shooter = (net.minecraft.world.entity.Mob) spawn("recruits:crossbowman", mayor);
            // a stone range high above the town: open sky between the lines, and nobody falls to death
            int ground = 250;
            for (int dx = -3; dx <= 9; dx++) level.setBlockAndUpdate(new net.minecraft.core.BlockPos(mayor.getBlockX() + dx, ground - 1, mayor.getBlockZ()),
                    net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            shooter.moveTo(mayor.getBlockX() + 0.5, ground, mayor.getBlockZ() + 0.5, 0, 0);
            check(hire(shooter, mayor), "a crossbowman is hired: " + mayor.last());
            shooter.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(musket ? item(MUSKET) : net.minecraft.world.item.Items.CROSSBOW));
            var inventory = (net.minecraft.world.SimpleContainer) invoke(shooter, "getInventory");
            inventory.setItem(10, musket ? new ItemStack(item("thirtyyearswar:paper_cartridge"), 3) : new ItemStack(net.minecraft.world.item.Items.ARROW, 16));
            invoke(shooter, "setShouldRanged", true);
            // the target: a bandit's recruit while the two nations are at war (vanilla monsters are trimmed from the pack)
            runConsole(console, "emc stats add 5 5 Розбійники_Вовки");
            runConsole(console, "emc diplo war Русь_Тестова Вовча_Зграя");
            var foe = (net.minecraft.world.entity.Mob) spawn("recruits:recruit", mayor);
            check(hire(foe, chief), "the bandits hire a recruit: " + chief.last());
            foe.moveTo(shooter.getX() + 8, ground, shooter.getZ(), 0, 0);
            foe.setNoAi(true);
            unit[0] = shooter;
            unit[1] = foe;
            if (musket) check(Boolean.TRUE.equals(call("ua.townyrecruits.Guns", "gun", shooter.getMainHandItem())), "the TYW musket is a gun for recruits");
            if (musket) check("thirtyyearswar:paper_cartridge".equals(call("ua.townyrecruits.Guns", "ammo", shooter.getMainHandItem())), "it is loaded with paper cartridges");
            // a pikeman: Epic Knights / TYW polearms are swords for Villager Recruits
            var pikeman = (net.minecraft.world.entity.Mob) spawn("recruits:recruit", mayor);
            var pike = new ItemStack(item("thirtyyearswar:baroque_steel_pike"));
            check(pike.getItem() instanceof net.minecraft.world.item.SwordItem, "a TYW pike is a melee weapon");
            pikeman.moveTo(shooter.getX() - 2, ground, shooter.getZ(), 0, 0);
            pikeman.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, pike);
            unit[2] = pikeman;
            // Siegeworks: siege engines are crewed by Villager Recruits' siege engineers
            var engineer = (net.minecraft.world.entity.LivingEntity) spawn("recruits:siege_engineer", mayor);
            check(Boolean.TRUE.equals(call("me.mss1r.siegeworks.api.SiegeOperatorRegistry", "isRegisteredOperator", engineer)),
                    "Siegeworks accepts the recruits' siege engineer as a crew");
            var culverin = net.minecraft.world.entity.EntityType.byString("siegeworks:culverin").orElseThrow().create(level);
            culverin.moveTo(engineer.getX() + 2, engineer.getY(), engineer.getZ(), 0, 0);
            level.addFreshEntity(culverin);
            check(culverin.isAlive(), "a culverin stands next to the engineer");
            engineer.discard();
            culverin.discard();
            wait = 80; // the army register picks both units up every 40 ticks
        });
        STEPS.add(() -> {
            var shooter = (net.minecraft.world.entity.Mob) unit[0];
            var foe = (net.minecraft.world.entity.LivingEntity) unit[1];
            shooter.setTarget(foe);
            health[0] = foe.getHealth();
            LOG.info("musketeer at start: {}", call("ua.townyrecruits.TywGunGoal", "why", shooter));
            check(shooter.getTarget() == foe, "at war, the musketeer takes the bandit as a target");
            if (musket) LOG.info("musket reload ticks: {}", call("ua.townyrecruits.TywGuns", "reload", shooter.getMainHandItem()));
            wait = 160; // a matchlock takes 52 ticks to load
        });
        STEPS.add(() -> {
            var shooter = (net.minecraft.world.entity.Mob) unit[0];
            var foe = (net.minecraft.world.entity.LivingEntity) unit[1];
            var inventory = (net.minecraft.world.SimpleContainer) invoke(shooter, "getInventory");
            int left = inventory.getItem(10).getCount();
            LOG.info("musketeer: cartridges {}, foe {} -> {} alive={}; {}", left, health[0], foe.getHealth(), foe.isAlive(),
                    call("ua.townyrecruits.TywGunGoal", "why", shooter));
            if (musket) check(left < 3, "the musketeer spent a cartridge: " + left);
            check(!foe.isAlive() || foe.getHealth() < health[0], "the shot hit the target: " + foe.getHealth());
            check(((net.minecraft.world.entity.Mob) unit[2]).getMainHandItem().getItem() instanceof net.minecraft.world.item.SwordItem, "the pikeman keeps the pike");
            for (Object o : unit) ((net.minecraft.world.entity.Entity) o).discard();
        });
        // Reuse the forced chunks, stone range and war from the musket test.
        for (String weapon : new String[]{"siegeworks:arquebus", "siegeworks:hand_cannon"}) {
            STEPS.add(() -> {
                runConsole(console, "emc stats add 5 5 Тестова_Русь");
                runConsole(console, "emc stats add 5 5 Розбійники_Вовки");
                var shooter = (net.minecraft.world.entity.Mob) spawn("recruits:crossbowman", mayor);
                shooter.moveTo(mayor.getBlockX() + 0.5, 250, mayor.getBlockZ() + 0.5, 0, 0);
                check(hire(shooter, mayor), weapon + " shooter hired");
                ItemStack gun = new ItemStack(item(weapon));
                shooter.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, gun);
                int caliber = (int) call("me.mss1r.siegeworks.gameplay.firearm.FirearmActions", "caliber", gun.getItem());
                var inventory = (net.minecraft.world.SimpleContainer) invoke(shooter, "getInventory");
                inventory.setItem(10, new ItemStack(item("siegeworks:black_powder"), 3));
                inventory.setItem(11, (ItemStack) call("me.mss1r.siegeworks.item.RoundShotItem", "withCaliber",
                        new ItemStack(item("siegeworks:cannon_ball"), 3), caliber));
                check(inventory.getItem(11).getCount() == 3, weapon + " starts with three balls");
                invoke(shooter, "setShouldRanged", true);
                var foe = (net.minecraft.world.entity.Mob) spawn("recruits:recruit", mayor);
                check(hire(foe, chief), weapon + " target hired");
                foe.moveTo(shooter.getX() + 8, 250, shooter.getZ(), 0, 0);
                foe.setNoAi(true);
                unit[0] = shooter;
                unit[1] = foe;
                health[0] = foe.getHealth();
                wait = 80;
            });
            STEPS.add(() -> {
                var shooter = (net.minecraft.world.entity.Mob) unit[0];
                shooter.setTarget((net.minecraft.world.entity.LivingEntity) unit[1]);
                check(shooter.getTarget() == unit[1], weapon + " acquired target");
                wait = 450;
            });
            STEPS.add(() -> {
                var shooter = (net.minecraft.world.entity.Mob) unit[0];
                var foe = (net.minecraft.world.entity.LivingEntity) unit[1];
                var inventory = (net.minecraft.world.SimpleContainer) invoke(shooter, "getInventory");
                check(inventory.getItem(10).getCount() < 3, weapon + " spent powder");
                check(inventory.getItem(11).getCount() < 3, weapon + " spent a ball");
                check(!foe.isAlive() || foe.getHealth() < health[0], weapon + " hit the target");
                shooter.discard();
                foe.discard();
            });
        }
        STEPS.add(() -> {
            for (int dx = -3; dx <= 9; dx++) mayor.serverLevel().setBlockAndUpdate(new net.minecraft.core.BlockPos(mayor.getBlockX() + dx, 249, mayor.getBlockZ()),
                    net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            for (int dx = -1; dx <= 1; dx++) mayor.serverLevel().setChunkForced((mayor.getBlockX() >> 4) + dx, mayor.getBlockZ() >> 4, false);
            runConsole(console, "emc diplo peace Русь_Тестова Вовча_Зграя");
        });
    }

    /** Recruits knocked out instead of dying: downed, finished off, revived by Shift + right click, bled out. */
    private static void knockout(Probe mayor, Probe chief) {
        Object[] r = new Object[4];
        int ground = 250;
        STEPS.add(() -> {
            for (int dx = -1; dx <= 1; dx++) for (int dz = 0; dz <= 1; dz++) mayor.serverLevel().setChunkForced((mayor.getBlockX() >> 4) + dx, (mayor.getBlockZ() >> 4) + dz, true);
            wait = 40;
        });
        STEPS.add(() -> {
            var level = mayor.serverLevel();
            for (int dz = 2; dz <= 6; dz++) level.setBlockAndUpdate(new net.minecraft.core.BlockPos(mayor.getBlockX(), ground - 1, mayor.getBlockZ() + dz),
                    net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            chance(1.0);
            for (int i = 0; i < 4; i++) {
                var unit = (net.minecraft.world.entity.Mob) spawn("recruits:recruit", mayor);
                unit.moveTo(mayor.getBlockX() + 0.5, ground, mayor.getBlockZ() + 2.5 + i, 0, 0);
                check(hire(unit, mayor), "knockout recruit " + i + " hired: " + mayor.last());
                if (i == 0) {
                    check(invoke(unit, "getGroup") != null, "a hired recruit joins a group, so the command screen reaches it");
                    // a recruit from before this fix has no group: opening the command screen moves it in, not crashes
                    invoke(unit, "setGroupUUID", (Object) null);
                    var picked = (List<?>) call("ua.townyrecruits.tactics.TacticalPlanner", "select", mayor, List.of(UUID.randomUUID()));
                    check(picked != null && invoke(unit, "getGroup") != null, "the command screen adopts a groupless recruit without an error");
                }
                r[i] = unit;
            }
            var first = (net.minecraft.world.entity.LivingEntity) r[0];
            mayor.heard.clear();
            first.hurt(level.damageSources().generic(), 1000F);
            check(first.isAlive() && first.getPersistentData().contains("TRDowned"), "a lethal hit knocks the recruit out: hp=" + first.getHealth());
            check(first.getPose() == net.minecraft.world.entity.Pose.SLEEPING && first.getBbWidth() > 0.5F, "the downed recruit lies with a hittable box: " + first.getBbWidth());
            // (the owner's "fell" message goes to online players only; fake players are not in the level's list)
            first.invulnerableTime = 0; // the next blow, not the same tick's i-frames
            first.hurt(level.damageSources().generic(), 1000F);
            check(first.isAlive(), "the next blow of the same fight does not finish it");
            first.getPersistentData().remove("TRDownedSafe"); // the seconds of grace are over
            first.invulnerableTime = 0;
            first.hurt(level.damageSources().generic(), 1000F);
            check(!first.isAlive(), "a downed recruit can be finished off");
            var second = (net.minecraft.world.entity.LivingEntity) r[1];
            second.hurt(level.damageSources().generic(), 1000F);
            check(second.getPersistentData().contains("TRDowned"), "the second recruit is down");
            chief.heard.clear();
            interact(chief, second);
            check(chief.heardText("не ваш"), "a stranger cannot revive it: " + chief.last());
            mayor.setShiftKeyDown(true);
            var third = (net.minecraft.world.entity.LivingEntity) r[2];
            third.hurt(level.damageSources().generic(), 1000F);
            third.getPersistentData().putInt("TRDowned", 3);
            chance(0.0);
            var fourth = (net.minecraft.world.entity.LivingEntity) r[3];
            fourth.hurt(level.damageSources().generic(), 1000F);
            check(!fourth.isAlive(), "with chance 0 a lethal hit kills");
            interact(mayor, second);
            wait = 4;
        });
        for (int i = 0; i < 16; i++) STEPS.add(() -> {
            // keep holding while it is down (a standing recruit's own right click opens its menu)
            if (((net.minecraft.world.entity.Entity) r[1]).getPersistentData().contains("TRDowned"))
                interact(mayor, (net.minecraft.world.entity.Entity) r[1]);
            wait = 4;
        });
        STEPS.add(() -> {
            var second = (net.minecraft.world.entity.LivingEntity) r[1];
            check(second.isAlive() && !second.getPersistentData().contains("TRDowned"), "holding Shift + right click revives the recruit");
            check(second.getPose() == net.minecraft.world.entity.Pose.STANDING && second.getHealth() >= second.getMaxHealth() * 0.29F,
                    "the revived recruit stands with some health: " + second.getHealth());
            check(mayor.heardText("підняли"), "the rescuer hears it: " + mayor.last());
            var third = (net.minecraft.world.entity.LivingEntity) r[2];
            check(!third.isAlive(), "an unrevived recruit bleeds out: hp=" + third.getHealth() + " tag=" + third.getPersistentData().getInt("TRDowned")
                    + " removed=" + third.getRemovalReason() + " ticks=" + third.tickCount);
            mayor.setShiftKeyDown(false);
            chance(0.6);
            ((net.minecraft.world.entity.Entity) r[1]).discard();
            for (int dz = 2; dz <= 6; dz++) mayor.serverLevel().setBlockAndUpdate(new net.minecraft.core.BlockPos(mayor.getBlockX(), ground - 1, mayor.getBlockZ() + dz),
                    net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            for (int dx = -1; dx <= 1; dx++) for (int dz = 0; dz <= 1; dz++) mayor.serverLevel().setChunkForced((mayor.getBlockX() >> 4) + dx, (mayor.getBlockZ() >> 4) + dz, false);
        });
    }

    /** Riding animals of the three animal mods under recruits, and the lance charge of players and recruits. */
    private static void cavalry(Probe mayor, Probe chief, Console console) {
        String[] herd = {"minecraft:horse", "minecraft:donkey", "minecraft:mule", "dragnlivestock:o_horse",
                "dragnlivestock:o_donkey", "dragnlivestock:o_mule", "dragnlivestock:o_camel", "dragnlivestock:unicorn", "dragnlivestock:caribou"};
        int ground = 250, lane = 4;
        var animals = new net.minecraft.world.entity.animal.horse.AbstractHorse[herd.length];
        var riders = new net.minecraft.world.entity.Mob[herd.length];
        double[] from = new double[herd.length];
        Vec3[] home = new Vec3[1];
        STEPS.add(() -> {
            for (int x = -2; x <= 5; x++) for (int z = -1; z <= 4; z++)
                mayor.serverLevel().setChunkForced((mayor.getBlockX() >> 4) + x, (mayor.getBlockZ() >> 4) + z, true);
            wait = 40;
        });
        for (int i = 0; i < 40; i++) STEPS.add(() -> { // the land around may still have to be made
            var level = mayor.serverLevel();
            boolean ready = true;
            for (int x = 0; x <= 60; x += 16) for (int z = 0; z <= 48; z += 16) ready &= level.isPositionEntityTicking(mayor.blockPosition().offset(x, 0, z));
            wait = ready ? 0 : 20;
        });
        STEPS.add(() -> {
            var level = mayor.serverLevel();
            for (int x = -4; x <= 60; x++) for (int z = -2; z <= herd.length * lane; z++)
                level.setBlock(new BlockPos(mayor.getBlockX() + x, ground - 1, mayor.getBlockZ() + z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
            runConsole(console, "emc stats add 50 50 Тестова_Русь");
            runConsole(console, "emc stats add 50 50 Розбійники_Вовки");
            for (int i = 0; i < herd.length; i++) {
                // the livestock mod puts its own animal in place of a vanilla one, and three times in ten nothing at all
                for (int attempt = 0; attempt < 30 && animals[i] == null; attempt++) {
                    var beast = net.minecraft.world.entity.EntityType.byString(herd[i]).orElseThrow().create(level);
                    beast.moveTo(mayor.getBlockX() + 3.5, ground, mayor.getBlockZ() + i * lane + 0.5, -90, 0);
                    level.addFreshEntity(beast);
                    animals[i] = level.getEntitiesOfClass(net.minecraft.world.entity.animal.horse.AbstractHorse.class, beast.getBoundingBox().inflate(0.5)).stream().findFirst().orElse(null);
                }
                check(animals[i] != null, "an animal in lane " + i + ": " + herd[i]);
                animals[i].setTamed(true);
                animals[i].setAge(0);
                riders[i] = (net.minecraft.world.entity.Mob) spawn("recruits:recruit", mayor);
                riders[i].moveTo(mayor.getBlockX() + 0.5, ground, mayor.getBlockZ() + i * lane + 0.5, -90, 0);
                check(hire(riders[i], mayor), "rider " + i + " hired: " + mayor.last());
            }
            wait = 5;
        });
        STEPS.add(() -> {
            // the player looks at the first horse; the squad takes the others around it
            home[0] = mayor.position();
            mayor.setPos(home[0].x, ground, home[0].z);
            check(Boolean.TRUE.equals(call("ua.townyrecruits.Cavalry", "order", mayor, animals[4].getUUID(), invoke(riders[0], "getGroup"))), "the mount order is about a horse");
            wait = 100;
        });
        STEPS.add(() -> {
            for (int i = 0; i < herd.length; i++) if (!riders[i].isPassenger()) {
                invoke(riders[i], "setShouldMount", false);
                LOG.info("not mounted by the order: {} {}", herd[i], riders[i].position());
            }
            int mounted = 0;
            for (var r : riders) if (r.isPassenger()) mounted++;
            check(mounted >= herd.length - 1, "the squad mounts the horses around, not one horse: " + mounted + " " + mayor.last());
            for (int i = 0; i < herd.length; i++) { // whoever sits where: now everybody on the animal of the lane
                riders[i].stopRiding();
            }
            for (int i = 0; i < herd.length; i++) {
                animals[i].ejectPassengers();
                animals[i].moveTo(mayor.getBlockX() + 3.5, ground, mayor.getBlockZ() + i * lane + 0.5, -90, 0);
                check(riders[i].startRiding(animals[i], true), "a recruit sits on " + herd[i]);
                invoke(riders[i], "setFollowState", 0);
            }
            wait = 20;
        });
        STEPS.add(() -> {
            for (int i = 0; i < herd.length; i++) {
                check(animals[i].getControllingPassenger() == riders[i], herd[i] + " obeys the recruit without a saddle");
                from[i] = animals[i].getX();
                call("ua.townyrecruits.tactics.TacticalActor", "navigate", riders[i], new Vec3(mayor.getBlockX() + 40.5, ground, mayor.getBlockZ() + i * lane + 0.5), 1.15);
            }
        });
        double[] pace = new double[herd.length];
        int[] clock = new int[1];
        STEPS.add(() -> wait = 10);
        STEPS.add(() -> {
            for (int i = 0; i < herd.length; i++) pace[i] = animals[i].getX();
            clock[0] = server.getTickCount();
            wait = 8;
        });
        STEPS.add(() -> {
            for (int i = 0; i < herd.length; i++) pace[i] = (animals[i].getX() - pace[i]) * 20 / (server.getTickCount() - clock[0]);
            wait = 50;
        });
        STEPS.add(() -> {
            StringBuilder speeds = new StringBuilder();
            for (int i = 0; i < herd.length; i++) speeds.append(herd[i]).append(String.format(java.util.Locale.ROOT, " %.1f m/s, went %.1f (attribute %.3f); ", pace[i], animals[i].getX() - from[i],
                    animals[i].getAttributeBaseValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)));
            LOG.info("cavalry speeds: {}", speeds);
            for (int i = 0; i < herd.length; i++) check(pace[i] > 7 && pace[i] < 16, "cavalry outruns infantry on " + herd[i] + ": " + pace[i] + " m/s");
            for (int i = 0; i < herd.length; i++) check(animals[i].getX() - from[i] > 10, "and stays where it was sent on " + herd[i] + ": " + (animals[i].getX() - from[i]) + " blocks");
            int goals = animals[3].goalSelector.getAvailableGoals().size();
            riders[3].stopRiding();
            check(animals[3].goalSelector.getAvailableGoals().size() > goals, "the horse returns to its herd when the recruit gets off");
            for (var r : riders) r.discard();
            for (var a : animals) a.discard();
        });

        // the lance: a player gallops at a dummy
        var hero = new net.minecraft.world.entity.LivingEntity[3];
        float[] life = new float[2];
        StringBuilder trace = new StringBuilder();
        STEPS.add(() -> {
            for (var r : riders) if (r != null) r.discard(); // when the step above failed
            for (var a : animals) if (a != null) a.discard();
            runConsole(console, "emc diplo war Русь_Тестова Вовча_Зграя");
            var horse = (net.minecraft.world.entity.animal.horse.AbstractHorse) spawn("dragnlivestock:o_horse", mayor);
            horse.setTamed(true);
            horse.moveTo(mayor.getBlockX() + 3.5, ground, mayor.getBlockZ() + 0.5, -90, 0);
            horse.setNoAi(true);
            var foe = (net.minecraft.world.entity.Mob) spawn("recruits:recruit", mayor);
            check(hire(foe, chief), "the bandits hire a dummy: " + chief.last());
            if (Stats.view(Countries.of(chief.getUUID()).orElseThrow().id()).bandit()) { // with ITEST_ONLY nobody has a lair
                int look = foe.getPersistentData().getInt("TRSkin");
                check(look >= 816 && look < 896, "a cutthroat looks like one: skin " + look);
                try {
                    for (String line : List.of("HIRE", "IDLE", "CHARGE", "DEATH", "FOLLOW")) {
                        String said = ((net.minecraft.sounds.SoundEvent) call("ua.townyrecruits.Voices", "sound", foe, Class.forName("ua.townyrecruits.Voices").getField(line).get(null))).getLocation().getPath();
                        check(said.equals("voice.bandit." + line.toLowerCase(java.util.Locale.ROOT)), "and speaks like one: " + said);
                    }
                } catch (ReflectiveOperationException ex) {
                    throw new AssertionError("voices: " + ex);
                }
            }
            float pitch = (float) call("ua.townyrecruits.Voices", "pitch", foe);
            for (int i = 0; i < 20; i++) check(Math.abs((float) call("ua.townyrecruits.Voices", "pitch", foe) - pitch) < 0.05F && pitch > 0.7F && pitch < 1.3F, "one recruit has one voice: " + pitch);
            foe.setNoAi(true);
            foe.moveTo(mayor.getBlockX() + 23.5, ground, mayor.getBlockZ() + 0.5, 90, 0);
            foe.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
            foe.setHealth(200);
            for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) foe.setItemSlot(slot, ItemStack.EMPTY);
            hero[0] = horse;
            hero[1] = foe;
            life[0] = foe.getHealth();
            wait = 80; // the army register
        });
        STEPS.add(() -> {
            ItemStack lance = new ItemStack(item("magistuarmory:iron_chivalrylance"));
            mayor.getInventory().clearContent();
            mayor.getInventory().selected = 0;
            mayor.getInventory().setItem(0, lance);
            mayor.getAttributes().addTransientAttributeModifiers(com.google.common.collect.ImmutableListMultimap.of(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE,
                    new net.minecraft.world.entity.ai.attributes.AttributeModifier(net.minecraft.resources.ResourceLocation.parse("itest:lance"), 6.3, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE)));
            hero[2] = mayor;
            mount(mayor, hero[0]); // a fake player refuses startRiding
            check(mayor.getRootVehicle() == hero[0], "the player mounts");
            wait = 0;
        });
        for (int i = 0; i < 60; i++) STEPS.add(() -> {
            wait = 0;
            if (hero[1].getHealth() < life[0]) return; // hit: rein in
            hero[0].setPos(hero[0].getX() + 0.43, hero[0].getY(), hero[0].getZ());
            mayor.setPos(hero[0].getX(), hero[0].getY() + 1.2, hero[0].getZ());
            mayor.setYRot(-90);
            mayor.setYHeadRot(-90);
            mayor.setXRot(10);
            Object struck = call("ua.townyrecruits.Lances", "tick", mayor); // a fake player has no ticks of its own
            trace.append(String.format(java.util.Locale.ROOT, " %.1f%s%s", hero[1].getX() - mayor.getX(), Boolean.TRUE.equals(invoke(mayor.getMainHandItem().getItem(), "isRaised", mayor)) ? "^" : "", struck == null ? "" : "!"));
        });
        STEPS.add(() -> {
            float dealt = life[0] - hero[1].getHealth();
            LOG.info("player's ride:{}", trace);
            LOG.info("player's charge: {} damage of an attribute of {} against armour {}", dealt, mayor.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE), hero[1].getArmorValue());
            check(dealt > 10 && dealt < 25, "a gallop with an iron lance hits hard: " + dealt);
            check(Math.hypot(hero[1].getDeltaMovement().x, hero[1].getDeltaMovement().z) > 0.2, "and throws the enemy back: " + hero[1].getDeltaMovement());
            check(mayor.getMainHandItem().getDamageValue() > 0, "the lance wears out: " + mayor.getMainHandItem().getDamageValue());
            check(Boolean.TRUE.equals(invoke(mayor.getMainHandItem().getItem(), "isRaised", mayor)), "after the blow the lance goes up");
            // standing still in front of the enemy does nothing by itself
            life[0] = hero[1].getHealth();
            hero[0].setPos(hero[1].getX() - 3, hero[0].getY(), hero[0].getZ());
            wait = 0;
        });
        for (int i = 0; i < 50; i++) {
            boolean settling = i < 8; // the jump of the test itself still counts as motion for a few ticks
            STEPS.add(() -> {
                wait = 0;
                mayor.setPos(hero[0].getX(), hero[0].getY() + 1.2, hero[0].getZ());
                mayor.getCooldowns().tick();
                call("ua.townyrecruits.Lances", "tick", mayor);
                if (settling) life[0] = hero[1].getHealth();
            });
        }
        STEPS.add(() -> {
            check(hero[1].getHealth() >= life[0] - 0.01, "a standing horse makes no charge: " + life[0] + " -> " + hero[1].getHealth() + " by " + (hero[1].getLastDamageSource() == null ? null
                    : hero[1].getLastDamageSource().getMsgId() + " of " + hero[1].getLastDamageSource().getEntity()) + " at " + hero[1].position() + " rider " + mayor.position());
            check(Boolean.FALSE.equals(invoke(mayor.getMainHandItem().getItem(), "isRaised", mayor)), "after the pause the lance comes down by itself");
            mayor.stopRiding();
            mayor.setPos(home[0].x, home[0].y, home[0].z);
            mayor.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE).removeModifier(net.minecraft.resources.ResourceLocation.parse("itest:lance"));
            mayor.getInventory().clearContent();
            hero[0].discard();
            // a recruit does it alone
            var horse = (net.minecraft.world.entity.animal.horse.AbstractHorse) spawn("dragnlivestock:o_horse", mayor);
            horse.setTamed(true);
            horse.moveTo(mayor.getBlockX() + 3.5, ground, mayor.getBlockZ() + 20.5, -90, 0);
            var lancer = (net.minecraft.world.entity.Mob) spawn("recruits:recruit", mayor);
            lancer.moveTo(mayor.getBlockX() + 3.5, ground, mayor.getBlockZ() + 20.5, -90, 0);
            check(hire(lancer, mayor), "a lancer is hired: " + mayor.last());
            lancer.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(item("magistuarmory:steel_chivalrylance")));
            check(lancer.startRiding(horse, true), "the lancer mounts");
            hero[0] = lancer;
            hero[1].moveTo(mayor.getBlockX() + 27.5, ground, mayor.getBlockZ() + 20.5, 90, 0);
            hero[1].setHealth(200);
            wait = 80;
        });
        int[] blows = new int[3];
        StringBuilder ride = new StringBuilder();
        STEPS.add(() -> {
            var lancer = (net.minecraft.world.entity.Mob) hero[0];
            invoke(lancer, "setFollowState", 0);
            lancer.setTarget(hero[1]);
            check(lancer.getTarget() == hero[1], "the lancer has a target");
            life[0] = hero[1].getHealth();
            wait = 0;
        });
        for (int i = 0; i < 500; i++) STEPS.add(() -> {
            wait = 0;
            if (++blows[2] % 8 == 0) ride.append(String.format(java.util.Locale.ROOT, " %.0f:%.0f/%.0f", hero[0].getX() - hero[1].getX(), hero[0].getZ() - hero[1].getZ(), hero[0].getY() - ground));
            if (hero[1].getY() < ground - 1 || !hero[1].isAlive()) return;
            if (hero[1].getHealth() < life[0]) {
                blows[0]++;
                blows[1] = Math.max(blows[1], Math.round(life[0] - hero[1].getHealth()));
                LOG.info("lancer's blow: {} at distance {}", life[0] - hero[1].getHealth(), hero[0].distanceTo(hero[1]));
            }
            life[0] = hero[1].getHealth();
            ((net.minecraft.world.entity.Mob) hero[0]).setTarget(hero[1]);
        });
        STEPS.add(() -> {
            LOG.info("the lancer's ride around the enemy:{}", ride);
            check(blows[0] >= 2 && blows[1] >= 10, "the lancer charges again and again: " + blows[0] + " blows, the best " + blows[1]);
            check(hero[0].getVehicle() != null, "and stays in the saddle");
            // the same rider with a sword
            hero[0].setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
            hero[1].setHealth(200);
            ((net.minecraft.world.entity.Mob) hero[0]).setTarget(hero[1]);
            wait = 200;
        });
        STEPS.add(() -> {
            check(hero[0].getVehicle() != null && hero[1].getHealth() < 190, "a mounted recruit wounds with a sword too: " + hero[1].getHealth() + " of 200");
            if (hero[0].getVehicle() != null) hero[0].getVehicle().discard();
            hero[0].discard();
            hero[1].discard();
            var level = mayor.serverLevel();
            for (int x = -4; x <= 60; x++) for (int z = -2; z <= herd.length * lane; z++)
                level.setBlock(new BlockPos(mayor.getBlockX() + x, ground - 1, mayor.getBlockZ() + z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            for (int x = -2; x <= 5; x++) for (int z = -1; z <= 4; z++)
                mayor.serverLevel().setChunkForced((mayor.getBlockX() >> 4) + x, (mayor.getBlockZ() >> 4) + z, false);
        });
    }

    /** Create Aeronautics: a contraption put together on the ground, or landing softly, leaves the ground alone. */
    private static void physics(Probe tramp, Console console) {
        int ground = 200;
        int[] drop = {0, 0, 1, 3, 40}; // the blocks of air under the hull
        String[] hull = {"minecraft:oak_planks", "minecraft:iron_block", "minecraft:oak_planks", "minecraft:oak_planks", "minecraft:iron_block"};
        BlockPos corner = tramp.blockPosition().atY(ground);
        STEPS.add(() -> {
            for (int x = -1; x <= 10; x++) for (int z = -1; z <= 2; z++)
                tramp.serverLevel().setChunkForced((corner.getX() >> 4) + x, (corner.getZ() >> 4) + z, true);
            wait = 40;
        });
        for (int i = 0; i < 40; i++) STEPS.add(() -> {
            boolean ready = true;
            for (int x = -8; x <= 140; x += 16) for (int z = -8; z <= 8; z += 16) ready &= tramp.serverLevel().isPositionEntityTicking(corner.offset(x, 0, z));
            wait = ready ? 0 : 20;
        });
        STEPS.add(() -> {
            var level = tramp.serverLevel();
            for (int i = 0; i < drop.length; i++) {
                BlockPos at = corner.offset(i * 32, 0, 0);
                for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) for (int y = -4; y < 0; y++)
                    level.setBlock(at.offset(x, y, z), (y == -4 ? net.minecraft.world.level.block.Blocks.STONE : y == -1 ? net.minecraft.world.level.block.Blocks.GRASS_BLOCK
                            : net.minecraft.world.level.block.Blocks.DIRT).defaultBlockState(), 2);
                var block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse(hull[i])).defaultBlockState();
                // a deck on four legs with a solid load: all the weight stands on four blocks
                for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) for (int y = 0; y < 5; y++)
                    if (y > 0 || Math.abs(x) == 3 && Math.abs(z) == 3) level.setBlock(at.offset(x, y + drop[i], z), block, 2);
                BlockPos a = at.offset(-3, drop[i], -3), b = at.offset(3, drop[i] + 4, 3);
                runConsole(console, "sable assemble area " + a.getX() + " " + a.getY() + " " + a.getZ() + " " + b.getX() + " " + b.getY() + " " + b.getZ());
            }
            wait = 100;
        });
        STEPS.add(() -> {
            var level = tramp.serverLevel();
            int[] broken = new int[drop.length];
            for (int i = 0; i < drop.length; i++) for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) for (int y = -4; y < 0; y++)
                if (level.getBlockState(corner.offset(i * 32 + x, y, z)).isAir()) broken[i]++;
            LOG.info("contraptions: drops {} broke {} blocks of ground", java.util.Arrays.toString(drop), java.util.Arrays.toString(broken));
            check(console.heardText("ssembl") || console.heard.stream().anyMatch(h -> h.contains("sub")), "contraptions are assembled: " + console.heard.get(console.heard.size() - 1));
            runConsole(console, "sable remove @e");
            for (int i = 0; i < 4; i++) check(broken[i] == 0, "a contraption put down from " + drop[i] + " blocks spares the ground: " + broken[i]);
            check(broken[4] < 200, "a crash from " + drop[4] + " blocks leaves a dent and no pit: " + broken[4]);
            for (int x = -1; x <= 10; x++) for (int z = -1; z <= 2; z++)
                tramp.serverLevel().setChunkForced((corner.getX() >> 4) + x, (corner.getZ() >> 4) + z, false);
        });
    }

    /** Right click on an entity as the network handler does it: the NeoForge event first, then the vanilla interaction. */
    // ---- signatures and treaty papers (empirecraft_diplomacy) ----

    /** A wavy line across the canvas: enough ink, wide and tall enough. */
    private static byte[] scribble() {
        byte[] ink = Ink.blank();
        int px = 10, py = 24;
        for (int x = 11; x < 150; x++) {
            int y = 24 + (int) Math.round(10 * Math.sin(x / 7.0));
            Ink.line(ink, px, py, x, y);
            px = x;
            py = y;
        }
        return ink;
    }

    /** The command screen's own packet: one message per group the screen lists, as the client sends it. */
    private static void orders(Probe mayor) {
        Object[] r = new Object[3];
        int ground = 250;
        STEPS.add(() -> {
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 2; dz++)
                mayor.serverLevel().setChunkForced((mayor.getBlockX() >> 4) + dx, (mayor.getBlockZ() >> 4) + dz, true);
            wait = 40;
        });
        STEPS.add(() -> {
            var level = mayor.serverLevel();
            for (int dx = -6; dx <= 8; dx++) for (int dz = 3; dz <= 15; dz++)
                level.setBlockAndUpdate(new net.minecraft.core.BlockPos(mayor.getBlockX() + dx, ground - 1, mayor.getBlockZ() + dz),
                        net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            chance(1.0);
            for (int i = 0; i < r.length; i++) {
                var unit = (net.minecraft.world.entity.Mob) spawn("recruits:recruit", mayor);
                unit.moveTo(mayor.getBlockX() + 0.5 + i, ground, mayor.getBlockZ() + 8.5, 0, 0);
                check(hire(unit, mayor), "ordered recruit " + i + " hired: " + mayor.last());
                r[i] = unit;
            }
            wait = 5;
        });
        STEPS.add(() -> {
            for (int state : new int[] {1, 3, 2, 1}) {
                order(mayor, state);
                for (Object unit : r) check((int) invoke(unit, "getFollowState") == state, "order " + state + " reaches the recruit: follow="
                        + invoke(unit, "getFollowState") + " listen=" + invoke(unit, "getListen") + " alive=" + invoke(unit, "isAlive"));
            }
            wait = 100;
        });
        STEPS.add(() -> {
            for (Object unit : r) {
                var data = ((net.minecraft.world.entity.Entity) unit).getPersistentData();
                double height = data.getDouble("TRStature");
                check(data.contains("TRSkin") && (height == 1.0 || height >= 0.6 && height <= 0.7 || height >= 1.25 && height <= 1.35),
                        "a recruit has a skin and a height: " + data.getInt("TRSkin") + " " + height);
                check(data.getInt("TRSkin") >= 256 && data.getInt("TRSkin") < 296 || data.getInt("TRSkin") >= 616 && data.getInt("TRSkin") < 656, "a recruit of a Rus country looks like one: skin " + data.getInt("TRSkin"));
                float scale = ((net.minecraft.world.entity.LivingEntity) unit).getScale();
                check(Math.abs(scale - height * 0.9375) < 1e-3, "drawn at the player's scale: " + scale + " for " + height);
            }
            looks(mayor);
            // the order stays: nothing of ours resets it a few seconds later
            for (Object unit : r) check(!(boolean) invoke(unit, "isAlive") || (int) invoke(unit, "getFollowState") == 1,
                    "the follow order holds: follow=" + invoke(unit, "getFollowState") + " listen=" + invoke(unit, "getListen"));
            for (Object unit : r) ((net.minecraft.world.entity.Entity) unit).discard();
        });
    }

    private static final String MUSKET = "thirtyyearswar:baroque_matchlock_musket";

    private static boolean has(String item) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(net.minecraft.resources.ResourceLocation.parse(item));
    }

    private static net.minecraft.world.SimpleContainer pack(Object recruit) {
        return (net.minecraft.world.SimpleContainer) invoke(recruit, "getInventory");
    }

    private static void loaded(ItemStack gun) {
        try {
            Class<?> load = Class.forName("me.mss1r.siegeworks.gameplay.firearm.FirearmLoad"), charge = Class.forName(load.getName() + "$Charge");
            Object ready = java.util.Arrays.stream(charge.getEnumConstants()).filter(c -> c.toString().equals("READY")).findFirst().orElseThrow();
            call("me.mss1r.siegeworks.gameplay.firearm.FirearmStack", "save", gun, load.getConstructor(charge, int.class, boolean.class).newInstance(ready, 0, false));
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError("the gun's load: " + ex);
        }
    }

    /** Any recruit with any ranged weapon: shoots at a place, stands its ground, follows, keeps its look when dead or promoted. */
    private static void shooters(Probe mayor, Probe chief, Console console) {
        Object[] r = new Object[5]; // archer, gunner without powder, foe, follower, hand cannon at a place
        double[] from = new double[2];
        net.minecraft.world.phys.Vec3[] home = new net.minecraft.world.phys.Vec3[1];
        int ground = 250;
        STEPS.add(() -> {
            var level = mayor.serverLevel();
            home[0] = mayor.position();
            for (int dx = -6; dx <= 8; dx++) for (int dz = 3; dz <= 30; dz++)
                level.setBlockAndUpdate(new net.minecraft.core.BlockPos(mayor.getBlockX() + dx, ground - 1, mayor.getBlockZ() + dz),
                        net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            runConsole(console, "emc stats add 9 9 Тестова_Русь");
            runConsole(console, "emc stats add 9 9 Розбійники_Вовки");
            runConsole(console, "emc diplo war Русь_Тестова Вовча_Зграя");
            for (int i = 0; i < r.length; i++) {
                var unit = (net.minecraft.world.entity.Mob) spawn("recruits:recruit", mayor);
                unit.moveTo(mayor.getBlockX() + 0.5 + (i == 2 ? 1 : i), ground, mayor.getBlockZ() + (i == 2 ? 24.5 : 8.5), 0, 0);
                check(hire(unit, i == 2 ? chief : mayor), "shooters: recruit " + i + " hired: " + mayor.last() + " " + chief.last());
                r[i] = unit;
            }
            for (String id : new String[] {"minecraft:bow", "minecraft:crossbow", "thirtyyearswar:baroque_wheellock_pistol", "siegeworks:hand_cannon"}) if (has(id))
                check((boolean) invoke(r[0], "canHoldItem", new ItemStack(item(id))), "an ordinary recruit takes " + id);
            var main = net.minecraft.world.entity.EquipmentSlot.MAINHAND;
            var archer = (net.minecraft.world.entity.Mob) r[0];
            archer.setItemSlot(main, new ItemStack(net.minecraft.world.item.Items.BOW));
            pack(archer).setItem(10, new ItemStack(net.minecraft.world.item.Items.ARROW, 16));
            ((net.minecraft.world.entity.Mob) r[1]).setItemSlot(main, new ItemStack(item("siegeworks:hand_cannon")));
            var gunner = (net.minecraft.world.entity.Mob) r[4];
            ItemStack gun = new ItemStack(item("siegeworks:hand_cannon"));
            loaded(gun); // the first shot at once, then a whole reload within the test's time
            gunner.setItemSlot(main, gun);
            int caliber = (int) call("me.mss1r.siegeworks.gameplay.firearm.FirearmActions", "caliber", gun.getItem());
            pack(gunner).setItem(10, new ItemStack(item("siegeworks:black_powder"), 3));
            pack(gunner).setItem(11, (ItemStack) call("me.mss1r.siegeworks.item.RoundShotItem", "withCaliber", new ItemStack(item("siegeworks:cannon_ball"), 3), caliber));
            ((net.minecraft.world.entity.Mob) r[2]).setNoAi(true);
            ((net.minecraft.world.entity.Mob) r[2]).getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
            ((net.minecraft.world.entity.Mob) r[2]).setHealth(1000); // it stands beside the place the others shoot at
            // held to a front, then told to follow from its own screen
            ((net.minecraft.world.entity.Entity) r[3]).getPersistentData().putBoolean("TRGuard", true);
            mayor.moveTo(home[0].x, ground, home[0].z + 26, 0, 0);
            mayor.serverLevel().players().add(mayor); // fake players are in no list; the recruit looks its owner up there
            invoke(r[3], "setHoldPos", ((net.minecraft.world.entity.Entity) r[3]).position());
            call("com.talhanation.recruits.CommandEvents", "onMovementCommandGUI", r[3], 1);
            check(!((net.minecraft.world.entity.Entity) r[3]).getPersistentData().getBoolean("TRGuard"), "«follow me» ends the front it held");
            from[0] = ((net.minecraft.world.entity.Entity) r[3]).distanceTo(mayor);
            var place = new net.minecraft.world.phys.Vec3(home[0].x + 5, ground, home[0].z + 28);
            for (int i : new int[] {0, 4}) call("ua.townyrecruits.tactics.FirePoint", "set", r[i], place);
            check((int) invoke(r[0], "getFollowState") == 2, "ordered to shoot at a place, it stands");
            wait = 60;
        });
        STEPS.add(() -> {
            var gunner = (net.minecraft.world.entity.Mob) r[1];
            from[1] = gunner.getZ();
            gunner.setTarget((net.minecraft.world.entity.LivingEntity) r[2]);
            check(gunner.getTarget() == r[2], "the gunner sees the foe 16 blocks away");
            wait = 200;
        });
        STEPS.add(() -> {
            mayor.serverLevel().players().remove(mayor);
            var follower = (net.minecraft.world.entity.LivingEntity) r[3];
            check(follower.distanceTo(mayor) < from[0] - 6, "it follows: " + from[0] + " -> " + follower.distanceTo(mayor));
            mayor.moveTo(home[0].x, home[0].y, home[0].z, 0, 0);
            check(pack(r[0]).getItem(10).getCount() < 16, "the archer shoots at the place: " + pack(r[0]).getItem(10));
            var shot = ((net.minecraft.world.entity.LivingEntity) r[4]).getMainHandItem().get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
            check(shot != null && shot.copyTag().contains("FirearmShotAt"), "the hand cannon shoots at the place: " + shot);
            check(pack(r[4]).getItem(11).getCount() < 3, "and loads the next ball: " + pack(r[4]).getItem(11));
            var gunner = (net.minecraft.world.entity.LivingEntity) r[1];
            check(Math.abs(gunner.getZ() - from[1]) < 1.0, "a gunner without powder stands, it does not run in with fists: " + from[1] + " -> " + gunner.getZ());
            // an enemy right in front: the sword from the backpack, then the gun again
            pack(gunner).setItem(12, new ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
            pack(gunner).setItem(10, new ItemStack(item("siegeworks:black_powder"), 1));
            pack(gunner).setItem(11, pack(r[4]).getItem(11).copyWithCount(1));
            var foe = (net.minecraft.world.entity.Mob) r[2];
            foe.moveTo(gunner.getX(), ground, gunner.getZ() + 1.5, 0, 0);
            ((net.minecraft.world.entity.Mob) gunner).setTarget(foe);
            for (int i = 0; i < 1; i++) call("ua.townyrecruits.tactics.Arms", "tick", gunner);
            check(gunner.getMainHandItem().is(net.minecraft.world.item.Items.IRON_SWORD), "an enemy up close: the sword is drawn, hand " + gunner.getMainHandItem());
            ((net.minecraft.world.entity.Mob) gunner).setTarget(null);
            call("ua.townyrecruits.tactics.Arms", "tick", gunner);
            check(gunner.getMainHandItem().is(item("siegeworks:hand_cannon")), "nobody near: the gun is back in the hand, " + gunner.getMainHandItem());
            for (int i : new int[] {0, 4}) call("ua.townyrecruits.tactics.FirePoint", "clear", r[i]);
            // looks
            var archer = (net.minecraft.world.entity.Entity) r[0];
            archer.getPersistentData().putDouble("TRStature", 1.29);
            UUID body = (UUID) call("com.talhanation.recruits.compat.corpse.RecruitCorpseAppearance", "encode", archer, (byte) 1);
            check((int) call("ua.townyrecruits.Appearance", "packedSkin", body.getLeastSignificantBits()) == archer.getPersistentData().getInt("TRSkin"),
                    "the dead body keeps the skin");
            check((double) call("ua.townyrecruits.Appearance", "packedHeight", body.getLeastSignificantBits()) == 1.29, "the dead body keeps the height");
            Object look = call("com.talhanation.recruits.compat.corpse.RecruitCorpseAppearance", "decode", body);
            check(look != null && invoke(look, "poseType").equals((byte) 1) && invoke(look, "entityTypeHash").equals(
                    call("com.talhanation.recruits.compat.corpse.RecruitCorpseEntityTypeResolver", "getEntityTypeHash", archer)), "Villager Recruits still reads the rest: " + look);
            int skin = archer.getPersistentData().getInt("TRSkin");
            invoke(archer, "setXpLevel", 10);
            call("com.talhanation.recruits.RecruitEvents", "promoteRecruit", archer, 3, "Воєвода", mayor);
            var promoted = mayor.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, archer.getBoundingBox().inflate(3),
                    one -> one != archer && one.getName().getString().equals("Воєвода")).stream().findFirst().orElse(null);
            check(promoted != null && promoted.getPersistentData().getInt("TRSkin") == skin && promoted.getPersistentData().getDouble("TRStature") == 1.29,
                    "a promoted recruit keeps the face: " + promoted);
            if (promoted != null) promoted.discard();
            // voices
            check(call("ua.townyrecruits.Voices", "hurt", r[4]) != null && call("ua.townyrecruits.Voices", "hurt", r[4]) == null, "it does not cry out at every scratch");
            for (States.Option culture : States.Field.CULTURE.options)
                check((boolean) call("ua.townyrecruits.Appearance", "drawn", culture.id()), "there are recruits to look like for " + culture.id());
            invoke(r[4], "townyrecruits$setSkin", 500);
            java.util.Set<String> cries = new java.util.TreeSet<>();
            try {
                Object charge = Class.forName("ua.townyrecruits.Voices").getField("CHARGE").get(null);
                for (int i = 0; i < 60; i++) cries.add(((net.minecraft.sounds.SoundEvent) call("ua.townyrecruits.Voices", "sound", r[4], charge)).getLocation().getPath());
            } catch (ReflectiveOperationException ex) {
                throw new AssertionError("voices: " + ex);
            }
            check(cries.equals(java.util.Set.of("voice.charge", "voice.chinese.charge")), "a recruit cries out like its culture: " + cries);
            for (Object unit : r) ((net.minecraft.world.entity.Entity) unit).discard();
            for (int dx = -6; dx <= 8; dx++) for (int dz = 3; dz <= 30; dz++)
                mayor.serverLevel().setBlockAndUpdate(new net.minecraft.core.BlockPos(mayor.getBlockX() + dx, ground - 1, mayor.getBlockZ() + dz),
                        net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        });
    }

    /** Engines against a wall on the mayor's claimed land: only a side at war with him may break it. */
    private static void siege(Probe mayor, Probe chief, Probe tramp, Console console) {
        STEPS.add(() -> {
            var level = mayor.serverLevel();
            var foot = new net.minecraft.core.BlockPos(mayor.getBlockX(), 230, mayor.getBlockZ() + 4);
            var claims = ua.empirecraft.townyforge.TownyForge.store().townOf(mayor.getUUID()).claims;
            List<String> lent = new ArrayList<>(); // the wall's own chunks, given back at the end
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                String key = ua.empirecraft.townyforge.TownStore.claimKey("minecraft:overworld", (foot.getX() >> 4) + dx, (foot.getZ() >> 4) + dz);
                if (claims.add(key)) lent.add(key);
            }
            check(ua.empirecraft.townyforge.TownyForge.isClaimed(level, foot), "the wall stands on claimed land");
            check(ua.empirecraft.townyforge.TownyForge.atWarWith(chief, level, foot), "the shooters' war is still on");
            check(cannonade(level, foot, null, null) == 0, "nobody's gun leaves the wall whole");
            check(cannonade(level, foot, tramp.getUUID(), null) == 0, "a stateless gunner leaves it whole");
            check(cannonade(level, foot, mayor.getUUID(), null) == 0, "the town's own gun leaves it whole");
            check(server.getPlayerList().getPlayer(chief.getUUID()) == null, "the enemy is offline");
            int holes = cannonade(level, foot, chief.getUUID(), null);
            check(holes > 0, "the enemy's gun breaks the wall, his owner offline: " + holes);
            online(chief, true);
            holes = cannonade(level, foot, chief.getUUID(), null);
            check(holes > 0, "and online: " + holes);
            online(chief, false);
            var engineer = (net.minecraft.world.entity.Mob) spawn("recruits:siege_engineer", chief);
            check(hire(engineer, chief), "an engineer is hired: " + chief.last());
            holes = cannonade(level, foot, null, engineer);
            check(holes > 0, "the enemy's engineer at a gun of nobody breaks it too: " + holes);
            holes = ramming(level, foot, chief.getUUID());
            check(holes > 0, "the enemy's ram breaks it: " + holes);
            check(ramming(level, foot, tramp.getUUID()) == 0, "a stranger's ram does not");
            runConsole(console, "emc diplo peace Русь_Тестова Вовча_Зграя");
            check(cannonade(level, foot, chief.getUUID(), null) == 0 && ramming(level, foot, chief.getUUID()) == 0, "after the peace the wall holds");
            check(cannonade(level, foot, null, engineer) == 0, "against the engineer as well");
            engineer.discard();
            lent.forEach(claims::remove);
            check(cannonade(level, foot, tramp.getUUID(), null) > 0, "in the wilderness anybody breaks it");
            wall(level, foot, net.minecraft.world.level.block.Blocks.AIR);
        });
    }

    // ---- cannons of Create Big Cannons, dynamite, powder: claimed land breaks only in war ----

    /** The wall stands on the town's land at a chunk border; everything is shot, thrown and lit from the wilderness before it. */
    private static void blasts(Probe mayor, Probe chief, Probe tramp, boolean war) {
        STEPS.add(() -> {
            around(mayor, true);
            wait = 20;
        });
        for (int i = 0; i < 20; i++) STEPS.add(() -> wait = entitiesLoaded(mayor) ? 0 : 20);
        STEPS.add(() -> {
            var level = mayor.serverLevel();
            var foot = new net.minecraft.core.BlockPos(mayor.getBlockX(), 230, ((mayor.getBlockZ() >> 4) + 1) << 4);
            var claims = ua.empirecraft.townyforge.TownyForge.store().townOf(mayor.getUUID()).claims;
            List<String> own = List.copyOf(claims);
            claims.clear();
            for (int dx = -1; dx <= 1; dx++) claims.add(ua.empirecraft.townyforge.TownStore.claimKey("minecraft:overworld", (foot.getX() >> 4) + dx, foot.getZ() >> 4));
            check(ua.empirecraft.townyforge.TownyForge.isClaimed(level, foot) && !ua.empirecraft.townyforge.TownyForge.isClaimed(level, foot.north()), "the wall is claimed, the ground before it is not");
            check(server.getPlayerList().getPlayer(chief.getUUID()) == null, "the enemy is offline");
            check(ua.empirecraft.townyforge.TownyForge.atWarWith(chief, level, foot) == war, "war: " + war);
            String when = war ? " in war" : " in peace";
            List<String> wrong = new ArrayList<>();
            try {
                for (String shell : List.of("shot", "ap_shot", "he_shell", "ap_shell", "mortar_stone", "ap_autocannon", "shrapnel_shell", "bag_of_grapeshot", "fluid_shell")) {
                    if (net.minecraft.world.entity.EntityType.byString("createbigcannons:" + shell).isEmpty()) continue; // cut from the pack
                    for (UUID stranger : java.util.Arrays.asList(null, tramp.getUUID(), mayor.getUUID()))
                        check(shoot(level, foot, shell, stranger) == 0, shell + " of " + (stranger == null ? "nobody" : stranger.equals(mayor.getUUID()) ? "the town itself" : "a stateless") + " harms nothing" + when);
                    int holes = shoot(level, foot, shell, chief.getUUID());
                    LOG.info("{} of the enemy: {}{}", shell, holes, when);
                    if (war != holes > 0) wrong.add(shell + " " + holes);
                }
                check(wrong.isEmpty(), "every shell of the enemy breaks the wall only in war, wrong" + when + ": " + wrong);

                check(gun(level, foot, tramp, null) == 0, "a gun placed by a stateless one harms nothing" + when);
                int holes = gun(level, foot, chief, null);
                check(war == holes > 0, "a gun placed by the enemy: " + holes + when);
                holes = gun(level, foot, tramp, chief);
                check(war == holes > 0, "a gun of a stateless one, laid by the enemy: " + holes + when);
                check(gun(level, foot, chief, mayor) == 0, "the enemy's gun turned by the town itself harms nothing" + when);

                var before = foot.offset(0, 2, -1);
                var behind = foot.offset(0, 2, 5);
                for (String charge : List.of("tnt", "tnt_minecart", "powder_charge", "powder_keg")) {
                    check(charge(level, foot, charge, before, null) == 0, charge + " set off from the wilderness harms nothing" + when);
                    holes = charge(level, foot, charge, behind, null);
                    check(holes > 0, charge + " set off on the town's own land works: " + holes + when);
                }
                for (String charge : List.of("tnt", "powder_keg")) {
                    check(charge(level, foot, charge, before, tramp) == 0 && charge(level, foot, charge, behind, tramp) == 0, charge + " of a stateless one harms nothing" + when);
                    holes = charge(level, foot, charge, before, chief);
                    check(war == holes > 0, charge + " of the enemy: " + holes + when);
                    holes = charge(level, foot, charge, before, mayor);
                    check(holes > 0, charge + " of a resident on his own land: " + holes + when);
                }
                claims.clear();
                check(shoot(level, foot, "shot", null) > 0 && gun(level, foot, tramp, null) > 0 && charge(level, foot, "tnt", before, tramp) > 0, "in the wilderness everything breaks" + when);
            } finally {
                claims.clear();
                claims.addAll(own);
                wall(level, foot, net.minecraft.world.level.block.Blocks.AIR);
                around(mayor, false);
            }
        });
    }

    private static int gone(ServerLevel level, net.minecraft.core.BlockPos foot, String what, Runnable blast) {
        wall(level, foot, brick);
        int before = wall(level, foot, null);
        blast.run();
        int gone = before - wall(level, foot, null);
        int fires = 0;
        for (var pos : net.minecraft.core.BlockPos.betweenClosed(foot.offset(-12, -8, -12), foot.offset(12, 14, 14)))
            if (level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.FIRE)) {
                if (ua.empirecraft.townyforge.TownyForge.isClaimed(level, pos)) fires++;
                level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            }
        LOG.info("blast {}: {} blocks gone, {} fires on claimed land", what, gone, fires);
        level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new net.minecraft.world.phys.AABB(foot).inflate(24),
                e -> !(e instanceof net.minecraft.world.entity.player.Player)).forEach(net.minecraft.world.entity.Entity::discard);
        return gone + fires;
    }

    /** Lets everything that flies fly to its end within this very tick. */
    private static void fly(ServerLevel level, net.minecraft.core.BlockPos foot) {
        for (int i = 0; i < 60; i++) {
            var flying = level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new net.minecraft.world.phys.AABB(foot).inflate(40),
                    e -> e instanceof rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile || e instanceof rbasamoyai.createbigcannons.munitions.fragment_burst.CBCProjectileBurst);
            if (flying.isEmpty()) return;
            flying.forEach(net.minecraft.world.entity.Entity::tick);
        }
    }

    private static int shoot(ServerLevel level, net.minecraft.core.BlockPos foot, String id, UUID shooter) {
        // splinters and small rounds only scratch planks
        if (List.of("shrapnel_shell", "bag_of_grapeshot", "ap_autocannon").contains(id)) brick = net.minecraft.world.level.block.Blocks.GLASS;
        try {
            return gone(level, foot, id, () -> {
                var shell = net.minecraft.world.entity.EntityType.byString("createbigcannons:" + id).orElseThrow().create(level);
                boolean fuzed = shell instanceof rbasamoyai.createbigcannons.munitions.big_cannon.FuzedBigCannonProjectile;
                shell.setPos(foot.getX() + 0.5, foot.getY() + 2.5, foot.getZ() - (fuzed ? 0.5 : 8));
                if (shell instanceof rbasamoyai.createbigcannons.munitions.big_cannon.fluid_shell.FluidShellProjectile fluid)
                    fluid.setFluidStack(new rbasamoyai.createbigcannons.munitions.big_cannon.fluid_shell.EndFluidStack(net.minecraft.world.level.material.Fluids.LAVA, 2000,
                            new net.minecraft.core.component.PatchedDataComponentMap(net.minecraft.core.component.DataComponentMap.EMPTY)));
                if (shooter != null) ua.empirecraft.siegeworks.Shooter.person(shooter, true).mark(shell);
                shell.setDeltaMovement(0, 0, 4);
                if (shell instanceof rbasamoyai.createbigcannons.munitions.autocannon.AbstractAutocannonProjectile round) round.setLifetime(200);
                level.addFreshEntity(shell);
                if (fuzed) { // a fuze goes off by chance, so it is helped at the wall
                    try {
                        Method detonate = shell.getClass().getDeclaredMethod("detonate", net.minecraft.core.Position.class);
                        detonate.setAccessible(true);
                        detonate.invoke(shell, shell.position());
                    } catch (ReflectiveOperationException ex) {
                        throw new IllegalStateException(ex);
                    }
                    shell.discard();
                }
                fly(level, foot);
            });
        } finally {
            brick = net.minecraft.world.level.block.Blocks.OAK_PLANKS;
        }
    }

    /** A real gun: the mount is put down by a player's hand, assembled and fired by redstone. */
    private static int gun(ServerLevel level, net.minecraft.core.BlockPos foot, Probe placer, Probe toucher) {
        var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        var facing = net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;
        var south = net.minecraft.core.Direction.SOUTH;
        var at = foot.offset(0, 0, -8);
        return gone(level, foot, "gun of " + placer.getScoreboardName(), () -> {
            level.setBlock(at.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
            click(level, placer, at.below(), "createbigcannons:cannon_mount");
            check(level.getBlockState(at).is(block("createbigcannons:cannon_mount")), "the mount is placed: " + level.getBlockState(at));
            level.setBlock(at, block("createbigcannons:cannon_mount").defaultBlockState()
                    .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, south), 2);
            if (toucher != null) click(level, toucher, at, "minecraft:stick");

            var breech = at.offset(0, 2, -1);
            String[] parts = {"cannon_end", "cannon_chamber", "cannon_barrel", "cannon_barrel"};
            for (int i = 0; i < parts.length; i++) {
                level.setBlock(breech.relative(south, i), block("createbigcannons:cast_iron_" + parts[i]).defaultBlockState().setValue(facing, i == 0 ? south.getOpposite() : south), 2);
                call("rbasamoyai.createbigcannons.cannons.big_cannons.BigCannonBlock", "onPlace", level, breech.relative(south, i));
            }
            load(level, breech.relative(south, 1), block("createbigcannons:powder_charge").defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, net.minecraft.core.Direction.Axis.Z));
            load(level, breech.relative(south, 2), block("createbigcannons:solid_shot").defaultBlockState().setValue(facing, south));
            var mount = level.getBlockEntity(at);
            invoke(mount, "onRedstoneUpdate", true, false, false, false, 0);
            var barrel = level.getEntitiesOfClass(rbasamoyai.createbigcannons.cannon_control.contraption.PitchOrientedContraptionEntity.class, new net.minecraft.world.phys.AABB(at).inflate(8));
            check(barrel.size() == 1, "the gun is assembled: " + barrel);
            invoke(mount, "onRedstoneUpdate", true, true, true, false, 15);
            var shot = level.getEntitiesOfClass(rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile.class, new net.minecraft.world.phys.AABB(at).inflate(16));
            check(shot.size() == 1, "the gun has fired: " + shot);
            LOG.info("shell {} {} by {}", shot.get(0).position(), shot.get(0).getDeltaMovement(), ua.empirecraft.siegeworks.Shooter.on(shot.get(0)));
            barrel.forEach(net.minecraft.world.entity.Entity::discard);
            for (var pos : List.of(at.below(), at)) level.setBlock(pos, air, 2);
            for (int i = 0; i < parts.length; i++) level.setBlock(breech.relative(south, i), air, 2);
            fly(level, foot);
        });
    }

    private static void load(ServerLevel level, net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState munition) {
        ((rbasamoyai.createbigcannons.cannons.big_cannons.IBigCannonBlockEntity) level.getBlockEntity(pos)).cannonBehavior()
                .loadBlock(new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo(net.minecraft.core.BlockPos.ZERO, munition, null));
    }

    private static void click(ServerLevel level, Probe hand, net.minecraft.core.BlockPos pos, String with) {
        var place = hand.position();
        hand.setPos(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() - 1.5);
        hand.setXRot(80);
        hand.setItemInHand(HAND, new ItemStack(item(with)));
        hand.gameMode.useItemOn(hand, level, hand.getItemInHand(HAND), HAND, top(pos));
        hand.setItemInHand(HAND, ItemStack.EMPTY);
        hand.setPos(place);
    }

    private static int charge(ServerLevel level, net.minecraft.core.BlockPos foot, String kind, net.minecraft.core.BlockPos at, Probe igniter) {
        double x = at.getX() + 0.5, y = at.getY() + 0.5, z = at.getZ() + 0.5;
        return gone(level, foot, kind + (at.getZ() < foot.getZ() ? " before" : " behind") + " by " + (igniter == null ? "nobody" : igniter.getScoreboardName()), () -> {
            switch (kind) {
                case "tnt" -> {
                    var tnt = new net.minecraft.world.entity.item.PrimedTnt(level, x, y, z, igniter);
                    tnt.setFuse(1);
                    level.addFreshEntity(tnt);
                    tnt.tick();
                }
                case "tnt_minecart" -> {
                    var cart = new net.minecraft.world.entity.vehicle.MinecartTNT(level, x, y, z);
                    level.addFreshEntity(cart);
                    try {
                        Method explode = net.minecraft.world.entity.vehicle.MinecartTNT.class.getDeclaredMethod("explode", double.class);
                        explode.setAccessible(true);
                        explode.invoke(cart, 0.0);
                    } catch (ReflectiveOperationException ex) {
                        throw new IllegalStateException(ex);
                    }
                }
                case "powder_charge" -> {
                    var powder = rbasamoyai.createbigcannons.munitions.big_cannon.propellant.PrimedPropellant.create(level, x, y, z, block("createbigcannons:powder_charge").defaultBlockState());
                    powder.setFuse(1);
                    level.addFreshEntity(powder);
                    powder.tick();
                }
                default -> {
                    var keg = new net.dries007.tfc.util.PowderKegExplosion(level, igniter, x, y, z, 6);
                    keg.explode();
                    keg.finalizeExplosion(true);
                }
            }
        });
    }

    private static final int WALL = 5;
    private static net.minecraft.world.level.block.Block brick = net.minecraft.world.level.block.Blocks.OAK_PLANKS;

    private static int wall(ServerLevel level, net.minecraft.core.BlockPos foot, net.minecraft.world.level.block.Block block) {
        int left = 0;
        for (var pos : net.minecraft.core.BlockPos.betweenClosed(foot.offset(-WALL, -1, 0), foot.offset(WALL, WALL, 3))) {
            if (block == null) left += level.getBlockState(pos).is(brick) ? 1 : 0;
            else level.setBlock(pos, block.defaultBlockState(), 2);
        }
        return left;
    }

    /** Fires a real ball from a real culverin; returns how many blocks of a fresh wall are gone. */
    private static int cannonade(ServerLevel level, net.minecraft.core.BlockPos foot, UUID owner, net.minecraft.world.entity.Entity operator) {
        return assault(level, foot, engine(level, "siegeworks:culverin", foot, owner, operator), gun -> {
            var ball = (net.minecraft.world.entity.projectile.Projectile) net.minecraft.world.entity.EntityType.byString("siegeworks:cannon_ball").orElseThrow().create(level);
            ball.setPos(foot.getX() + 0.5, foot.getY() + 2.5, foot.getZ() - 4);
            ball.setOwner(gun);
            ball.setDeltaMovement(0, 0, 8);
            for (int i = 0; i < 40 && !ball.isRemoved(); i++) ball.tick();
            ball.discard();
        });
    }

    private static int ramming(ServerLevel level, net.minecraft.core.BlockPos foot, UUID owner) {
        return assault(level, foot, engine(level, "siegeworks:battering_ram", foot, owner, null), ram -> {
            try {
                Method blow = ram.getClass().getDeclaredMethod("performAttack", ServerLevel.class);
                blow.setAccessible(true);
                for (int i = 0; i < 20; i++) blow.invoke(ram, level);
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException(ex);
            }
        });
    }

    private static net.minecraft.world.entity.Entity engine(ServerLevel level, String id, net.minecraft.core.BlockPos foot, UUID owner, net.minecraft.world.entity.Entity operator) {
        var engine = net.minecraft.world.entity.EntityType.byString(id).orElseThrow().create(level);
        engine.moveTo(foot.getX() + 0.5, foot.getY(), foot.getZ() - 5, 0, 0); // the ram's head strikes 5.25 blocks ahead
        invoke(engine, "setOwnerUuid", owner);
        invoke(engine, "setOperator", operator);
        return engine;
    }

    private static int assault(ServerLevel level, net.minecraft.core.BlockPos foot, net.minecraft.world.entity.Entity engine, Consumer<net.minecraft.world.entity.Entity> attack) {
        wall(level, foot, net.minecraft.world.level.block.Blocks.OAK_PLANKS);
        int before = wall(level, foot, null);
        attack.accept(engine);
        int gone = before - wall(level, foot, null);
        var debris = level.getEntitiesOfClass(net.minecraft.world.entity.item.FallingBlockEntity.class, new net.minecraft.world.phys.AABB(foot).inflate(24));
        LOG.info("siege {}: {} blocks gone, {} fly", engine.getType(), gone, debris.size());
        debris.forEach(net.minecraft.world.entity.Entity::discard);
        engine.discard();
        return gone;
    }

    // ---- empirecraft_corpse_armor and empirecraft_interactions: their mixins really work ----

    private static net.minecraft.core.BlockPos aloft(Probe near, int dy) {
        return new net.minecraft.core.BlockPos(near.getBlockX(), 236 + dy, near.getBlockZ());
    }

    private static void around(Probe near, boolean forced) {
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            near.serverLevel().setChunkForced((near.getBlockX() >> 4) + dx, (near.getBlockZ() >> 4) + dz, forced);
    }

    private static boolean entitiesLoaded(Probe near) {
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            if (!near.serverLevel().areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong((near.getBlockX() >> 4) + dx, (near.getBlockZ() >> 4) + dz))) return false;
        return true;
    }

    private static List<ItemStack> armourLayers() {
        return List.of(new ItemStack(item("minecraft:leather_chestplate")), new ItemStack(item("minecraft:chainmail_chestplate")),
                new ItemStack(item("minecraft:iron_chestplate")));
    }

    private static ItemStack layered() {
        ItemStack worn = ua.empirecraft.armor.LayerData.wrap(armourLayers());
        check(ua.empirecraft.armor.LayerData.pieces(worn).size() == 3, "three armour layers in one stack");
        return worn;
    }

    /** Everything lies in the corpse exactly once, every armour layer by itself. */
    private static void loot(ServerLevel level, net.minecraft.core.BlockPos where, String whose, List<ItemStack> expected) {
        var bodies = level.getEntitiesOfClass(de.maxhenkel.corpse.entities.CorpseEntity.class, new net.minecraft.world.phys.AABB(where).inflate(6));
        var lying = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(where).inflate(6));
        LOG.info("{} corpses {}, on the ground {}", whose, bodies.stream().map(b -> b.getDeath().getAllItems()).toList(), lying);
        check(bodies.size() == 1, whose + " leaves one corpse: " + bodies.size());
        var inside = bodies.get(0).getDeath().getAllItems();
        for (ItemStack want : expected) {
            int found = inside.stream().filter(s -> s.is(want.getItem())).mapToInt(ItemStack::getCount).sum();
            check(found == want.getCount(), whose + " corpse holds " + want + ": " + found + " of " + inside);
        }
        check(inside.stream().noneMatch(ua.empirecraft.armor.LayerData::layered), whose + " corpse has no hidden layers");
        check(inside.size() == expected.size(), whose + " corpse has nothing twice: " + inside);
        check(lying.isEmpty(), whose + " drops nothing beside the corpse: " + lying);
        bodies.get(0).discard(); // it spills what it held
        level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(where).inflate(6)).forEach(net.minecraft.world.entity.Entity::discard);
    }

    private static void corpses(Probe mayor) {
        STEPS.add(() -> {
            around(mayor, true);
            wait = 20;
        });
        // blocks load at once, entities later: a corpse in a half-loaded chunk cannot be found
        for (int i = 0; i < 20; i++) STEPS.add(() -> wait = entitiesLoaded(mayor) ? 0 : 20);
        STEPS.add(() -> {
            var level = mayor.serverLevel();
            var where = aloft(mayor, 0);
            level.setBlockAndUpdate(where.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());

            Probe dead = probe(level, "Небіжчик", where.getX(), where.getY(), where.getZ());
            dead.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, layered());
            dead.getInventory().setItem(3, new ItemStack(item("minecraft:bread"), 5));
            dead.getInventory().setItem(20, new ItemStack(item("minecraft:gold_ingot"), 7));
            try {
                Method drops = net.minecraft.world.entity.LivingEntity.class.getDeclaredMethod("dropAllDeathLoot", ServerLevel.class,
                        net.minecraft.world.damagesource.DamageSource.class);
                drops.setAccessible(true);
                drops.invoke(dead, level, level.damageSources().generic());
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException(ex);
            }
            List<ItemStack> all = new ArrayList<>(armourLayers());
            all.add(new ItemStack(item("minecraft:bread"), 5));
            all.add(new ItemStack(item("minecraft:gold_ingot"), 7));
            loot(level, where, "a player's", all);

            var recruit = (net.minecraft.world.entity.Mob) spawn("recruits:recruit", mayor);
            recruit.moveTo(where.getX() + 0.5, where.getY(), where.getZ() + 0.5, 0, 0);
            var pack = pack(recruit);
            for (int i = 0; i < pack.getContainerSize(); i++) pack.setItem(i, ItemStack.EMPTY);
            pack.setItem(1, layered());
            pack.setItem(6, new ItemStack(item("minecraft:bread"), 5));
            pack.setItem(7, new ItemStack(item("minecraft:gold_ingot"), 7));
            check((Boolean) call("com.talhanation.recruits.compat.corpse.RecruitCorpseSpawner", "spawnCorpse", recruit), "a recruit gets a corpse");
            recruit.discard();
            loot(level, where, "a recruit's", all);
            level.setBlockAndUpdate(where.below(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        });
    }

    private static net.minecraft.world.level.block.Block block(String id) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(net.minecraft.resources.ResourceLocation.parse(id)).orElseThrow(() -> new IllegalStateException("no block " + id));
    }

    private static net.minecraft.world.phys.BlockHitResult top(net.minecraft.core.BlockPos pos) {
        return new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos).add(0, 0.5, 0), net.minecraft.core.Direction.UP, pos, false);
    }

    private static final net.minecraft.world.InteractionHand HAND = net.minecraft.world.InteractionHand.MAIN_HAND;

    private static net.neoforged.neoforge.fluids.FluidStack inBottle(ItemStack bottle) {
        return bottle.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.ITEM).getFluidInTank(0);
    }

    private static void interactions(Probe mayor) {
        var fire = net.minecraft.world.level.block.Blocks.FIRE;
        var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        var stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        var planks = net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState();
        var kiln = new net.minecraft.world.level.block.entity.BlockEntity[1];
        STEPS.add(() -> {
            var level = mayor.serverLevel();
            var at = aloft(mayor, 0);
            Probe hand = probe(level, "Палій", at.getX(), at.getY() + 1, at.getZ());
            for (boolean fuel : new boolean[]{false, true}) {
                String on = fuel ? "planks" : "bare stone";
                level.setBlockAndUpdate(at, fuel ? planks : stone);
                level.setBlockAndUpdate(at.above(), fire.defaultBlockState());
                check(level.getBlockState(at.above()).is(fire) == fuel, "fire placed on " + on + " burns: " + fuel);
                level.setBlockAndUpdate(at.above(), air);
                hand.setItemInHand(HAND, new ItemStack(item("minecraft:flint_and_steel")));
                hand.gameMode.useItemOn(hand, level, hand.getItemInHand(HAND), HAND, top(at));
                check(level.getBlockState(at.above()).is(fire) == fuel, "flint and steel on " + on + " starts a fire: " + fuel);
                level.setBlockAndUpdate(at.above(), air);
            }

            // TFC: a lit pit kiln keeps a fire above itself, or it goes out
            for (var side : net.minecraft.core.Direction.values()) if (side != net.minecraft.core.Direction.UP) level.setBlockAndUpdate(at.relative(side), stone);
            var pit = net.dries007.tfc.common.blocks.TFCBlocks.PIT_KILN.get();
            level.setBlockAndUpdate(at, pit.defaultBlockState().setValue(net.dries007.tfc.common.blocks.devices.PitKilnBlock.STAGE, 15));
            kiln[0] = level.getBlockEntity(at);
            hand.gameMode.useItemOn(hand, level, hand.getItemInHand(HAND), HAND, top(at));
            check((Boolean) invoke(kiln[0], "isLit") && level.getBlockState(at.above()).is(fire), "flint and steel lights a pit kiln: " + level.getBlockState(at.above()));

            var steel = block("tfc:metal/block/black_steel");
            check(steel.defaultBlockState().getDestroySpeed(level, at) >= 8.5F && steel.getExplosionResistance() >= 24F,
                    "black steel is hard: " + steel.defaultBlockState().getDestroySpeed(level, at) + " / " + steel.getExplosionResistance());
            wait = 60;
        });
        STEPS.add(() -> {
            var level = mayor.serverLevel();
            var at = aloft(mayor, 0);
            check(level.getBlockEntity(at) == kiln[0] && (Boolean) invoke(kiln[0], "isLit") && level.getBlockState(at.above()).is(fire),
                    "the pit kiln is still burning: " + level.getBlockState(at) + " under " + level.getBlockState(at.above()));
            level.setBlockAndUpdate(at.above(), air);
            level.removeBlock(at, false);
            for (var side : net.minecraft.core.Direction.values()) level.setBlockAndUpdate(at.relative(side), air);
            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(at).inflate(6)).forEach(net.minecraft.world.entity.Entity::discard);

            // pavise: the shape follows the board, and both halves crack as one
            var lower = net.minecraft.core.registries.BuiltInRegistries.BLOCK.stream()
                    .filter(b -> b.getClass().getSimpleName().equals("PaviseBlock")).findFirst().orElseThrow();
            var upper = net.minecraft.core.registries.BuiltInRegistries.BLOCK.stream()
                    .filter(b -> b.getClass().getSimpleName().equals("PaviseUpperCollisionBlock")).findFirst().orElseThrow();
            level.setBlockAndUpdate(at.below(), stone);
            var standing = lower.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.ROTATION_16, 2);
            level.setBlockAndUpdate(at, standing);
            level.setBlockAndUpdate(at.above(), upper.defaultBlockState());
            check(standing.getShape(level, at).toAabbs().size() > 1 && level.getBlockState(at.above()).getShape(level, at.above()).toAabbs().size() > 1,
                    "a slanting pavise has a slanting shape: " + standing.getShape(level, at).toAabbs().size());
            String damage = "me.mss1r.axiomata.ballistics.damage.StructuralDamageSystem";
            check(call(damage, "applyImpact", level, at.above(), 0.4F, 1F).toString().equals("ACCUMULATED"), "a ball in the upper half cracks it");
            check((Float) call(damage, "progress", level, at, standing) == 0.4F && (Float) call(damage, "progress", level, at.above(), level.getBlockState(at.above())) == 0.4F,
                    "both halves show the same crack");
            call(damage, "applyImpact", level, at, 0.4F, 1F);
            check(call(damage, "applyImpact", level, at.above(), 0.4F, 1F).toString().equals("BREAK_BLOCK"), "hits in either half add up");
            level.setBlock(at.above(), air, 2);
            level.setBlock(at, air, 2);

            // a kettle and TFC glass bottles
            level.setBlockAndUpdate(at, block("farmersrespite:kettle").defaultBlockState());
            var tank = (net.neoforged.neoforge.fluids.capability.templates.FluidTank) invoke(level.getBlockEntity(at), "getFluidTank");
            var tea = net.minecraft.core.registries.BuiltInRegistries.FLUID.get(net.minecraft.resources.ResourceLocation.parse("farmersrespite:black_tea"));
            var now = net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
            tank.fill(new net.neoforged.neoforge.fluids.FluidStack(tea, 1000), now);
            Probe guest = probe(level, "Чайник", at.getX(), at.getY() + 1, at.getZ());
            var glass = item("tfc:silica_glass_bottle");
            guest.setItemInHand(HAND, new ItemStack(glass, 3));
            guest.gameMode.useItemOn(guest, level, guest.getItemInHand(HAND), HAND, top(at));
            var bottles = guest.getInventory().items.stream().filter(s -> s.is(glass)).toList();
            check(bottles.stream().mapToInt(ItemStack::getCount).sum() == 3, "no bottle is lost at the kettle: " + bottles);
            var full = bottles.stream().filter(s -> !inBottle(s.copyWithCount(1)).isEmpty()).findFirst().orElse(ItemStack.EMPTY);
            check(!full.isEmpty() && full.getCount() == 1 && inBottle(full).getAmount() == 250 && tank.getFluidAmount() == 750, "one serving of tea in one bottle: " + bottles + ", kettle " + tank.getFluidAmount());
            guest.setItemInHand(HAND, full.copy());
            guest.gameMode.useItemOn(guest, level, guest.getItemInHand(HAND), HAND, top(at));
            check(tank.getFluidAmount() == 1000 && inBottle(guest.getItemInHand(HAND)).isEmpty(), "and back into the kettle: " + tank.getFluidAmount());

            var thirst = net.dries007.tfc.common.player.IPlayerInfo.get(guest);
            ItemStack cup = ItemStack.EMPTY; // TFC breaks one bottle in two hundred after a drink
            for (int i = 0; i < 5 && cup.isEmpty(); i++) {
                thirst.setThirst(20);
                cup = full.copy().finishUsingItem(level, guest);
            }
            check(cup.is(glass) && inBottle(cup).isEmpty() && thirst.getThirst() == 70F, "tea quenches thirst and leaves the bottle: " + thirst.getThirst());
            check(!guest.getActiveEffects().isEmpty(), "tea has its effect: " + guest.getActiveEffects());

            ItemStack water = new ItemStack(glass);
            var holder = water.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.ITEM);
            check(holder.fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 200), now) == 200, "a glass bottle still takes water");
            ItemStack boiled = (ItemStack) call("ua.empirecraft.interactions.Glassware", "boiledWater", water);
            check(boiled.getHoverName().toString().contains("empirecraft.water.boiled") && !water.getHoverName().toString().contains("boiled"), "boiled water is named so: " + boiled.getHoverName());
            ItemStack left = ItemStack.EMPTY;
            for (int i = 0; i < 5 && left.isEmpty(); i++) {
                thirst.setThirst(20);
                left = boiled.copy();
                left.finishUsingItem(level, guest);
            }
            check(thirst.getThirst() > 20F && inBottle(left).getAmount() == 100, "water is drunk as TFC does it: " + thirst.getThirst());
            level.setBlockAndUpdate(at, air);
            level.setBlockAndUpdate(at.below(), air);
            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(at).inflate(6)).forEach(net.minecraft.world.entity.Entity::discard);
            around(mayor, false);
        });
    }

    /** Many recruits at once: nine in ten as tall as a player, empty hands, human voices; bowmen keep their bows. */
    private static void looks(Probe near) {
        int player = 0, dwarfs = 0, giants = 0, armed = 0;
        for (int i = 0; i < 1000; i++) {
            var unit = (net.minecraft.world.entity.LivingEntity) spawn(i % 2 == 0 ? "recruits:recruit" : "recruits:recruit_shieldman", near);
            invoke(unit, "initSpawn"); // what the spawn egg and the villager conversion call
            double height = unit.getPersistentData().getDouble("TRStature");
            if (height == 1.0) player++;
            else if (height < 1) dwarfs++;
            else giants++;
            for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) if (!unit.getItemBySlot(slot).isEmpty()) armed++;
            unit.discard();
        }
        check(player > 850 && player < 950 && dwarfs > 20 && giants > 20, "heights: " + player + " / " + dwarfs + " / " + giants);
        check(armed == 0, "recruits and shieldmen appear unarmed: " + armed);
        var bowman = (net.minecraft.world.entity.LivingEntity) spawn("recruits:bowman", near);
        invoke(bowman, "initSpawn");
        check(!bowman.getMainHandItem().isEmpty(), "a bowman keeps his bow");
        try {
            var death = net.minecraft.world.entity.LivingEntity.class.getDeclaredMethod("getDeathSound");
            death.setAccessible(true);
            var sound = (net.minecraft.sounds.SoundEvent) death.invoke(bowman);
            check(sound.getLocation().toString().matches("townyrecruits:voice\\.([a-z]+\\.)?death"), "a human voice: " + sound.getLocation());
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
        bowman.discard();
    }

    private static void order(Probe player, int state) {
        try {
            Object manager = Class.forName("com.talhanation.recruits.RecruitEvents").getField("recruitsGroupsManager").get(null);
            var groups = (List<?>) invoke(manager, "getPlayerGroups", player);
            Class<?> context = Class.forName("net.neoforged.neoforge.network.handling.IPayloadContext");
            Object proxy = java.lang.reflect.Proxy.newProxyInstance(context.getClassLoader(), new Class<?>[] {context}, (self, method, args) -> switch (method.getName()) {
                case "player" -> player;
                case "enqueueWork" -> {
                    if (args[0] instanceof Runnable run) run.run();
                    yield java.util.concurrent.CompletableFuture.completedFuture(null);
                }
                default -> null;
            });
            var message = Class.forName("com.talhanation.recruits.network.MessageMovement")
                    .getConstructor(UUID.class, int.class, UUID.class, int.class, boolean.class, boolean.class);
            for (Object group : groups) {
                Object packet = message.newInstance(player.getUUID(), state, (UUID) invoke(group, "getUUID"), 0, false, false);
                packet.getClass().getMethod("executeServerSide", context).invoke(packet, proxy);
            }
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static void signatures(Probe mayor, Probe chief, Probe tramp, Probe admin) {
        call("ua.empirecraft.registry.Menus", "openTown", mayor);
        check(buttons(mayor).equals(List.of(4, 19, 21, 23, 25, 49)) && name(mayor, 19).startsWith("Ім'я") && name(mayor, 21).startsWith("Підпис")
                && name(mayor, 23).contains("Налаштування держави") && name(mayor, 25).startsWith("Печатка держави"),
                "a new country begins with a name, a signature, the settings and a seal: " + buttons(mayor));
        call("ua.empirecraft.registry.Menus", "openTown", tramp);
        check(buttons(tramp).equals(List.of(21, 23, 31, 49)) && name(tramp, 21).startsWith("Ім'я") && name(tramp, 23).startsWith("Підпис"),
                "a player without a country begins with a name and a signature too: " + buttons(tramp));
        tramp.closeContainer();
        call("ua.empirecraft.registry.Menus", "openHome", mayor);
        check(name(mayor, 19).startsWith("Ім'я") && mayor.heardText("Спершу придумайте собі ім'я"), "other menus fall back to the town page until then: " + mayor.last());
        run(mayor, "town name Іваненко");
        check(mayor.heardText("/t name <прізвище> <ім'я>"), "a surname alone is no name: " + mayor.last());
        run(mayor, "town name Bot_1 Іван");
        check(!People.named(mayor.getUUID()) && mayor.heardText("Лише літери"), "a nick is no name: " + mayor.last());
        run(mayor, "town name ІВАНЕНКО-сірко Іван Петрович");
        check("Іваненко-Сірко Іван Петрович".equals(People.full(mayor.getUUID())) && mayor.heardText("Тепер вас звуть"), "the mayor has a name: " + People.full(mayor.getUUID()));
        run(chief, "town name іваненко-сірко іван петрович");
        check(!People.named(chief.getUUID()) && chief.heardText("уже є"), "every name is one person's: " + chief.last());
        for (Probe p : List.of(chief, tramp, admin)) baptize(p);
        call("ua.empirecraft.registry.Menus", "openHome", mayor);
        check(mayor.heardText("Спершу створіть свій підпис"), "then the signature: " + mayor.last());
        byte[] dot = Ink.blank();
        Ink.line(dot, 50, 20, 53, 21);
        Papers.saveSignature(mayor, dot);
        check(!Papers.hasSignature(mayor.getUUID()) && mayor.heardText("Замало чорнила"), "a dot is not a signature: " + mayor.last());
        byte[] good = scribble();
        check(Ink.problem(good) == null, "the test scribble is a proper signature: " + Ink.problem(good) + " ink=" + Ink.count(good));
        for (Probe p : List.of(mayor, chief, tramp, admin)) Papers.saveSignature(p, good);
        check(Papers.hasSignature(mayor.getUUID()) && mayor.heardText("Підпис збережено"), "a proper signature is saved: " + mayor.last());
        byte[] blank = Ink.blank();
        Papers.saveSignature(mayor, blank);
        check(Papers.hasSignature(mayor.getUUID()) && java.util.Arrays.equals(Papers.signature(mayor.getUUID()), good),
                "wiping the canvas never removes the stored signature");
        states(mayor, chief);
        mayor.closeContainer();
        call("ua.empirecraft.registry.Menus", "openTown", mayor);
        check(name(mayor, 28).contains("Будівлі"), "with a signature and the settings the menu opens: " + buttons(mayor));
        // the client draws this page as a ledger (menu-art Ledger, its country layout): head in slot 4, stats in 10-16, at most 10 buttons
        java.util.List<Integer> filled = new java.util.ArrayList<>();
        for (int slot = 0; slot < 54; slot++) if (!mayor.containerMenu.getSlot(slot).getItem().isEmpty()) filled.add(slot);
        java.util.List<Integer> buttons = new java.util.ArrayList<>(filled);
        buttons.removeAll(List.of(4, 10, 12, 14, 16));
        check("EmpireCraft · Держава".equals(mayor.menuTitle) && filled.containsAll(List.of(4, 10, 12, 14, 16, 49))
                && buttons.size() <= 10, "the town page fits the ledger layout: " + mayor.menuTitle + " " + filled);
        int closed = mayor.closed;
        press(mayor, "Володіння");
        press(mayor, "Назад");
        press(mayor, "Папери");
        press(mayor, "Назад");
        check(mayor.closed == closed && "EmpireCraft · Держава".equals(mayor.menuTitle), "from page to page the client is never told to close, so the cursor stays: " + (mayor.closed - closed));
        // every other page is drawn by menu-art Ledger too: heading from the title, body from slots 0-44, navigation 45-53
        for (String page : List.of("Рекрути", "Володіння")) {
            int at = -1;
            for (int slot = 0; slot < 54; slot++) if (name(mayor, slot).startsWith(page)) at = slot;
            if (at < 0) continue;
            click(mayor, at);
            int body = 0, nav = 0;
            for (int slot = 0; slot < 54; slot++) {
                if (slot == 4 || mayor.containerMenu.getSlot(slot).getItem().isEmpty()) continue;
                if (slot >= 45) nav++; else body++;
            }
            check(mayor.menuTitle != null && mayor.menuTitle.startsWith("EmpireCraft · ") && nav >= 1 && nav <= 9 && body >= 1,
                    "the " + page + " page fits the ledger: " + mayor.menuTitle + " body=" + body + " nav=" + nav);
            call("ua.empirecraft.registry.Menus", "openTown", mayor);
        }
        mayor.closeContainer();
    }

    /** The «Тип» button opens a list, a city's buildings come in groups, and emblems replace the vanilla items. */
    private static void pickers(Probe mayor) {
        call("ua.empirecraft.registry.Menus", "openHome", mayor);
        press(mayor, "Зареєструвати будівлю");
        press(mayor, "Тип: ");
        check("EmpireCraft · Тип поселення".equals(mayor.menuTitle) && buttons(mayor).stream().filter(s -> s < 45).count() == 3, "three types to choose: " + buttons(mayor));
        press(mayor, "Місто");
        check("EmpireCraft · Реєстрація будівлі".equals(mayor.menuTitle) && name(mayor, 20).equals("Тип: Місто"), "back on the form: " + name(mayor, 20));
        check(art(mayor, 20).equals("empirecraft_menu_art:settlement/city"), "the city's emblem: " + art(mayor, 20));
        press(mayor, "Будівля");
        check(buttons(mayor).stream().filter(s -> s < 45).count() == 5, "thirty city buildings in five groups: " + buttons(mayor));
        press(mayor, "Управління");
        check(art(mayor, 0).equals("empirecraft_menu_art:building/town_hall"), "the town hall's emblem: " + art(mayor, 0));
        press(mayor, "Архів");
        check("EmpireCraft · Реєстрація будівлі".equals(mayor.menuTitle) && name(mayor, 25).equals("Архів"), "picked from the group: " + name(mayor, 25));
        mayor.closeContainer();
    }

    private static long stands(UUID country, String type) {
        var ledger = (ua.empirecraft.registry.core.Ledger) ledger();
        return ledger.settlements(country).stream().flatMap(s -> ledger.buildings(s.id).stream()).filter(b -> type.equals(b.buildingType)).count();
    }

    private static int slotOf(Probe player, String label) {
        for (int slot = 0; slot < 45; slot++) if (name(player, slot).startsWith(label)) return slot;
        throw new AssertionError("no «" + label + "» on " + player.menuTitle);
    }

    /** Any proper name of its own for a probe: the menus ask for it before anything else. */
    private static void baptize(Probe player) {
        String nick = player.getGameProfile().getName();
        StringBuilder letters = new StringBuilder();
        for (char c : nick.substring(nick.indexOf('_') + 1).toCharArray()) letters.append(Character.isDigit(c) ? "абвгдежзик".charAt(c - '0') : c);
        People.save(player, letters + "енко", "Тест", "Тестович");
        check(People.named(player.getUUID()), "a name for " + nick + ": " + player.last());
    }

    private static String art(Probe player, int slot) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(player.containerMenu.getSlot(slot).getItem().getItem()).toString();
    }

    private static List<Integer> buttons(Probe player) {
        List<Integer> out = new ArrayList<>();
        for (int slot = 0; slot < 54; slot++) if (!player.containerMenu.getSlot(slot).getItem().isEmpty()) out.add(slot);
        return out;
    }

    private static void press(Probe player, String label) {
        for (int slot = 0; slot < 54; slot++) if (name(player, slot).startsWith(label)) {
            click(player, slot);
            return;
        }
        throw new AssertionError("no button «" + label + "» on " + player.menuTitle + ": " + buttons(player));
    }

    /** «Налаштування держави»: three free choices open the menu; changing culture costs coins, the government is free. */
    private static void states(Probe mayor, Probe chief) {
        UUID country = Countries.of(mayor.getUUID()).orElseThrow().id();
        call("ua.empirecraft.registry.Menus", "openTown", mayor);
        check(buttons(mayor).equals(List.of(4, 19, 21, 23, 25, 49)), "signed, but the settings still close the menu: " + buttons(mayor));
        call("ua.empirecraft.registry.Menus", "openHome", mayor);
        check("EmpireCraft · Держава".equals(mayor.menuTitle) && mayor.heardText("завершіть «Налаштування держави»"), "the registry waits for the settings too");
        press(mayor, "Налаштування держави");
        check("EmpireCraft · Налаштування держави".equals(mayor.menuTitle), "settings page: " + mayor.menuTitle);
        press(mayor, "Культура");
        check(name(mayor, 18).equals("Руська") && name(mayor, 22).equals("Східна"), "the cultures: " + name(mayor, 18) + ".." + name(mayor, 22));
        check(name(mayor, 23).equals("Африканська") && name(mayor, 24).equals("Китайська") && States.Field.RELIGION.options.size() == 8
                && States.Field.GOVERNMENT.options.size() == 10, "the new cultures, religions and governments");
        press(mayor, "Північна");
        press(mayor, "Віра");
        press(mayor, "Православ'я");
        press(mayor, "Тип правління");
        press(mayor, "Монархія");
        check("EmpireCraft · Налаштування держави".equals(mayor.menuTitle) && name(mayor, 26).contains("намалюйте"),
                "with everything chosen the seal is still to be drawn: " + mayor.menuTitle + " " + name(mayor, 26));
        call("ua.empirecraft.registry.Menus", "openHome", mayor);
        check("EmpireCraft · Держава".equals(mayor.menuTitle) && mayor.heardText("намалювати печатку"), "and the menu waits for it: " + mayor.last());
        for (Probe leader : List.of(mayor, chief)) Seals.save(leader, sign(leader == mayor ? 1 : 6), true);
        check(mayor.heardText("Державну печатку вирізано"), "no town hall is needed for the seal: " + mayor.last());
        mayor.getInventory().clearContent();
        call("ua.empirecraft.registry.Menus", "openTown", mayor);
        check("EmpireCraft · Держава".equals(mayor.menuTitle) && name(mayor, 28).contains("Будівлі"), "the seal opens the country menu: " + mayor.menuTitle);
        States.State state = States.of(country);
        check(state.complete() && state.culture().equals("northern") && state.religion().equals("orthodox") && state.government().equals("monarchy"), "choices stored: " + state);
        // changing: the culture costs coins and asks twice, the government is free
        press(mayor, "Налаштування держави");
        press(mayor, "Північна культура");
        press(mayor, "Руська");
        check(States.of(country).culture().equals("northern") && mayor.heardText("Натисніть ще раз"), "a paid change asks first: " + mayor.last());
        press(mayor, "Руська");
        check(States.of(country).culture().equals("northern") && mayor.heardText("Не вистачає: потрібно 10"), "no coins, no change: " + mayor.last());
        var gold = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("empirecraft_coins:gold_coin"));
        mayor.getInventory().add(new ItemStack(gold, 12));
        press(mayor, "Руська");
        press(mayor, "Руська");
        check(States.of(country).culture().equals("rus") && mayor.getInventory().countItem(gold) == 2, "ten coins change the culture: "
                + States.of(country) + ", left " + mayor.getInventory().countItem(gold));
        mayor.getInventory().clearContent();
        press(mayor, "Монархія");
        press(mayor, "Республіка");
        check(States.of(country).government().equals("republic"), "the form of government changes for free: " + mayor.last());
        // the band's chief through administrator commands
        Console console = new Console();
        for (String choice : List.of("culture steppe", "religion pagan", "government military")) runConsole(console, "emc state set " + choice + " Розбійники_Вовки");
        check(States.of(Countries.of(chief.getUUID()).orElseThrow().id()).complete() && console.heardText("Культура: Степова"), "/emc state set works from the console");
        run(chief, "emc state set culture rus Розбійники_Вовки");
        check(States.of(Countries.of(chief.getUUID()).orElseThrow().id()).culture().equals("steppe"), "players cannot use /emc state set");
    }

    private static UUID paperIn(Probe player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            UUID id = Papers.docId(player.getInventory().getItem(i));
            if (id != null) return id;
        }
        return null;
    }

    /** Moves every copy of the paper from one player to another: papers are handed over in person. */
    private static void hand(Probe from, Probe to, UUID id) {
        for (int i = 0; i < from.getInventory().getContainerSize(); i++) {
            ItemStack stack = from.getInventory().getItem(i);
            if (id.equals(Papers.docId(stack))) {
                to.getInventory().add(stack.copy());
                from.getInventory().setItem(i, ItemStack.EMPTY);
            }
        }
    }

    private static void papers(Probe mayor, Probe chief, Probe tramp, Console console) {
        UUID[] doc = new UUID[2];
        STEPS.add(() -> {
            runConsole(console, "emc diplo peace Русь_Тестова Вовча_Зграя"); // the shooters' war is over
            Papers.giveBlank(tramp);
            check(tramp.heardText("глава держави") && paperIn(tramp) == null, "no country, no treaty paper: " + tramp.last());
            Papers.giveBlank(mayor);
            doc[0] = paperIn(mayor);
            check(doc[0] != null && mayor.heardText("чистий аркуш"), "the head of a nation gets a blank paper: " + mayor.last());
            UUID a = Treaties.of(mayor.getUUID()).orElseThrow().id(), b = Treaties.of(chief.getUUID()).orElseThrow().id();
            Papers.act(chief, doc[0], Papers.SIGN, "B", "");
            check(chief.heardText("тримайте аркуш"), "signing needs the paper in hand: " + chief.last());
            Papers.act(mayor, doc[0], Papers.KIND, "NONAGGRESSION", "");
            DocView view = Papers.view(mayor, doc[0]);
            check("Пакт про ненапад".equals(view.kind()) && view.kinds().contains("Вільний договір") && !view.kinds().contains("Союзний договір") && view.text().contains("не нападати"), "choosing the kind fills in its text: " + view.text());
            check("Тестова_Русь".equals(view.sideA()), "a side is shown by its country's name, not the /nation name: " + view.sideA());
            check(view.nations().stream().noneMatch(n -> n.contains("Розбійники")), "bands are a secret, no country is offered a treaty with one: " + view.nations());
            Papers.act(mayor, doc[0], Papers.PARTY, "Розбійники_Вовки", view.text());
            check(mayor.heardText("Такої держави немає") && Papers.view(mayor, doc[0]).nationB().isEmpty(), "nor by its name: " + mayor.last());
            Papers.act(mayor, doc[0], Papers.KIND, "CLAN", "");
            check(mayor.heardText("укладають лише банди"), "a country cannot write a clan's paper: " + mayor.last());
            rename(chief, "Вовче_Поле"); // the wolves settle down for the treaties of ordinary countries
            view = Papers.view(mayor, doc[0]);
            check(view.nations().contains("Вовче_Поле") && !view.nations().contains("Вовча_Зграя"), "other countries are listed by name: " + view.nations());
            Papers.act(mayor, doc[0], Papers.PARTY, "Вовче_Поле", view.text());
            view = Papers.view(mayor, doc[0]);
            check("Вовче_Поле".equals(view.nationB()) && view.text().contains("Вовче_Поле"), "the other country goes into the text: " + view.text());
            Papers.act(mayor, doc[0], Papers.SAVE, "", "Русь і Вовки не воюють.\nКордон по річці.");
            check(Papers.view(mayor, doc[0]).text().equals("Русь і Вовки не воюють.\nКордон по річці."), "the drafter rewrites the text");
            Papers.act(mayor, doc[0], Papers.SIGN, "B", "");
            check(mayor.heardText("Спершу договір підписує"), "side B cannot sign before side A: " + mayor.last());
            // no seal, no treaty
            Papers.act(mayor, doc[0], Papers.SIGN, "A", "Русь і Вовки не воюють.\nКордон по річці.");
            check(mayor.heardText("Спершу поставте на аркуш") && Papers.view(mayor, doc[0]).editable(), "no mark of the country's seal, no treaty: " + mayor.last());
            Seals.save(tramp, sign(1), true);
            check(tramp.heardText("ріже лише глава держави"), "only a leader cuts a country's seal: " + tramp.last());
            Seals.save(mayor, Seal.blank(), true);
            check(mayor.heardText("Замало ліній"), "an empty seal is refused: " + mayor.last());
            Seals.save(mayor, sign(1), false);
            stamp(mayor, doc[0]);
            Papers.act(mayor, doc[0], Papers.SIGN, "A", Papers.view(mayor, doc[0]).text());
            check(Papers.view(mayor, doc[0]).stamps().size() == 1 && Papers.view(mayor, doc[0]).editable(), "a handmade seal binds nothing: " + mayor.last());
            mayor.getInventory().clearOrCountMatchingItems(Seals::is, -1, mayor.inventoryMenu.getCraftSlots());
            Seals.save(mayor, sign(2), true);
            check(mayor.heardText("Державну печатку вирізано"), "the leader cuts the seal anew: " + mayor.last());
            Papers.act(mayor, doc[0], Papers.SIGN, "A", Papers.view(mayor, doc[0]).text());
            check(mayor.heardText("Спершу поставте на аркуш"), "the seal has to be pressed first: " + mayor.last());
            stamp(mayor, doc[0]);
            check(Papers.view(mayor, doc[0]).stamps().size() == 2 && Papers.view(mayor, doc[0]).stamps().get(1).x() == 60, "the seal stands where it was pressed");
            Papers.act(mayor, doc[0], Papers.SIGN, "A", "Русь і Вовки не воюють.\nКордон по річці.", Ink.blank());
            check(mayor.heardText("Замало чорнила") && Papers.view(mayor, doc[0]).editable(), "a signature drawn on the spot is checked too: " + mayor.last());
            byte[] drawn = scribble();
            Ink.line(drawn, 20, 30, 120, 34);
            Papers.act(mayor, doc[0], Papers.SIGN, "A", "Русь і Вовки не воюють.\nКордон по річці.", drawn);
            check(java.util.Arrays.equals(Papers.view(mayor, doc[0]).sigA(), drawn) && !java.util.Arrays.equals(Papers.signature(mayor.getUUID()), drawn),
                    "a signature drawn anew stays on this paper only");
            check(mayor.heardText("Ви підписали") && !Papers.view(mayor, doc[0]).editable(), "side A signs and the text freezes: " + mayor.last());
            Papers.act(mayor, doc[0], Papers.SAVE, "", "Інший текст");
            check(Papers.view(mayor, doc[0]).text().startsWith("Русь і Вовки"), "a signed text cannot be changed");
            hand(mayor, tramp, doc[0]);
            Papers.act(tramp, doc[0], Papers.SIGN, "B", "");
            check(tramp.heardText("Ви не можете підписати"), "a nobody cannot sign for a nation: " + tramp.last());
            hand(tramp, chief, doc[0]);
            check(Papers.view(chief, doc[0]).canSignB(), "the other head may sign the right side");
            Papers.act(chief, doc[0], Papers.SIGN, "B", "");
            check(chief.heardText("Стіл дипломатії") && !Treaties.active(a, b, "NONAGGRESSION"),
                    "no diplomacy table on side B, no treaty: " + chief.last());
            run(mayor, "emc land deputy set " + tramp.getGameProfile().getName());
            check(mayor.heardText("Такого жителя у вашій країні немає"), "only a resident can be the deputy: " + mayor.last());
            // Peace needs no table: a war, a paper, two signatures.
            runConsole(console, "emc diplo war Русь_Тестова Вовча_Зграя");
            check(Treaties.atWar(a, b), "admin declares war for the peace paper");
            Papers.giveBlank(mayor);
            doc[1] = null;
            for (int i = 0; i < mayor.getInventory().getContainerSize(); i++) {
                UUID id = Papers.docId(mayor.getInventory().getItem(i));
                if (id != null && !id.equals(doc[0])) doc[1] = id;
            }
            Papers.act(mayor, doc[1], Papers.KIND, "PEACE", "");
            Papers.act(mayor, doc[1], Papers.PARTY, "Вовча_Зграя", Papers.view(mayor, doc[1]).text());
            stamp(mayor, doc[1]);
            Papers.act(mayor, doc[1], Papers.SIGN, "A", Papers.view(mayor, doc[1]).text());
            hand(mayor, chief, doc[1]);
            Papers.act(chief, doc[1], Papers.SIGN, "B", "");
            check(chief.heardText("Спершу поставте на аркуш") && Treaties.atWar(a, b), "no mark of the seal, no peace: " + chief.last());
            chief.getInventory().clearOrCountMatchingItems(Seals::is, -1, chief.inventoryMenu.getCraftSlots()); // the old one, void from now on
            seal(chief, "building:pot_bellied_hut");
            stamp(chief, doc[1]);
            Papers.act(chief, doc[1], Papers.SIGN, "B", "");
            check(chief.heardText("набув чинності") && !Treaties.atWar(a, b) && Papers.view(chief, doc[1]).status().contains("чинний"),
                    "both signatures make peace: " + chief.last());
            ItemStack paper = ItemStack.EMPTY;
            for (int i = 0; i < chief.getInventory().getContainerSize(); i++)
                if (doc[1].equals(Papers.docId(chief.getInventory().getItem(i)))) paper = chief.getInventory().getItem(i);
            check(paper.getHoverName().getString().equals("Мирний договір") && lore(paper).contains("Чинний"), "the paper shows it is in force: " + lore(paper));
            chief.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            Papers.copyHeld(chief, 2);
            check(chief.heardText("Візьміть документ"), "copying needs a paper in hand: " + chief.last());
            rename(chief, "Розбійники_Вовки");
        });
        STEPS.add(() -> {
            // Copies: any number, readable, never signable.
            Papers.giveBlank(mayor);
            UUID id = null;
            for (int i = 0; i < mayor.getInventory().getContainerSize(); i++) {
                UUID found = Papers.docId(mayor.getInventory().getItem(i));
                if (found != null && !found.equals(doc[0]) && !found.equals(doc[1])) id = found;
            }
            Papers.act(mayor, id, Papers.KIND, "Торгова угода", "");
            Papers.act(mayor, id, Papers.COPY, "3", "Мито на кордоні немає.");
            Papers.act(mayor, id, Papers.COPY, "64", Papers.view(mayor, id).text());
            int copies = 0;
            ItemStack copy = ItemStack.EMPTY;
            for (int i = 0; i < mayor.getInventory().getContainerSize(); i++) {
                ItemStack stack = mayor.getInventory().getItem(i);
                if (id.equals(Papers.docId(stack)) && Papers.isCopy(stack)) {
                    copies += stack.getCount();
                    copy = stack.copyWithCount(1);
                }
            }
            check(copies == 67 && copy.getHoverName().getString().equals("Торгова угода (копія)"),
                    "any number of copies of a paper: " + copies + " " + copy.getHoverName().getString());
            check(Papers.view(mayor, id).text().equals("Мито на кордоні немає.") && Papers.view(mayor, id).editable(),
                    "copying keeps the typed text and the original stays editable");
            tramp.getInventory().clearContent();
            tramp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, copy);
            DocView seen = Papers.view(tramp, id);
            check(seen.text().equals("Мито на кордоні немає.") && seen.status().startsWith("Копія") && !seen.canSignA(),
                    "a copy reads the same and cannot be signed: " + seen.status());
            Papers.copyHeld(tramp, 2);
            check(tramp.heardText("Зроблено копій: 2"), "a copy can be copied too: " + tramp.last());
            // even the head of the side cannot sign a copy
            mayor.getInventory().clearContent();
            mayor.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, copy.copy());
            check(!Papers.view(mayor, id).editable() && !Papers.view(mayor, id).canSignA(), "no signing on a copy, even for the head");
            Papers.act(mayor, id, Papers.SIGN, "A", "Інший текст");
            check(mayor.heardText("Це копія") && Papers.view(mayor, id).text().equals("Мито на кордоні немає."), "a copy changes nothing: " + mayor.last());
        });
        STEPS.add(() -> {
            // A mayor whose country is in no nation: the paper founds one, named after the country.
            Probe founder = probe(server.overworld(), "itest_founder", -9000, 70, -9000);
            run(founder, "town new Нова_Земля");
            var store = ua.empirecraft.townyforge.TownyForge.store();
            check(founder.heardText("засновано") && store.alliance(store.townOf(founder.getUUID())) == null,
                    "a fresh country is in no alliance: " + founder.last());
            baptize(founder);
            Papers.saveSignature(founder, scribble());
            Papers.giveBlank(founder);
            check(founder.heardText("Стіл дипломатії") && paperIn(founder) == null, "no diplomacy table, no treaty paper: " + founder.last());
            unlockDiplomacy(store.townOf(founder.getUUID()).id);
            Papers.giveBlank(founder);
            var nation = Treaties.of(founder.getUUID());
            check(paperIn(founder) != null && nation.isPresent() && "Нова_Земля".equals(nation.get().name())
                    && "Нова_Земля".equals(nation.get().nationName()) && Papers.head(nation.get().id(), founder.getUUID()),
                    "the paper speaks for the country itself, its mayor at the head: " + founder.last());
        });
    }

    /** Third-party ModLog: what an operator needs after a grief. Runs only when the mod is installed. */
    private static void blockLog(Probe op, Probe plain) {
        BlockPos at = new BlockPos(30000, 200, 30000), chest = at.offset(40, 0, 0);
        var brick = net.minecraft.world.level.block.Blocks.STONE_BRICKS;
        java.util.function.IntSupplier wall = () -> (int) BlockPos.betweenClosedStream(at.offset(-2, -2, 0), at.offset(2, 2, 0)).filter(p -> server.overworld().getBlockState(p).is(brick)).count();
        java.util.function.IntSupplier inside = () -> server.overworld().getBlockEntity(chest) instanceof net.minecraft.world.Container c ? c.countItem(net.minecraft.world.item.Items.DIAMOND) : -1;
        int[] left = new int[1];
        STEPS.add(() -> {
            ServerLevel level = server.overworld();
            server.getPlayerList().op(op.getGameProfile()); // never in the player list between steps: a fake player has no connection for the server to write to
            op.setPos(at.getX() + 0.5, at.getY() + 3, at.getZ() + 6.5);
            op.getInventory().clearContent();
            plain.heard.clear();
            run(plain, "ml status");
            check(!plain.heardText("ModLog:"), "players have no access to the log: " + plain.last());
            run(op, "ml status");
            check(op.heardText("database OK"), "the log is on: " + op.last());
            keep(at, true);
        });
        written(); // the land there is being made just now
        STEPS.add(() -> {
            ServerLevel level = server.overworld();
            BlockPos.betweenClosedStream(at.offset(-2, -2, 0), at.offset(2, 2, 0)).forEach(p -> level.setBlockAndUpdate(p.immutable(), brick.defaultBlockState()));
            check(wall.getAsInt() == 25, "a wall of 25 bricks: " + wall.getAsInt());
            level.explode(null, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 2.0, 4F, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
            left[0] = wall.getAsInt();
            check(left[0] < 20, "the wall is blown up, bricks left: " + left[0]);
        });
        written();
        STEPS.add(() -> {
            op.heard.clear();
            run(op, "ml l t:5m r:12 a:block");
        });
        written();
        STEPS.add(() -> {
            check(op.heardText("stone_bricks") || op.heardText("Stone Bricks"), "the log knows what was blown up: " + op.heard);
            run(op, "ml rb t:5m r:12 a:block");
        });
        written();
        STEPS.add(() -> {
            int back = wall.getAsInt();
            String told = String.join(" / ", op.heard), gaps = BlockPos.betweenClosedStream(at.offset(-2, -2, 0), at.offset(2, 2, 0))
                    .filter(p -> !server.overworld().getBlockState(p).is(brick)).map(p -> p.toShortString() + "=" + server.overworld().getBlockState(p)).toList().toString();
            run(op, "ml undo");
            check(back == 25, "the rollback puts the wall back: " + back + ", gaps " + gaps + ", " + told);
        });
        written();
        STEPS.add(() -> {
            check(wall.getAsInt() == left[0], "and it can be undone: " + wall.getAsInt() + " bricks, " + left[0] + " after the blast: " + op.last());
            // a chest is robbed: the same two packets a client sends
            ServerLevel level = server.overworld();
            level.setBlockAndUpdate(chest.below(), brick.defaultBlockState());
            level.setBlockAndUpdate(chest, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
            ((net.minecraft.world.Container) level.getBlockEntity(chest)).setItem(0, new ItemStack(net.minecraft.world.item.Items.DIAMOND, 8));
            op.setPos(chest.getX() + 0.5, chest.getY(), chest.getZ() + 2.5);
            packet(op, new net.minecraft.network.protocol.game.ServerboundUseItemOnPacket(HAND, top(chest), 0), () -> {
                op.openMenu((MenuProvider) level.getBlockEntity(chest));
                NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerContainerEvent.Open(op, op.containerMenu));
            });
            packet(op, new net.minecraft.network.protocol.game.ServerboundContainerClickPacket(op.containerMenu.containerId, 0, 0, 0, ClickType.QUICK_MOVE, ItemStack.EMPTY,
                    new it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<>()), () -> op.containerMenu.clicked(0, 0, ClickType.QUICK_MOVE, op));
            op.closeContainer();
            check(inside.getAsInt() == 0 && op.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND) == 8, "eight diamonds are taken: " + inside.getAsInt());
        });
        written();
        STEPS.add(() -> {
            op.heard.clear();
            run(op, "ml l t:5m r:8 a:container");
        });
        written();
        STEPS.add(() -> {
            check(op.heardText("itest_") && (op.heardText("diamond") || op.heardText("Diamond")), "the log knows who robbed the chest: " + op.heard);
            run(op, "ml rb t:5m r:8 a:container");
        });
        written();
        STEPS.add(() -> {
            check(inside.getAsInt() == 8, "the diamonds are back in the chest: " + inside.getAsInt() + " " + op.heard);
            LOG.info("modlog: diamonds left with the thief: {}", op.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND));
            op.getInventory().clearContent();
        });
        siegeLog(op, plain, "culverin", at.offset(80, 0, 0), foot -> cannonade(server.overworld(), foot, plain.getUUID(), null));
        siegeLog(op, plain, "ram", at.offset(120, 0, 0), foot -> ramming(server.overworld(), foot, plain.getUUID()));
        siegeLog(op, plain, "cannon", at.offset(160, 0, 0), foot -> shoot(server.overworld(), foot, "shot", plain.getUUID()));
        if (net.minecraft.world.entity.EntityType.byString("createbigcannons:he_shell").isPresent()) siegeLog(op, plain, "shell", at.offset(200, 0, 0), foot -> shoot(server.overworld(), foot, "he_shell", plain.getUUID()));
        BlockPos rubble = at.offset(100, 5, 0);
        STEPS.add(() -> {
            op.setPos(rubble.getX() + 0.5, rubble.getY(), rubble.getZ() + 3.5);
            check(me.mss1r.siegeworks.gameplay.ballistics.SiegeBlockBreaker.placeBlock(server.overworld(), rubble, brick.defaultBlockState(), plain)
                    && server.overworld().getBlockState(rubble).is(brick), "debris comes to rest as a block");
        });
        written();
        STEPS.add(() -> {
            run(op, "ml rb t:5m r:5 a:block");
        });
        written();
        STEPS.add(() -> {
            check(server.overworld().getBlockState(rubble).isAir(), "the rollback clears debris: " + server.overworld().getBlockState(rubble) + " " + op.last());
            keep(at, false);
            server.getPlayerList().deop(op.getGameProfile());
        });
    }

    /** Walls of a siege come back too, and the log names the one who shot. */
    private static void siegeLog(Probe op, Probe gunner, String gun, BlockPos foot, java.util.function.ToIntFunction<BlockPos> attack) {
        int[] whole = new int[1], gone = new int[1];
        STEPS.add(() -> {
            server.getProfileCache().add(gunner.getGameProfile());
            op.setPos(foot.getX() + 0.5, foot.getY() + 2, foot.getZ() + 8.5);
            wall(server.overworld(), foot, brick);
            whole[0] = wall(server.overworld(), foot, null);
            gone[0] = attack.applyAsInt(foot);
            check(gone[0] > 0, "the " + gun + " breaks the wall: " + gone[0]);
        });
        written();
        STEPS.add(() -> {
            op.heard.clear();
            run(op, "ml l t:5m r:20 a:block");
        });
        written();
        STEPS.add(() -> {
            check(op.heardText("itest_mayor"), "the log knows who fired the " + gun + ": " + op.heard);
            run(op, "ml rb t:5m r:20 a:block");
        });
        written();
        STEPS.add(() -> {
            int back = wall(server.overworld(), foot, null);
            LOG.info("modlog {}: {} of {} gone, {} stand after the rollback", gun, gone[0], whole[0], back);
            check(back == whole[0], "the wall broken by the " + gun + " is whole again: " + back + " of " + whole[0] + ", " + op.last());
        });
    }

    /** The log writes and answers on a thread of its own, in real time; a server that catches up runs through any number of ticks meanwhile. */
    private static void written() {
        STEPS.add(() -> {
            try {
                Thread.sleep(1500);
            } catch (InterruptedException ex) {
                throw new IllegalStateException(ex);
            }
            wait = 5;
        });
    }

    /** A real player keeps the land around him loaded, a fake one does not. */
    private static void keep(BlockPos from, boolean loaded) {
        for (int x = (from.getX() >> 4) - 1; x <= (from.getX() + 210 >> 4) + 1; x++)
            for (int z = (from.getZ() >> 4) - 1; z <= (from.getZ() >> 4) + 1; z++) server.overworld().setChunkForced(x, z, loaded);
    }

    /** Every item of every creative tab, taken by one and by the stack: what the server refuses is a phantom in the hand. */
    private static void creative(Probe mayor) {
        ServerLevel level = server.overworld();
        Probe one = probe(level, "itest_creative", 1000, 70, 1000);
        var old = one.connection;
        var wire = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        List<Object> sent = new ArrayList<>();
        var real = new net.minecraft.server.network.ServerGamePacketListenerImpl(server, wire, one,
                net.minecraft.server.network.CommonListenerCookie.createInitial(one.getGameProfile(), false)) {
            @Override
            public void send(net.minecraft.network.protocol.Packet<?> packet) {
                sent.add(packet);
            }
        };
        one.inventoryMenu.setSynchronizer(new net.minecraft.world.inventory.ContainerSynchronizer() {
            public void sendInitialData(AbstractContainerMenu menu, net.minecraft.core.NonNullList<ItemStack> items, ItemStack carried, int[] data) { sent.add(items.get(36).copy()); }
            public void sendSlotChange(AbstractContainerMenu menu, int slot, ItemStack stack) { if (slot == 36) sent.add(stack.copy()); }
            public void sendCarriedChange(AbstractContainerMenu menu, ItemStack stack) {}
            public void sendDataChange(AbstractContainerMenu menu, int id, int value) {}
        });
        try {
            one.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            check(one.gameMode.isCreative(), "the creative mode");
            var space = new net.minecraft.world.item.CreativeModeTab.ItemDisplayParameters(level.enabledFeatures(), true, level.registryAccess());
            java.util.Set<String> refused = new java.util.TreeSet<>(), broken = new java.util.TreeSet<>();
            int taken = 0;
            for (var tab : net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB) {
                try {
                    tab.buildContents(space);
                } catch (Throwable client) {
                    broken.add(net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB.getKey(tab) + ": " + client);
                    continue;
                }
                for (ItemStack shown : List.copyOf(tab.getDisplayItems())) if (!shown.isEmpty()) for (int count : new int[] {1, shown.getMaxStackSize()}) {
                    ItemStack got = asked(real, one, shown.copyWithCount(count));
                    taken++;
                    if (!ItemStack.isSameItem(got, shown) || got.getCount() != count) refused.add(shown + " x" + count + " gave " + got);
                }
            }
            LOG.info("creative: {} stacks taken, refused {}, tabs that do not open on a server {}", taken, refused, broken);
            check(taken > 5000 && refused.isEmpty(), "every creative item reaches the server: " + taken + " taken, " + refused.size() + " refused");
            // a client that thinks the stack is bigger, and a client that is wrong about the mode
            ItemStack sword = new ItemStack(net.minecraft.world.item.Items.IRON_SWORD), stone = new ItemStack(net.minecraft.world.item.Items.STONE, 1);
            check(asked(real, one, sword.copyWithCount(5)).getCount() == 1, "a stack too big is cut, not lost: " + one.inventoryMenu.getSlot(36).getItem());
            check(sent.get(sent.size() - 1) instanceof ItemStack told && told.getCount() == 1, "and the client learns the real count");
            one.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            sent.clear();
            check(asked(real, one, stone).is(net.minecraft.world.item.Items.IRON_SWORD), "nothing is taken outside the creative mode");
            check(sent.stream().anyMatch(x -> x instanceof ItemStack told && told.is(net.minecraft.world.item.Items.IRON_SWORD)), "and the phantom is taken off the client: " + sent);
        } finally {
            one.connection = old;
            one.getInventory().clearContent();
        }
    }

    private static ItemStack asked(net.minecraft.server.network.ServerGamePacketListenerImpl real, Probe one, ItemStack stack) {
        var buf = new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), server.registryAccess(), net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
        var codec = net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket.STREAM_CODEC;
        try {
            codec.encode(buf, new net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket((short) 36, stack));
            real.handleSetCreativeModeSlot(codec.decode(buf));
        } catch (RuntimeException ex) {
            LOG.info("creative: {} does not travel: {}", stack, ex.toString());
            one.inventoryMenu.getSlot(36).set(ItemStack.EMPTY);
        } finally {
            buf.release();
        }
        return one.inventoryMenu.getSlot(36).getItem();
    }

    /** Each breed of DragN's horses has its own seat, on 24 and 25 December too. */
    private static void seats(Probe rider) {
        var horse = (net.minecraft.world.entity.Entity) spawn("dragnlivestock:o_horse", rider);
        java.util.Set<Double> heights = new java.util.TreeSet<>();
        var at = rider.position();
        try {
            var breed = java.util.Arrays.stream(horse.getClass().getMethods()).filter(m -> m.getName().equals("setBreed") && m.getParameterCount() == 1).findFirst().orElseThrow();
            mount(rider, horse);
            for (int i = 0; i < 28; i++) {
                breed.invoke(horse, i);
                horse.positionRider(rider);
                heights.add(Math.round((rider.getY() - horse.getY()) * 100) / 100.0);
            }
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        } finally {
            rider.stopRiding();
            horse.discard();
            rider.setPos(at);
        }
        check(heights.size() > 5 && heights.contains(0.46), "a pony's rider sits lower than a shire's, today " + java.time.LocalDate.now() + ": " + heights);
    }

    /** Runs what a packet does with ModLog's wrapper around it: fake players have no network. */
    private static void packet(Probe player, net.minecraft.network.protocol.Packet<?> packet, Runnable action) {
        try {
            ((Runnable) Class.forName("dev.nopox.modlog.container.ContainerTracker")
                    .getMethod("wrapPacket", net.minecraft.network.protocol.Packet.class, net.minecraft.network.PacketListener.class, Runnable.class)
                    .invoke(null, packet, player.connection, action)).run();
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /** Third-party Advanced Backups: one whole archive of this world, made while the server runs. */
    private static void backup(Console console) {
        Path[] zip = new Path[1];
        STEPS.add(() -> runConsole(console, "backup start"));
        for (int i = 0; i < 90; i++) STEPS.add(() -> { // at most a minute and a half
            if (zip[0] != null) {
                wait = 0;
                return;
            }
            wait = 20;
            try (var files = Files.walk(server.getServerDirectory().resolve("world-backups"))) {
                zip[0] = files.filter(f -> f.toString().endsWith(".zip") && !f.getFileName().toString().contains("incomplete")).findFirst().orElse(null);
            } catch (java.io.IOException ex) {
                LOG.info("no backups yet: {}", ex.toString());
            }
        });
        STEPS.add(() -> {
            check(zip[0] != null, "the backup is made");
            try (var archive = new java.util.zip.ZipFile(zip[0].toFile())) {
                List<String> names = archive.stream().map(e -> e.getName().replace('\\', '/')).toList();
                check(names.contains("level.dat") && names.stream().anyMatch(n -> n.contains("region/r.")) && names.stream().anyMatch(n -> n.endsWith("data/empirecraft_towns.dat")),
                        "the world, its land and our towns are in it: " + names.size() + " files, " + Files.size(zip[0]) + " bytes");
            } catch (java.io.IOException ex) {
                throw new IllegalStateException(ex);
            }
        });
    }

    /** Whether a country is a band goes by its name, so a new name makes it an ordinary country and back. */
    private static void rename(Probe leader, String name) {
        ua.empirecraft.townyforge.TownyForge.store().townOf(leader.getUUID()).name = name;
        call("ua.empirecraft.registry.StatsSync", "syncAll");
        check(Stats.view(Countries.of(leader.getUUID()).orElseThrow().id()).bandit() == name.startsWith("Розбійники"), "now called " + name);
    }

    /** /t menu of a band: its own pages on its own sheet, and nothing of a state. */
    private static void bandMenu(Probe chief) {
        STEPS.add(() -> {
            online(chief, true);
            var ledger = (ua.empirecraft.registry.core.Ledger) ledger();
            UUID wolves = Countries.of(chief.getUUID()).orElseThrow().id();
            Probe right = probe(server.overworld(), "itest_bandit0", -4000, 70, 4000);
            for (Probe p : List.of(chief, right)) server.getProfileCache().add(p.getGameProfile());
            run(chief, "t menu");
            check("EmpireCraft · Банда".equals(chief.menuTitle) && buttons(chief).equals(List.of(4, 10, 12, 14, 16, 22, 28, 30, 32, 34, 36, 38, 40, 42, 49)),
                    "the ataman's menu: " + chief.menuTitle + " " + buttons(chief));
            check(name(chief, 4).equals("Розбійники_Вовки") && lore(chief, 4).contains("Отаман: itest_chief") && lore(chief, 4).contains("Осавул: немає"), "the band's flag: " + lore(chief, 4));
            check(name(chief, 10).equals("Ватага: 8 / 8") && name(chief, 16).equals("Поразки: 0 / 2") && name(chief, 12).startsWith("Головорізи: "), "people and defeats: " + name(chief, 10) + ", " + name(chief, 16));
            check(name(chief, 22).equals("Набіг") && lore(chief, 22).contains("Сторожова вежа"), "the raid says what it lacks: " + lore(chief, 22));
            for (String word : List.of("Паспорт", "Папери", "Дипломатія", "Налаштування", "Титул", "Володіння"))
                for (int slot : buttons(chief)) check(!name(chief, slot).contains(word) && !lore(chief, slot).contains(word), "no «" + word + "» in a band's menu: " + slot);
            call("ua.empirecraft.registry.Menus", "openArchive", chief);
            check("EmpireCraft · Банда".equals(chief.menuTitle), "a state's pages lead back to the flag: " + chief.menuTitle);
            press(chief, "Набіг");
            check("EmpireCraft · Банда: Набіг: чиє село".equals(chief.menuTitle) && name(chief, 0).equals("Тестова_Русь"), "whose village: " + chief.menuTitle + " " + name(chief, 0));
            click(chief, 45);
            press(chief, "Награбоване");
            check("EmpireCraft · Банда: Награбоване".equals(chief.menuTitle), "the loot: " + chief.menuTitle);
            var raids = ledger.raids.stream().filter(r -> wolves.equals(r.attacker) && !r.phase.live() && r.phase != ua.empirecraft.registry.core.Raids.Phase.CANCELLED).toList();
            check(buttons(chief).size() == raids.size() + 3 && raids.stream().anyMatch(r -> r.phase == ua.empirecraft.registry.core.Raids.Phase.WON), "every raid of the band is there: " + buttons(chief));
            press(chief, "Село «Вишгород»");
            check(java.util.stream.IntStream.range(0, 9).anyMatch(i -> name(chief, i).equals("Село «Вишгород»") && lore(chief, i).contains("×") && lore(chief, i).contains("Держава: Тестова_Русь")), "with what was taken: " + lore(chief, 0));
            click(chief, 45);
            press(chief, "Лігво");
            check("EmpireCraft · Банда: Лігво".equals(chief.menuTitle) && name(chief, 4).equals("Лігво «Барліг»") && name(chief, 18).equals("Зареєструвати будівлю"),
                    "the lair: " + name(chief, 4) + " " + buttons(chief));
            click(chief, 18);
            check("EmpireCraft · Банда: Будівля лігва".equals(chief.menuTitle) && name(chief, 24).equals("Поселення: Барліг"), "the form knows the lair: " + chief.menuTitle + " " + name(chief, 24));
            run(chief, "t menu");
            click(chief, 28);
            check("EmpireCraft · Банда: Головорізи".equals(chief.menuTitle) && name(chief, 18).equals("Найняти головоріза") && name(chief, 19).equals("Лігво «Барліг»"), "cutthroats: " + buttons(chief) + " " + name(chief, 19));
            click(chief, 45);
            press(chief, "Клан");
            check("EmpireCraft · Банда: Клан".equals(chief.menuTitle) && name(chief, 18).equals("Союз банд"), "the clan has one paper: " + buttons(chief));
            // a common bandit sees less, the right hand of the ataman as much as he does
            online(right, true);
            run(right, "t menu");
            check(buttons(right).equals(List.of(4, 21, 23, 49)) && name(right, 21).startsWith("Ім'я") && name(right, 23).startsWith("Мітка"), "first a name and the mark: " + buttons(right));
            baptize(right);
            Papers.saveSignature(right, scribble());
            check(right.heardText("Мітку збережено"), "the mark is drawn: " + right.last());
            run(right, "t menu");
            check(buttons(right).equals(List.of(4, 10, 12, 14, 16, 30, 32, 34, 36, 40, 42, 49)), "a bandit's menu: " + buttons(right));
            run(chief, "t menu");
            click(chief, 36);
            check("EmpireCraft · Банда: Ватага".equals(chief.menuTitle) && name(chief, 0).equals("itest_chief") && lore(chief, 0).contains("Отаман."), "the gang: " + lore(chief, 0));
            press(chief, "itest_bandit0");
            check(buttons(chief).equals(List.of(4, 23, 24, 40, 45, 49)) && lore(chief, 4).contains("Розбійник."), "one bandit: " + buttons(chief) + " " + lore(chief, 4));
            click(chief, 24);
            check(Ranks.deputy(wolves).filter(right.getUUID()::equals).isPresent() && right.heardText("правою рукою: осавул"), "the ataman names his right hand: " + right.last());
            run(right, "t menu");
            check(buttons(right).size() == 15 && lore(right, 4).contains("Осавул: itest_bandit0"), "who leads the band with him: " + buttons(right));
            run(chief, "emc land deputy clear");
            online(right, false);
            online(chief, false);
            chief.closeContainer();
        });
    }

    private static String hint(Probe who, Object raid, Object place, int lead) {
        return (String) call("ua.empirecraft.registry.RaidShow", "hint", who, raid, place, 64, lead);
    }

    /** /t claim around a piece of land: the land inside joins the country by itself. */
    private static void pockets(Probe mayor) {
        STEPS.add(() -> {
            var store = ua.empirecraft.townyforge.TownyForge.store();
            var town = store.townOf(mayor.getUUID());
            var before = java.util.Set.copyOf(town.claims);
            var stood = mayor.position();
            // a ring of 5 by 5 without its corners: they may join by the corners of chunks
            int x = 700, z = 700;
            java.util.function.IntFunction<List<String>> ring = dx -> {
                List<String> out = new java.util.ArrayList<>();
                for (int i = 1; i <= 3; i++) for (int[] c : new int[][]{{i, 0}, {i, 4}, {0, i}, {4, i}}) out.add(ua.empirecraft.townyforge.TownStore.claimKey("minecraft:overworld", dx + c[0], z + c[1]));
                return out;
            };
            String last = ua.empirecraft.townyforge.TownStore.claimKey("minecraft:overworld", x + 2, z);
            town.claims.addAll(ring.apply(x));
            town.claims.remove(last);
            int size = town.claims.size();
            long cost = ua.empirecraft.townyforge.Provisions.dailyCost(town, 0, 30);
            mayor.setPos(x * 16 + 40, 100, z * 16 + 8);
            run(mayor, "town claim");
            check(town.claims.contains(last) && town.claims.size() == size + 10 && mayor.heardText("Коло замкнено! Земля всередині теж ваша: ще 9 чанк."),
                    "a closed ring gives the 9 chunks inside: " + (town.claims.size() - size) + " " + mayor.last());
            long now = ua.empirecraft.townyforge.Provisions.dailyCost(town, 0, 30);
            check(now == cost / size * (size + 10) && mayor.heardText("Провізія держави:"), "and they are fed like any other: " + cost + " -> " + now);

            var wolves = store.towns.values().stream().filter(o -> o != town && !ua.empirecraft.townyforge.api.Stats.view(o.id).bandit()).findFirst().orElseThrow();
            int far = 720;
            String gap = ua.empirecraft.townyforge.TownStore.claimKey("minecraft:overworld", far + 2, z), theirs = ua.empirecraft.townyforge.TownStore.claimKey("minecraft:overworld", far + 2, z + 2);
            town.claims.addAll(ring.apply(far));
            town.claims.remove(gap);
            wolves.claims.add(theirs);
            size = town.claims.size();
            mayor.setPos(far * 16 + 40, 100, z * 16 + 8);
            run(mayor, "town claim");
            check(town.claims.size() == size + 1 && wolves.claims.contains(theirs) && mayor.heardText("всередині є чужа земля"), "a ring around a neighbour takes nothing: " + mayor.last());
            wolves.claims.remove(theirs);
            town.claims.clear();
            town.claims.addAll(before);
            mayor.setPos(stood);
        });
    }

    /** «Жителі» and /t rights, guest, kick: what residents, guests and strangers may do on the country's land. */
    private static void residents(Probe mayor, Console console) {
        var no = net.neoforged.neoforge.common.util.TriState.FALSE;
        STEPS.add(() -> {
            var level = mayor.serverLevel();
            UUID country = Countries.of(mayor.getUUID()).orElseThrow().id();
            Probe settler = probe(server.overworld(), "itest_settler", 1000, 70, 1000), guest = probe(server.overworld(), "itest_guest", 1000, 70, 1000);
            for (Probe one : List.of(settler, guest)) {
                server.getProfileCache().add(one.getGameProfile());
                online(one, true);
                baptize(one);
                Papers.saveSignature(one, scribble());
            }
            online(mayor, true);
            // the middle of the chunk: two steps from its edge may be no man's land
            BlockPos at = new BlockPos((mayor.getBlockX() & ~15) + 8, 230, (mayor.getBlockZ() & ~15) + 8), chest = at.offset(2, 0, 0), door = at.offset(0, 0, 2), stone = at.offset(2, 0, 2);
            check(ua.empirecraft.townyforge.TownyForge.townAt(level, at) != null && ua.empirecraft.townyforge.TownyForge.townAt(level, at).id.equals(country), "the test stands on the country's land");
            for (Probe one : List.of(settler, guest)) one.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 1.5);
            level.setBlockAndUpdate(chest, net.minecraft.world.level.block.Blocks.BARREL.defaultBlockState());
            level.setBlockAndUpdate(door, net.minecraft.world.level.block.Blocks.OAK_FENCE_GATE.defaultBlockState());
            level.setBlockAndUpdate(stone, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            var cow = (net.minecraft.world.entity.Entity) spawn("dragnlivestock:o_cow", mayor);
            cow.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);

            boolean[] may = {breaks(settler, stone), opens(settler, chest), opens(settler, door), strikes(settler, cow)};
            check(!may[0] && !may[1] && !may[2] && !may[3], "a stranger touches nothing: " + java.util.Arrays.toString(may) + " at " + at + ", the cow " + cow);
            run(settler, "town new Чужа_Держава");
            check(Countries.of(settler.getUUID()).isEmpty() && settler.heardText("вже належить державі «Тестова_Русь»"), "one piece of land, one country: " + settler.last());
            openTown(settler);
            check(buttons(settler).equals(List.of(20, 22, 24, 49)) && lore(settler, 22).contains("чужій землі"), "nor from the menu: " + buttons(settler) + lore(settler, 22));
            strangers(mayor, settler, level, at, chest, door, stone, cow);
            openTown(mayor);
            press(mayor, "Жителі");
            check("EmpireCraft · Жителі".equals(mayor.menuTitle) && name(mayor, 47).equals("Прийняти") && name(mayor, 51).equals("Права всіх жителів"), "the page of residents: " + mayor.menuTitle + buttons(mayor));
            press(mayor, "Прийняти");
            check("EmpireCraft · Прийняти жителя".equals(mayor.menuTitle), "who may be taken in: " + mayor.menuTitle);
            press(mayor, "itest_settler");
            check(Countries.of(settler.getUUID()).filter(c -> c.id().equals(country)).isPresent() && settler.heardText("Вас прийнято до держави"), "taken in from the menu: " + settler.last());
            check("EmpireCraft · Жителі".equals(mayor.menuTitle), "and back to the list: " + mayor.menuTitle);

            // at first a resident may do everything on the land but take people in and claim
            check(breaks(settler, stone) && opens(settler, chest) && opens(settler, door) && strikes(settler, cow) && places(settler, stone, "minecraft:stone") != no, "a resident lives freely");
            run(settler, "town claim");
            check(settler.heardText("Розширювати землі може глава держави"), "but does not claim land: " + settler.last());
            run(settler, "town add itest_guest");
            check(Countries.of(guest.getUUID()).isEmpty(), "nor take people in: " + settler.last());
            run(settler, "town rights all build off");
            check(Rights.common(country, Rights.Right.BUILD), "nor set rights: " + settler.last());
            run(settler, "town kick itest_mayor");
            check(Countries.of(mayor.getUUID()).isPresent(), "nor turn the leader out: " + settler.last());

            run(mayor, "town rights all build off");
            check(!breaks(settler, stone) && places(settler, stone, "minecraft:stone") == no && places(settler, stone, "minecraft:water_bucket") == no && opens(settler, chest)
                    && settler.heardText("будувати й ламати заборонено"), "without the right to build: " + settler.last());
            check(breaks(mayor, stone) && opens(settler, stone), "the leader builds on");
            check(uses(settler, "minecraft:bread") && uses(settler, "minecraft:bow") && !uses(settler, "minecraft:water_bucket"), "the resident eats and shoots at home but pours no water: " + ua.empirecraft.townyforge.TownyForge.townAt(level, settler.blockPosition()));
            run(mayor, "town rights itest_settler build on");
            check(breaks(settler, stone) && settler.heardText("Ваші права в державі"), "one person may be trusted more: " + settler.last());
            run(mayor, "town rights itest_settler build default");
            check(!breaks(settler, stone), "or be as everybody again");
            run(mayor, "town rights all build on");

            // the same in the menu
            press(mayor, "itest_settler");
            check("EmpireCraft · Житель".equals(mayor.menuTitle) && buttons(mayor).equals(List.of(4, 19, 20, 21, 23, 24, 25, 40, 45, 49)), "one resident: " + buttons(mayor));
            check(lore(mayor, 4).contains("Settlerенко Тест") && lore(mayor, 23).contains("✔ Скрині") && lore(mayor, 23).contains("✘ Розширювати"), "who it is and what is allowed: " + lore(mayor, 4) + " / " + lore(mayor, 23));
            press(mayor, "Права");
            check("EmpireCraft · Права жителя".equals(mayor.menuTitle) && buttons(mayor).equals(List.of(4, 19, 20, 21, 22, 23, 24, 25, 45, 49)), "personal rights: " + buttons(mayor));
            press(mayor, "✔ Скрині");
            check(!opens(settler, chest) && opens(settler, door) && name(mayor, 21).startsWith("✘ Скрині"), "the chests are closed for one person: " + name(mayor, 21));
            press(mayor, "✘ Скрині");
            check(opens(settler, chest) && Rights.personal(country, settler.getUUID(), Rights.Right.CHESTS) == null, "and open again");
            press(mayor, "✔ Тварини");
            check(!strikes(settler, cow), "somebody else's cow");
            press(mayor, "✘ Приймати");
            openTown(settler);
            press(settler, "Жителі");
            press(settler, "Прийняти");
            press(settler, "itest_guest");
            check(Countries.of(guest.getUUID()).filter(c -> c.id().equals(country)).isPresent(), "a resident with the right takes people in: " + settler.last());
            check(!buttons(settler).contains(51), "but the rights stay with the leader: " + buttons(settler));
            press(settler, "itest_mayor");
            check(buttons(settler).equals(List.of(4, 19, 45, 49)) && name(settler, 19).startsWith("Володіння: "), "a resident only looks: " + buttons(settler));
            press(settler, "Володіння");
            check("EmpireCraft · Володіння жителя".equals(settler.menuTitle) && (((ua.empirecraft.registry.core.Ledger) ledger()).settlementByName("Острог") == null || !name(settler, 0).isEmpty()), "what the leader holds: " + name(settler, 0) + " " + lore(settler, 0));
            settler.closeContainer();

            // common rights in the menu
            openTown(mayor);
            press(mayor, "Жителі");
            press(mayor, "Права всіх");
            press(mayor, "✔ Скрині");
            check("EmpireCraft · Права жителів".equals(mayor.menuTitle) && !opens(settler, chest) && !Rights.common(country, Rights.Right.CHESTS), "the chests are closed for everybody: " + mayor.menuTitle);

            // land, a permit and the office go with the resident
            var ledger = (ua.empirecraft.registry.core.Ledger) ledger();
            var fort = ledger.settlementByName("Острог");
            UUID before = fort == null ? null : fort.lord; // with ITEST_ONLY there is no fort
            if (fort != null) {
                fort.lord = settler.getUUID();
                resident(mayor, "itest_settler");
                check(name(mayor, 19).equals("Володіння: " + ua.empirecraft.registry.core.Lands.holdings(ledger, country, settler.getUUID()).size()) && !name(mayor, 19).endsWith(" 0"), "his land is counted: " + name(mayor, 19));
                press(mayor, "Володіння");
                check(java.util.stream.IntStream.range(0, 9).anyMatch(i -> name(mayor, i).equals("Острог")), "and shown: " + name(mayor, 0) + ", " + name(mayor, 1));
            }
            resident(mayor, "itest_settler");
            press(mayor, "Вигнати");
            check(name(mayor, 40).contains("ще раз") && Countries.of(settler.getUUID()).isPresent(), "the first press only asks: " + name(mayor, 40));
            press(mayor, "Вигнати");
            check(Countries.of(settler.getUUID()).isEmpty() && settler.heardText("Вас вигнали з держави"), "the second turns him out: " + settler.last());
            check(!breaks(settler, stone) && !opens(settler, door), "and the land is closed to him");
            call("ua.empirecraft.registry.StatsSync", "syncAll");
            if (fort != null) {
                check(!settler.getUUID().equals(fort.lord), "his land goes back to the leader: " + fort.lord);
                fort.lord = before;
            }

            // a guest is no resident, but may act
            run(mayor, "town kick itest_guest");
            check(Countries.of(guest.getUUID()).isEmpty() && !breaks(guest, stone), "turned out by command: " + guest.last());
            run(mayor, "town guest add itest_guest");
            check(breaks(guest, stone) && opens(guest, chest) && opens(guest, door) && Countries.of(guest.getUUID()).isEmpty(), "a guest acts on the land: " + mayor.last());
            run(mayor, "town rights itest_guest doors off");
            check(!opens(guest, door) && breaks(guest, stone), "within limits: " + mayor.last());
            run(guest, "town here");
            check(guest.heardText("Земля: Тестова_Русь") && guest.heardText("✘ Двері"), "/t here tells him: " + guest.last());
            run(mayor, "town guest add itest_settler");
            run(mayor, "town guest remove itest_settler");
            check(!breaks(settler, stone) && breaks(guest, stone), "a guest no more: " + mayor.last());

            for (String command : List.of("residents", "help", "rights", "guest")) run(mayor, "town " + command);
            check(mayor.heardText("❖ Жителі: ") && mayor.heardText("Команди держави") && mayor.heardText("Гості: itest_guest"), "lists in the chat: " + mayor.last());
            run(mayor, "town say Збір на площі");
            check(mayor.heardText("[Тестова_Русь] itest_mayor: Збір на площі"), "/t say: " + mayor.last());

            run(mayor, "t rights strangers doors on"); // the restart must remember it
            runConsole(console, "emc name clear itest_settler");
            check(!People.named(settler.getUUID()) && console.heardText("itest_settler"), "the administration takes a bad name away: " + console.heard.getLast());
            for (BlockPos block : List.of(chest, door, stone)) level.setBlockAndUpdate(block, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            cow.discard();
            mayor.closeContainer();
            for (Probe one : List.of(settler, guest, mayor)) online(one, false);
        });
    }

    /** What people from outside may do: open doors if the leader says so, and never touch the machines of Create. */
    private static void strangers(Probe mayor, Probe stranger, ServerLevel level, BlockPos at, BlockPos chest, BlockPos door, BlockPos stone, net.minecraft.world.entity.Entity cow) {
        UUID country = Countries.of(mayor.getUUID()).orElseThrow().id();
        BlockPos lever = at.offset(-2, 0, 2), motor = at.offset(-2, 0, 0);
        level.setBlockAndUpdate(lever, net.minecraft.world.level.block.Blocks.LEVER.defaultBlockState());
        openTown(mayor);
        press(mayor, "Жителі");
        press(mayor, "Права всіх");
        press(mayor, "✘ Двері для всіх чужих");
        check(Rights.openDoors(country) && name(mayor, 31).startsWith("✔"), "the leader opens the doors for everybody: " + name(mayor, 31));
        check(opens(stranger, door) && places(stranger, door, "minecraft:stone") == net.neoforged.neoforge.common.util.TriState.FALSE && !opens(stranger, chest) && !opens(stranger, lever) && !breaks(stranger, stone)
                && !breaks(stranger, door) && !strikes(stranger, cow), "strangers open doors and nothing else");
        run(stranger, "t here");
        check(stranger.heardText("(лише двері)"), "/t here says so: " + stranger.last());
        run(stranger, "t rights strangers doors off");
        check(Rights.openDoors(country), "only the leader decides: " + stranger.last());
        run(mayor, "t rights strangers doors off");
        check(!Rights.openDoors(country) && !opens(stranger, door), "and closes them again: " + mayor.last());
        run(stranger, "t");
        check(stranger.heardText("Ви ще не в державі") && stranger.heardText("[Заснувати]"), "/t of a man without a country: " + stranger.last());
        run(mayor, "t");
        check(mayor.heardText("❖ Тестова_Русь ❖") && mayor.heardText("Жителів: ") && mayor.heardText("[Права]"), "/t of a country: " + mayor.last());

        // machines
        level.setBlockAndUpdate(motor, net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("create:creative_motor")).defaultBlockState());
        var engine = (com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity) level.getBlockEntity(motor);
        engine.initialize();
        java.util.function.BiConsumer<Probe, Integer> turn = (who, speed) -> new com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsPacket(motor, 0, speed, null, top(motor), net.minecraft.core.Direction.UP, false, 0).handle(who);
        int before = engine.generatedSpeed.getValue();
        check(!opens(stranger, motor) && !breaks(stranger, motor), "a stranger's hand off the motor");
        stranger.heard.clear();
        turn.accept(stranger, 77);
        check(engine.generatedSpeed.getValue() == before, "his packet changes nothing: " + before + " -> " + engine.generatedSpeed.getValue());
        Rights.invite(country, mayor.getUUID(), stranger.getUUID());
        check(opens(stranger, motor), "a guest runs the machines");
        stranger.setPos(motor.getX() + 0.5, motor.getY(), motor.getZ() + 1.5);
        turn.accept(stranger, 33);
        check(Math.abs(engine.generatedSpeed.getValue()) == 33, "and his packet counts: " + engine.generatedSpeed.getValue());
        Rights.set(country, mayor.getUUID(), stranger.getUUID(), Rights.Right.MACHINES, false);
        turn.accept(stranger, 44);
        check(Math.abs(engine.generatedSpeed.getValue()) == 33 && !opens(stranger, motor) && opens(stranger, chest), "unless that one right is taken away");
        Rights.dismiss(country, mayor.getUUID(), stranger.getUUID());
        var parcel = (net.minecraft.world.entity.Entity) spawn("create:package", mayor);
        parcel.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        check(!strikes(stranger, parcel) && strikes(mayor, parcel), "packages lie untouched");
        parcel.discard();

        // a drill on nobody's land beside the border
        var store = ua.empirecraft.townyforge.TownyForge.townAt(level, at);
        BlockPos outside = null;
        for (int d = 1; d < 400 && outside == null; d++) if (ua.empirecraft.townyforge.TownyForge.townAt(level, at.offset(d, 0, 0)) == null) outside = at.offset(d, 0, 0);
        check(store != null && outside != null && ua.empirecraft.townyforge.TownyForge.townAt(level, outside.west()) == store, "the border: " + outside);
        var drillBlock = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("create:mechanical_drill"));
        var facing = net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;
        level.setBlockAndUpdate(outside, drillBlock.defaultBlockState().setValue(facing, net.minecraft.core.Direction.WEST));
        level.setBlockAndUpdate(outside.west(2), drillBlock.defaultBlockState().setValue(facing, net.minecraft.core.Direction.WEST));
        try {
            Field aim = com.simibubi.create.content.kinetics.base.BlockBreakingKineticBlockEntity.class.getDeclaredField("breakingPos");
            aim.setAccessible(true);
            var rock = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
            var foreign = (com.simibubi.create.content.kinetics.base.BlockBreakingKineticBlockEntity) level.getBlockEntity(outside);
            aim.set(foreign, outside.west());
            boolean across = foreign.canBreak(rock, 1.5F);
            aim.set(foreign, outside.east());
            boolean own = foreign.canBreak(rock, 1.5F);
            var home = (com.simibubi.create.content.kinetics.base.BlockBreakingKineticBlockEntity) level.getBlockEntity(outside.west(2));
            aim.set(home, outside.west(3));
            check(!across && own && home.canBreak(rock, 1.5F), "a drill does not dig over the border: " + across + " " + own);
            // every way into Create that no event sees is watched: the mixins have found their methods
            for (String type : List.of("com.simibubi.create.content.contraptions.AbstractContraptionEntity", "com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity",
                    "com.simibubi.create.content.redstone.link.controller.LinkedControllerPacketBase", "com.simibubi.create.content.trains.entity.TrainRelocationPacket",
                    "com.simibubi.create.content.contraptions.elevator.ElevatorTargetFloorPacket", "com.simibubi.create.content.contraptions.glue.SuperGlueRemovalPacket",
                    "com.simibubi.create.content.contraptions.glue.SuperGlueSelectionPacket", "com.simibubi.create.content.contraptions.wrench.RadialWrenchMenuSubmitPacket",
                    "com.simibubi.create.content.contraptions.sync.ContraptionInteractionPacket", "com.simibubi.create.content.logistics.packagePort.PackagePortPlacementPacket",
                    "com.simibubi.create.content.logistics.depot.EjectorPlacementPacket", "com.simibubi.create.content.logistics.depot.EjectorElytraPacket",
                    "com.simibubi.create.content.equipment.clipboard.ClipboardEditPacket", "com.simibubi.create.content.equipment.toolbox.ToolboxEquipPacket",
                    "com.simibubi.create.content.equipment.toolbox.ToolboxDisposeAllPacket", "com.simibubi.create.content.equipment.extendoGrip.ExtendoGripInteractionPacket",
                    "com.simibubi.create.content.kinetics.mechanicalArm.ArmPlacementPacket", "rbasamoyai.createbigcannons.network.ServerboundSetFixedCannonMountValuePacket",
                    "rbasamoyai.createbigcannons.network.ServerboundUseWelderPacket", "com.enzonic.aeronauticswinds.network.SailLoftEditPayload",
                    "com.enzonic.aeronauticswinds.network.RiggingLinePayload", "com.enzonic.aeronauticswinds.network.ClimateSensorSettingsPayload"))
                check(java.util.Arrays.stream(Class.forName(type).getDeclaredMethods()).anyMatch(m -> m.getName().contains("townyforge$")), "the land is asked by " + type);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
        for (BlockPos block : List.of(lever, motor, outside, outside.west(2))) level.setBlockAndUpdate(block, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        stranger.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 1.5);
    }

    /** The page of one resident, from the start. */
    private static void resident(Probe player, String who) {
        openTown(player);
        press(player, "Жителі");
        press(player, who);
    }

    /** Titles, land, permits and the deputy: every role sees its own menu and may do only its own things. */
    private static void lands(Probe mayor, Probe chief, Console console, int[] ids) {
        Probe[] p = new Probe[1];
        int[] at = new int[3];
        STEPS.add(() -> {
            var ledger = (ua.empirecraft.registry.core.Ledger) ledger();
            at[0] = ledger.settlementByName("Острог").id;
            at[1] = ledger.settlementByName("Слобода").id;
            Probe lord = p[0] = probe(server.overworld(), "itest_lord", 1000, 70, 1000);
            server.getProfileCache().add(lord.getGameProfile());
            online(lord, true);
            run(mayor, "town add itest_lord");
            openTown(lord);
            check(buttons(lord).equals(List.of(4, 21, 23, 49)), "a newcomer begins with a name and a signature: " + buttons(lord));
            baptize(lord);
            Papers.saveSignature(lord, scribble());
            openTown(lord);
            check(buttons(lord).equals(List.of(4, 30, 34, 37, 39, 43, 49)), "a commoner has his empty estate, provisions, the passport and papers: " + buttons(lord));
            check(lore(lord, 4).contains("Смерд Тестова_Русь") && lore(lord, 4).contains("Київ"), "the commoner's title and the main city: " + lore(lord, 4));
            clearCooldown();
            run(lord, "emc buildings building " + at[1] + " well at 1760 70 1010");
            check(idFrom(lord.last()) == 0 && lord.heardText("реєструє його власник"), "a commoner registers nothing: " + lord.last());
            run(lord, "emc land grant " + at[0] + " itest_lord");
            check(lord.heardText("Володіння роздає"), "nobody gives land to himself: " + lord.last());
            openTown(mayor);
            check(buttons(mayor).equals(List.of(4, 10, 12, 14, 16, 28, 30, 32, 34, 37, 39, 41, 43, 49)), "the tsar's menu: " + buttons(mayor));
            press(mayor, "Володіння");
            check(name(mayor, 0).equals("Київ") && buttons(mayor).size() >= 5, "the whole country as a tree: " + buttons(mayor));
            openTown(mayor);
            press(mayor, "Жителі");
            check(lore(mayor, 0).contains("Цар Тестова_Русь"), "the tsar comes first: " + lore(mayor, 0));
            press(mayor, "itest_lord");
            press(mayor, "Надати володіння");
            press(mayor, "Острог");
            check(Ranks.describe(lord.getUUID()).startsWith("Смерд"), "an unsigned charter gives nothing: " + Ranks.describe(lord.getUUID()));
            UUID charter = sheet(mayor, Diplomacy.CHARTER.get());
            check(Papers.view(mayor, charter).text().contains("itest_lord") && Papers.view(mayor, charter).canSignA(), "the charter names the count: " + Papers.view(mayor, charter).text());
            hand(mayor, lord, charter);
            Papers.act(lord, charter, Papers.SIGN, "A", "");
            check(lord.heardText("Грамоту підписує глава"), "nobody signs his own charter: " + lord.last());
            hand(lord, mayor, charter);
            Papers.act(mayor, charter, Papers.SIGN, "A", Papers.view(mayor, charter).text());
            check(Ranks.describe(lord.getUUID()).equals("Граф Острог") && lord.heardText("Ви тепер володієте «Острог»"), "a fortress makes a count: " + Ranks.describe(lord.getUUID()));
            openTown(lord);
            check(buttons(lord).equals(List.of(4, 10, 12, 14, 16, 28, 30, 34, 37, 39, 43, 49)), "the count's menu: " + buttons(lord));
            press(lord, "Володіння");
            check(name(lord, 0).equals("Острог") && name(lord, 1).equals("Слобода") && lore(lord, 1).contains("через «Острог»"),
                    "the fortress with its village: " + lore(lord, 1));
            press(lord, "Слобода");
            press(lord, "Ресурси й скрині");
            check("EmpireCraft · Село: ресурси й скрині".equals(lord.menuTitle), "the count runs his village: " + lord.menuTitle);
            clearCooldown();
            run(lord, "emc buildings building " + at[1] + " well at 1760 70 1010");
            at[2] = idFrom(lord.last());
            check(at[2] > 0, "the count registers buildings in his village: " + lord.last());
            run(lord, "emc buildings withdraw " + at[2]);
            clearCooldown();
            run(lord, "emc buildings building " + ids[0] + " court at 1000 70 1120");
            check(idFrom(lord.last()) == 0 && lord.heardText("Будівлі в «Київ» реєструє"), "but not in the city above him: " + lord.last());
            online(lord, false);
        });
        STEPS.add(() -> {
            Probe lord = p[0];
            online(lord, true);
            run(mayor, "emc land grant " + ids[0] + " itest_lord");
            UUID charter = sheet(mayor, Diplomacy.CHARTER.get());
            Papers.act(mayor, charter, Papers.SIGN, "A", Papers.view(mayor, charter).text());
            check(Papers.view(mayor, charter).status().startsWith("Грамота чинна"), "the signed charter: " + Papers.view(mayor, charter).status());
            // the prince asks for a count: only the ruler's signature makes him one
            Deeds.petition(lord);
            UUID plea = sheet(lord, Diplomacy.PETITION.get());
            String village = Papers.view(lord, plea).kinds().stream().filter(k -> k.contains("Слобода")).findFirst().orElseThrow();
            Papers.act(lord, plea, Papers.KIND, village, "");
            check(Papers.view(lord, plea).nations().isEmpty() && Papers.view(lord, plea).nationB().isEmpty(), "nobody else lives here to be a count: " + Papers.view(lord, plea).nations());
            Papers.act(lord, plea, Papers.SIGN, "A", "");
            check(lord.heardText("Оберіть стрілками, чого просите"), "a petition for nobody is not signed: " + lord.last());
            check(Ranks.describe(lord.getUUID()).equals("Князь Київ"), "a city makes a prince: " + Ranks.describe(lord.getUUID()));
            run(lord, "emc land title prince Самозванець");
            check(lord.heardText("лише глава держави"), "only the tsar renames titles: " + lord.last());
            run(mayor, "emc land title prince великий князь");
            run(lord, "town title");
            check(Ranks.describe(lord.getUUID()).equals("Великий князь Київ") && lord.heardText("Великий князь Київ"), "the country's own title: " + lord.last());
            run(mayor, "emc land title prince 1234");
            check(mayor.heardText("Титул це 2-20 літер"), "a title is made of letters: " + mayor.last());
            // the deputy: the tsar's menu, treaty papers, but no settings
            openTown(mayor);
            press(mayor, "Жителі");
            press(mayor, "itest_lord");
            press(mayor, "Призначити");
            UUID country = Countries.of(mayor.getUUID()).orElseThrow().id();
            check(Ranks.deputy(country).filter(lord.getUUID()::equals).isPresent() && lord.heardText("довірена особа"), "the deputy is appointed: " + lord.last());
            openTown(lord);
            check(buttons(lord).equals(buttons(mayor(mayor))), "the deputy has the tsar's menu: " + buttons(lord));
            press(lord, "Жителі");
            press(lord, "itest_lord");
            check(!buttons(lord).contains(24), "the deputy appoints no deputy: " + buttons(lord));
            run(lord, "emc land deputy clear");
            check(lord.heardText("призначає лише глава"), "nor by command: " + lord.last());
            lord.getInventory().clearContent();
            Papers.giveBlank(lord);
            check(paperIn(lord) != null, "the deputy writes treaties: " + lord.last());
            // the deputy issues a passport for himself; he may show it, sign it, and it goes stale with a new one
            lord.getInventory().clearContent();
            check(!Deeds.hasPassport(lord.getUUID()), "no passport yet");
            Deeds.passport(lord, lord.getUUID());
            UUID passport = sheet(lord, Diplomacy.PASSPORT.get());
            DocView seen = Papers.view(lord, passport);
            check(seen.lines().containsAll(List.of("Прізвище|Lordенко", "Ім'я|Тест", "По батькові|Тестович", "Ігровий нік|itest_lord")) && seen.lines().stream().noneMatch(l -> l.startsWith("Альянс")) && seen.lines().contains("Держава|Тестова_Русь") && seen.canSignA() && seen.stamps().isEmpty(), "the passport: " + seen.lines());
            Papers.act(lord, passport, Papers.SIGN, "A", "");
            check(Papers.view(lord, passport).sigA().length == Ink.BYTES && Deeds.hasPassport(lord.getUUID()), "its bearer signs it: " + lord.last());
            Seals.save(mayor, sign(2), true); // the earlier one went with the inventory a step ago
            Deeds.passport(mayor, lord.getUUID());
            UUID fresh = sheet(mayor, Diplomacy.PASSPORT.get());
            check(Papers.view(mayor, fresh).stamps().size() == 1 && Papers.view(lord, passport).status().contains("недійсний"), "a new passport has the seal and ends the old one: "
                    + Papers.view(lord, passport).status());
            Papers.act(mayor, fresh, Papers.SIGN, "A", "");
            check(mayor.heardText("Паспорт підписує лише його власник"), "nobody else signs it: " + mayor.last());
            // the archive keeps every paper in force
            openTown(mayor);
            press(mayor, "Папери");
            press(mayor, "Архів");
            check(name(mayor, 22).equals("Архіву ще немає"), "no archive building, no archive: " + name(mayor, 22));
            country(mayor, "building:town_hall", "building:archive", "diplomacy");
            openTown(mayor);
            press(mayor, "Папери");
            press(mayor, "Архів");
            var kept = Deeds.archive(Countries.of(mayor.getUUID()).orElseThrow().id()).stream().map(Deeds.Entry::title).toList();
            check(kept.contains("Мирний договір") && kept.contains("Жалувана грамота") && kept.contains("Паспорт") && name(mayor, 0).equals(kept.get(0)), "the archive: " + kept);
            mayor.closeContainer();
            mayor.getInventory().clearContent();
            Papers.act(mayor, charter, Papers.COPY, "1", "");
            check(Papers.isCopy(mayor.getInventory().getItem(0)) || paperIn(mayor) != null, "a copy straight from the archive: " + mayor.last());
            check(!Papers.view(mayor, charter).canSignA() && !Papers.view(chief, charter).canCopy(), "strangers get none");
            // a free sheet: any seal, any signature, any heading, and nobody is told
            Seals.save(chief, sign(6), false);
            Deeds.letter(chief);
            UUID letter = null;
            for (int i = 0; i < chief.getInventory().getContainerSize(); i++) {
                UUID found = Papers.docId(chief.getInventory().getItem(i));
                if (found != null && chief.getInventory().getItem(i).getHoverName().getString().equals("Грамота")) letter = found;
            }
            Papers.act(chief, letter, Papers.KIND, "Договір", "Русь платить Вовкам данину.");
            stamp(chief, letter);
            stamp(chief, letter);
            Papers.act(chief, letter, Papers.SIGN, "A", "Русь платить Вовкам данину.");
            Papers.act(chief, letter, Papers.SIGN, "B", "", scribble());
            seen = Papers.view(chief, letter);
            check(seen.heading().equals("ДОГОВІР") && seen.stamps().size() == 2 && seen.sigB().length == Ink.BYTES && seen.signerA().isEmpty() && seen.status().isEmpty(),
                    "a forged treaty says nothing about itself: " + seen.status());
            // an adviser from before 1.3.0 becomes the deputy
            run(mayor, "emc land deputy clear");
            check(Ranks.deputy(country).isEmpty(), "dismissed");
            var data = (ua.empirecraft.diplomacy.DiploData) call("ua.empirecraft.diplomacy.Papers", "data");
            UUID nation = Countries.of(mayor.getUUID()).orElseThrow().nation();
            data.advisers.put(nation, new java.util.LinkedHashMap<>(java.util.Map.of(lord.getUUID(), "itest_lord")));
            call("ua.empirecraft.diplomacy.Papers", "adoptAdvisers");
            check(Ranks.deputy(country).isPresent() && data.advisers.isEmpty(), "an old adviser is the deputy now");
            run(mayor, "emc land deputy clear");
            online(lord, false);
        });
        STEPS.add(() -> {
            Probe lord = p[0];
            online(lord, true);
            run(mayor, "emc land revoke " + ids[0]);
            run(mayor, "emc land revoke " + at[0]);
            // a commoner's petition: written, carried to the tsar, signed by him
            lord.getInventory().clearContent();
            mayor.getInventory().clearContent();
            check(Ranks.describe(lord.getUUID()).equals("Смерд Тестова_Русь"), "revoked: " + Ranks.describe(lord.getUUID()));
            openTown(lord);
            press(lord, "Папери");
            press(lord, "Чолобитна");
            UUID plea = sheet(lord, Diplomacy.PETITION.get());
            Papers.act(lord, plea, Papers.KIND, Papers.view(lord, plea).kinds().stream().filter(k -> k.contains("Слобода")).findFirst().orElseThrow(), "");
            check(Papers.view(lord, plea).text().contains("Граф Слобода") && Papers.view(lord, plea).nationB().equals("itest_lord"), "the plea writes itself: " + Papers.view(lord, plea).text());
            Papers.act(lord, plea, Papers.SIGN, "A", Papers.view(lord, plea).text());
            Papers.act(lord, plea, Papers.SIGN, "B", "");
            check(lord.heardText("Справа підписує глава") && Ranks.describe(lord.getUUID()).startsWith("Смерд"), "no granting to oneself: " + lord.last());
            hand(lord, mayor, plea);
            Papers.act(mayor, plea, Papers.SIGN, "B", "");
            check(mayor.heardText("Прохання вволено") && Ranks.describe(lord.getUUID()).equals("Граф Слобода"), "the tsar's signature grants it: " + mayor.last());
            run(mayor, "emc land revoke " + at[1]);
            check(Ranks.describe(lord.getUUID()).equals("Смерд Тестова_Русь"), "without land a commoner again: " + Ranks.describe(lord.getUUID()));
            titles(mayor, lord);
            forms(mayor, lord, chief);
            names(mayor, lord);
            // a permit: may register a village under the fortress, owns nothing
            openTown(mayor);
            press(mayor, "Володіння");
            press(mayor, "Острог");
            press(mayor, "Дозволи");
            press(mayor, "itest_lord");
            check(lord.heardText("Вам дозволено реєструвати села під «Острог»"), "the permit is announced: " + lord.last());
            openTown(lord);
            check(buttons(lord).equals(List.of(4, 28, 30, 34, 37, 39, 43, 49)), "a permit opens the registry: " + buttons(lord));
            clearCooldown();
            run(lord, "emc buildings settlement village under " + at[0] + " at 1600 70 1250 Дозволене");
            int id = idFrom(lord.last());
            check(id > 0, "a village under the permitted fortress: " + lord.last());
            run(lord, "emc buildings withdraw " + id);
            clearCooldown();
            run(lord, "emc buildings settlement fortress under " + ids[0] + " at 1000 70 1400 Самовільна");
            check(idFrom(lord.last()) == 0 && lord.heardText("не ваше володіння"), "no permit for the city: " + lord.last());
            // who leaves the country loses land and permits
            run(mayor, "emc land grant " + at[0] + " itest_lord");
            UUID charter = sheet(mayor, Diplomacy.CHARTER.get());
            Papers.act(mayor, charter, Papers.SIGN, "A", "");
            check(Ranks.describe(lord.getUUID()).equals("Граф Острог"), "granted once more: " + mayor.last());
            run(lord, "town leave");
            call("ua.empirecraft.registry.StatsSync", "syncAll");
            var fort = ((ua.empirecraft.registry.core.Ledger) ledger()).get(at[0]);
            check(fort.lord == null && fort.permits.isEmpty(), "the land went back to the tsar");
            run(mayor, "emc land title prince звичайний князь");
            online(lord, false);
        });
    }

    /** A title without land: the tsar's choice in the residents' menu, or a commoner's own request. */
    private static void titles(Probe mayor, Probe lord) {
        UUID country = Countries.of(mayor.getUUID()).orElseThrow().id();
        lord.getInventory().clearContent();
        mayor.getInventory().clearContent();
        openTown(mayor);
        press(mayor, "Жителі");
        press(mayor, "itest_lord");
        press(mayor, "Титул");
        check("EmpireCraft · Титул жителя".equals(mayor.menuTitle), "the page of titles: " + mayor.menuTitle);
        press(mayor, "Воєвода");
        UUID paper = sheet(mayor, Diplomacy.item(Forms.APPOINTMENT));
        check(Papers.view(mayor, paper).text().contains("«Воєвода»") && Papers.view(mayor, paper).nationB().equals("itest_lord"), "the paper names both: " + Papers.view(mayor, paper).text());
        hand(mayor, lord, paper);
        Papers.act(lord, paper, Papers.SIGN, "A", "");
        check(Ranks.honour(country, lord.getUUID()).isEmpty(), "nobody gives himself a title: " + lord.last());
        hand(lord, mayor, paper);
        Papers.act(mayor, paper, Papers.SIGN, "A", Papers.view(mayor, paper).text());
        check(Ranks.honour(country, lord.getUUID()).isEmpty() && mayor.heardText("печатк"), "the title needs the seal: " + mayor.last());
        Seals.save(mayor, sign(2), true);
        Papers.act(mayor, paper, Papers.SIGN, "A", Papers.view(mayor, paper).text());
        check(Ranks.describe(lord.getUUID()).equals("Воєвода Тестова_Русь") && Papers.view(mayor, paper).stamps().size() == 1, "signature and seal give it: "
                + Ranks.describe(lord.getUUID()) + " / " + mayor.last());
        // the commoner's own way: an empty estate with a button, a letter, the tsar's signature
        openTown(lord);
        press(lord, "Володіння");
        check("EmpireCraft · Володіння жителя".equals(lord.menuTitle) || lord.menuTitle.contains("олодін"), "his own page of land: " + lord.menuTitle);
        press(lord, "Написати прохання");
        UUID plea = sheet(lord, Diplomacy.PETITION.get());
        Papers.act(lord, plea, Papers.KIND, "титул «Суддя»", "");
        Papers.act(lord, plea, Papers.SIGN, "A", Papers.view(lord, plea).text());
        hand(lord, mayor, plea);
        Papers.act(mayor, plea, Papers.SIGN, "B", "");
        check(Ranks.describe(lord.getUUID()).equals("Суддя Тестова_Русь"), "a title on request: " + Ranks.describe(lord.getUUID()) + " / " + mayor.last());
        Deeds.petition(lord);
        plea = sheet(lord, Diplomacy.PETITION.get());
        Papers.act(lord, plea, Papers.KIND, "іншу милість", "");
        Papers.act(lord, plea, Papers.SIGN, "A", "Володарю, прошу коня.");
        hand(lord, mayor, plea);
        Papers.act(mayor, plea, Papers.SIGN, "B", "");
        check(Papers.view(mayor, plea).status().contains("Прохання вволено") && Ranks.describe(lord.getUUID()).startsWith("Суддя"), "any other favour: " + Papers.view(mayor, plea).status());
        openTown(mayor);
        press(mayor, "Жителі");
        press(mayor, "itest_lord");
        press(mayor, "Титул: Суддя");
        press(mayor, "Забрати титул");
        check(Ranks.describe(lord.getUUID()).equals("Смерд Тестова_Русь") && lord.heardText("забрав у вас титул"), "taken away: " + Ranks.describe(lord.getUUID()));
        mayor.closeContainer();
    }

    /** Every new kind of paper is made, signed and read; a paper is shown once in half a minute and never over an open screen. */
    private static void forms(Probe mayor, Probe lord, Probe other) {
        for (Forms form : Forms.values()) {
            if (form == Forms.BREAK || form == Forms.APPOINTMENT) continue;
            mayor.getInventory().clearContent();
            lord.getInventory().clearContent();
            Forms.give(mayor, form);
            UUID doc = sheet(mayor, Diplomacy.item(form));
            DocView view = Papers.view(mayor, doc);
            check(view.paper().equals(form.id()) && !view.heading().isEmpty() && view.text().length() < 400 && view.canSignA(), form + ": " + view.text());
            if (!view.nations().isEmpty()) {
                Papers.act(mayor, doc, Papers.SIGN, "A", "");
                check(Papers.view(mayor, doc).sigA().length == 0, form + " about nobody is not signed: " + mayor.last());
                Papers.act(mayor, doc, Papers.PARTY, "itest_lord", "");
                check(Papers.view(mayor, doc).nationB().equals("itest_lord"), form + " names a person");
            }
            Papers.act(mayor, doc, Papers.SIGN, "A", Papers.view(mayor, doc).text());
            check(Papers.view(mayor, doc).sigA().length == Ink.BYTES, form + " is signed: " + mayor.last());
            if (Papers.view(mayor, doc).sideB().isEmpty()) continue;
            Papers.act(mayor, doc, Papers.SIGN, "B", "");
            check(Papers.view(mayor, doc).sigB().length == 0, form + ": nobody signs for the other: " + mayor.last());
            hand(mayor, lord, doc);
            Papers.act(lord, doc, Papers.SIGN, "B", "");
            check(Papers.view(lord, doc).sigB().length == Ink.BYTES && Papers.view(lord, doc).status().contains("Підписано"), form + " is signed by both: " + lord.last());
        }
        lord.getInventory().clearContent();
        Forms.give(lord, Forms.DECREE);
        check(paperIn(lord) == null && lord.heardText("Такий папір складає глава"), "a commoner writes no decrees: " + lord.last());
        Forms.give(lord, Forms.RECEIPT);
        UUID doc = paperIn(lord);
        check(doc != null, "but private papers are for everybody");
        openTown(lord);
        press(lord, "Папери");
        press(lord, "Угоди між людьми");
        check(name(lord, 0).equals("Боргова розписка") && buttons(lord).size() >= 6, "the page of papers: " + buttons(lord));

        long now = System.currentTimeMillis();
        String busy = Showing.refusal(mayor, lord, doc, now);
        check(busy != null, "nobody shows what he does not hold: " + busy);
        UUID own = doc;
        openTown(mayor);
        check(String.valueOf(Showing.refusal(lord, mayor, own, now)).contains("почекайте, коли гравець закриє екран"), "not over an open menu: " + Showing.refusal(lord, mayor, own, now));
        mayor.closeContainer();
        check(Showing.refusal(lord, mayor, own, now) == null, "a free player may be shown a paper: " + Showing.refusal(lord, mayor, own, now));
        Showing.settle(lord, mayor, own, false, now);
        check(lord.heardText("Документ показати не можна: почекайте, коли гравець закриє екран."), "the other client has a screen open: " + lord.last());
        check(Showing.refusal(lord, mayor, own, now + 3_100) == null, "that costs only a moment");
        Showing.settle(lord, mayor, own, true, now + 3_100);
        check(mayor.heardText("показує вам документ «Боргова розписка»"), "shown: " + mayor.last());
        String wait = Showing.refusal(lord, other, own, now + 20_000);
        check(wait != null && wait.contains("раз на 30 секунд") && Showing.refusal(lord, other, own, now + 33_200) == null, "once in half a minute, whoever it is shown to: " + wait);
        lord.getInventory().clearContent();
        mayor.getInventory().clearContent();
        openTown(mayor);
        press(mayor, "Папери");
        press(mayor, "Державні папери");
        press(mayor, "Указ");
        check(sheet(mayor, Diplomacy.item(Forms.DECREE)) != null, "a decree from the menu: " + mayor.last());
        mayor.getInventory().clearContent();
    }

    /** Which parts a name has depends on the culture; the plate over the head shows the chosen ones and always the nick. */
    private static void names(Probe mayor, Probe lord) {
        UUID country = Countries.of(mayor.getUUID()).orElseThrow().id();
        String was = States.of(country).culture();
        Console console = new Console();
        check(People.save(lord, "Нігга", "Філіп 3", "").startsWith("§c") && lord.heardText("Впишіть: по батькові"), "a Rus name needs the father's: " + lord.last());
        check(People.save(lord, "", "Филипп 3", "Андреевич", People.SURNAME).startsWith("§a") && People.full(lord.getUUID()).equals("Филипп 3 Андреевич"), "but no surname, Russian letters and a number are fine: " + lord.last());
        check(People.shown(lord.getUUID()).equals("Филипп 3"), "the plate has no patronymic until asked: " + People.shown(lord.getUUID()));
        People.show(lord.getUUID(), People.PATRONYMIC);
        check(People.shown(lord.getUUID()).equals("Филипп 3 Андреевич"), "asked: " + People.shown(lord.getUUID()));
        lord.refreshDisplayName();
        check(lord.getDisplayName().getString().contains("Филипп 3 Андреевич (itest_lord)") && lord.getGameProfile().getName().equals("itest_lord"), "the plate over the head: " + lord.getDisplayName().getString());
        runConsole(console, "emc state set culture western Тестова_Русь");
        check(People.save(lord, "", "Річард", "").startsWith("§c") && lord.heardText("Впишіть: рід"), "a western name needs the house: " + lord.last());
        run(lord, "town name Ланкастер річард XIV");
        check(People.full(lord.getUUID()).equals("Ланкастер Річард XIV") && People.of(lord.getUUID()).patronymic().isEmpty(), "and has no patronymic: " + People.full(lord.getUUID()));
        check(People.save(lord, "Рід1", "Річард", "").startsWith("§c") && People.save(lord, "Рід", "Річард 12345", "").startsWith("§c") && People.save(lord, "Рід", "", "").startsWith("§c"), "digits only after the name, and the name is a must: " + lord.last());
        runConsole(console, "emc state set culture japanese Тестова_Русь");
        People.save(lord, "Ода", "Нобунага", "", People.SURNAME);
        check(People.shown(lord.getUUID()).equals("Ода Нобунага"), "the house goes first: " + People.shown(lord.getUUID()));
        runConsole(console, "emc state set culture " + was + " Тестова_Русь");
        check(States.of(country).culture().equals(was), "the culture is back");
        baptize(lord);
        People.show(lord.getUUID(), People.SURNAME);
    }

    /** The original paper of this sort in the inventory. */
    private static UUID sheet(Probe player, net.minecraft.world.item.Item item) {
        UUID last = null;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(item) && !Papers.isCopy(stack) && Papers.view(player, Papers.docId(stack)).sigB().length == 0) last = Papers.docId(stack);
        }
        if (last == null) throw new AssertionError("no " + item + " on " + player.getGameProfile().getName() + ": " + player.last());
        return last;
    }

    /** Publishes these buildings for the leader's country until the registry's next sync. */
    private static void country(Probe leader, String... unlocks) {
        Stats.publish(Countries.of(leader.getUUID()).orElseThrow().id(), new Stats.Profile(false, false, 0, 0, 0, 0, java.util.Map.of(), java.util.Set.of(unlocks)));
    }

    private static void openTown(Probe player) {
        call("ua.empirecraft.registry.Menus", "openTown", player);
    }

    private static Probe mayor(Probe mayor) {
        openTown(mayor);
        return mayor;
    }

    /** Countries, residents, wars and alliances of the towns mod show up in Villager Recruits by themselves. */
    private static void mirror(Console console) {
        Probe[] p = new Probe[3];
        UUID[] id = new UUID[3], paper = new UUID[4];
        STEPS.add(() -> {
            for (String type : List.of("MessageCreateTeam", "MessageChangeDiplomacyStatus", "MessageSendTreaty", "MessageUpdateClaim")) {
                try {
                    check(java.util.Arrays.stream(Class.forName("com.talhanation.recruits.network." + type).getDeclaredMethods())
                            .anyMatch(m -> m.getName().contains("townyOnly")), "the Recruits screens cannot use " + type);
                } catch (ClassNotFoundException ex) {
                    throw new IllegalStateException(ex);
                }
            }
            p[0] = probe(server.overworld(), "itest_mirror", -12000, 70, -12000);
            p[1] = probe(server.overworld(), "itest_friend", -12000, 70, -12400);
            p[2] = probe(server.overworld(), "itest_third", -12000, 70, -12800);
            // real players are in the server's name cache; fake ones must be put there
            for (Probe one : p) server.getProfileCache().add(one.getGameProfile());
            run(p[0], "town new Дзеркало");
            online(p[1], true);
            run(p[0], "town add itest_friend");
            online(p[1], false);
            id[0] = ua.empirecraft.townyforge.TownyForge.store().townOf(p[0].getUUID()).id;
            wait = 90;
        });
        STEPS.add(() -> {
            check(faction(id[0]) != null, "a new country is a Recruits faction by itself");
            check(team(id[0]).contains("itest_mirror") && team(id[0]).contains("itest_friend"), "its residents are members: " + team(id[0]));
            run(p[1], "town leave");
            wait = 90;
        });
        STEPS.add(() -> {
            check(!team(id[0]).contains("itest_friend"), "who leaves the country leaves the faction: " + team(id[0]));
            run(p[1], "town new Друг_Землі");
            id[1] = ua.empirecraft.townyforge.TownyForge.store().townOf(p[1].getUUID()).id;
            runConsole(console, "emc diplo war Дзеркало Друг_Землі");
            wait = 90;
        });
        STEPS.add(() -> {
            check("ENEMY".equals(relation(id[0], id[1])) && "ENEMY".equals(relation(id[1], id[0])), "war in the towns mod is war in Recruits: " + relation(id[0], id[1]));
            runConsole(console, "emc diplo peace Дзеркало Друг_Землі");
            run(p[0], "nation new Союз_Тест");
            run(p[1], "nation join Союз_Тест");
            check(p[1].heardText("Вступ до альянсу лише за договором") && !Treaties.alliance(Treaties.of(p[1].getUUID()).orElseThrow().id()),
                    "nobody walks into an alliance: " + p[1].last());
            run(p[0], "town delete"); // the named alliance of one goes; the alliance below is made by treaty
            run(p[0], "town new Дзеркало");
            id[0] = ua.empirecraft.townyforge.TownyForge.store().townOf(p[0].getUUID()).id;
            for (Probe one : p) baptize(one);
            for (Probe one : p) Papers.saveSignature(one, scribble());
            unlockDiplomacy(id[0], id[1]);
            for (int i = 0; i < 2; i++) Seals.save(p[i], sign(3 + i), true);
            Papers.giveBlank(p[0]);
            UUID doc = paperIn(p[0]);
            Papers.act(p[0], doc, Papers.KIND, "UNION_FOUND", "");
            Papers.act(p[0], doc, Papers.PARTY, "Друг_Землі", Papers.view(p[0], doc).text());
            stamp(p[0], doc);
            Papers.act(p[0], doc, Papers.SIGN, "A", Papers.view(p[0], doc).text());
            hand(p[0], p[1], doc);
            stamp(p[1], doc);
            Papers.act(p[1], doc, Papers.SIGN, "B", "");
            paper[3] = doc;
            check(p[1].heardText("Договір про альянс") && Treaties.alliance(Treaties.of(p[0].getUUID()).orElseThrow().id())
                    && Treaties.of(p[1].getUUID()).equals(Treaties.of(p[0].getUUID())), "the alliance treaty founds the alliance: " + p[1].last());
            wait = 90;
        });
        STEPS.add(() -> {
            check("ALLY".equals(relation(id[0], id[1])) && "ALLY".equals(relation(id[1], id[0])), "an alliance (nation) is an alliance in Recruits: " + relation(id[0], id[1]));
            run(p[2], "town new Третя_Земля");
            id[2] = ua.empirecraft.townyforge.TownyForge.store().townOf(p[2].getUUID()).id;
            unlockDiplomacy(id[0], id[1], id[2]);
            Seals.save(p[2], sign(5), true);
            paper[0] = treaty(p[0], p[2], "TRADE", "Третя_Земля");
            check(Papers.view(p[2], paper[0]).status().contains("чинний"), "a trade treaty with the alliance is in force: " + Papers.view(p[2], paper[0]).status());
            Papers.giveBlank(p[0]);
            UUID doc = paperIn(p[0]);
            Papers.act(p[0], doc, Papers.KIND, "UNION_JOIN", "");
            Papers.act(p[0], doc, Papers.PARTY, "Третя_Земля", Papers.view(p[0], doc).text());
            stamp(p[0], doc);
            Papers.act(p[0], doc, Papers.SIGN, "A", Papers.view(p[0], doc).text());
            hand(p[0], p[2], doc);
            check(Papers.view(p[2], doc).canSignB(), "the newcomer may sign the joining paper");
            stamp(p[2], doc);
            Papers.act(p[2], doc, Papers.SIGN, "B", "");
            check(p[2].heardText("Друг_Землі") && !Treaties.alliance(Treaties.of(p[2].getUUID()).orElseThrow().id()),
                    "not joined while a country of the alliance has not signed: " + p[2].last());
            hand(p[2], p[1], doc);
            DocView view = Papers.view(p[1], doc);
            check(view.canSignA() && view.status().contains("Друг_Землі"), "the other member may sign for the alliance: " + view.status());
            stamp(p[1], doc);
            Papers.act(p[1], doc, Papers.SIGN, "A", "");
            check(p[1].heardText("вступ до альянсу") || p[1].heardText("набув чинності"), "the last signature puts it in force: " + p[1].last());
            check(Treaties.of(p[2].getUUID()).equals(Treaties.of(p[0].getUUID())), "the newcomer is in the alliance");
            view = Papers.view(p[1], doc);
            check(view.status().contains("чинний") && "Третя_Земля".equals(view.nationB()) && view.stamps().size() == 3, "the paper keeps the newcomer's name: " + view.nationB() + " " + view.status());
            wait = 90;
        });
        STEPS.add(() -> {
            check("ALLY".equals(relation(id[2], id[0])) && "ALLY".equals(relation(id[2], id[1])), "the newcomer is an ally of every member in Recruits");
            String status = Papers.view(p[2], paper[0]).status();
            check(status.contains("утратив силу") && status.contains("Третя_Земля увійшла до альянсу"), "its own treaty from before is void: " + status);
            run(p[2], "nation leave");
            run(p[1], "nation leave");
            wait = 90;
        });
        STEPS.add(() -> {
            check("NEUTRAL".equals(relation(id[0], id[1])), "leaving the alliance ends it in Recruits: " + relation(id[0], id[1]));
            unlockDiplomacy(id[0], id[1], id[2]); // the registry has counted the buildings anew meanwhile
            paper[1] = treaty(p[0], p[1], "TRADE", "Друг_Землі");
            check(Papers.view(p[1], paper[1]).status().contains("чинний"), "a treaty of two living countries is in force: " + Papers.view(p[1], paper[1]).status());
            // torn up in the menu with two clicks: the paper about it goes to both sides
            UUID mine = Treaties.of(p[0].getUUID()).orElseThrow().id(), theirs = Treaties.of(p[1].getUUID()).orElseThrow().id();
            for (Probe one : List.of(p[0], p[1])) online(one, true);
            check(Breaking.rows(p[0]).size() == 1 && Breaking.rows(p[0]).get(0).other().equals("Друг_Землі"), "the treaty is listed: " + Breaking.rows(p[0]));
            java.util.Map<UUID, String> told = new java.util.HashMap<>();
            check(Breaking.treaty(p[2], Breaking.rows(p[0]).get(0).id(), told::put) != null, "strangers break nothing");
            check(Breaking.treaty(p[0], Breaking.rows(p[0]).get(0).id(), told::put) == null, "broken: " + p[0].last());
            check(!Treaties.active(mine, theirs, "TRADE") && told.getOrDefault(p[1].getUUID(), "").contains("розірвала з вами"), "it ends at once and they hear of it: " + told);
            check(Papers.view(p[1], paper[1]).status().equals("Договір більше не діє."), "a broken treaty is void: " + Papers.view(p[1], paper[1]).status());
            UUID torn = sheet(p[0], Diplomacy.item(Forms.BREAK));
            check(Papers.view(p[0], torn).sigA().length == Ink.BYTES && Papers.view(p[0], torn).text().contains("розриває"), "the paper about it: " + Papers.view(p[0], torn).text());
            UUID truce = treaty(p[0], p[1], "NONAGGRESSION", "Друг_Землі");
            check(Breaking.treaty(p[1], Breaking.rows(p[1]).get(0).id(), told::put) == null && Treaties.active(mine, theirs, "NONAGGRESSION"), "nonaggression holds one more day: " + p[1].last());
            check(Papers.view(p[1], truce).status().startsWith("Договір розірвано. Він діє до") && !Breaking.rows(p[1]).get(0).ends().isEmpty(), "and says until when: " + Papers.view(p[1], truce).status());
            check(Breaking.treaty(p[1], Breaking.rows(p[1]).get(0).id(), told::put) != null, "it is broken once");
            for (Probe one : List.of(p[0], p[1])) online(one, false);
            unlockDiplomacy(id[0], id[1], id[2]);
            paper[2] = treaty(p[1], p[2], "PASSAGE", "Третя_Земля");
            check(Papers.view(p[2], paper[2]).status().contains("чинний"), "a passage treaty is in force: " + Papers.view(p[2], paper[2]).status());
            run(p[2], "town delete");
            String status = Papers.view(p[2], paper[2]).status();
            check(status.contains("утратив силу") && status.contains("держави Третя_Земля більше немає"), "a treaty with a deleted country is void: " + status);
            check(Papers.view(p[1], paper[2]).status().startsWith("Копія. Договір утратив силу"), "its copy says so too: " + Papers.view(p[1], paper[2]).status());
            check(lore(p[2], paper[2]).contains("Чинний"), "the sheet in the bag still has its old label");
            Papers.open(p[2], paper[2]);
            check(lore(p[2], paper[2]).contains("Утратив силу"), "read once, it is labelled anew: " + lore(p[2], paper[2]));
            run(p[0], "town delete");
            run(p[1], "town delete");
            wait = 90;
        });
        STEPS.add(() -> {
            check(faction(id[0]) == null && faction(id[1]) == null && faction(id[2]) == null, "a disbanded country's faction is gone");
            check(Papers.view(p[1], paper[3]).status().contains("альянсу більше немає"), "the alliance's founding paper outlives it: " + Papers.view(p[1], paper[3]).status());
        });
    }

    /** A treaty drawn up, sealed and signed by both sides; the sheet stays with the second one. */
    private static UUID treaty(Probe a, Probe b, String kind, String partner) {
        for (Probe side : List.of(a, b)) for (int i = 0; i < side.getInventory().getContainerSize(); i++)
            if (Papers.docId(side.getInventory().getItem(i)) != null) side.getInventory().setItem(i, ItemStack.EMPTY);
        Papers.giveBlank(a);
        UUID doc = paperIn(a);
        Papers.act(a, doc, Papers.KIND, kind, "");
        Papers.act(a, doc, Papers.PARTY, partner, Papers.view(a, doc).text());
        stamp(a, doc);
        Papers.act(a, doc, Papers.SIGN, "A", Papers.view(a, doc).text());
        hand(a, b, doc);
        stamp(b, doc);
        Papers.act(b, doc, Papers.SIGN, "B", "");
        check(b.heardText("набув чинності"), kind + " signed by both: " + b.last());
        return doc;
    }

    private static String lore(Probe player, UUID doc) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (doc.equals(Papers.docId(stack))) return String.valueOf(stack.get(net.minecraft.core.component.DataComponents.LORE));
        }
        return "no such paper";
    }

    /** Both sides of a treaty need the diplomacy table; the test opens it without building one. */
    private static void unlockDiplomacy(UUID... towns) {
        for (UUID town : towns)
            Stats.publish(town, new Stats.Profile(false, false, 0, 0, 0, 0, java.util.Map.of(), java.util.Set.of("diplomacy", "building:town_hall")));
    }

    /** A proper sign for a seal; each number gives another one. */
    private static byte[] sign(int number) {
        byte[] seal = Seal.blank();
        seal[0] = (byte) (number % 5);
        Seal.line(seal, 6, 6, 40, 40, true);
        Seal.line(seal, 40, 6, 6, 40, true);
        Seal.line(seal, 6, 10 + number * 3, 40, 10 + number * 3, true);
        return seal;
    }

    /** Gives the leader's country this building and cuts its seal. */
    private static void seal(Probe leader, String seat) {
        UUID country = Countries.of(leader.getUUID()).orElseThrow().id();
        Stats.publish(country, new Stats.Profile(Stats.view(country).bandit(), false, 0, 0, 0, 0, java.util.Map.of(), java.util.Set.of(seat)));
        Seals.save(leader, sign(6), true);
    }

    private static void stamp(Probe player, UUID doc) {
        Papers.act(player, doc, Papers.STAMP, "60,250", Papers.view(player, doc).text());
    }

    private static String teamName(UUID town) {
        return "tr_" + town.toString().replace("-", "");
    }

    private static Object recruitsManager(String field) {
        try {
            return Class.forName("com.talhanation.recruits.FactionEvents").getField(field).get(null);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static Object faction(UUID town) {
        return invoke(recruitsManager("recruitsFactionManager"), "getFactionByStringID", teamName(town));
    }

    private static java.util.Collection<String> team(UUID town) {
        var team = server.getScoreboard().getPlayerTeam(teamName(town));
        return team == null ? List.of() : team.getPlayers();
    }

    private static String relation(UUID a, UUID b) {
        try {
            Object diplomacy = recruitsManager("recruitsDiplomacyManager");
            var map = (java.util.Map<?, ?>) diplomacy.getClass().getField("diplomacyMap").get(diplomacy);
            var row = (java.util.Map<?, ?>) map.get(teamName(a));
            return row == null ? "" : String.valueOf(row.get(teamName(b)));
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /** Coins: change in the hand, tidy, the admin's give, the wallet. */
    private static void coins(Probe mayor, Console console) {
        var gold = ua.empirecraft.coins.Coins.Kind.GOLD;
        var silver = ua.empirecraft.coins.Coins.Kind.SILVER;
        var bronze = ua.empirecraft.coins.Coins.Kind.BRONZE;
        check(gold.count(1).equals("1 золота") && gold.count(3).equals("3 золоті") && gold.count(5).equals("5 золотих")
                && gold.count(11).equals("11 золотих") && gold.count(21).equals("21 золота") && silver.coins(2).equals("2 срібні монети")
                && bronze.coins(12).equals("12 бронзових монет"), "Ukrainian plurals of coins");
        mayor.getInventory().clearContent();
        mayor.getInventory().selected = 0; // the first free slot is the hand
        online(mayor, true); // a player selector finds only listed players
        runConsole(console, "coins give itest_mayor 2 gold");
        online(mayor, false);
        check(ua.empirecraft.coins.Wallet.count(mayor, gold) == 2 && mayor.getMainHandItem().is(gold.item())
                && mayor.heardText("Ви отримали: 2 золоті монети"), "the admin gives coins: " + mayor.last());
        String told = ua.empirecraft.coins.Wallet.split(mayor, net.minecraft.world.InteractionHand.MAIN_HAND);
        check(ua.empirecraft.coins.Wallet.count(mayor, gold) == 1 && ua.empirecraft.coins.Wallet.count(mayor, silver) == 10,
                "right-click changes 1 gold into 10 silver: " + told);
        var inv = mayor.getInventory();
        int slot = findSlot(mayor, silver.item());
        ItemStack held = inv.getItem(0);
        inv.setItem(0, inv.getItem(slot));
        inv.setItem(slot, held);
        ua.empirecraft.coins.Wallet.split(mayor, net.minecraft.world.InteractionHand.MAIN_HAND);
        check(ua.empirecraft.coins.Wallet.count(mayor, silver) == 9 && ua.empirecraft.coins.Wallet.count(mayor, bronze) == 10
                && ua.empirecraft.coins.Wallet.value(mayor) == 200, "silver into bronze, the value stays 200");
        told = ua.empirecraft.coins.Wallet.merge(mayor, net.minecraft.world.InteractionHand.MAIN_HAND);
        check(told.contains("тримайте в руці 10") && ua.empirecraft.coins.Wallet.count(mayor, silver) == 9, "nine silver cannot be joined: " + told);
        int made = ua.empirecraft.coins.Wallet.tidy(mayor);
        // 10 bronze make a silver, and with the 9 silver already there that is 10 silver: one more gold
        check(made == 2 && ua.empirecraft.coins.Wallet.count(mayor, gold) == 2 && ua.empirecraft.coins.Wallet.count(mayor, silver) == 0
                && ua.empirecraft.coins.Wallet.count(mayor, bronze) == 0 && ua.empirecraft.coins.Wallet.value(mayor) == 200,
                "tidy joins small coins all the way up: " + ua.empirecraft.coins.Wallet.describe(mayor));
        fresh(mayor, "coins");
        check(mayor.heardText("Гаманець") && mayor.heardText("2 золоті"), "/coins shows the wallet: " + mayor.last());
        fresh(mayor, "coins give itest_mayor 5 gold");
        check(ua.empirecraft.coins.Wallet.count(mayor, gold) == 2, "a player cannot give himself coins");
        mayor.getInventory().clearContent();
    }

    private static int findSlot(Probe player, net.minecraft.world.item.Item item) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) if (player.getInventory().getItem(i).is(item)) return i;
        return -1;
    }

    /** Provisions: fresh TFC food from the hand, and the larder chest. */
    private static void provisions(Probe mayor) {
        var store = ua.empirecraft.townyforge.TownyForge.store();
        var town = store.townOf(mayor.getUUID());
        var apple = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("tfc:food/red_apple"));
        check(apple != net.minecraft.world.item.Items.AIR, "TFC red apple exists");
        mayor.getInventory().clearContent();
        mayor.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(apple, 3));
        check(ua.empirecraft.townyforge.Provisions.value(new ItemStack(apple, 1)) > 0, "a fresh TFC apple is worth something");
        long before = town.foodReserve;
        run(mayor, "town provision deposit");
        check(town.foodReserve > before && mayor.getMainHandItem().isEmpty(), "a fresh TFC apple from the hand feeds the town: " + mayor.last());
        before = town.foodReserve;
        run(mayor, "town provision");
        check(mayor.containerMenu instanceof ua.empirecraft.townyforge.ProvisionChest
                && !mayor.menuTitle.startsWith("EmpireCraft"), "/t provision opens the larder chest: " + mayor.menuTitle);
        mayor.containerMenu.getSlot(0).set(new ItemStack(apple, 2));
        mayor.containerMenu.getSlot(5).set(new ItemStack(net.minecraft.world.item.Items.COBBLESTONE, 5));
        mayor.closeContainer();
        check(town.foodReserve > before && mayor.heardText("До комори"), "food put in the chest goes to the reserve: " + mayor.last());
        check(mayor.getInventory().countItem(net.minecraft.world.item.Items.COBBLESTONE) == 5 && mayor.getInventory().countItem(apple) == 0,
                "what is not food comes back, food does not");
        check(mayor.heardText("Не їжу повернено (5 шт.)"), "the chest names what it did not take: " + mayor.last());
        check(ua.empirecraft.townyforge.Provisions.value(new ItemStack(net.minecraft.world.item.Items.BREAD)) > 0, "ordinary bread is food too");
        mayor.getInventory().clearContent();
    }

    private static String lore(ItemStack stack) {
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore == null) return "";
        StringBuilder text = new StringBuilder();
        for (Component line : lore.lines()) text.append(line.getString()).append(' ');
        return text.toString();
    }

    private static void interact(Probe player, net.minecraft.world.entity.Entity target) {
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        if (net.neoforged.neoforge.common.CommonHooks.onInteractEntity(player, target, hand) == null) player.interactOn(target, hand);
    }

    private static void chance(double value) {
        try {
            Field f = Class.forName("ua.townyrecruits.Knockout").getDeclaredField("CHANCE");
            f.setAccessible(true);
            ((net.neoforged.neoforge.common.ModConfigSpec.DoubleValue) f.get(null)).set(value);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static net.minecraft.world.item.Item item(String id) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(net.minecraft.resources.ResourceLocation.parse(id)).orElseThrow(() -> new IllegalStateException("no item " + id));
    }

    private static Object invoke(Object target, String method, Object... args) {
        try {
            for (Method m : target.getClass().getMethods())
                if (m.getName().equals(method) && m.getParameterCount() == args.length) return m.invoke(target, args);
            throw new NoSuchMethodException(method);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static String currency() {
        try {
            Object value = Class.forName("com.talhanation.recruits.config.RecruitsServerConfig").getField("RecruitCurrency").get(null);
            return String.valueOf(value.getClass().getMethod("get").invoke(value));
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static void fresh(Probe player, String command) {
        player.heard.clear();
        run(player, command);
    }

    private static UUID holder(int id) {
        return ((ua.empirecraft.registry.core.Ledger) ledger()).get(id).holder();
    }

    private static int logs(Probe p) {
        int n = 0;
        for (ItemStack stack : p.getInventory().items)
            if (net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals("tfc:wood/log/oak")) n += stack.getCount();
        return n;
    }

    /**
     * Probes are not in the player list; raids count residents online, so the test puts them there and takes them out
     * within one step: other mods (JourneyMap) must not see a fake player in their own tick, it has no network channel.
     */
    @SuppressWarnings("unchecked")
    private static void online(Probe p, boolean on) {
        try {
            var list = server.getPlayerList();
            Field players = net.minecraft.server.players.PlayerList.class.getDeclaredField("players");
            Field byId = net.minecraft.server.players.PlayerList.class.getDeclaredField("playersByUUID");
            players.setAccessible(true);
            byId.setAccessible(true);
            List<net.minecraft.server.level.ServerPlayer> l = (List<net.minecraft.server.level.ServerPlayer>) players.get(list);
            java.util.Map<UUID, net.minecraft.server.level.ServerPlayer> m = (java.util.Map<UUID, net.minecraft.server.level.ServerPlayer>) byId.get(list);
            if (on) {
                if (!l.contains(p)) l.add(p);
                m.put(p.getUUID(), p);
            } else {
                l.remove(p);
                m.remove(p.getUUID());
            }
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static ua.empirecraft.registry.core.VillageEconomy.State state(int id) {
        return ((ua.empirecraft.registry.core.Ledger) ledger()).villages.get(id);
    }

    private static int stock(BlockPos pos, String item) {
        if (!(server.overworld().getBlockEntity(pos) instanceof net.minecraft.world.Container c)) return -1;
        int n = 0;
        for (int i = 0; i < c.getContainerSize(); i++)
            if (net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(c.getItem(i).getItem()).toString().equals(item)) n += c.getItem(i).getCount();
        return n;
    }

    private static void mount(Probe player, net.minecraft.world.entity.Entity vehicle) {
        try {
            var field = net.minecraft.world.entity.Entity.class.getDeclaredField("vehicle");
            field.setAccessible(true);
            field.set(player, vehicle);
            var add = net.minecraft.world.entity.Entity.class.getDeclaredMethod("addPassenger", net.minecraft.world.entity.Entity.class);
            add.setAccessible(true);
            add.invoke(vehicle, player);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static Object spawn(String id, Probe near) {
        net.minecraft.world.entity.EntityType<?> type = net.minecraft.world.entity.EntityType.byString(id).orElseThrow();
        net.minecraft.world.entity.Entity entity = type.create(near.serverLevel());
        entity.setPos(near.getX() + 1, near.getY(), near.getZ());
        near.serverLevel().addFreshEntity(entity);
        return entity;
    }

    private static boolean hire(Object recruit, Probe player) {
        try {
            for (Method m : recruit.getClass().getMethods())
                if (m.getName().equals("hire") && m.getParameterCount() == 3)
                    return (Boolean) m.invoke(recruit, player, null, false);
            throw new NoSuchMethodException("hire");
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /** Second boot: what the first boot accepted is still there. */
    /** /emc test: one operator tries the whole state alone; nothing of the other countries may change. */
    private static void testDesk(Probe tramp, Probe mayor) {
        ServerLevel level = server.overworld();
        Probe op = probe(level, "itest_boss", 20000, 70, 20000);
        int[] before = new int[2];
        String[] was = new String[1];
        UUID[] id = new UUID[2];
        java.util.function.Supplier<String> others = () -> Countries.all().stream().filter(c -> !c.name().startsWith("Тестова_держава") && !c.name().startsWith("Сусідія") && !c.name().startsWith("Розбійники_Тест"))
                .map(c -> c.name() + c.leader() + c.residents()).sorted().toList().toString();
        STEPS.add(() -> {
            run(tramp, "emc test start");
            check(Countries.of(tramp.getUUID()).filter(c -> c.name().startsWith("Тестова_держава")).isEmpty(), "test commands are closed to players");
            server.getPlayerList().op(op.getGameProfile());
            was[0] = others.get();
            before[0] = Countries.all().size();
            run(op, "emc test start");
            check(op.heardText("готова"), "test start: " + op.last());
            id[0] = Countries.of(op.getUUID()).orElseThrow().id();
            id[1] = Countries.byName("Сусідія").orElseThrow().id();
            check(Stats.unlocked(id[0], "building:town_hall") && Stats.unlocked(id[1], "building:town_hall") && Stats.unlocked(id[0], "building:archive") && Stats.unlocked(id[0], "diplomacy"),
                    "town hall, archive and treaties work at once in both countries");
            check(Countries.byId(id[0]).orElseThrow().residents().size() == 2, "a test resident moved in");
            var kept = ua.empirecraft.registry.core.Ledger.read(((ua.empirecraft.registry.core.Ledger) ledger()).write());
            check(kept.testPeople.size() == 2 && kept.testCountries.contains(id[1]), "test people and countries are remembered in the save");
            before[1] = ledgerSize();
            run(op, "emc test start");
            check(ledgerSize() == before[1] && Countries.all().size() == before[0] + 2, "a second start adds nothing");
        });
        STEPS.add(() -> {
            baptize(op);
            check(Papers.saveSignature(op, scribble()).contains("збережено"), "the operator signs: " + op.last());
            Seals.save(op, sign(2), true);
            run(op, "emc test treaty nonaggression");
            UUID paper = paperIn(op);
            check(paper != null && Papers.view(op, paper).canSignB(), "the neighbour brings a signed treaty: " + op.last());
            stamp(op, paper);
            String told = Papers.act(op, paper, Papers.SIGN, "B", "");
            check(told.contains("набув чинності"), "and it is concluded: " + told);
            // the other way round: our draft, countersigned by the neighbour
            op.getInventory().clearContent();
            Seals.save(op, sign(3), true);
            Papers.giveBlank(op);
            paper = paperIn(op);
            Papers.act(op, paper, Papers.KIND, "TRADE", "");
            Papers.act(op, paper, Papers.PARTY, "Сусідія", "");
            take(op, paper);
            run(op, "emc test sign");
            check(op.heardText("Сперш") || op.last().contains("самі"), "an unsigned draft is not signed for its author: " + op.last());
            stamp(op, paper);
            check(Papers.act(op, paper, Papers.SIGN, "A", "").contains("підписали"), "our side signs: " + op.last());
            run(op, "emc test sign");
            check(Treaties.active(Treaties.of(op.getUUID()).orElseThrow().id(), Countries.byId(id[1]).orElseThrow().nation(), "TRADE"),
                    "the neighbour seals and signs our treaty: " + op.last());
        });
        STEPS.add(() -> {
            op.getInventory().clearContent();
            run(op, "emc test petition");
            UUID paper = paperIn(op);
            check(paper != null && Papers.view(op, paper).canSignB(), "a test resident brings a petition: " + op.last());
            Papers.act(op, paper, Papers.SIGN, "B", "");
            UUID bot = Countries.byId(id[0]).orElseThrow().residents().stream().filter(p -> !p.equals(op.getUUID())).findFirst().orElseThrow();
            check(Ranks.describe(bot).startsWith("Граф"), "the petition makes a count: " + Ranks.describe(bot));
            op.getInventory().clearContent();
            Deeds.passport(op, bot);
            UUID passport = paperIn(op);
            check(Papers.view(op, passport).lines().contains("Ігровий нік|Bot_Boyan"), "a passport for a test resident: " + Papers.view(op, passport).lines());
            take(op, passport);
            run(op, "emc test sign Bot_Boyan");
            check(Papers.view(op, passport).sigA().length == Ink.BYTES, "the test resident signs the passport: " + op.last());
        });
        STEPS.add(() -> {
            for (String[] one : new String[][] {{"commoner", "Смерд"}, {"count", "Граф"}, {"prince", "Князь"}, {"deputy", "Довірена особа"}, {"tsar", "Цар"}}) {
                run(op, "emc test role " + one[0]);
                check(Ranks.describe(op.getUUID()).startsWith(one[1]), "role " + one[0] + ": " + Ranks.describe(op.getUUID()) + " / " + op.last());
            }
            run(op, "emc test role commoner");
            op.getInventory().clearContent();
            Deeds.petition(op);
            UUID paper = paperIn(op);
            Papers.act(op, paper, Papers.KIND, Papers.view(op, paper).kinds().get(1), ""); // the first wish is «іншу милість»
            Papers.act(op, paper, Papers.SIGN, "A", "");
            take(op, paper);
            run(op, "emc test sign");
            check(Ranks.describe(op.getUUID()).startsWith("Князь"), "the test tsar grants the operator's petition: " + Ranks.describe(op.getUUID()) + " / " + op.last());
            run(op, "emc test build all");
            check(op.heardText("Будівель додано"), "all buildings at once: " + op.last());
            run(op, "emc test list");
            check(op.heardText("Bot_Boyan"), "the list names test people");
            // the admin panel: any building of any country at once, and away again; the test commands leave it alone
            UUID band = Countries.byName("Розбійники_Вовки").orElseThrow().id(), rus = Countries.byName("Тестова_Русь").orElseThrow().id();
            int size = ledgerSize();
            run(mayor, "emc buildings admin instant market Тестова_Русь");
            check(ledgerSize() == size, "players have no such command: " + mayor.last());
            call("ua.empirecraft.registry.Menus", "openAdmin", op);
            press(op, "Миттєві будівлі");
            check(buttons(op).contains(43) && !buttons(op).contains(4), "all 44 places of a long list are buttons, the heading is not one: " + buttons(op));
            check("EmpireCraft · Миттєві будівлі".equals(op.menuTitle) && name(op, 47).startsWith("Держава: Тестова_держава"), "the page starts with one's own country: " + name(op, 47));
            for (int i = 0; i < 20 && !name(op, 47).endsWith("Тестова_Русь"); i++) press(op, "Держава:");
            long wells = stands(rus, "well");
            String well = name(op, slotOf(op, "Колодязь"));
            press(op, well);
            check(stands(rus, "well") == wells + 1 && op.heardText("стоїть і діє"), "a well at one click: " + op.last());
            press(op, "Зараз: ставити");
            press(op, well);
            check(stands(rus, "well") == wells && op.heardText("Прибрано"), "and away: " + op.last());
            press(op, well);
            check(stands(rus, "well") == wells && op.heardText("Справжні будівлі гравців вона не чіпає"), "what players built stays: " + op.last());
            run(op, "emc buildings admin instant market Розбійники_Вовки");
            check(op.heardText("у такої держави бути не може"), "a band has no market: " + op.last());
            op.closeContainer();
        });
        // the whole way through the menu, without a command
        STEPS.add(() -> {
            online(op, true);
            online(mayor, true);
            run(op, "emc test role tsar");
            for (States.Field field : States.Field.values()) States.set(id[0], field, field.options.get(0).id());
            raidMenu(op, "Тестова_Русь", "Вишгород");
            check(name(op, 22).contains("Зараз не можна") && lore(op, 22).contains("недавно був рейд"), "a raided village rests: " + name(op, 22) + " " + lore(op, 22));
            for (var old : ((ua.empirecraft.registry.core.Ledger) ledger()).raids) old.endedAt = 1;
            raidMenu(op, "Тестова_Русь", "Вишгород");
            check(name(op, 20).equals("Рейд (7 хв)") && name(op, 24).equals("Розвідка й рейд (12 хв)"), "two ways to raid: " + buttons(op));
            click(op, 24);
            var r = raid();
            check(r.scouts && r.prepareMs == 12 * 60_000L && !r.test && mayor.heardText("Держава «Тестова_держава» нападе на село «Вишгород»"), "a raid with scouts is declared from the menu: " + op.last());
            r.spentMs = r.scoutMs;
            call(RAIDING, "stepAll", server, r.lastStep + 1000);
            check(op.heardText("Розвідка повернулась із села «Вишгород». Рівень: ") && op.heardText("Видобуток: Дерево"), "the scouts report: " + op.last());
            run(op, "t menu");
            check(lore(op, 41).contains("Іде рейд"), "the menu shows the raid: " + lore(op, 41));
            click(op, 41);
            check(name(op, 23).equals("Скасувати рейд"), "it can be called off: " + buttons(op));
            click(op, 23);
            check(r.phase == ua.empirecraft.registry.core.Raids.Phase.CANCELLED && mayor.heardText("передумали"), "called off: " + r.phase + " " + r.note);
            raidMenu(op, "Тестова_Русь", "Вишгород");
            check(lore(op, 22).contains("відпочивають"), "with scouts sent the attempt is spent: " + lore(op, 22));
            op.closeContainer();
            // everybody who walks in sees the name of the village
            var home = mayor.position();
            call("ua.empirecraft.registry.RaidShow", "borders", server, 100);
            mayor.setPos(1210, 70, 1050);
            call("ua.empirecraft.registry.RaidShow", "greet", mayor, System.currentTimeMillis());
            check(((java.util.Map<?, ?>) field("ua.empirecraft.registry.RaidShow", "INSIDE")).containsKey(mayor.getUUID()), "the border of the village is noticed");
            mayor.setPos(home);
            check(ua.empirecraft.townyforge.api.Places.villages().contains("\"name\":\"Вишгород\",\"country\":\"Тестова_Русь\""), "the map gets the villages: " + ua.empirecraft.townyforge.api.Places.villages());
            online(mayor, false);
            online(op, false);
        });
        STEPS.add(() -> {
            online(op, true);
            op.setPos(20000, 70, 20000);
            run(op, "emc test raid attack");
            var r = raid();
            check(r.test && r.prepareMs == 30_000 && r.attacker.equals(id[0]) && r.defender.equals(id[1]), "a short raid on the neighbour's village: " + op.last());
            run(op, "emc test raid defend");
            check(op.last().contains("уже йде"), "one test raid at a time: " + op.last());
            run(op, "emc test raid skip");
            battle(r, 70);
            check(r.phase == ua.empirecraft.registry.core.Raids.Phase.WON && op.heardText("Здобич"), "the operator wins it alone: " + r.phase + " " + r.note);
            run(op, "emc test raid defend");
            r = raid();
            check(r.defender.equals(id[0]) && r.ghosts == 2, "the neighbour attacks: " + op.last());
            run(op, "emc test raid skip");
            battle(r, 62);
            check(r.phase == ua.empirecraft.registry.core.Raids.Phase.FAILED && op.heardText("Селяни дякують"), "and is beaten off: " + r.phase + " " + r.note);
            online(op, false);
        });
        STEPS.add(() -> {
            online(op, true);
            run(op, "emc test raid lair");
            var ledger = (ua.empirecraft.registry.core.Ledger) ledger();
            UUID band = Countries.all().stream().filter(c -> c.name().startsWith("Розбійники_Тест")).findFirst().orElseThrow().id();
            var lair = ledger.settlements(band, "lair").get(0);
            check(op.last().contains("120 блоків") && Math.round(Math.hypot(lair.x - op.getX(), lair.z - op.getZ())) == 120, "a lair to look for: " + op.last());
            op.setPos(lair.x + 5, lair.y, lair.z);
            for (int i = 0; i < 10; i++) call(LAIRS, "watch", server, System.currentTimeMillis());
            check((boolean) call(LAIRS, "found", band, id[0]), "it is found on foot: " + op.last());
            op.closeContainer();
            for (int win = 1; win <= 2; win++) {
                run(op, "emc test raid lair");
                var r = raid();
                check(r.lair && r.defender.equals(band), "a raid on the lair: " + op.last());
                run(op, "emc test raid skip");
                battle(r, 70);
                check(r.phase == ua.empirecraft.registry.core.Raids.Phase.WON, "victory " + win + ": " + r.phase + " " + r.note);
                if (win == 1) check(ledger.band(band).defeats == 1 && lair.status == ua.empirecraft.registry.core.Application.Status.ACCEPTED, "the first one does not destroy the band");
            }
            check(lair.status == ua.empirecraft.registry.core.Application.Status.WITHDRAWN && ledger.buildings(lair.id).isEmpty() && ledger.settlements(band).isEmpty(), "the second one destroys the lair with its buildings");
            check(op.heardText("розгромила банду") || op.heardText("взято"), "everybody hears of it: " + op.last());
            check(!(boolean) call(LAIRS, "found", band, id[0]) && Countries.byId(band).isPresent(), "the band lives on, a new lair would have to be found again");
            online(op, false);
        });
        // the operator turns bandit: a clan of two bands, then of three
        STEPS.add(() -> {
            online(op, true);
            op.getInventory().clearContent();
            run(op, "emc test treaty clan");
            check(op.last().contains("лише банди"), "no clan for a country: " + op.last());
            run(op, "emc test band");
            var band = Countries.of(op.getUUID()).orElseThrow();
            check(band.name().startsWith("Розбійники_Ватага") && band.isLeader(op.getUUID()) && Countries.byId(id[0]).isPresent(), "the operator leads a band: " + op.last());
            run(op, "t menu");
            check("EmpireCraft · Банда".equals(op.menuTitle) && buttons(op).size() == 15 && lore(op, 22).startsWith("Банда готова"), "ready to raid: " + op.menuTitle + " " + buttons(op) + " " + lore(op, 22));
            press(op, "Лігво");
            check(buttons(op).stream().filter(s -> s > 21 && s < 45 && lore(op, s).contains("Дає:")).count() == 15 && buttons(op).stream().anyMatch(s -> name(op, s).equals("Сторожова вежа")), "the lair and its 15 buildings: " + buttons(op));
            run(op, "emc test treaty nonaggression");
            check(op.last().contains("один документ"), "one paper only: " + op.last());
            run(op, "emc test treaty clan");
            UUID paper = paperIn(op);
            DocView view = Papers.view(op, paper);
            check(paper != null && view.heading().equals("СОЮЗ БАНД") && view.canSignB() && !view.canStamp(), "another band brings its union, no seal needed: " + op.last());
            String told = Papers.act(op, paper, Papers.SIGN, "B", "");
            check(told.contains("набув чинності") && Treaties.alliance(Countries.byId(band.id()).orElseThrow().nation()), "a clan of two: " + told);
            run(op, "t menu");
            press(op, "Клан");
            check(name(op, 4).startsWith("Клан «Розбійники_Тест") && buttons(op).equals(List.of(4, 18, 19, 20, 44, 45, 49)), "the clan's page: " + name(op, 4) + " " + buttons(op));
            click(op, 44);
            check(name(op, 44).equals("Точно вийти?") && Treaties.alliance(Countries.byId(band.id()).orElseThrow().nation()), "leaving asks first");
            click(op, 44);
            check(!Treaties.alliance(Countries.byId(band.id()).orElseThrow().nation()) && name(op, 4).equals("Клану немає"), "and leaves: " + op.last());
            // our own draft
            op.getInventory().clearContent();
            press(op, "Союз банд");
            paper = paperIn(op);
            view = Papers.view(op, paper);
            check(view.kinds().isEmpty() && "Союз банд".equals(view.kind()) && view.nations().stream().allMatch(n -> n.startsWith("Розбійники")) && view.nations().contains("Розбійники_Вовки"),
                    "only bands to choose from: " + view.nations());
            Papers.act(op, paper, Papers.KIND, "TRADE", "");
            check(op.last().contains("один документ"), "the kind cannot be changed: " + op.last());
            Papers.act(op, paper, Papers.PARTY, "Тестова_Русь", "");
            check(op.last().contains("Такої банди немає"), "nor a country chosen: " + op.last());
            Papers.act(op, paper, Papers.PARTY, "Розбійники_Вовки", view.text());
            check(Papers.view(op, paper).text().contains("Розбійники_Вовки") && Papers.view(op, paper).above().startsWith("між бандою"), "the text names both bands");
            check(Papers.act(op, paper, Papers.SIGN, "A", Papers.view(op, paper).text()).contains("від імені банди"), "signed without a seal, one band is no clan yet: " + op.last());
            Probe wolf = probe(level, "itest_chief", 20000, 70, 20000);
            online(wolf, true);
            hand(op, wolf, paper);
            Papers.act(wolf, paper, Papers.SIGN, "B", "");
            check(wolf.heardText("Союз банд") && Treaties.alliance(Countries.byId(band.id()).orElseThrow().nation()), "the wolves join: " + wolf.last());
            // the third band: everybody of the clan has to agree
            op.getInventory().clearContent();
            run(op, "emc test treaty clan");
            paper = paperIn(op);
            told = Papers.act(op, paper, Papers.SIGN, "B", "");
            check(told.contains("Ще чекаємо") && told.contains("Розбійники_Вовки"), "one ataman of the clan is not enough: " + told);
            hand(op, wolf, paper);
            Papers.act(wolf, paper, Papers.SIGN, "B", "");
            check((int) call("ua.empirecraft.registry.Capturing", "clanBands", Countries.byId(band.id()).orElseThrow()) == 3, "a clan of three: " + wolf.last());
            online(wolf, false);
            run(op, "emc test raid attack");
            var r = raid();
            run(op, "t menu");
            check(name(op, 22).startsWith("Набіг на ") && name(op, 44).equals("Скасувати набіг"), "the raid on the flag: " + name(op, 22) + " " + buttons(op));
            run(op, "emc test raid skip");
            battle(r, 70);
            check(r.phase == ua.empirecraft.registry.core.Raids.Phase.WON, "the band wins: " + r.note);
            run(op, "t menu");
            press(op, "Награбоване");
            check(name(op, 0).equals("Село «" + r.villageName + "»") && lore(op, 0).contains("Ще свіже"), "fresh loot: " + name(op, 0) + " " + lore(op, 0));
            op.closeContainer();
            run(op, "emc test band back");
            check(Countries.of(op.getUUID()).filter(c -> c.id().equals(id[0]) && c.isLeader(op.getUUID())).isPresent(), "home again, on the throne: " + op.last());
            run(op, "t menu");
            check("EmpireCraft · Держава".equals(op.menuTitle), "with a state's menu: " + op.menuTitle);
            op.closeContainer();
            online(op, false);
        });
        STEPS.add(() -> {
            run(op, "emc test clear");
            check(op.heardText("Прибрано"), "clear: " + op.last());
            var mine = Countries.of(op.getUUID()).orElseThrow();
            check(mine.isLeader(op.getUUID()) && mine.residents().size() == 1, "the operator has the country back, test residents are gone");
            check(Countries.byId(id[1]).isEmpty() && Countries.all().size() == before[0] + 1, "the neighbour is gone");
            check(((ua.empirecraft.registry.core.Ledger) ledger()).settlements(id[0]).isEmpty(), "test settlements are gone");
            check(others.get().equals(was[0]), "other countries are untouched");
            run(op, "town delete");
            check(Countries.of(op.getUUID()).isEmpty(), "the test country is disbanded: " + op.last());
            server.getPlayerList().deop(op.getGameProfile());
        });
    }

    /** /t menu, «Дипломатія», «Рейд», the country, the village. */
    private static void raidMenu(Probe player, String country, String village) {
        run(player, "t menu");
        click(player, 41);
        check(name(player, 22).equals("Рейд на село") && name(player, 19).equals("Аркуш договору"), "the page of diplomacy: " + buttons(player));
        click(player, 22);
        press(player, country);
        press(player, "Село «" + village + "»");
    }

    private static Object field(String type, String name) {
        try {
            Field f = Class.forName(type).getDeclaredField(name);
            f.setAccessible(true);
            return f.get(null);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /** Moves the original of this paper into the main hand. */
    private static void take(Probe player, UUID id) {
        var pocket = player.getInventory();
        for (int i = 0; i < pocket.getContainerSize(); i++)
            if (id.equals(Papers.docId(pocket.getItem(i)))) {
                ItemStack paper = pocket.removeItemNoUpdate(i), held = player.getMainHandItem();
                pocket.setItem(i, held);
                pocket.setItem(pocket.selected, paper);
                return;
            }
    }

    // ---- the world map: discovery, letters, spies ----

    @SuppressWarnings("unchecked")
    private static <T> T realms(String method, Class<?>[] types, Object... args) {
        try {
            Method m = Class.forName("ua.empirecraft.registry.Realms").getDeclaredMethod(method, types);
            m.setAccessible(true);
            return (T) m.invoke(null, args);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static List<Realm> atlasOf(Probe who) {
        return realms("view", new Class<?>[] {UUID.class}, who.getUUID());
    }

    private static Realm onMap(Probe who, UUID country) {
        return atlasOf(who).stream().filter(one -> one.id().equals(country)).findFirst().orElse(null);
    }

    private static Desk deskOf(Probe who) {
        return realms("desk", new Class<?>[] {UUID.class, long.class}, who.getUUID(), System.currentTimeMillis());
    }

    /** What the button of the map answers: a Component when it was done, a String with the reason when not. */
    private static Object act(Probe who, AtlasNet.Act act) {
        return realms("perform", new Class<?>[] {net.minecraft.server.level.ServerPlayer.class, AtlasNet.Act.class, long.class}, who, act, System.currentTimeMillis());
    }

    /** Puts the player into a chunk and lets them look around. */
    private static void walk(Probe who, int chunkX, int chunkZ) {
        who.setPos(chunkX * 16 + 8, 100, chunkZ * 16 + 8);
        realms("look", new Class<?>[] {net.minecraft.server.level.ServerPlayer.class, String.class, net.minecraft.world.level.ChunkPos.class},
                who, "minecraft:overworld", new net.minecraft.world.level.ChunkPos(chunkX, chunkZ));
    }

    private static int seenChunks(Realm realm) {
        return realm.lands().stream().mapToInt(l -> l.chunks().length).sum();
    }

    private static void worldMap(ServerLevel level, Probe admin, Probe bandit) {
        int x = 1600, z = 1600; // chunks: nobody else is near
        Probe north = probe(level, "itest_north", x * 16 + 8, 100, z * 16 + 8), south = probe(level, "itest_south", (x + 40) * 16 + 8, 100, z * 16 + 8);
        Probe walker = probe(level, "itest_walker", 0, 100, 0);
        UUID[] id = new UUID[3];
        STEPS.add(() -> {
            for (Probe one : List.of(north, south)) server.getProfileCache().add(one.getGameProfile()); // as after a real login
            run(north, "town new Північне_Князівство");
            run(south, "town new Південне_Князівство");
            var store = ua.empirecraft.townyforge.TownyForge.store();
            id[0] = store.townOf(north.getUUID()).id;
            id[1] = store.townOf(south.getUUID()).id;
            id[2] = store.townOf(bandit.getUUID()).id;
            for (int dx = 0; dx < 12; dx++) for (int dz = 0; dz < 12; dz++) {
                store.townOf(north.getUUID()).claims.add(ua.empirecraft.townyforge.TownStore.claimKey("minecraft:overworld", x + dx, z + dz));
                store.townOf(south.getUUID()).claims.add(ua.empirecraft.townyforge.TownStore.claimKey("minecraft:overworld", x + 40 + dx, z + dz));
            }
            var gov = States.Field.GOVERNMENT.options.get(0);
            States.set(id[1], States.Field.GOVERNMENT, gov.id());
            check(atlasOf(walker).isEmpty(), "somebody without a country starts with an empty map");
            Realm own = onMap(north, id[0]);
            check(own != null && own.own() && own.known() == Topic.ALL && seenChunks(own) >= 144, "a citizen sees their own country whole");
            check(atlasOf(north).size() == 1, "and nobody else's");
        });
        STEPS.add(() -> {
            walk(north, x + 38, z + 5);
            check(onMap(north, id[1]) == null, "two chunks from the border nothing is seen yet");
            walk(north, x + 39, z + 5);
            Realm met = onMap(north, id[1]);
            check(met != null && met.known() == 0 && met.name().equals("Південне_Князівство") && "itest_south".equals(met.leader().nick()), "a chunk from the border the country, its name and its head appear");
            check(seenChunks(met) == 21 && met.lands().get(0).open().length > 0, "with the piece of border walked by: " + seenChunks(met));
            check(met.government().isEmpty() && met.culture().isEmpty() && met.religion().isEmpty() && met.alliance().isEmpty() && met.places().isEmpty(), "the rest stays unknown and is never sent");
            check(onMap(south, id[0]) == null, "the neighbour noticed nothing");
            walk(walker, x + 39, z + 5);
            check(onMap(walker, id[1]) != null, "strangers without a country discover too");
        });
        STEPS.add(() -> {
            check(act(walker, new AtlasNet.Act(AtlasNet.Kind.WRITE, id[1], Topic.ALL, 0, "")) instanceof String, "without a country no letters");
            check(act(south, new AtlasNet.Act(AtlasNet.Kind.WRITE, id[0], Topic.ALL, 0, "")) instanceof String, "an unseen country gets no letter");
            check(act(north, new AtlasNet.Act(AtlasNet.Kind.WRITE, id[1], Topic.GOVERNMENT.bit | Topic.BORDERS.bit, Topic.CULTURE.bit, "Пізнаймося")) instanceof Component, "the head writes a letter");
            check(deskOf(north).letters().size() == 1 && !deskOf(north).letters().get(0).incoming(), "it is on the writer's desk");
            Desk.Letter in = deskOf(south).letters().get(0);
            check(in.incoming() && in.want() == (Topic.GOVERNMENT.bit | Topic.BORDERS.bit) && in.give() == Topic.CULTURE.bit && in.note().equals("Пізнаймося"), "and on the other's");
            check(onMap(north, id[1]).known() == 0, "nothing is learned before the answer");
            check(act(north, AtlasNet.Act.letter(AtlasNet.Kind.ACCEPT, in.id())) instanceof String, "nobody answers their own letter");
            check(act(south, AtlasNet.Act.letter(AtlasNet.Kind.ACCEPT, in.id())) instanceof Component, "the other head agrees");
            Realm there = onMap(north, id[1]), back = onMap(south, id[0]);
            check(there.known() == (Topic.GOVERNMENT.bit | Topic.BORDERS.bit) && !there.government().isEmpty() && there.culture().isEmpty() && seenChunks(there) >= 144, "the asker knows what was asked, not more");
            check(back != null && back.known() == Topic.CULTURE.bit && back.lands().isEmpty(), "the other learns what was promised: " + back);
            check(act(south, new AtlasNet.Act(AtlasNet.Kind.WRITE, id[0], Topic.HOLDINGS.bit, 0, "")) instanceof Component, "now they can write back");
            check(act(north, AtlasNet.Act.letter(AtlasNet.Kind.REFUSE, deskOf(north).letters().stream().filter(Desk.Letter::incoming).findFirst().orElseThrow().id())) instanceof Component, "and be refused");
            check(onMap(south, id[0]).known() == Topic.CULTURE.bit, "a refusal teaches nothing");
        });
        STEPS.add(() -> {
            check(act(north, new AtlasNet.Act(AtlasNet.Kind.SPY, id[1], 0, 0, "")) instanceof String, "no spy without the building");
            server.getPlayerList().op(admin.getGameProfile());
            run(admin, "emc buildings admin instant secret_chancery Північне_Князівство");
            check(deskOf(north).chancery(), "the secret chancery stands: " + admin.last());
            check(onMap(north, id[0]).places().stream().anyMatch(p -> p.kind() == Realm.CITY && p.buildings().contains("Таємна канцелярія")
                    && "itest_north".equals(p.owner().nick())), "the card of a holding tells its lord and buildings: " + onMap(north, id[0]).places());
            check(act(north, new AtlasNet.Act(AtlasNet.Kind.SPY, id[1], 0, 0, "")) instanceof Component, "a spy leaves");
            check(act(north, new AtlasNet.Act(AtlasNet.Kind.SPY, id[1], 0, 0, "")) instanceof String, "one at a time");
            check(id[1].equals(deskOf(north).spyTarget()) && deskOf(north).spyLeft() > 0, "he is on his way");
            server.getPlayerList().op(north.getGameProfile());
            run(north, "emc map spy now");
            server.getPlayerList().deop(north.getGameProfile());
            wait = 30; // upkeep runs once a second
        });
        STEPS.add(() -> {
            check(onMap(north, id[1]).known() == Topic.ALL && deskOf(north).spyTarget() == null, "the spy returned with everything");
            check(realms("hidden", new Class<?>[] {UUID.class}, id[2]).equals(Stats.view(id[2]).bandit()), "bands hide from the map");
            if (Stats.view(id[2]).bandit()) {
                ua.empirecraft.townyforge.TownyForge.store().towns.get(id[2]).claims.add(ua.empirecraft.townyforge.TownStore.claimKey("minecraft:overworld", x + 80, z));
                walk(walker, x + 80, z);
                check(onMap(walker, id[2]) == null, "even to somebody who stands on their land");
                check(act(bandit, new AtlasNet.Act(AtlasNet.Kind.WRITE, id[1], Topic.ALL, 0, "")) instanceof String, "and write no letters");
            }
        });
    }

    private static void persistence() {
        STEPS.add(() -> {
            int before;
            try {
                before = Integer.parseInt(Files.readString(server.getServerDirectory().resolve("itest-phase1.done")).trim());
            } catch (java.io.IOException ex) {
                throw new IllegalStateException(ex);
            }
            check(ledgerSize() == before && before >= 5, "applications survive a restart: " + ledgerSize() + " vs " + before);
            Console console = new Console();
            runConsole(console, "emc buildings admin list accepted");
            check(console.heardText("Київ") && console.heardText("Барліг"), "accepted settlements survive a restart");
            runConsole(console, "emc buildings admin list rejected");
            check(console.heardText("Частокіл"), "rejection reasons survive a restart");
            UUID kyiv = Countries.all().stream().filter(c -> c.name().equals("Тестова_Русь")).findFirst().orElseThrow().id();
            Stats.View v = Stats.view(kyiv);
            check(v.armyLimit() >= 20 && v.manpower() >= 1, "town stats survive a restart (the captured fortress adds army): " + v);
            var village = ((ua.empirecraft.registry.core.Ledger) ledger()).villages.values().stream().filter(st -> "wood".equals(st.resource)).findFirst();
            check(village.isPresent() && village.get().chests.size() == 1 && !village.get().chests.get(0).confirmed && !village.get().log.isEmpty(),
                    "village resource, chest (paused after the capture) and log survive a restart");
            check(((ua.empirecraft.registry.core.Ledger) ledger()).raids.size() == 3
                    && ((ua.empirecraft.registry.core.Ledger) ledger()).raids.get(0).loot.size() >= 2, "raid history survives a restart");
            check(((ua.empirecraft.registry.core.Ledger) ledger()).captures.size() == 4, "capture history survives a restart");
            UUID mayorId = UUID.nameUUIDFromBytes("itest:itest_mayor".getBytes(StandardCharsets.UTF_8));
            check(Papers.hasSignature(mayorId), "signatures survive a restart");
            var titled = Countries.byId(kyiv).orElseThrow().residents().stream().filter(one -> "Суддя".equals(Ranks.honour(kyiv, one))).toList();
            check(titled.size() == 1, "a title without land survives a restart: " + titled);
            check(People.shown(mayorId).equals("Іван"), "what the nameplate shows survives a restart: " + People.shown(mayorId));
            check("Іваненко-Сірко Іван Петрович".equals(People.full(mayorId)), "names survive a restart: " + People.full(mayorId));
            UUID guest = UUID.nameUUIDFromBytes("itest:itest_guest".getBytes(StandardCharsets.UTF_8));
            check(!Rights.common(kyiv, Rights.Right.CHESTS) && Rights.common(kyiv, Rights.Right.BUILD) && Rights.guests(kyiv).contains(guest)
                    && Rights.may(kyiv, guest, Rights.Right.CHESTS) && !Rights.may(kyiv, guest, Rights.Right.DOORS), "rights and guests survive a restart: " + Rights.describe(kyiv, guest));
            check(Rights.openDoors(kyiv), "and the doors open for strangers");
            UUID south = Countries.byName("Південне_Князівство").orElseThrow().id(), north = UUID.nameUUIDFromBytes("itest:itest_north".getBytes(StandardCharsets.UTF_8));
            List<Realm> map = realms("view", new Class<?>[] {UUID.class}, north);
            check(map.stream().anyMatch(one -> one.id().equals(south) && one.known() == Topic.ALL), "what the spy learned survives a restart");
            UUID walker = UUID.nameUUIDFromBytes("itest:itest_walker".getBytes(StandardCharsets.UTF_8));
            map = realms("view", new Class<?>[] {UUID.class}, walker);
            check(map.stream().anyMatch(one -> one.id().equals(south) && one.known() == 0 && seenChunks(one) == 21), "and what was walked by");
            check(States.of(kyiv).culture().equals("rus") && States.of(kyiv).complete(), "culture, religion and government survive a restart: " + States.of(kyiv));
        });
    }

    // ---- helpers ----

    private static Probe probe(ServerLevel level, String name, int x, int y, int z) {
        Probe p = new Probe(level, name);
        p.setPos(x, y, z);
        return p;
    }

    private static void run(Probe player, String command) {
        server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), command);
    }

    private static void runConsole(Console console, String command) {
        CommandSourceStack source = new CommandSourceStack(console, Vec3.ZERO, Vec2.ZERO, server.overworld(), 4, "itest",
                Component.literal("itest"), server, null);
        server.getCommands().performPrefixedCommand(source, command);
    }

    private static final java.util.Map<UUID, Long> LAST_CLICK = new java.util.HashMap<>();

    /**
     * A left click on a menu slot. Menus take one click per 150 ms of wall-clock time, and a server catching up runs
     * the 5 ticks between steps faster than that, so the click waits out the rest of the 150 ms first.
     */
    private static void click(Probe player, int slot) {
        Long last = LAST_CLICK.get(player.getUUID());
        if (last != null) {
            long left = last + 170_000_000L - System.nanoTime();
            if (left > 0) {
                try {
                    Thread.sleep(left / 1_000_000L + 1);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }
        player.containerMenu.clicked(slot, 0, ClickType.PICKUP, player);
        LAST_CLICK.put(player.getUUID(), System.nanoTime());
    }

    private static String name(Probe player, int slot) {
        ItemStack stack = player.containerMenu.getSlot(slot).getItem();
        return stack.isEmpty() ? "" : stack.getHoverName().getString();
    }

    private static String lore(Probe player, int slot) {
        ItemLore lore = player.containerMenu.getSlot(slot).getItem().get(DataComponents.LORE);
        if (lore == null) return "";
        StringBuilder text = new StringBuilder();
        for (Component line : lore.lines()) text.append(line.getString()).append(' ');
        return text.toString();
    }

    private static int idFrom(String message) {
        int hash = message.indexOf("Заявку #");
        if (hash < 0) return 0;
        int start = hash + "Заявку #".length(), end = start;
        while (end < message.length() && Character.isDigit(message.charAt(end))) end++;
        return end > start ? Integer.parseInt(message.substring(start, end)) : 0;
    }

    private static Object ledger() {
        return call("ua.empirecraft.registry.EmpireRegistry", "ledger");
    }

    private static int ledgerSize() {
        try {
            return ((List<?>) ledger().getClass().getField("applications").get(ledger())).size();
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    @SuppressWarnings("unchecked")
    private static List<String> notices(Probe player) {
        try {
            Object ledger = ledger();
            java.util.Map<UUID, List<String>> notices = (java.util.Map<UUID, List<String>>) ledger.getClass().getField("notices").get(ledger);
            return notices.getOrDefault(player.getUUID(), List.of());
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static void clearCooldown() {
        try {
            Field field = Class.forName("ua.empirecraft.registry.EmpireRegistry").getDeclaredField("LAST_SUBMIT");
            field.setAccessible(true);
            ((java.util.Map<?, ?>) field.get(null)).clear();
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static boolean capture(Probe player, String text) {
        return (Boolean) call("ua.empirecraft.registry.Prompts", "capture", player, text);
    }

    private static Object call(String type, String method, Object... args) {
        try {
            for (Method m : Class.forName(type).getDeclaredMethods()) {
                if (!m.getName().equals(method) || m.getParameterCount() != args.length) continue;
                m.setAccessible(true);
                return m.invoke(null, args);
            }
            throw new NoSuchMethodException(type + "." + method);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    static void check(boolean ok, String what) {
        checks++;
        if (!ok) throw new AssertionError(what);
        LOG.info("ok {}", what);
    }

    private static void fail(String why) {
        done = true;
        LOG.error("ITEST_FAIL {}", why);
        server.halt(false);
    }
}
