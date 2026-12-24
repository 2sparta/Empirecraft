package net.perelom.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = "perelom", value = Dist.CLIENT)
public final class BloodGroundClient {
   private static final ResourceLocation TEX = ResourceLocation.parse("perelom121:textures/entity/blood_splat.png");
   private static final List<Stain> STORE = new ArrayList<>();
   private static ResourceKey<Level> dim;
   private static final int MAX = 500;

   private BloodGroundClient() {
   }

   private record Stain(double x, double y, double z, float size, float rot, float alpha, long born, int life) {}

   @SubscribeEvent
   public static void onTick(LevelTickEvent.Post var0) {
      Minecraft var1 = Minecraft.getInstance();
      if (var1.level != null && var0.getLevel() == var1.level && !var1.isPaused()) {
         long var2 = var1.level.getGameTime();
         if (var1.level.dimension() != dim) {
            STORE.clear();
            dim = var1.level.dimension();
         }

         STORE.removeIf(var3 -> var2 - var3.born() > var3.life());

         for (Player var4 : var1.level.players()) {
            if (!var4.isAlive()) continue;
            float var5 = BloodDripClient.bloodLevel(var4);
            if (var5 <= 0.0F) continue;
            if (var4.tickCount % 8 != 0 || var4.getRandom().nextFloat() >= 0.25F + var5 * 0.5F) continue;
            int var6 = var4.getRandom().nextInt(3) + 1;
            for (int var7 = 0; var7 < var6; var7++) {
               double var8 = var4.getX() + (var4.getRandom().nextDouble() - 0.5) * 3.2;
               double var9 = var4.getZ() + (var4.getRandom().nextDouble() - 0.5) * 3.2;
               Vec3 var10 = new Vec3(var8, var4.getY() + 0.8, var9);
               Vec3 var11 = new Vec3(var8, var4.getY() - 3.5, var9);
               BlockHitResult var12 = var1.level.clip(new ClipContext(var10, var11, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, var4));
               if (var12 != null && var12.getType() == HitResult.Type.BLOCK && var12.getDirection().getStepY() != 0) {
                  Vec3 var13 = var12.getLocation().add(Vec3.atLowerCornerOf(var12.getDirection().getNormal()).scale(0.02));
                  if (STORE.size() >= MAX) STORE.remove(0);
                  STORE.add(new Stain(var13.x, var13.y, var13.z, 0.6F + var4.getRandom().nextFloat() * 0.7F, var4.getRandom().nextFloat() * 6.283F, 0.65F + var4.getRandom().nextFloat() * 0.3F, var2, 2400));
               }
            }
         }
      }
   }

   @SubscribeEvent
   public static void onRender(RenderLevelStageEvent var0) {
      if (var0.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS && !STORE.isEmpty()) {
         Minecraft var1 = Minecraft.getInstance();
         if (var1.level != null && var1.level.dimension() == dim) {
            Vec3 var2 = var0.getCamera().getPosition();
            PoseStack var3 = var0.getPoseStack();
            MultiBufferSource.BufferSource var4 = var1.renderBuffers().bufferSource();
            VertexConsumer var5 = var4.getBuffer(RenderType.entityTranslucent(TEX));
            long var6 = var1.level.getGameTime();

            for (Stain var8 : STORE) {
               float var9 = var8.alpha();
               long var10 = var6 - var8.born();
               if (var10 > var8.life() - 200) {
                  var9 *= Math.max(0.0F, (float)(var8.life() - var10) / 200.0F);
               }

               float var11 = var8.size();
               double var12 = var8.x() - var2.x;
               double var13 = var8.y() - var2.y;
               double var14 = var8.z() - var2.z;
               float var15 = (float)Math.cos(var8.rot()) * var11;
               float var16 = (float)Math.sin(var8.rot()) * var11;
               float var17 = (float)var12 - var15 + var16;
               float var18 = (float)var14 - var16 - var15;
               float var19 = (float)var12 - var15 - var16;
               float var20 = (float)var14 - var16 + var15;
               float var21 = (float)var12 + var15 - var16;
               float var22 = (float)var14 + var16 + var15;
               float var23 = (float)var12 + var15 + var16;
               float var24 = (float)var14 + var16 - var15;
               quad(var5, var3.last().pose(), var17, (float)var13, var18, var19, (float)var13, var20, var21, (float)var13, var22, var23, (float)var13, var24, var9);
            }

            var4.endBatch(RenderType.entityTranslucent(TEX));
         }
      }
   }

   private static void quad(VertexConsumer var0, org.joml.Matrix4f var1, float var2, float var3, float var4, float var5, float var6, float var7, float var8, float var9, float var10, float var11, float var12, float var13, float var14) {
      int var15 = (int)(var14 * 255.0F);
      vertex(var0, var1, var2, var3, var4, 0.0F, 0.0F, var15);
      vertex(var0, var1, var5, var6, var7, 0.0F, 1.0F, var15);
      vertex(var0, var1, var8, var9, var10, 1.0F, 1.0F, var15);
      vertex(var0, var1, var11, var12, var13, 1.0F, 0.0F, var15);
      vertex(var0, var1, var11, var12, var13, 1.0F, 0.0F, var15);
      vertex(var0, var1, var8, var9, var10, 1.0F, 1.0F, var15);
      vertex(var0, var1, var5, var6, var7, 0.0F, 1.0F, var15);
      vertex(var0, var1, var2, var3, var4, 0.0F, 0.0F, var15);
   }

   private static void vertex(VertexConsumer var0, org.joml.Matrix4f var1, float var2, float var3, float var4, float var5, float var6, int var7) {
      var0.addVertex(var1, var2, var3, var4)
         .setColor(255, 255, 255, var7)
         .setUv(var5, var6)
         .setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(LightTexture.FULL_BRIGHT)
         .setNormal(0.0F, 1.0F, 0.0F);
   }
}
