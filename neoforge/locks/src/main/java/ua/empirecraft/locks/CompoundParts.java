package ua.empirecraft.locks;

import net.minecraft.world.Container;

/** Implemented by the {@link net.minecraft.world.CompoundContainer} mixin. */
public interface CompoundParts {
    Container empirecraftLocks$first();

    Container empirecraftLocks$second();
}
