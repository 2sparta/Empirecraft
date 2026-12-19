package ua.townyrecruits.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.talhanation.recruits.entities.AbstractRecruitEntity;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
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
   private final Deque<PoseStack> townyrecruits$poses = new ArrayDeque<>();
   @Unique
   private float townyrecruits$scale = 1.0F;

   @Unique
   private static ResourceLocation[] townyrecruits$makeSkins() {
      ResourceLocation[] var0 = new ResourceLocation[128];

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
      var2.setReturnValue(townyrecruits$skins[Appearance.skin(var1.getUUID())]);
   }

   @ModifyVariable(
      method = {"render(Lcom/talhanation/recruits/entities/AbstractRecruitEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"},
      at = @At("HEAD"),
      argsOnly = true,
      index = 1
   )
   private AbstractRecruitEntity rememberEntity(AbstractRecruitEntity var1) {
      this.townyrecruits$scale = Appearance.renderScale(var1.getUUID());
      return var1;
   }

   @ModifyVariable(
      method = {"render(Lcom/talhanation/recruits/entities/AbstractRecruitEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"},
      at = @At(
         value = "LOAD",
         ordinal = 0
      ),
      argsOnly = true,
      index = 4
   )
   private PoseStack scalePose(PoseStack var1) {
      var1.pushPose();
      this.townyrecruits$poses.push(var1);
      var1.scale(1.0F, this.townyrecruits$scale, 1.0F);
      return var1;
   }

   @Inject(
      method = {"render(Lcom/talhanation/recruits/entities/AbstractRecruitEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"},
      at = {@At("RETURN")}
   )
   private void restore(CallbackInfo var1) {
      if (!this.townyrecruits$poses.isEmpty()) {
         this.townyrecruits$poses.pop().popPose();
      }
   }
}
