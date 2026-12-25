package ua.townyrecruits.mixin;

import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.townyrecruits.Guns;
import ua.townyrecruits.Lances;

/**
 * Perelom weakens every blow of a player against anything that is not a player (0.6), a rule meant for animals.
 * Recruits fell under it, and a gallop with a lance struck them like a poke. The charge at a recruit skips that rule;
 * exhaustion, armour, effects, animals, players and every other weapon stay as they are. Perelom stays optional.
 */
@Pseudo
@Mixin(targets = "net.perelom.body.BodyDamageEvents", remap = false)
public abstract class PerelomChargeMixin {
    @Inject(method = "onIncomingDamage", at = @At("HEAD"), cancellable = true, require = 0)
    private static void townyrecruits$charge(LivingIncomingDamageEvent event, CallbackInfo ci) {
        if (Guns.lances() && Lances.atRecruit(event)) ci.cancel();
    }
}
