package ua.townyrecruits.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import org.joml.Matrix4f;
import ua.townyrecruits.tactics.TacticalMath;
import ua.townyrecruits.tactics.TacticalOrder;
import ua.townyrecruits.tactics.TacticalPlanner;
import ua.townyrecruits.tactics.TacticalTerrain;

@EventBusSubscriber(
   modid = "townyrecruits",
   value = {Dist.CLIENT}
)
public final class PreviewRenderer {
   private static final List<PreviewRenderer.Patch> PATCHES = new ArrayList<>();
   private static final int GREEN = 1714679398;
   private static final int YELLOW = 1157618995;
   private static final int RED = -1996541133;
   private static final int MAX_PATCHES = 6000;

   private PreviewRenderer() {
   }

   public static void clear() {
      PATCHES.clear();
   }

   public static void rebuild(TacticalPlanner.Preview var0) {
      rebuild(var0, List.of());
   }

   public static void rebuild(TacticalPlanner.Preview var0, List<TacticalPlanner.Preview> var1) {
      PATCHES.clear();
      Minecraft var2 = Minecraft.getInstance();
      if (var2.level != null) {
         boolean var3 = var0.validCount() > 0L;
         if (var0.mode().bomb()) {
            if (var0.mode() == TacticalOrder.Mode.BOMB_AREA) {
               disk(var0.anchor(), 2.5, var3 ? 1714679398 : -1996541133);
            } else {
               bombFront(var0);
            }
         } else {
            for (TacticalPlanner.Marker var5 : var0.markers()) {
               rectangle(var5.target(), var5.footprint(), var5.footprint(), var5.yaw(), var5.valid() ? 1714679398 : -1996541133);
               arrow(var5.target(), var5.yaw(), var5.valid() ? 1714679398 : -1996541133);
            }

            for (TacticalPlanner.Preview var18 : var1) {
               if (PATCHES.size() >= 4500) {
                  break;
               }

               for (TacticalPlanner.Marker var7 : var18.markers()) {
                  if (PATCHES.size() >= 4500) {
                     break;
                  }

                  outline(var7.target(), var7.footprint(), var7.footprint(), var7.yaw(), var7.valid() ? 1714679398 : -1996541133);
               }

               arrow(var18.anchor(), var18.yaw(), var18.validCount() > 0L ? 1714679398 : -1996541133);
            }

            for (TacticalPlanner.Marker var19 : var0.markers()) {
               Vec3 var20 = var19.from();

               for (Vec3 var9 : var19.route().isEmpty() ? List.of(var19.target()) : var19.route()) {
                  if (PATCHES.size() >= 6000) {
                     break;
                  }

                  strip(var20, var9, 0.35, var19.valid() ? 1157618995 : -1996541133);
                  var20 = var9;
               }
            }

            if (!var0.markers().isEmpty()) {
               double var17 = Double.MAX_VALUE;
               double var21 = -var17;
               double var23 = var17;
               double var10 = -var17;

               for (TacticalPlanner.Marker var13 : var0.markers()) {
                  double[] var14 = TacticalMath.rotate(var13.target().x - var0.anchor().x, var13.target().z - var0.anchor().z, -var0.yaw());
                  var17 = Math.min(var17, var14[0]);
                  var21 = Math.max(var21, var14[0]);
                  var23 = Math.min(var23, var14[1]);
                  var10 = Math.max(var10, var14[1]);
               }

               double[] var24 = TacticalMath.rotate((var17 + var21) / 2.0, (var23 + var10) / 2.0, var0.yaw());
               outline(var0.anchor().add(var24[0], 0.0, var24[1]), var21 - var17 + 1.1, var10 - var23 + 1.1, var0.yaw(), var3 ? 1714679398 : -1996541133);
            }
         }

         if (var0.markers().isEmpty()) {
            rectangle(var0.anchor(), 2.0, 2.0, var0.yaw(), -1996541133);
         }
      }
   }

   private static void bombFront(TacticalPlanner.Preview var0) {
      double[] var1 = TacticalMath.rotate(1.0, 0.0, var0.yaw());
      List var2 = var0.markers().stream().sorted(Comparator.comparingDouble(var1x -> var1x.target().x * var1[0] + var1x.target().z * var1[1])).toList();

      for (int var3 = 0; var3 < var2.size(); var3++) {
         TacticalPlanner.Marker var4 = (TacticalPlanner.Marker)var2.get(var3);
         double var5 = var3 == 0 ? 2.5 : var4.target().distanceTo(((TacticalPlanner.Marker)var2.get(var3 - 1)).target()) / 2.0;
         double var7 = var3 + 1 == var2.size() ? 2.5 : var4.target().distanceTo(((TacticalPlanner.Marker)var2.get(var3 + 1)).target()) / 2.0;
         Vec3 var9 = var4.target().add(var1[0] * (var7 - var5) / 2.0, 0.0, var1[1] * (var7 - var5) / 2.0);
         rectangle(var9, Math.max(0.1, var5 + var7), 5.0, var0.yaw(), var4.valid() ? 1714679398 : -1996541133);
      }
   }

   private static Vec3 project(Vec3 var0) {
      Minecraft var1 = Minecraft.getInstance();
      Vec3 var2 = TacticalTerrain.surface(var1.level, var0.x, var0.z, var0.y, var1.player);
      return var2 == null ? null : var2.add(0.0, 0.025, 0.0);
   }

   private static void patch(Vec3 var0, Vec3 var1, Vec3 var2, Vec3 var3, int var4) {
      if (PATCHES.size() < 6000) {
         var0 = project(var0);
         var1 = project(var1);
         var2 = project(var2);
         var3 = project(var3);
         if (var0 != null && var1 != null && var2 != null && var3 != null) {
            double var5 = Math.min(Math.min(var0.y, var1.y), Math.min(var2.y, var3.y));
            double var7 = Math.max(Math.max(var0.y, var1.y), Math.max(var2.y, var3.y));
            if (!(var7 - var5 > 1.1)) {
               PATCHES.add(new PreviewRenderer.Patch(var0, var1, var2, var3, var4));
            }
         }
      }
   }

   private static Vec3 local(Vec3 var0, double var1, double var3, float var5) {
      double[] var6 = TacticalMath.rotate(var1, var3, var5);
      return var0.add(var6[0], 0.0, var6[1]);
   }

   private static void rectangle(Vec3 var0, double var1, double var3, float var5, int var6) {
      int var7 = Math.max(1, (int)Math.ceil(var1 / 0.4));
      int var8 = Math.max(1, (int)Math.ceil(var3 / 0.4));

      for (int var9 = 0; var9 < var7; var9++) {
         for (int var10 = 0; var10 < var8; var10++) {
            double var11 = var1 * ((double)var9 / (double)var7 - 0.5);
            double var13 = var1 * (((double)var9 + 1.0) / (double)var7 - 0.5);
            double var15 = var3 * ((double)var10 / (double)var8 - 0.5);
            double var17 = var3 * (((double)var10 + 1.0) / (double)var8 - 0.5);
            patch(local(var0, var11, var15, var5), local(var0, var13, var15, var5), local(var0, var13, var17, var5), local(var0, var11, var17, var5), var6);
         }
      }
   }

   private static void outline(Vec3 var0, double var1, double var3, float var5, int var6) {
      rectangle(local(var0, -var1 / 2.0, 0.0, var5), 0.1, var3, var5, var6);
      rectangle(local(var0, var1 / 2.0, 0.0, var5), 0.1, var3, var5, var6);
      rectangle(local(var0, 0.0, -var3 / 2.0, var5), var1, 0.1, var5, var6);
      rectangle(local(var0, 0.0, var3 / 2.0, var5), var1, 0.1, var5, var6);
   }

   private static void strip(Vec3 var0, Vec3 var1, double var2, int var4) {
      double var5 = var1.x - var0.x;
      double var7 = var1.z - var0.z;
      double var9 = Math.sqrt(var5 * var5 + var7 * var7);
      if (!(var9 < 0.05)) {
         double var11 = var7 / var9 * var2 / 2.0;
         double var13 = -var5 / var9 * var2 / 2.0;
         int var15 = Math.max(1, (int)Math.ceil(var9 / 0.4));

         for (int var16 = 0; var16 < var15 && PATCHES.size() < 6000; var16++) {
            double var17 = (double)var16 / (double)var15;
            double var19 = ((double)var16 + 1.0) / (double)var15;
            Vec3 var21 = var0.add(var5 * var17, (var1.y - var0.y) * var17, var7 * var17);
            Vec3 var22 = var0.add(var5 * var19, (var1.y - var0.y) * var19, var7 * var19);
            patch(var21.add(var11, 0.0, var13), var21.add(-var11, 0.0, -var13), var22.add(-var11, 0.0, -var13), var22.add(var11, 0.0, var13), var4);
         }
      }
   }

   private static void arrow(Vec3 var0, float var1, int var2) {
      Vec3 var3 = local(var0, 0.0, 1.25, var1);
      strip(var0, var3, 0.08, var2);
      strip(var3, local(var0, -0.3, 0.85, var1), 0.08, var2);
      strip(var3, local(var0, 0.3, 0.85, var1), 0.08, var2);
   }

   private static void disk(Vec3 var0, double var1, int var3) {
      int var4 = (int)Math.ceil(var1 * 2.0 / 0.35);

      for (int var5 = 0; var5 < var4; var5++) {
         for (int var6 = 0; var6 < var4; var6++) {
            double var7 = -var1 + (double)var5 * var1 * 2.0 / (double)var4;
            double var9 = -var1 + (double)var6 * var1 * 2.0 / (double)var4;
            double var11 = var1 * 2.0 / (double)var4;
            if (!(Math.hypot(var7 + var11 / 2.0, var9 + var11 / 2.0) > var1)) {
               patch(
                  var0.add(var7, 0.0, var9),
                  var0.add(var7 + var11, 0.0, var9),
                  var0.add(var7 + var11, 0.0, var9 + var11),
                  var0.add(var7, 0.0, var9 + var11),
                  var3
               );
            }
         }
      }

      for (int var13 = 0; var13 < 64; var13++) {
         double var14 = (double)var13 * Math.PI / 32.0;
         double var8 = (double)(var13 + 1) * Math.PI / 32.0;
         strip(var0.add(Math.cos(var14) * var1, 0.0, Math.sin(var14) * var1), var0.add(Math.cos(var8) * var1, 0.0, Math.sin(var8) * var1), 0.1, var3);
      }
   }

   @SubscribeEvent
   public static void render(RenderLevelStageEvent var0) {
      if (ClientTactics.active() && !PATCHES.isEmpty() && var0.getStage() == Stage.AFTER_TRANSLUCENT_BLOCKS) {
         PoseStack var1 = var0.getPoseStack();
         Vec3 var2 = var0.getCamera().getPosition();
         var1.pushPose();
         var1.translate(-var2.x, -var2.y, -var2.z);
         RenderSystem.enableBlend();
         RenderSystem.defaultBlendFunc();
         RenderSystem.disableCull();
         RenderSystem.enableDepthTest();
         RenderSystem.depthMask(false);
         RenderSystem.setShader(GameRenderer::getPositionColorShader);
         BufferBuilder var3 = Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
         Matrix4f var4 = var1.last().pose();

         for (PreviewRenderer.Patch var6 : PATCHES) {
            for (Vec3 var10 : new Vec3[]{var6.a, var6.b, var6.c, var6.d}) {
               int var11 = var6.color;
               var3.addVertex(var4, (float)var10.x, (float)var10.y, (float)var10.z)
                  .setColor(var11 >> 16 & 0xFF, var11 >> 8 & 0xFF, var11 & 0xFF, var11 >>> 24 & 0xFF);
            }
         }

         BufferUploader.drawWithShader(var3.build());
         RenderSystem.depthMask(true);
         RenderSystem.enableCull();
         RenderSystem.disableBlend();
         var1.popPose();
      }
   }

   private static record Patch(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color) {
   }
}
