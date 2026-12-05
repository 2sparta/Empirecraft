package ua.empirecraft.locks.mixin;

import melonslise.locks.common.container.LockPickingMode;
import melonslise.locks.common.event.LocksGameEvents;
import melonslise.locks.common.util.Lockable;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.empirecraft.locks.SteelPickingMenu;

/** Routes a steel pick interaction into the shuffled, cooldown-limited picking session. */
@Mixin(LocksGameEvents.class)
public abstract class SteelOpenPickingMixin {
    @Inject(method = "openPicking", at = @At("HEAD"), cancellable = true)
    private static void empirecraft$shuffledPicking(Player player, Lockable lockable, LockPickingMode mode,
                                                    CallbackInfo ci) {
        if (!SteelPickingMenu.opensFor(player, mode)) return;
        SteelPickingMenu.open(player, lockable, mode);
        ci.cancel();
    }
}
