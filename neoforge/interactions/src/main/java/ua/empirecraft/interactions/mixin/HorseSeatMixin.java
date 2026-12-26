package ua.empirecraft.interactions.mixin;

import java.time.LocalDate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * DragN's Livestock seats a rider by the horse's breed, but on 24 and 25 December puts everybody at one height, a block
 * above the ground: on a pony the rider hangs in the air. For the seat every day is an ordinary one.
 */
@Pseudo
@Mixin(targets = "com.dragn0007.dragnlivestock.entities.horse.OHorse", remap = false)
public abstract class HorseSeatMixin {
    @Redirect(method = "positionRider", at = @At(value = "INVOKE", target = "Ljava/time/LocalDate;getDayOfMonth()I"), require = 0)
    private int empirecraft$ordinaryDay(LocalDate today) {
        return 1;
    }
}
