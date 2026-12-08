package ua.empirecraft.packfixes.mixin;

import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Bukkit/CoreProtect reads vanilla jump strength even on modded mount classes without it. */
@Mixin(value = LivingEntity.class, remap = false)
public abstract class HorseJumpReadMixin {
    @Inject(method = "getAttributeValue", at = @At("HEAD"), cancellable = true)
    private void empirecraft$missingJumpAttribute(Holder<Attribute> attribute, CallbackInfoReturnable<Double> callback) {
        if (attribute != Attributes.JUMP_STRENGTH) return;
        var entity = (LivingEntity) (Object) this;
        if (!entity.getAttributes().hasAttribute(Attributes.JUMP_STRENGTH))
            callback.setReturnValue(Attributes.JUMP_STRENGTH.value().getDefaultValue());
    }
}
