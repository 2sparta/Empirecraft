package com.otectus.immersivetanning.mixin;

import com.otectus.immersivetanning.effect.LeatherworkEffects;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.function.Consumer;

/** Applied after the default priority, so it also reaches durability damage another mod routes here. */
@Mixin(value = ItemStack.class, priority = 1500)
public abstract class ItemStackMixin {

    /** Scales incoming durability damage for leatherwork before Unbreaking is applied. */
    @ModifyVariable(method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V",
            at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int immersive_tanning$scaleDurabilityDamage(int amount, int rawAmount, ServerLevel level, LivingEntity entity, Consumer<Item> onBroken) {
        return LeatherworkEffects.adjustDamage((ItemStack) (Object) this, amount);
    }
}
