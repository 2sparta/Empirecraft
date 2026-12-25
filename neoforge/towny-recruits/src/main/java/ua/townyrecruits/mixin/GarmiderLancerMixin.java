package ua.townyrecruits.mixin;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.townyrecruits.Guns;
import ua.townyrecruits.Lances;

/**
 * Garmider swings the blades of armed mobs itself and cancels every ordinary blow of theirs. It knows no charge with a
 * lance, so a mounted lancer rode through the enemy without a scratch. He is not Garmider's fencer: his blows are
 * decided by {@link Lances}. On foot, or with another weapon, nothing changes. Garmider stays optional.
 */
@Pseudo
@Mixin(targets = "dev.garmider.combat.MobCombatManager", remap = false)
public abstract class GarmiderLancerMixin {
    @Inject(method = "isEligibleArmedMob", at = @At("HEAD"), cancellable = true, require = 0)
    private static void townyrecruits$lancer(Mob mob, CallbackInfoReturnable<Boolean> cir) {
        if (mob instanceof AbstractRecruitEntity && mob.isPassenger() && Guns.lances() && Lances.lance(mob.getMainHandItem())) cir.setReturnValue(false);
    }
}
