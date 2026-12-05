package ua.posters;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Quaternionf;

public final class PosterRenderer extends EntityRenderer<PosterEntity> {
   public PosterRenderer(EntityRendererProvider.Context context) {
      super(context);
   }

   @Override
   public ResourceLocation getTextureLocation(PosterEntity poster) {
      return PosterTextures.texture(poster.drawing());
   }

   @Override
   public void render(PosterEntity poster, float yaw, float partialTick, PoseStack poses, MultiBufferSource buffers, int light) {
      if (!DrawingData.headerValid(poster.drawing())) {
         return;
      }
      poses.pushPose();
      poses.mulPose(new Quaternionf().rotationY((float)Math.toRadians(PosterSurface.rotation(poster.getDirection().toYRot()))));
      VertexConsumer consumer = buffers.getBuffer(RenderType.entityCutoutNoCull(this.getTextureLocation(poster)));
      PoseStack.Pose pose = poses.last();
      float halfW = (float)poster.posterWidth() / 32.0F;
      float halfH = (float)poster.posterHeight() / 32.0F;
      for (PosterSurface.Corner corner : PosterSurface.corners(halfW, halfH)) {
         vertex(consumer, pose, corner.x(), corner.y(), corner.u(), corner.v(), light);
      }
      poses.popPose();
      super.render(poster, yaw, partialTick, poses, buffers, light);
   }

   private static void vertex(VertexConsumer consumer, PoseStack.Pose pose, float x, float y, float u, float v, int light) {
      consumer.addVertex(pose, x, y, 0.02F)
         .setColor(255, 255, 255, 255)
         .setUv(u, v)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(light)
         .setNormal(pose, 0.0F, 0.0F, 1.0F);
   }
}
