package ua.empirecraft.itest;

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

        @Override
        public void sendSystemMessage(Component message, boolean overlay) {
            heard.add(message.getString());
            LOG.info("[{}] {}", getGameProfile().getName(), message.getString());
        }

        @Override
        public OptionalInt openMenu(MenuProvider provider, Consumer<RegistryFriendlyByteBuf> extra) {
            AbstractContainerMenu menu = provider.createMenu(++counter, getInventory(), this);
            if (menu == null) return OptionalInt.empty();
            containerMenu = menu;
            return OptionalInt.of(menu.containerId);
        }

        @Override
        public OptionalInt openMenu(MenuProvider provider) {
            return openMenu(provider, (Consumer<RegistryFriendlyByteBuf>) null);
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

    private static void tick(ServerTickEvent.Post event) {
        if (done || STEPS.isEmpty()) return;
        if (wait-- > 0) return;
        wait = 4;
        try {
            STEPS.get(step++).run();
        } catch (Throwable failure) {
            fail("step " + step + ": " + failure);
            LOG.error("itest failure", failure);
            return;
        }
        if (step >= STEPS.size()) {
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
        int[] ids = new int[8];

        STEPS.add(() -> {
            run(mayor, "town new Тестова_Русь");
            check(mayor.heardText("засновано"), "Cyrillic country name accepted by /town new");
            run(chief, "town new Розбійники_Вовки");
            check(chief.heardText("засновано"), "bandit country created");
        });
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
        // The chest menu: Анкета 1 with a chat prompt for the name, then submit.
        STEPS.add(() -> {
            clearCooldown();
            call("ua.empirecraft.registry.Menus", "openHome", mayor);
            check(name(mayor, 20).contains("Анкета 1") && name(mayor, 22).contains("Анкета 2"), "home page shows both forms");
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
            server.getPlayerList().deop(admin.getGameProfile());
            server.overworld().getDataStorage().save();
            try {
                Files.writeString(marker, String.valueOf(ledgerSize()));
            } catch (java.io.IOException ex) {
                throw new IllegalStateException(ex);
            }
        });
    }

    /** Second boot: what the first boot accepted is still there. */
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

    private static void click(Probe player, int slot) {
        player.containerMenu.clicked(slot, 0, ClickType.PICKUP, player);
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
