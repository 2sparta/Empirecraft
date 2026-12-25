package ua.empirecraft.townyforge.mixin;

import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import java.util.List;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.empirecraft.townyforge.Machines;

/** A mechanical arm does not take from chests over the border, nor put into them. */
@Mixin(value = ArmBlockEntity.class, remap = false)
public abstract class ArmMixin {
    @Shadow List<ArmInteractionPoint> inputs;
    @Shadow List<ArmInteractionPoint> outputs;

    @Inject(method = "initInteractionPoints", at = @At("TAIL"))
    private void townyforge$ownLandOnly(CallbackInfo ci) {
        BlockEntity self = (BlockEntity) (Object) this;
        inputs.removeIf(point -> Machines.crosses(self.getLevel(), self.getBlockPos(), point.getPos()));
        outputs.removeIf(point -> Machines.crosses(self.getLevel(), self.getBlockPos(), point.getPos()));
    }
}
