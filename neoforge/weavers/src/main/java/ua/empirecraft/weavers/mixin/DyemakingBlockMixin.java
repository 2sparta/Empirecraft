/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.core.BlockPos
 *  net.minecraft.server.level.ServerPlayer
 *  net.minecraft.world.MenuProvider
 *  net.minecraft.world.level.Level
 *  net.minecraft.world.level.block.state.BlockState
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.Redirect
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable
 *  xox.labvorty.weaversparadise.blocks.DyemakingBlock
 */
package ua.empirecraft.weavers.mixin;

import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.empirecraft.weavers.StationMenu;
import xox.labvorty.weaversparadise.blocks.DyemakingBlock;

@Mixin(value={DyemakingBlock.class}, remap=false)
public abstract class DyemakingBlockMixin {
    @Redirect(method={"useWithoutItem"}, at=@At(value="INVOKE", target="Lnet/minecraft/server/level/ServerPlayer;openMenu(Lnet/minecraft/world/MenuProvider;Lnet/minecraft/core/BlockPos;)Ljava/util/OptionalInt;"))
    private OptionalInt empirecraft$openStation(ServerPlayer serverPlayer, MenuProvider menuProvider, BlockPos blockPos) {
        return serverPlayer.openMenu(StationMenu.at(blockPos), registryFriendlyByteBuf -> registryFriendlyByteBuf.writeBlockPos(blockPos));
    }

    @Inject(method={"getMenuProvider"}, at={@At(value="RETURN")}, cancellable=true, remap=false)
    private void empirecraft$medievalMenu(BlockState blockState, Level level, BlockPos blockPos, CallbackInfoReturnable<MenuProvider> callbackInfoReturnable) {
        if (callbackInfoReturnable.getReturnValue() != null) {
            callbackInfoReturnable.setReturnValue(StationMenu.at(blockPos));
        }
    }
}

