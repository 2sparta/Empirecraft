package ua.empirecraft.armor;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import top.theillusivec4.curios.common.inventory.CurioSlot;

final class WardrobeSlots {
   static final String[] ORDER = new String[]{"ring", "bracelet", "necklace", "charm", "hands", "belt", "back", "head", "upperwear", "pants", "feet"};
   static final int X0 = 14;
   static final int Y0 = 104;
   static final int STEP_X = 22;
   static final int STEP_Y = 20;
   static final int PER_ROW = 7;
   static final int MAX = 14;

   private WardrobeSlots() {
   }

   static List<Slot> build(Player var0, List<String> var1) {
      ArrayList var2 = new ArrayList();
      ICuriosItemHandler var3 = (ICuriosItemHandler)CuriosApi.getCuriosInventory(var0).orElse(null);
      if (var3 == null) {
         return var2;
      }

      int var4 = 0;

      for (String var8 : ORDER) {
         ICurioStacksHandler var9 = (ICurioStacksHandler)var3.getStacksHandler(var8).orElse(null);
         if (var9 != null && var9.getSlots() > 0) {
            for (int var10 = 0; var10 < var9.getSlots() && var4 < 14; var4++) {
               int var11 = 14 + var4 % 7 * 22;
               int var12 = 104 + var4 / 7 * 20;
               var2.add(new CurioSlot(var0, var9.getStacks(), var10, var8, var11, var12, PanelCurios.renders(var9.getRenders(), var9.getSlots()), PanelCurios.actives(var9.getSlots()), false, false, false));
               var1.add(var8);
               var10++;
            }
         }
      }

      return var2;
   }
}
