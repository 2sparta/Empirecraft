package ua.empirecraft.armor.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.empirecraft.armor.DownedState;
import ua.empirecraft.armor.LayerData;

@Mixin(value = Player.class, remap = false)
public abstract class ArmorDeathMixin {
   @Inject(remap = false, method = "dropEquipment()V", at = @At("HEAD"))
   private void individualDrops(CallbackInfo var1) {
      Player var2 = (Player)(Object)this;
      if (DownedState.isDowned(var2)) {
         return;
      }

      if (!var2.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) {
         LayerData.releaseInner(var2);
      }
   }
}
