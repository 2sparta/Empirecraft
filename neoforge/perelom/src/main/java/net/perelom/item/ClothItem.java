package net.perelom.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Item.Properties;

public class ClothItem extends Item {
   public ClothItem(Properties var1) {
      super(var1.stacksTo(64).rarity(Rarity.COMMON));
   }
}
