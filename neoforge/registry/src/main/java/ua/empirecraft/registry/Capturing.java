package ua.empirecraft.registry;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import ua.empirecraft.registry.core.Application;
import ua.empirecraft.registry.core.Captures;
import ua.empirecraft.registry.core.Captures.Capture;
import ua.empirecraft.registry.core.Catalog;
import ua.empirecraft.registry.core.Raids;
import ua.empirecraft.registry.core.VillageEconomy;
import ua.empirecraft.townyforge.TownyForge;
import ua.empirecraft.townyforge.api.Countries;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Stage 5: captures of villages and fortresses and attacks on bandit lairs. The admin opens one after the ticket, the
 * owner is warned, the assault is fought in the game, and the admin records the result. Rules live in {@link Captures}.
 */
final class Capturing {
    private static int ticks;

    private Capturing() {}

    static void onTick(ServerTickEvent.Post event) {
        MinecraftServer server = EmpireRegistry.server();
        if (server == null || ++ticks % 20 != 0) return;
        if (!Countries.ready() || EmpireRegistry.frozen() != null) return;
        stepAll(server, System.currentTimeMillis());
    }

    static void stepAll(MinecraftServer server, long now) {
        boolean changed = false;
        for (Capture c : EmpireRegistry.ledger().captures) {
            if (!Captures.step(c, now)) continue;
            changed = true;
            String what = what(c);
            Raiding.tellCountry(server, c.defender, what + " «" + c.targetName + "»: попередження скінчилось, «" + c.attackerName + "» може починати штурм.");
            Raiding.tellCountry(server, c.attacker, what + " «" + c.targetName + "»: можна починати штурм. Результат підтвердить адміністрація.");
            Villages.tellAdmins(server, what + " «" + c.targetName + "» (" + c.attackerName + " проти " + c.defenderName
                    + "): штурм почався. Підсумок: /emc capture win|fail " + c.target);
        }
        if (changed) EmpireRegistry.dirty();
    }

    static String what(Capture c) {
        return switch (c.targetType) {
            case "fortress" -> "Штурм фортеці";
            case "lair" -> "Напад на лігво";
            default -> "Захоплення села";
        };
    }

    /** Bandit countries in the country's nation (the clan), itself included. 1 for a band without a nation. */
    static int clanBands(Countries.Country country) {
        if (country.nation() == null) return EmpireRegistry.rules().bandit(country.name()) ? 1 : 0;
        int n = 0;
        for (Countries.Country other : Countries.all())
            if (Objects.equals(other.nation(), country.nation()) && EmpireRegistry.rules().bandit(other.name())) n++;
        return n;
    }

    /** A settlement by application number or name (Cyrillic in quotes). */
    static Application settlement(String text) {
        try {
            Application a = EmpireRegistry.ledger().get(Integer.parseInt(text.trim()));
            return a != null && a.kind == Application.Kind.SETTLEMENT ? a : null;
        } catch (NumberFormatException notNumber) {
            String key = text.trim().toLowerCase(Locale.ROOT);
            for (Application a : EmpireRegistry.ledger().applications)
                if (a.kind == Application.Kind.SETTLEMENT && a.status == Application.Status.ACCEPTED && a.name.toLowerCase(Locale.ROOT).equals(key))
                    return a;
            return null;
        }
    }

    static String typeName(Application a) {
        Catalog.SettlementType type = EmpireRegistry.catalog().settlements.get(a.settlementType);
        return type == null ? a.settlementType : type.name();
    }

    /**
     * Gives the settlement to another country. A fortress takes along its villages that its old holder held. Village
     * chests stand on the old holder's land, so they are paused until the new holder adds its own (or an admin confirms).
     */
    static List<Integer> transfer(Application a, UUID to, String toName, String actor) {
        List<Integer> moved = new ArrayList<>();
        UUID from = a.holder();
        move(a, to, toName, actor);
        moved.add(a.id);
        if ("fortress".equals(a.settlementType)) {
            for (Application v : EmpireRegistry.ledger().find(v -> v.kind == Application.Kind.SETTLEMENT && v.parent == a.id
                    && v.status == Application.Status.ACCEPTED && Objects.equals(v.holder(), from))) {
                move(v, to, toName, actor + ", разом із фортецею «" + a.name + "»");
                moved.add(v.id);
            }
        }
        EmpireRegistry.dirty();
        StatsSync.request();
        return moved;
    }

    private static void move(Application a, UUID to, String toName, String actor) {
        a.owner = to;
        a.history.add(new Application.Event(System.currentTimeMillis(), actor, "перейшло до «" + toName + "»"));
        if (!Villages.isVillage(a)) return;
        VillageEconomy.State state = EmpireRegistry.ledger().villages.get(a.id);
        if (state == null) return;
        int paused = 0;
        for (VillageEconomy.Chest chest : state.chests) if (chest.confirmed) {
            chest.confirmed = false;
            paused++;
        }
        state.note(TownyForge.calendarDay(), "Село перейшло до «" + toName + "»" + (paused > 0 ? ", " + paused + " скрині чекають підтвердження" : ""));
    }

    // ---- commands ----

    /** /emc capture ... */
    static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("capture")
                .executes(Capturing::help)
                .then(Commands.literal("status").then(Commands.argument("target", StringArgumentType.string()).executes(Capturing::status)))
                .then(Commands.literal("list").requires(EmpireRegistry::admin).executes(Capturing::list))
                .then(Commands.literal("start").requires(EmpireRegistry::admin).then(Commands.argument("target", StringArgumentType.string())
                        .then(Commands.argument("attacker", StringArgumentType.greedyString()).executes(Capturing::start))))
                .then(Commands.literal("win").requires(EmpireRegistry::admin).then(Commands.argument("target", StringArgumentType.string())
                        .executes(c -> finish(c, Captures.Phase.WON))))
                .then(Commands.literal("fail").requires(EmpireRegistry::admin).then(Commands.argument("target", StringArgumentType.string())
                        .executes(c -> finish(c, Captures.Phase.FAILED))))
                .then(Commands.literal("stop").requires(EmpireRegistry::admin).then(Commands.argument("target", StringArgumentType.string())
                        .executes(c -> finish(c, Captures.Phase.CANCELLED))))
                .then(Commands.literal("give").requires(EmpireRegistry::admin).then(Commands.argument("target", StringArgumentType.string())
                        .then(Commands.argument("country", StringArgumentType.greedyString()).executes(Capturing::give))));
    }

    private static int help(CommandContext<CommandSourceStack> c) {
        Raids.Config r = Raiding.config();
        say(c, "Захоплення: тікет у «реєстрація конфлікту» → адміністрація відкриває штурм → власника попереджають (село "
                + r.captureVillageWarnMinutes + " хв, фортеця " + r.captureFortressWarnMinutes + " хв, лігво " + r.lairAttackWarnMinutes
                + " хв) → штурм → результат підтверджує адміністрація.");
        say(c, "Банда бере села; фортецю — лише клан (нація з " + r.clanBands + " банд), разом із нею переходять її села. "
                + "Країни забирають у розбійників села й фортеці та атакують лігва. Міста не захоплюються.");
        say(c, "Потрібен хоча б один гравець країни-власника онлайн. Після вайпу: " + Raiding.season(LocalDate.now()) + ". /emc capture status <поселення>");
        if (EmpireRegistry.admin(c.getSource()))
            say(c, "Адмін: start <поселення> <нападник>, win|fail|stop <поселення>, give <поселення> <країна>, list");
        return 1;
    }

    private static int start(CommandContext<CommandSourceStack> c) {
        if (EmpireRegistry.frozen() != null) return fail(c, EmpireRegistry.frozen());
        Application a = settlement(StringArgumentType.getString(c, "target"));
        if (a == null) return fail(c, "Поселення не знайдено. Вкажіть номер заявки або назву в лапках.");
        String attackerName = StringArgumentType.getString(c, "attacker").trim();
        Optional<Countries.Country> attacker = Countries.byName(attackerName);
        if (attacker.isEmpty()) return fail(c, "Країни «" + attackerName + "» немає.");
        MinecraftServer server = c.getSource().getServer();
        UUID defender = a.holder();
        String defenderName = defender == null ? "" : Countries.byId(defender).map(Countries.Country::name).orElse("");
        boolean attackerBandit = EmpireRegistry.rules().bandit(attacker.get().name());
        String why = Captures.refuse(Raiding.config(), Raids.afterWipe(Raiding.config(), LocalDate.now()), a.settlementType,
                a.status == Application.Status.ACCEPTED, attacker.get().id().equals(defender), attackerBandit, clanBands(attacker.get()),
                !defenderName.isEmpty() && EmpireRegistry.rules().bandit(defenderName), Raiding.online(server, defender),
                EmpireRegistry.ledger().liveCapture(a.id) != null);
        if (why != null) return fail(c, "Штурм не можна відкрити: " + why + ".");
        Capture cap = Captures.start(Raiding.config(), a, attacker.get().id(), attacker.get().name(), defender, defenderName,
                c.getSource().getTextName(), System.currentTimeMillis());
        EmpireRegistry.ledger().captures.add(cap);
        EmpireRegistry.dirty();
        int warn = Captures.warnMinutes(Raiding.config(), a.settlementType);
        Raiding.tellCountry(server, defender, "Увага! " + what(cap) + " «" + a.name + "» (" + a.coords() + "): «" + cap.attackerName
                + "» почне штурм через " + warn + " хв.");
        Raiding.tellCountry(server, cap.attacker, "Адміністрація відкрила: " + what(cap).toLowerCase(Locale.ROOT) + " «" + a.name + "» ("
                + a.coords() + "). Штурм — через " + warn + " хв.");
        discord(server, what(cap) + ": оголошено", cap, a);
        return say(c, what(cap) + " «" + a.name + "» відкрито, штурм через " + warn + " хв.");
    }

    private static int finish(CommandContext<CommandSourceStack> c, Captures.Phase phase) {
        Application a = settlement(StringArgumentType.getString(c, "target"));
        Capture cap = a == null ? null : EmpireRegistry.ledger().liveCapture(a.id);
        if (cap == null) return fail(c, "На це поселення зараз немає штурму.");
        if (phase == Captures.Phase.WON && cap.phase == Captures.Phase.WARNING)
            return fail(c, "Попередження ще не скінчилося: штурм не міг початися. Скасувати — /emc capture stop.");
        MinecraftServer server = c.getSource().getServer();
        String actor = c.getSource().getTextName();
        cap.phase = phase;
        cap.endedAt = System.currentTimeMillis();
        cap.note = phase.label + " (" + actor + ")";
        String result;
        if (phase == Captures.Phase.WON && Captures.takes(cap.targetType)) {
            cap.moved.addAll(transfer(a, cap.attacker, cap.attackerName, actor));
            result = "«" + a.name + "» тепер належить «" + cap.attackerName + "»" + (cap.moved.size() > 1 ? " разом із " + (cap.moved.size() - 1) + " селами" : "") + ".";
        } else if (phase == Captures.Phase.WON) {
            result = "Напад на лігво «" + a.name + "» вдався. Лігво не захоплюється.";
        } else if (phase == Captures.Phase.FAILED) {
            result = "Штурм «" + a.name + "» відбито.";
        } else {
            result = "Штурм «" + a.name + "» скасовано адміністрацією.";
        }
        EmpireRegistry.dirty();
        Raiding.tellCountry(server, cap.defender, result);
        Raiding.tellCountry(server, cap.attacker, result);
        discord(server, what(cap) + ": " + phase.label, cap, a);
        return say(c, result);
    }

    private static int give(CommandContext<CommandSourceStack> c) {
        if (EmpireRegistry.frozen() != null) return fail(c, EmpireRegistry.frozen());
        Application a = settlement(StringArgumentType.getString(c, "target"));
        if (a == null || a.status != Application.Status.ACCEPTED) return fail(c, "Прийнятого поселення не знайдено.");
        String name = StringArgumentType.getString(c, "country").trim();
        Optional<Countries.Country> to = Countries.byName(name);
        if (to.isEmpty()) return fail(c, "Країни «" + name + "» немає.");
        List<Integer> moved = transfer(a, to.get().id(), to.get().name(), c.getSource().getTextName());
        return say(c, typeName(a) + " «" + a.name + "» передано «" + to.get().name() + "»" + (moved.size() > 1 ? " разом із " + (moved.size() - 1) + " селами" : "") + ".");
    }

    static String describe(Capture cap) {
        String state = switch (cap.phase) {
            case WARNING -> "штурм через " + Math.max(0, (cap.assaultAt - System.currentTimeMillis() + 59_999) / 60_000) + " хв";
            case ASSAULT -> "штурм триває, чекає рішення адміністрації";
            default -> cap.note;
        };
        return what(cap) + " «" + cap.targetName + "»: «" + cap.attackerName + "» проти «" + cap.defenderName + "» — " + state;
    }

    private static int status(CommandContext<CommandSourceStack> c) {
        Application a = settlement(StringArgumentType.getString(c, "target"));
        if (a == null || a.bandit && !EmpireRegistry.admin(c.getSource())) return fail(c, "Поселення не знайдено."); // lairs are secret
        Capture live = EmpireRegistry.ledger().liveCapture(a.id);
        String holder = Optional.ofNullable(a.holder()).flatMap(Countries::byId)
                .map(h -> Raiding.bandit(h) && !EmpireRegistry.admin(c.getSource()) ? "розбійники" : h.name()).orElse("немає");
        say(c, typeName(a) + " «" + a.name + "», власник: " + holder + (Objects.equals(a.holder(), a.country) ? "" : " (захоплено)"));
        return say(c, live == null ? "Штурму зараз немає." : describe(live));
    }

    private static int list(CommandContext<CommandSourceStack> c) {
        List<Capture> all = EmpireRegistry.ledger().captures;
        if (all.isEmpty()) return say(c, "Штурмів ще не було.");
        for (Capture cap : all.subList(Math.max(0, all.size() - 10), all.size())) say(c, (cap.phase.live() ? "● " : "  ") + describe(cap));
        return all.size();
    }

    private static void discord(MinecraftServer server, String title, Capture cap, Application a) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("Поселення", typeName(a) + " «" + a.name + "» (#" + a.id + (a.bandit ? "" : ", " + a.coords()) + ")");
        fields.put("Нападник", cap.attackerName);
        fields.put("Власник", cap.defenderName);
        fields.put("Стан", cap.phase.label);
        Discord.send(server, EmpireRegistry.settings().discordChannel, title, "Захоплення поселень", fields);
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
