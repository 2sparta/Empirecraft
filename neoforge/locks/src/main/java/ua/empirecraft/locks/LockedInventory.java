package ua.empirecraft.locks;

import melonslise.locks.common.util.LocksUtil;
import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;


/** A locked block must not hand its contents to pipes, hoppers or any other item handler. */
public final class LockedInventory {
    public static boolean isLocked(Container inventory) {
        if (inventory instanceof BlockEntity) {
            BlockEntity blockEntity = (BlockEntity) inventory;
            Level level = blockEntity.getLevel();
            return level != null && !level.isClientSide()
                    && LocksUtil.locked(level, blockEntity.getBlockPos());
        }
        if (inventory instanceof CompoundContainer) {
            CompoundParts parts = (CompoundParts) inventory;
            return isLocked(parts.empirecraftLocks$first()) || isLocked(parts.empirecraftLocks$second());
        }
        return false;
    }

    private LockedInventory() {}
}
