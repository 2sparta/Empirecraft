package ua.empirecraft.townyforge;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import ua.empirecraft.townyforge.api.Stats;
import ua.empirecraft.townyforge.stats.StatsSettings;
import ua.empirecraft.townyforge.stats.TownStats;

/**
 * Owner's rules for diplomacy: wars are declared only by the administration (players open a ticket),
 * treaties (alliance, non-aggression, trade, passage) need an accepted diplomacy table in the capital.
 * Both switches live in {@code config/empirecraft-town-stats.json}.
 */
public final class DiploRules {
    public static final String WAR_BY_ADMIN = "Війну оголошує лише адміністрація: відкрийте тікет у каналі «реєстрація конфлікту».";

    public static final String PAPER_ONLY = "Договори укладають на папері з печатками: /t menu → «Дипломатія».";

    private DiploRules() {}

    static boolean onPaper() {
        return TownStats.settings().treatiesOnPaper && net.neoforged.fml.ModList.get().isLoaded("empirecraft_diplomacy");
    }

    static boolean warNeedsAdmin(ServerPlayer player) {
        return TownStats.settings().warNeedsAdmin && !player.hasPermissions(2);
    }

    /** Null when the capital may sign treaties, otherwise the reason. */
    public static String treatyLocked(TownStore.Town capital) {
        StatsSettings settings = TownStats.settings();
        String key = settings.treatyUnlock == null ? "" : settings.treatyUnlock.trim();
        if (key.isEmpty() || capital == null || Stats.unlocked(capital.id, key)) return null;
        return "Договори відкриває «Стіл дипломатії» у столиці: зареєструйте його через /emc buildings.";
    }

    /** {@code /emc diplo war|peace <нація> <нація>} for admins (names in Cyrillic, separated by a space). */
    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("diplo")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("war").then(Commands.argument("nations", StringArgumentType.greedyString())
                        .executes(c -> war(c, true))))
                .then(Commands.literal("break").then(Commands.argument("nations", StringArgumentType.greedyString())
                        .executes(DiploRules::breakAll)))
                .then(Commands.literal("dissolve").then(Commands.argument("nation", StringArgumentType.greedyString())
                        .executes(DiploRules::dissolve)))
                .then(Commands.literal("peace").then(Commands.argument("nations", StringArgumentType.greedyString())
                        .executes(c -> war(c, false))));
    }

    /** Every treaty between the two ends at once; an alliance they are both in is {@code dissolve}'s business. */
    private static int breakAll(CommandContext<CommandSourceStack> c) {
        TownStore store = TownyForge.store();
        String[] names = StringArgumentType.getString(c, "nations").trim().split("\\s+");
        TownStore.Nation a = store == null || names.length != 2 ? null : store.realm(names[0]), b = a == null ? null : store.realm(names[1]);
        if (a == null || b == null || a.id.equals(b.id)) {
            c.getSource().sendFailure(Component.literal("Формат: /emc diplo break <держава> <держава>. Країни одного альянсу: /emc diplo dissolve <держава>"));
            return 0;
        }
        int broken = 0;
        for (ua.empirecraft.townyforge.api.Treaties.Pact pact : ua.empirecraft.townyforge.api.Treaties.pacts(a.id))
            if (pact.other(a.id).equals(b.id) && ua.empirecraft.townyforge.api.Treaties.breakOff(pact.id(), null) == null) broken++;
        if (broken == 0) {
            c.getSource().sendFailure(Component.literal("Чинних договорів між ними немає"));
            return 0;
        }
        String text = "Розірвано договорів: " + broken + " (" + a.name + " і " + b.name + ")";
        c.getSource().sendSuccess(() -> Component.literal(text), true);
        TownStats.LOG.info("Admin {}: {}", c.getSource().getTextName(), text);
        return broken;
    }

    private static int dissolve(CommandContext<CommandSourceStack> c) {
        TownStore store = TownyForge.store();
        TownStore.Nation nation = store == null ? null : store.realm(StringArgumentType.getString(c, "nation").trim());
        String problem = ua.empirecraft.townyforge.api.Treaties.dissolve(nation == null ? null : nation.id);
        if (problem != null) {
            c.getSource().sendFailure(Component.literal(problem));
            return 0;
        }
        String text = "Альянс " + nation.name + " розпущено";
        c.getSource().sendSuccess(() -> Component.literal(text), true);
        TownStats.LOG.info("Admin {}: {}", c.getSource().getTextName(), text);
        return 1;
    }

    private static int war(CommandContext<CommandSourceStack> c, boolean war) {
        TownStore store = TownyForge.store();
        String[] names = StringArgumentType.getString(c, "nations").trim().split("\\s+");
        if (store == null || names.length != 2) {
            c.getSource().sendFailure(Component.literal("Формат: /emc diplo " + (war ? "war" : "peace") + " <нація> <нація>"));
            return 0;
        }
        TownStore.Nation a = store.realm(names[0]), b = store.realm(names[1]);
        if (a == null || b == null || a.id.equals(b.id)) {
            c.getSource().sendFailure(Component.literal("Потрібні дві різні нації: " + names[0] + ", " + names[1]));
            return 0;
        }
        if (war) {
            if (store.atWar(a.id, b.id)) {
                c.getSource().sendFailure(Component.literal("Вони вже воюють"));
                return 0;
            }
            TownStore.Treaty treaty = new TownStore.Treaty(UUID.randomUUID(), a.id, b.id, "WAR");
            treaty.status = "ACTIVE";
            treaty.terms = "війна, оголошена адміністрацією";
            store.treaties.put(treaty.id, treaty);
        } else {
            store.treaties.values().removeIf(t -> "WAR".equals(t.kind)
                    && ((t.a.equals(a.id) && t.b.equals(b.id)) || (t.a.equals(b.id) && t.b.equals(a.id))));
        }
        store.setDirty();
        String text = (war ? "Війна: " : "Мир: ") + a.name + " — " + b.name;
        c.getSource().sendSuccess(() -> Component.literal(text), true);
        TownStats.LOG.info("Admin {}: {}", c.getSource().getTextName(), text);
        return 1;
    }
}
