package ua.empirecraft.townyforge;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/**
 * Create and its addons on claimed land. Their blocks are used like any other, but they are set up with packets of
 * their own (speed, filters, stations, arms), which no event of the game sees, and their drills break blocks without a
 * player. This class answers for those ways in; the mixins of this mod ask it.
 */
public final class Machines {
    private static final Set<String> MODS = Set.of("create", "createbigcannons", "copycats", "simulated", "aeronautics", "offroad", "aeronauticswinds");
    /** What a packet calls the entity it is about. */
    private static final Set<String> ENTITY = Set.of("target", "entityId");
    /** Places inside a contraption, and where a sound comes from: not places on the land. */
    private static final Set<String> NOT_PLACES = Set.of("localPos", "controlsPos", "soundSource");
    /** Sent by just looking at a gauge or by flying off an ejector: refused without a word. */
    private static final Set<String> QUIET = Set.of("GaugeObservedPacket", "EjectorAwardPacket", "EjectorElytraPacket");
    private static final Map<Class<?>, List<Field>> FIELDS = new ConcurrentHashMap<>();

    private Machines() {}

    static boolean ours(ResourceLocation id) {
        return id != null && MODS.contains(id.getNamespace());
    }

    static boolean cannon(ResourceLocation id) {
        return id != null && id.getNamespace().equals("createbigcannons");
    }

    /** Trains, contraptions, packages, seats and mounted guns. */
    static boolean entity(Entity entity) {
        return ours(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
    }

    /** The packet sets up something on land where this player may not touch machines. */
    public static boolean refuses(ServerPlayer player, Object packet) {
        if (player == null || packet == null) return false;
        ServerLevel level = player.serverLevel();
        boolean cannon = packet.getClass().getName().contains("createbigcannons");
        for (Field field : FIELDS.computeIfAbsent(packet.getClass(), Machines::fields)) {
            try {
                Object value = field.get(packet);
                if (value instanceof BlockPos pos) {
                    boolean gun = cannon || cannon(BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()));
                    if (ClaimGuard.keepsMachine(player, level, pos, gun)) return refused(player, level, pos, packet);
                } else if (value instanceof Integer id) {
                    Entity target = level.getEntity(id);
                    // whoever already rides the machine holds its controls
                    if (target != null && entity(target) && player.getRootVehicle() != target.getRootVehicle()
                            && ClaimGuard.keepsMachine(player, level, target.blockPosition(), cannon(BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()))))
                        return refused(player, level, target.blockPosition(), packet);
                }
            } catch (IllegalAccessException impossible) {
                return false;
            }
        }
        return false;
    }

    private static boolean refused(ServerPlayer player, ServerLevel level, BlockPos pos, Object packet) {
        if (!QUIET.contains(packet.getClass().getSimpleName())) ClaimGuard.refuse(player, TownyForge.townAt(level, pos), ua.empirecraft.townyforge.api.Rights.Right.MACHINES);
        return true;
    }

    private static List<Field> fields(Class<?> packet) {
        List<Field> out = new ArrayList<>();
        for (Class<?> type = packet; type != null && type != Object.class; type = type.getSuperclass())
            for (Field field : type.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) continue;
                boolean place = field.getType() == BlockPos.class && !NOT_PLACES.contains(field.getName());
                boolean entity = field.getType() == int.class && ENTITY.contains(field.getName());
                if ((place || entity) && field.trySetAccessible()) out.add(field);
            }
        return List.copyOf(out);
    }

    /** A machine that stands (or was put together) at {@code from} reaches over the border of somebody's land. */
    public static boolean crosses(Level world, BlockPos from, BlockPos to) {
        if (!(world instanceof ServerLevel level) || from == null || to == null) return false;
        TownStore.Town owner = TownyForge.townAt(level, to);
        return owner != null && owner != TownyForge.townAt(level, from);
    }
}
