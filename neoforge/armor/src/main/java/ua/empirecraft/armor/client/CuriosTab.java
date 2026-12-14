package ua.empirecraft.armor.client;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import ua.empirecraft.armor.LayerInventory;
import ua.empirecraft.armor.LayerInventoryAccess;

public final class CuriosTab {
   private static final String BUTTON = "top.theillusivec4.curios.client.gui.CuriosButton";

   private CuriosTab() {
   }

   public static void align(Screen var0) {
      if (var0 instanceof InventoryScreen var1) {
         if (var1.getMenu() instanceof LayerInventoryAccess var2) {
            LayerInventory var8 = var2.empirecraft$layers();
            boolean var4 = var8 != null && var8.expanded();

            for (Renderable var6 : var1.renderables) {
               if ("top.theillusivec4.curios.client.gui.CuriosButton".equals(var6.getClass().getName()) && var6 instanceof AbstractWidget var7) {
                  var7.visible = !var4;
               }
            }
         }
      }
   }
}
