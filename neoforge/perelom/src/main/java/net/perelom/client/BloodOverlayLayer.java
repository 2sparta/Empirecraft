package net.perelom.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.EnumMap;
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
import net.perelom.body.BodyDamageCapability;
import net.perelom.body.BodyDamageAPI;
import net.perelom.body.BodyPart;
import net.perelom.body.BodyPartData;

public class BloodOverlayLayer<T extends Player, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
   private static final ResourceLocation TEXTURE = ResourceLocation.parse("perelom121:textures/entity/blood_splat.png");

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
            VertexConsumer var14 = var2.getBuffer(RenderType.entityTranslucent(TEXTURE));
            this.bloodOn(var1, var14, var3, var13.head, var12.getOrDefault(BodyPart.BodyGroup.HEAD, 0.0F));
            this.bloodOn(var1, var14, var3, var13.body, var12.getOrDefault(BodyPart.BodyGroup.BODY, 0.0F));
            this.bloodOn(var1, var14, var3, var13.rightArm, Math.max(var12.getOrDefault(BodyPart.BodyGroup.RIGHT_ARM, 0.0F), var12.getOrDefault(BodyPart.BodyGroup.RIGHT_HAND, 0.0F)));
            this.bloodOn(var1, var14, var3, var13.leftArm, Math.max(var12.getOrDefault(BodyPart.BodyGroup.LEFT_ARM, 0.0F), var12.getOrDefault(BodyPart.BodyGroup.LEFT_HAND, 0.0F)));
            this.bloodOn(var1, var14, var3, var13.rightLeg, Math.max(var12.getOrDefault(BodyPart.BodyGroup.RIGHT_LEG, 0.0F), var12.getOrDefault(BodyPart.BodyGroup.RIGHT_FOOT, 0.0F)));
            this.bloodOn(var1, var14, var3, var13.leftLeg, Math.max(var12.getOrDefault(BodyPart.BodyGroup.LEFT_LEG, 0.0F), var12.getOrDefault(BodyPart.BodyGroup.LEFT_FOOT, 0.0F)));
         }
      }
   }

   private void bloodOn(PoseStack var1, VertexConsumer var2, int var3, ModelPart var4, float var5) {
      if (!(var5 <= 0.0F)) {
         int var6 = (int)(Math.min(0.85F, 0.35F + var5 * 0.5F) * 255.0F);
         var1.pushPose();
         var4.translateAndRotate(var1);
         java.util.List<ModelPart.Cube> var7 = cubes(var4);
         for (ModelPart.Cube var8 : var7) {
            float var9 = 0.035F;
            float var10 = var8.minX - var9;
            float var11 = var8.maxX + var9;
            float var12 = var8.minY - var9;
            float var13 = var8.maxY + var9;
            float var14 = var8.minZ - var9;
            float var15 = var8.maxZ + var9;
            quad(var2, var1, var10, var13, var14, var11, var13, var14, var11, var13, var15, var10, var13, var15, 0.0F, 1.0F, 0.0F, var6, var3);
            quad(var2, var1, var10, var12, var15, var11, var12, var15, var11, var12, var14, var10, var12, var14, 0.0F, -1.0F, 0.0F, var6, var3);
            quad(var2, var1, var10, var12, var14, var11, var12, var14, var11, var13, var14, var10, var13, var14, 0.0F, 0.0F, -1.0F, var6, var3);
            quad(var2, var1, var11, var12, var15, var10, var12, var15, var10, var13, var15, var11, var13, var15, 0.0F, 0.0F, 1.0F, var6, var3);
            quad(var2, var1, var10, var12, var15, var10, var12, var14, var10, var13, var14, var10, var13, var15, -1.0F, 0.0F, 0.0F, var6, var3);
            quad(var2, var1, var11, var12, var14, var11, var12, var15, var11, var13, var15, var11, var13, var14, 1.0F, 0.0F, 0.0F, var6, var3);
         }

         var1.popPose();
      }
   }

   @SuppressWarnings("unchecked")
   private static java.util.List<ModelPart.Cube> cubes(ModelPart var0) {
      try {
         java.lang.reflect.Field var1 = ModelPart.class.getDeclaredField("cubes");
         var1.setAccessible(true);
         return (java.util.List<ModelPart.Cube>)var1.get(var0);
      } catch (ReflectiveOperationException var2) {
         return java.util.List.of();
      }
   }

   private static void quad(VertexConsumer var0, PoseStack var1, float var2, float var3, float var4, float var5, float var6, float var7, float var8, float var9, float var10, float var11, float var12, float var13, float var14, float var15, float var16, int var17, int var18) {
      vertex(var0, var1, var2, var3, var4, 0.0F, 0.0F, var14, var15, var16, var17, var18);
      vertex(var0, var1, var5, var6, var7, 0.0F, 1.0F, var14, var15, var16, var17, var18);
      vertex(var0, var1, var8, var9, var10, 1.0F, 1.0F, var14, var15, var16, var17, var18);
      vertex(var0, var1, var11, var12, var13, 1.0F, 0.0F, var14, var15, var16, var17, var18);
   }

   private static void vertex(VertexConsumer var0, PoseStack var1, float var2, float var3, float var4, float var5, float var6, float var7, float var8, float var9, int var10, int var11) {
      var0.addVertex(var1.last().pose(), var2, var3, var4)
         .setColor(255, 255, 255, var10)
         .setUv(var5, var6)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(var11)
         .setNormal(var1.last(), var7, var8, var9);
   }
}
