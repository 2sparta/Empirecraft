package ua.empirecraft.townyforge.mixin;

import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.empirecraft.townyforge.Machines;

/**
 * Create sets its blocks up with packets that no protection event sees: a stranger could change a filter, a speed or a
 * station's name through the fence. Every packet that names a place or a machine asks the land first.
 * {@code BlockEntityConfigurationPacket} is the parent of twenty-odd of them.
 */
@Pseudo
@Mixin(targets = {
        "com.simibubi.create.foundation.networking.BlockEntityConfigurationPacket",
        "com.simibubi.create.content.redstone.link.controller.LinkedControllerPacketBase",
        "com.simibubi.create.content.trains.entity.TrainRelocationPacket",
        "com.simibubi.create.content.contraptions.elevator.ElevatorTargetFloorPacket",
        "com.simibubi.create.content.contraptions.glue.SuperGlueRemovalPacket",
        "com.simibubi.create.content.contraptions.glue.SuperGlueSelectionPacket",
        "com.simibubi.create.content.contraptions.wrench.RadialWrenchMenuSubmitPacket",
        "com.simibubi.create.content.contraptions.sync.ContraptionInteractionPacket",
        "com.simibubi.create.content.logistics.packagePort.PackagePortPlacementPacket",
        "com.simibubi.create.content.logistics.depot.EjectorPlacementPacket",
        "com.simibubi.create.content.logistics.depot.EjectorElytraPacket",
        "com.simibubi.create.content.equipment.clipboard.ClipboardEditPacket",
        "com.simibubi.create.content.equipment.toolbox.ToolboxEquipPacket",
        "com.simibubi.create.content.equipment.toolbox.ToolboxDisposeAllPacket",
        "com.simibubi.create.content.equipment.extendoGrip.ExtendoGripInteractionPacket",
        "com.simibubi.create.content.kinetics.mechanicalArm.ArmPlacementPacket"}, remap = false)
public abstract class MachinePacketMixin {
    @Inject(method = "handle(Lnet/minecraft/server/level/ServerPlayer;)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void townyforge$askTheLand(ServerPlayer player, CallbackInfo ci) {
        if (Machines.refuses(player, this)) ci.cancel();
    }
}
