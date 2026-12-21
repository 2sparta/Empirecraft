package ua.townyrecruits.mixin;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.townyrecruits.Appearance;

@Mixin(
   targets = {"com.talhanation.recruits.client.render.RecruitHumanRenderer"},
   remap = false
)
public abstract class HumanAppearanceMixin {
   @Unique
   private static final ResourceLocation[] townyrecruits$skins = townyrecruits$makeSkins();
   @Unique
   private static ResourceLocation[] townyrecruits$makeSkins() {
      ResourceLocation[] var0 = new ResourceLocation[Appearance.SKIN_COUNT];

      for (int var1 = 0; var1 < var0.length; var1++) {
         var0[var1] = ResourceLocation.fromNamespaceAndPath("townyrecruits", "textures/entity/human/skin_" + var1 + ".png");
      }

      return var0;
   }

   @Inject(
      method = {"getTextureLocation(Lcom/talhanation/recruits/entities/AbstractRecruitEntity;)Lnet/minecraft/resources/ResourceLocation;"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void skin(AbstractRecruitEntity var1, CallbackInfoReturnable<ResourceLocation> var2) {
      var2.setReturnValue(townyrecruits$skins[((Appearance.SyncedSkin) var1).townyrecruits$getSkin()]);
   }
}
