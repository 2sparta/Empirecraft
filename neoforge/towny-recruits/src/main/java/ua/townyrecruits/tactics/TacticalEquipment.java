package ua.townyrecruits.tactics;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.ItemAbilities;
import net.minecraft.core.registries.BuiltInRegistries;
import ua.townyrecruits.Guns;
import ua.townyrecruits.SiegeGuns;

public final class TacticalEquipment {
   private static final TagKey<Item> PIKES = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("townyrecruits", "pikes"));

   private TacticalEquipment() {
   }

   public static boolean pike(AbstractRecruitEntity var0) {
      ItemStack var1 = var0.getMainHandItem();
      if (var1.is(PIKES)) {
         return true;
      } else {
         ResourceLocation var2 = BuiltInRegistries.ITEM.getKey(var1.getItem());
         return var2 == null
            ? false
            : Set.of("magistuarmory", "magistuarmoryaddon", "darkagesarmory", "antiquelegacy", "slavicarmory").contains(var2.getNamespace())
               && (var2.getPath().endsWith("_pike") || var2.getPath().endsWith("_spear"));
      }
   }

   public static boolean shield(AbstractRecruitEntity var0) {
      return var0.getOffhandItem().canPerformAction(ItemAbilities.SHIELD_BLOCK);
   }

   public static boolean ranged(AbstractRecruitEntity var0) {
      return ranged(var0.getMainHandItem());
   }

   /** A bow, a crossbow or a firearm recruits can use. */
   public static boolean ranged(ItemStack var1) {
      return var1.getItem() instanceof BowItem || var1.getItem() instanceof CrossbowItem || Guns.gun(var1);
   }

   public static boolean ammunition(AbstractRecruitEntity var0) {
      return ammunition(var0, var0.getMainHandItem());
   }

   public static boolean ammunition(AbstractRecruitEntity var0, ItemStack weapon) {
      if (Guns.siege() && SiegeGuns.gun(weapon)) return SiegeGuns.hasAmmo(var0, weapon);
      boolean var1 = Guns.gun(weapon);
      String var2 = var1 ? Guns.ammo(weapon) : "";

      for (int var3 = 6; var3 < var0.getInventory().getContainerSize(); var3++) {
         ItemStack var4 = var0.getInventory().getItem(var3);
         if (!var4.isEmpty()) {
            if (!var1 && var4.is(ItemTags.ARROWS)) {
               return true;
            }

            if (var1 && var2.equals(String.valueOf(BuiltInRegistries.ITEM.getKey(var4.getItem())))) {
               return true;
            }
         }
      }

      return false;
   }
}
