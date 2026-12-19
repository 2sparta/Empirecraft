package ua.townyrecruits;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import ua.empirecraft.townyforge.api.Countries;
import ua.empirecraft.townyforge.api.Stats;

/**
 * The only place townyrecruits touches town stats ({@code townyforge} {@link Stats}): the army limit comes from
 * there, every hire pays manpower and development there, and the soldier count per town is reported back.
 * townyrecruits keeps no copy of these numbers.
 */
public final class StatsLink {
    /** What the current hire took, so a hire that fails afterwards gives it back. */
    private static final ThreadLocal<Charge> CHARGED = new ThreadLocal<>();

    private record Charge(UUID town, double manpower, double development) {}

    private StatsLink() {}

    public static boolean active() {
        try {
            return Stats.ready();
        } catch (LinkageError olderTowns) {
            return false;
        }
    }

    /** Army limit of a nation: the sum of its towns' limits. Without stats the old formula stays. */
    public static int limit(UUID nation, int towns) {
        if (!active()) return Policy.limit(towns, null);
        long sum = 0;
        for (Countries.Country country : Countries.all())
            if (nation.equals(country.nation())) sum += Stats.view(country.id()).armyLimit();
        return (int) Math.min(Integer.MAX_VALUE, sum);
    }

    public static String unit(Entity entity) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath();
    }

    /** Before a hire: takes the price or refuses with a message. True = go on with the hire. */
    public static boolean charge(Player player, Entity recruit) {
        CHARGED.remove();
        if (!active() || player.level().isClientSide) return true;
        String unit = unit(recruit);
        Optional<Countries.Country> country = Countries.of(player.getUUID());
        if (country.isEmpty()) return refuse(player, "Наймати рекрутів можна лише жителю держави.");
        UUID town = country.get().id();
        Stats.View view = Stats.view(town);
        if (Stats.isShieldman(unit) && !view.shieldmen())
            return refuse(player, view.bandit() ? "У розбійників немає щитоносців."
                    : "Щитоносці ще не відкриті для вашої держави: їх розблоковує адміністрація.");
        Stats.Cost cost = Stats.cost(unit);
        String error = Stats.spend(town, cost.manpower(), cost.development(), "найм: " + recruit.getName().getString() + " (" + player.getGameProfile().getName() + ")");
        if (error != null) return refuse(player, error + " Ціна: людський ресурс " + number(cost.manpower()) + ", розвиток " + number(cost.development()) + ".");
        CHARGED.set(new Charge(town, cost.manpower(), cost.development()));
        return true;
    }

    /** After a hire: gives the price back when the hire did not happen. */
    public static void settle(boolean hired) {
        Charge charge = CHARGED.get();
        CHARGED.remove();
        if (charge != null && !hired) Stats.refund(charge.town(), charge.manpower(), charge.development(), "найм не відбувся, повернено");
    }

    /** Soldiers held by the residents of each town, for «Ліміт армії: використано / ліміт». */
    public static void report(ArmyData data) {
        if (!active()) return;
        Map<UUID, UUID> townOfPlayer = new HashMap<>();
        Map<UUID, Integer> used = new HashMap<>();
        for (Countries.Country country : Countries.all()) {
            used.put(country.id(), 0);
            for (UUID resident : country.residents()) townOfPlayer.put(resident, country.id());
        }
        for (ArmyData.Unit unit : data.units.values()) {
            if (unit.retired() || unit.owner() == null) continue;
            UUID town = townOfPlayer.get(unit.owner());
            if (town != null) used.merge(town, 1, Integer::sum);
        }
        used.forEach((town, count) -> Stats.reportArmy(town, count, 0));
    }

    private static boolean refuse(Player player, String text) {
        player.sendSystemMessage(Component.literal("[Рекрути] " + text).withStyle(ChatFormatting.RED));
        return false;
    }

    private static String number(double value) {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.valueOf(value).replace('.', ',');
    }
}
