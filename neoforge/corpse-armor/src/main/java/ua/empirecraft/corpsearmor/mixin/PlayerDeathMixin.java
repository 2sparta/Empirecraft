package ua.empirecraft.corpsearmor.mixin;

import de.maxhenkel.corpse.corelib.death.Death;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.empirecraft.corpsearmor.DeathOps;

/** A player's corpse keeps every armour layer visible as its own entry. */
@Mixin(value = Death.class, remap = false)
public abstract class PlayerDeathMixin {

    @Inject(method = "fromPlayer", at = @At("RETURN"), cancellable = true, remap = false)
    private static void empirecraft$spreadLayers(Player player, CallbackInfoReturnable<Death> info) {
        if (info.getReturnValue() != null) DeathOps.spread(info.getReturnValue());
    }
}
