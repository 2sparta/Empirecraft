package ua.townyrecruits.mixin;

import com.magistuarmory.item.LanceItem;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.townyrecruits.Lances;

/** Hands Epic Knights' lance charge over to {@link Lances}. */
@Mixin(value = LanceItem.class, remap = false)
public abstract class LanceMixin {
    /** The client's own collision check: the server decides now, or one charge would hit twice. */
    @Inject(method = "collide", at = @At("HEAD"), cancellable = true)
    private void townyrecruits$serverDecides(Player player, LivingEntity victim, Level level, CallbackInfo ci) {
        ci.cancel();
    }

    /** The mod threw the click away, so a lance could not even be used for a plain thrust. */
    @Inject(method = "onAttackClickEntity", at = @At("HEAD"), cancellable = true)
    private void townyrecruits$thrust(ItemStack stack, Player player, Entity entity, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(true);
    }

    @Inject(method = "use", at = @At("RETURN"))
    private void townyrecruits$choice(Level level, Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
        if (!level.isClientSide()) Lances.raised(player, ((LanceItem) (Object) this).isRaised(player));
    }
}
