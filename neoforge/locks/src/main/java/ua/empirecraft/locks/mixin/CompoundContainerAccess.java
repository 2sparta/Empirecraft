package ua.empirecraft.locks.mixin;

import net.minecraft.world.CompoundContainer;
import net.minecraft.world.Container;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Exposes the two halves of a double chest so a locked half makes the whole inventory locked. */
@Mixin(CompoundContainer.class)
public abstract class CompoundContainerAccess implements ua.empirecraft.locks.CompoundParts {
    @Shadow @Final private Container container1;
    @Shadow @Final private Container container2;

    @Override
    public Container empirecraftLocks$first() {
        return container1;
    }

    @Override
    public Container empirecraftLocks$second() {
        return container2;
    }
}
