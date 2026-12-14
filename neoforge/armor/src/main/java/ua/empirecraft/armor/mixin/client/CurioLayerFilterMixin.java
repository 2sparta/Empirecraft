package ua.empirecraft.armor.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.CuriosRendererRegistry;
import top.theillusivec4.curios.api.client.ICurioRenderer;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;
import ua.empirecraft.armor.Wardrobe;

@Mixin(targets = "top.theillusivec4.curios.client.render.CuriosLayer", remap = false)
public abstract class CurioLayerFilterMixin {
   @Shadow
   @Final
   private RenderLayerParent<?, ?> renderLayerParent;

   @Inject(
      method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
      at = @At("HEAD"),
      cancellable = true,
      remap = false
   )
   private void empirecraft$outerLayersOnly(
      PoseStack var1,
      MultiBufferSource var2,
      int var3,
      LivingEntity var4,
      float var5,
      float var6,
      float var7,
      float var8,
      float var9,
      float var10,
      CallbackInfo var11
   ) {
      var11.cancel();
      Player var12 = var4 instanceof Player var13 ? var13 : null;
      RenderLayerParent var28 = this.renderLayerParent;
      var1.pushPose();
      ArrayList<Map.Entry<String, ICurioStacksHandler>> var14 = new ArrayList<>();
      CuriosApi.getCuriosInventory(var4).ifPresent(var1x -> var1x.getCurios().forEach((var1xx, var2x) -> var14.add(Map.entry(var1xx, var2x))));
      var14.sort(Comparator.comparingInt(var0 -> layerRank((String)var0.getKey())));

      for (Entry var16 : var14) {
         String var17 = (String)var16.getKey();
         if (!Wardrobe.covered(var12, var17)) {
            ICurioStacksHandler var18 = (ICurioStacksHandler)var16.getValue();
            IDynamicStackHandler var19 = var18.getStacks();
            IDynamicStackHandler var20 = var18.getCosmeticStacks();
            NonNullList var21 = var18.getRenders();

            for (int var22 = 0; var22 < var19.getSlots(); var22++) {
               boolean var23 = var21.size() > var22 && var21.get(var22) != Boolean.FALSE;
               ItemStack var24 = var20.getStackInSlot(var22);
               boolean var25 = true;
               if (var24.isEmpty() && var23) {
                  var24 = var19.getStackInSlot(var22);
                  var25 = false;
               }

               if (!var24.isEmpty()) {
                  SlotContext var26 = new SlotContext(var17, var4, var22, var25, var23);
                  ItemStack var27 = var24;
                  CuriosRendererRegistry.getRenderer(var24.getItem())
                     .ifPresent(var12x -> empirecraft$render(var12x, var27, var26, var1, var28, var2, var3, var5, var6, var7, var8, var9, var10));
               }
            }
         }
      }

      var1.popPose();
   }

   private static int layerRank(String var0) {
      return switch (var0) {
         case "mittens" -> 0;
         case "gloves" -> 100;
         default -> 50;
      };
   }

   private static <T extends LivingEntity, M extends net.minecraft.client.model.EntityModel<T>> void empirecraft$render(
      ICurioRenderer var0,
      ItemStack var1,
      SlotContext var2,
      PoseStack var3,
      RenderLayerParent<T, M> var4,
      MultiBufferSource var5,
      int var6,
      float var7,
      float var8,
      float var9,
      float var10,
      float var11,
      float var12
   ) {
      var0.render(var1, var2, var3, var4, var5, var6, var7, var8, var9, var10, var11, var12);
   }
}
