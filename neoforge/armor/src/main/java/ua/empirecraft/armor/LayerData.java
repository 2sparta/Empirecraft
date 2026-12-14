package ua.empirecraft.armor;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public final class LayerData {
   public static final String KEY = "EmpirecraftArmorLayers";
   public static final List<EquipmentSlot> SLOTS = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
   private static final TagKey<Item> UPPERWEAR = TagKey.create(Registries.ITEM, ResourceLocation.parse("curios:upperwear"));
   private static final TagKey<Item> HEADWEAR = TagKey.create(Registries.ITEM, ResourceLocation.parse("curios:head"));
   private static final TagKey<Item> PANTS = TagKey.create(Registries.ITEM, ResourceLocation.parse("curios:pants"));
   private static final TagKey<Item> LEGWEAR = TagKey.create(Registries.ITEM, ResourceLocation.parse("curios:legwear"));
   private static final TagKey<Item> GLOVES = TagKey.create(Registries.ITEM, ResourceLocation.parse("curios:gloves"));
   private static Provider registries;

   private LayerData() {
   }

   public static void registries(Provider var0) {
      registries = var0;
   }

   private static Provider registries() {
      if (registries == null) {
         throw new IllegalStateException("Empirecraft armour: registry access is not available yet");
      } else {
         return registries;
      }
   }

   public static EquipmentSlot slot(ItemStack var0) {
      if (var0.is(GLOVES) || var0.is(LEGWEAR)) {
         return null;
      } else if (var0.getItem() instanceof ArmorItem var3) {
         return var3.getType().getSlot();
      } else {
         EquipmentSlot var1 = var0.getEquipmentSlot();
         if (var1 != null && SLOTS.contains(var1)) {
            return var1;
         } else if (var0.is(UPPERWEAR)) {
            return EquipmentSlot.CHEST;
         } else if (var0.is(HEADWEAR)) {
            return EquipmentSlot.HEAD;
         } else {
            return var0.is(PANTS) ? EquipmentSlot.LEGS : null;
         }
      }
   }

   public static int row(ItemStack var0) {
      EquipmentSlot var1 = slot(var0);
      return var1 == null ? -1 : SLOTS.indexOf(var1);
   }

   public static int rank(ItemStack var0) {
      if (slot(var0) == null) {
         return -1;
      }

      if (!var0.is(UPPERWEAR) && !var0.is(HEADWEAR) && !var0.is(PANTS) && !var0.is(LEGWEAR)) {
         for (int var1 = 0; var1 < 3; var1++) {
            if (var0.is(TagKey.create(Registries.ITEM, ResourceLocation.parse("empirecraft_armor:" + List.of("padded", "mail", "outer").get(var1))))) {
               return var1;
            }
         }

         String var3 = Objects.toString(BuiltInRegistries.ITEM.getKey(var0.getItem()), "");
         String var2 = var3.substring(var3.indexOf(58) + 1);
         if (var2.contains("gambeson")
            || var2.contains("padded")
            || var2.contains("padding")
            || var2.contains("quilted")
            || var2.contains("arming_")
            || var2.contains("cloth")
            || var2.contains("linen")
            || var2.contains("cotton")
            || var2.contains("wool")
            || var2.contains("mitten")
            || var2.contains("_mitt")
            || var2.contains("hide")
            || var2.contains("fur_")
            || var2.contains("leather")
            || var3.startsWith("minecraft:leather_")) {
            return 0;
         } else {
            return !var2.contains("chain")
                  && !var2.contains("hauberk")
                  && !var2.contains("haubergeon")
                  && !var2.contains("mail_")
                  && !var2.endsWith("_mail")
                  && !var2.contains("coif")
                  && !var2.contains("scale")
                  && !var2.contains("lamellar")
               ? 2
               : 1;
         }
      } else {
         return 0;
      }
   }

   private static ListTag inner(ItemStack var0) {
      CustomData var1 = (CustomData)var0.get(DataComponents.CUSTOM_DATA);
      if (var1 == null) {
         return new ListTag();
      }

      CompoundTag var2 = var1.copyTag();
      return var2.contains("EmpirecraftArmorLayers", 9) ? var2.getList("EmpirecraftArmorLayers", 10) : new ListTag();
   }

   public static boolean layered(ItemStack var0) {
      return !inner(var0).isEmpty();
   }

   public static ItemStack plain(ItemStack var0) {
      ItemStack var1 = var0.copy();
      CustomData var2 = (CustomData)var1.get(DataComponents.CUSTOM_DATA);
      if (var2 != null) {
         CompoundTag var3 = var2.copyTag();
         var3.remove("EmpirecraftArmorLayers");
         if (var3.isEmpty()) {
            var1.remove(DataComponents.CUSTOM_DATA);
         } else {
            var1.set(DataComponents.CUSTOM_DATA, CustomData.of(var3));
         }
      }

      return var1;
   }

   private static void put(ItemStack var0, ListTag var1) {
      CustomData var2 = (CustomData)var0.get(DataComponents.CUSTOM_DATA);
      CompoundTag var3 = var2 == null ? new CompoundTag() : var2.copyTag();
      if (var1.isEmpty()) {
         var3.remove("EmpirecraftArmorLayers");
      } else {
         var3.put("EmpirecraftArmorLayers", var1);
      }

      if (var3.isEmpty()) {
         var0.remove(DataComponents.CUSTOM_DATA);
      } else {
         var0.set(DataComponents.CUSTOM_DATA, CustomData.of(var3));
      }
   }

   private static ItemStack decode(CompoundTag var0) {
      RegistryOps var1 = RegistryOps.create(NbtOps.INSTANCE, registries());
      return (ItemStack)ItemStack.CODEC.parse(var1, var0).result().orElse(ItemStack.EMPTY);
   }

   private static CompoundTag encode(ItemStack var0) {
      RegistryOps var1 = RegistryOps.create(NbtOps.INSTANCE, registries());
      return (CompoundTag)ItemStack.CODEC.encodeStart(var1, var0).getOrThrow();
   }

   public static List<ItemStack> pieces(ItemStack var0) {
      ArrayList var1 = new ArrayList();
      if (var0.isEmpty()) {
         return var1;
      }

      for (Tag var3 : inner(var0)) {
         ItemStack var4 = decode((CompoundTag)var3);
         if (!var4.isEmpty() && slot(var4) == slot(var0) && var1.size() < 2) {
            var1.add(plain(var4));
         }
      }

      var1.add(plain(var0));
      return var1;
   }

   public static void releaseInner(Player var0) {
      for (EquipmentSlot var2 : SLOTS) {
         ItemStack var3 = var0.getItemBySlot(var2);
         if (layered(var3)) {
            List<ItemStack> var4 = pieces(var3);
            var0.setItemSlot(var2, var4.remove(var4.size() - 1));

            for (ItemStack var6 : var4) {
               if (!KeepOnDeath.kept(var6)) {
                  var0.drop(var6, true, false);
               }
            }
         }
      }
   }

   public static List<ItemStack> everyPiece(Iterable<ItemStack> var0) {
      ArrayList var1 = new ArrayList();

      for (ItemStack var3 : var0) {
         var1.addAll(pieces(var3));
      }

      return var1;
   }

   public static ItemStack wrap(List<ItemStack> var0) {
      if (var0.isEmpty()) {
         return ItemStack.EMPTY;
      }

      ItemStack var1 = plain((ItemStack)var0.get(var0.size() - 1));
      var1.setCount(1);
      ListTag var2 = new ListTag();

      for (int var3 = 0; var3 < var0.size() - 1; var3++) {
         if (!((ItemStack)var0.get(var3)).isEmpty()) {
            var2.add(encode(plain((ItemStack)var0.get(var3))));
         }
      }

      put(var1, var2);
      return var1;
   }

   public static boolean canAdd(ItemStack var0, ItemStack var1) {
      return add(var0, var1) != null;
   }

   public static List<ItemStack> add(ItemStack var0, ItemStack var1) {
      if (!var0.isEmpty() && slot(var0) != null && slot(var0) == slot(var1) && !layered(var1)) {
         List<ItemStack> var2 = pieces(var0);
         if (var2.size() >= 3) {
            return null;
         }

         int var3 = rank(var1);

         for (ItemStack var5 : var2) {
            if (rank(var5) == var3) {
               return null;
            }
         }

         var2.add(plain(var1));
         sort(var2);
         return var2;
      } else {
         return null;
      }
   }

   public static List<ItemStack> swap(ItemStack var0, ItemStack var1, ItemStack[] var2) {
      if (!var0.isEmpty() && slot(var0) != null && slot(var0) == slot(var1) && !layered(var1)) {
         List var3 = pieces(var0);
         int var4 = rank(var1);

         for (int var5 = 0; var5 < var3.size(); var5++) {
            if (rank((ItemStack)var3.get(var5)) == var4) {
               var2[0] = (ItemStack)var3.get(var5);
               var3.set(var5, plain(var1));
               sort(var3);
               return var3;
            }
         }

         return null;
      } else {
         return null;
      }
   }

   public static void sort(List<ItemStack> var0) {
      var0.sort((var0x, var1) -> rank(var0x) - rank(var1));
   }

   public static void copyLayers(ItemStack var0, ItemStack var1) {
      put(var1, inner(var0).copy());
   }

   public static UUID modifier(EquipmentSlot var0, int var1, UUID var2) {
      return UUID.nameUUIDFromBytes(("empirecraft.armor.layer/" + var0.name() + "/" + var1 + "/" + var2).getBytes(StandardCharsets.UTF_8));
   }

   public static ResourceLocation modifierId(EquipmentSlot var0, int var1, ResourceLocation var2) {
      return ResourceLocation.fromNamespaceAndPath("empirecraft_armor", "layer/" + var0.getSerializedName() + "/" + var1 + "/" + var2.getPath());
   }
}
