package ua.empirecraft.townymap;

import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Sable's sub-levels in the shape the bridge needs: enumeration, identity, world bounds and the
 * world/local transforms. Sable keeps one container per level and no global ship list, so a ship is
 * identified by its persistent UUID's high half and is only enumerable while its level is loaded.
 */
public final class Ships {
    private Ships() {}

    public static long id(SubLevel ship) { return ship.getUniqueId().getMostSignificantBits(); }

    public static List<SubLevel> loaded(Level level) {
        if (level == null) return List.of();
        var container = SubLevelContainer.getContainer(level);
        if (container == null) return List.of();
        var all = new ArrayList<SubLevel>();
        for (SubLevel ship : container.getAllSubLevels()) if (!ship.isRemoved()) all.add(ship);
        return all;
    }

    public static SubLevel byId(Level level, long id) {
        for (SubLevel ship : loaded(level)) if (id(ship) == id) return ship;
        return null;
    }

    public static List<SubLevel> intersecting(Level level, AABB box) {
        var hits = new ArrayList<SubLevel>();
        for (SubLevel ship : loaded(level)) if (box(ship).intersects(box)) hits.add(ship);
        return hits;
    }

    public static AABB box(SubLevel ship) {
        var b = ship.boundingBox();
        return new AABB(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ());
    }

    public static LevelChunk chunk(SubLevel ship, int x, int z) {
        return ship.getPlot().getChunk(new ChunkPos(x >> 4, z >> 4));
    }

    public static Vec3 toWorld(SubLevel ship, Vec3 local) { var v = ship.logicalPose().transformPosition(local); return new Vec3(v.x, v.y, v.z); }
    public static Vec3 toLocal(SubLevel ship, Vec3 world) { var v = ship.logicalPose().transformPositionInverse(world); return new Vec3(v.x, v.y, v.z); }
    public static Vec3 direction(SubLevel ship, Vec3 local) { var v = ship.logicalPose().transformNormal(local); return new Vec3(v.x, v.y, v.z); }
}
