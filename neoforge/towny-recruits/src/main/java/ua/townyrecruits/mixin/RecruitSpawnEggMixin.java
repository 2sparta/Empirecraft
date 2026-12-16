package ua.townyrecruits.mixin;

import com.talhanation.recruits.items.RecruitsSpawnEgg;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.context.UseOnContext;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   value = {RecruitsSpawnEgg.class},
   remap = false
)
public abstract class RecruitSpawnEggMixin extends DeferredSpawnEggItem {
   protected RecruitSpawnEggMixin(Supplier<? extends EntityType<? extends Mob>> var1, int var2, int var3, Properties var4) {
      super(var1, var2, var3, var4);
   }

   @Inject(
      method = {"useOn"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void ordinaryEgg(UseOnContext var1, CallbackInfoReturnable<InteractionResult> var2) {
      CompoundTag var3 = var1.getItemInHand().get(DataComponents.CUSTOM_DATA) == null ? null : var1.getItemInHand().get(DataComponents.CUSTOM_DATA).copyTag();
      if (var3 != null && !var3.isEmpty()) {
         CompoundTag var4 = var3.getCompound("EntityTag");
         if (!var4.contains("Items", 9) || !var4.contains("ArmorItems", 9) || !var4.contains("HandItems", 9)) {
            var2.setReturnValue(super.useOn(var1));
         }
      }
   }
}
