package ua.townyrecruits.mixin;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import com.talhanation.recruits.inventory.RecruitInventoryMenu;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import ua.townyrecruits.ExchangeGuards;

@Mixin(
   value = {RecruitInventoryMenu.class},
   remap = false
)
public abstract class ExchangeMenuMixin {
   @Shadow
   public abstract AbstractRecruitEntity getRecruit();

   public boolean stillValid(Player var1) {
      AbstractRecruitEntity var2 = this.getRecruit();
      return var2 != null && var2.isAlive() && var1.distanceToSqr(var2) <= 64.0 && ExchangeGuards.controls(var2, var1);
   }
}
