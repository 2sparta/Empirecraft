package ua.townyrecruits.mixin;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Garmider swings the blades of armed mobs itself and cancels every ordinary blow of theirs. It does not fight from the
 * saddle, so a mounted recruit, with a lance or a sword, rode around the enemy without a scratch. In the saddle he is
 * not Garmider's fencer: his own blows and {@link ua.townyrecruits.Lances} count. On foot nothing changes. Garmider
 * stays optional.
 */
@Pseudo
@Mixin(targets = "dev.garmider.combat.MobCombatManager", remap = false)
public abstract class GarmiderRiderMixin {
    @Inject(method = "isEligibleArmedMob", at = @At("HEAD"), cancellable = true, require = 0)
    private static void townyrecruits$rider(Mob mob, CallbackInfoReturnable<Boolean> cir) {
        if (mob instanceof AbstractRecruitEntity && mob.getVehicle() instanceof LivingEntity) cir.setReturnValue(false);
    }
}
