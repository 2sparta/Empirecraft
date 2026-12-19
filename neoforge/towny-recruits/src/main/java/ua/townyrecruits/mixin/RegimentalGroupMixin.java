package ua.townyrecruits.mixin;

import com.talhanation.recruits.world.RecruitsGroup;
import com.talhanation.recruits.world.RecruitsGroupsManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.townyrecruits.MilitaryData;
import ua.townyrecruits.MilitarySystem;
import ua.townyrecruits.RegimentExchange;

@Mixin(
   value = {RecruitsGroupsManager.class},
   remap = false
)
public abstract class RegimentalGroupMixin {
   @Inject(
      method = {"addOrUpdateGroup"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void protect(ServerLevel var1, ServerPlayer var2, RecruitsGroup var3, CallbackInfo var4) {
      if (var3 != null && MilitarySystem.protectedGroup(var3.getUUID())) {
         if (RegimentExchange.locked(var3.getUUID())) {
            var4.cancel();
         } else {
            MilitaryData.Company var5 = MilitarySystem.current().data.companies.get(var3.getUUID());
            if (var2 == null
               || !var5.commander().equals(var2.getUUID())
               || !var5.commander().equals(var3.getPlayerUUID())
               || var3.removed
               || var3.disbandContext != null && var3.disbandContext.disband) {
               var4.cancel();
            }
         }
      }
   }

   @Inject(
      method = {"mergeGroups"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void merge(RecruitsGroup var1, RecruitsGroup var2, ServerLevel var3, CallbackInfo var4) {
      if (MilitarySystem.protectedGroup(var1.getUUID()) || MilitarySystem.protectedGroup(var2.getUUID())) {
         var4.cancel();
      }
   }

   @Inject(
      method = {"splitGroup"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void split(RecruitsGroup var1, ServerLevel var2, CallbackInfo var3) {
      if (MilitarySystem.protectedGroup(var1.getUUID())) {
         var3.cancel();
      }
   }
}
