package ua.empirecraft.townyforge.mixin;

import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.actors.harvester.HarvesterMovementBehaviour;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.kinetics.base.BlockBreakingMovementBehaviour;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import ua.empirecraft.townyforge.Machines;

/** Moving drills, saws, ploughs, rollers and harvesters work only on the land where the machine was put together, or on nobody's. */
@Mixin(value = AbstractContraptionEntity.class, remap = false)
public abstract class ContraptionActorsMixin {
    @Redirect(method = "tickActors", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/api/behaviour/movement/MovementBehaviour;visitNewPosition(Lcom/simibubi/create/content/contraptions/behaviour/MovementContext;Lnet/minecraft/core/BlockPos;)V"))
    private void townyforge$ownLandOnly(MovementBehaviour actor, MovementContext context, BlockPos pos) {
        boolean breaks = actor instanceof BlockBreakingMovementBehaviour || actor instanceof HarvesterMovementBehaviour;
        if (breaks && Machines.crosses(context.world, context.contraption.anchor, pos)) return;
        actor.visitNewPosition(context, pos);
    }
}
