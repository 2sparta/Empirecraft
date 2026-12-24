package net.perelom.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.lang.reflect.Field;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.perelom.body.BodyDamageAPI;
import net.perelom.body.BodyDamageCapability;
import net.perelom.body.BodyPart;
import net.perelom.body.BodyPartData;

public class BloodOverlayLayer<T extends Player, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
   private static final ResourceLocation MASK = ResourceLocation.parse("perelom121:textures/entity/skin_blood_mask.png");

   public BloodOverlayLayer(RenderLayerParent<T, M> var1) {
      super(var1);
   }

   public void render(PoseStack var1, MultiBufferSource var2, int var3, T var4, float var5, float var6, float var7, float var8, float var9, float var10) {
      BodyDamageCapability var11 = BodyDamageAPI.getCapability(var4);
      if (var11 != null) {
         Map<BodyPart.BodyGroup, Float> var12 = new EnumMap<>(BodyPart.BodyGroup.class);

         for (BodyPart var16 : BodyPart.values()) {
            BodyPartData var17 = var11.getPartData(var16);
            if (var17 != null && var17.isBleeding()) {
               var12.merge(var16.getGroup(), var17.getSeverity(), Math::max);
            }
         }

         if (!var12.isEmpty()) {
            M var13 = this.getParentModel();
            VertexConsumer var14 = var2.getBuffer(RenderType.entityTranslucent(MASK));
            this.part(var1, var14, var3, var13.head, var12.getOrDefault(BodyPart.BodyGroup.HEAD, 0.0F));
            this.part(var1, var14, var3, var13.body, var12.getOrDefault(BodyPart.BodyGroup.BODY, 0.0F));
            this.part(var1, var14, var3, var13.rightArm, Math.max(var12.getOrDefault(BodyPart.BodyGroup.RIGHT_ARM, 0.0F), var12.getOrDefault(BodyPart.BodyGroup.RIGHT_HAND, 0.0F)));
            this.part(var1, var14, var3, var13.leftArm, Math.max(var12.getOrDefault(BodyPart.BodyGroup.LEFT_ARM, 0.0F), var12.getOrDefault(BodyPart.BodyGroup.LEFT_HAND, 0.0F)));
            this.part(var1, var14, var3, var13.rightLeg, Math.max(var12.getOrDefault(BodyPart.BodyGroup.RIGHT_LEG, 0.0F), var12.getOrDefault(BodyPart.BodyGroup.RIGHT_FOOT, 0.0F)));
            this.part(var1, var14, var3, var13.leftLeg, Math.max(var12.getOrDefault(BodyPart.BodyGroup.LEFT_LEG, 0.0F), var12.getOrDefault(BodyPart.BodyGroup.LEFT_FOOT, 0.0F)));
         }
      }
   }

   private void part(PoseStack var1, VertexConsumer var2, int var3, ModelPart var4, float var5) {
      if (!(var5 <= 0.0F)) {
         int var6 = ((int)(Math.min(0.9F, 0.35F + var5 * 0.5F) * 255.0F) << 24) | 0xFFFFFF;
         var1.pushPose();
         var4.translateAndRotate(var1);

         for (ModelPart.Cube var8 : cubes(var4)) {
            var8.compile(var1.last(), var2, var3, OverlayTexture.NO_OVERLAY, var6);
         }

         var1.popPose();
      }
   }

   @SuppressWarnings("unchecked")
   private static List<ModelPart.Cube> cubes(ModelPart var0) {
      try {
         Field var1 = ModelPart.class.getDeclaredField("cubes");
         var1.setAccessible(true);
         return (List<ModelPart.Cube>)var1.get(var0);
      } catch (ReflectiveOperationException var2) {
         return List.of();
      }
   }
}
