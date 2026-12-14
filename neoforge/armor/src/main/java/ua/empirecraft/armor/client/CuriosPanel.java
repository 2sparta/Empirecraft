package ua.empirecraft.armor.client;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import top.theillusivec4.curios.api.CuriosApi;

public final class CuriosPanel {
   public static final int COLUMNS = 4;
   private static final Map<String, ResourceLocation> ICONS = new HashMap<>();

   private CuriosPanel() {
   }

   public static int rows(int var0) {
      return (var0 + 4 - 1) / 4;
   }

   public static int panelBottom(int var0) {
      return 70 + var0 * 18 + 2;
   }

   public static Component label(String var0) {
      return Component.translatable("curios.identifier.".concat(var0));
   }

   public static void drawIcon(GuiGraphics var0, int var1, int var2, String var3) {
      ResourceLocation var4 = ICONS.get(var3);
      if (var4 == null) {
         ResourceLocation var5 = CuriosApi.getSlotIcon(var3);
         if (var5 == null) {
            return;
         }

         var4 = ResourceLocation.fromNamespaceAndPath(var5.getNamespace(), "textures/".concat(var5.getPath()).concat(".png"));
         ICONS.put(var3, var4);
      }

      var0.blit(var4, var1, var2, 0.0F, 0.0F, 16, 16, 16, 16);
   }
}
