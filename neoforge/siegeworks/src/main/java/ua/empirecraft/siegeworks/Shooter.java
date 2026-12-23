package ua.empirecraft.siegeworks;

import it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Explosion;
import rbasamoyai.createbigcannons.remix.CustomExplosion;
import ua.empirecraft.townyforge.TownStore;
import ua.empirecraft.townyforge.TownyForge;

/**
 * Who answers for a cannon ball or a charge. A person if one is known, otherwise the town on whose land it was set off,
 * otherwise nobody. The answer is written on the entity itself, so it survives a restart and an offline owner.
 *
 * @param gun a gun never harms its own town's walls; a charge may, so that people can blast their own land
 */
public record Shooter(UUID player, UUID town, boolean gun) {
    private static final String KEY = "EmpireCraftShooter";

    public static Shooter person(UUID player, boolean gun) {
        return new Shooter(player, null, gun);
    }

    public static Shooter land(ServerLevel level, BlockPos pos, boolean gun) {
        TownStore.Town town = TownyForge.townAt(level, pos);
        return new Shooter(null, town == null ? null : town.id, gun);
    }

    /** The mark left on the entity, or null. */
    public static Shooter on(Entity entity) {
        if (entity == null || !entity.getPersistentData().contains(KEY)) return null;
        CompoundTag tag = entity.getPersistentData().getCompound(KEY);
        return new Shooter(tag.hasUUID("Player") ? tag.getUUID("Player") : null, tag.hasUUID("Town") ? tag.getUUID("Town") : null, tag.getBoolean("Gun"));
    }

    public void mark(Entity entity) {
        CompoundTag tag = new CompoundTag();
        if (player != null) tag.putUUID("Player", player);
        if (town != null) tag.putUUID("Town", town);
        tag.putBoolean("Gun", gun);
        entity.getPersistentData().put(KEY, tag);
    }

    /** Null for blasts this rule does not judge: creepers and other mobs. */
    public static Shooter of(Explosion explosion, ServerLevel level) {
        Entity direct = explosion.getDirectSourceEntity();
        Shooter marked = direct == null ? Cannons.bursting() : on(direct);
        if (marked != null) return marked;
        LivingEntity behind = explosion.getIndirectSourceEntity();
        if (behind instanceof Player player) return person(player.getUUID(), false);
        if (behind != null || direct instanceof Mob) return null;
        // A shell nobody owns up to is a stranger's, wherever it falls.
        if (explosion instanceof CustomExplosion) return new Shooter(null, null, true);
        return land(level, BlockPos.containing(explosion.center()), false);
    }

    public boolean mayDamage(ServerLevel level, BlockPos pos) {
        TownStore.Town owner = TownyForge.townAt(level, pos);
        if (owner == null) return true;
        TownStore store = TownyForge.store();
        TownStore.Town mine = player != null ? store.townOf(player) : town != null ? store.towns.get(town) : null;
        if (mine == null) return false;
        return store.atWar(mine.nation, owner.nation) || !gun && mine == owner;
    }

    /** The same answer for many blocks of one blast: land is held by whole chunks, so each chunk is asked about once. */
    public Predicate<BlockPos> judge(ServerLevel level) {
        Long2BooleanOpenHashMap known = new Long2BooleanOpenHashMap();
        return pos -> known.computeIfAbsent(ChunkPos.asLong(pos), chunk -> mayDamage(level, pos));
    }
}
