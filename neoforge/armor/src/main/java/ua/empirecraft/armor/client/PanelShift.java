package ua.empirecraft.armor.client;

import net.minecraft.client.gui.components.AbstractWidget;

public final class PanelShift {
   public static final Boolean FALSE = Boolean.FALSE;

   private PanelShift() {
   }

   public static void shift(Iterable<?> var0, int var1) {
      if (var1 != 0) {
         for (Object var3 : var0) {
            if (var3 instanceof AbstractWidget var4) {
               var4.setX(var4.getX() + var1);
            }
         }
      }
   }
}
