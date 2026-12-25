package net.perelom.body;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.neoforge.capabilities.Capabilities.ItemHandler;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.items.IItemHandler;

@EventBusSubscriber(bus = Bus.GAME)
public class ZombieCloneManager {
   public static final String CLONE_ITEMS_TAG = "ZmonectorCloneItems";
   public static final String CLONE_FLAG_TAG = "ZmonectorClone";

   @SubscribeEvent
   public static void onPlayerDrops(LivingDropsEvent var0) {
      if (BodyDamageConfig.ZOMBIE_CLONE_ON_DEATH) {
         if (var0.getEntity() instanceof ServerPlayer var2) {
            if (var2.level() instanceof ServerLevel var4) {
               boolean var5 = BodyDamageAPI.isInfected(var2);
               boolean var6 = InfectionManager.hasActiveBites(var2);
               if (var5 || var6) {
                  // Clear drops instead of cancelling the event so the Corpse mod still spawns a body.
                  var0.getDrops().clear();
                  List var7 = collectInventory(var2);
                  Zombie var8 = new Zombie(var4);
                  var8.moveTo(var2.getX(), var2.getY(), var2.getZ(), var2.getYRot(), var2.getXRot());
                  var8.setPersistenceRequired();
                  equipVisual(var8, var2);
                  CompoundTag var9 = var8.getPersistentData();
                  var9.putBoolean("ZmonectorClone", true);
                  var9.put("ZmonectorCloneItems", writeItems(var7, var4.registryAccess()));
                  var4.addFreshEntity(var8);
                  if (BodyDamageConfig.DEBUG_LOGGING) {
                     System.out.println("[BodyDamage] Zombie clone spawned Player=" + var2.getScoreboardName() + " Items=" + var7.size());
                  }
               }
            }
         }
      }
   }

   @SubscribeEvent
   public static void onCloneDrops(LivingDropsEvent var0) {
      if (var0.getEntity() instanceof Zombie var2) {
         CompoundTag var3 = var2.getPersistentData();
         if (var3.getBoolean("ZmonectorClone")) {
            for (ItemStack var6 : readItems(var3.getList("ZmonectorCloneItems", 10), var2.level().registryAccess())) {
               if (!var6.isEmpty()) {
                  var0.getDrops().add(new ItemEntity(var2.level(), var2.getX(), var2.getY() + 0.5, var2.getZ(), var6));
               }
            }

            var3.remove("ZmonectorCloneItems");
         }
      }
   }

   private static List<ItemStack> collectInventory(ServerPlayer var0) {
      ArrayList var1 = new ArrayList();

      for (int var2 = 0; var2 < var0.getInventory().getContainerSize(); var2++) {
         ItemStack var3 = var0.getInventory().getItem(var2);
         if (!var3.isEmpty()) {
            var1.add(var3.copy());
         }
      }

      IItemHandler var5 = (IItemHandler)var0.getCapability(ItemHandler.ENTITY);
      if (var5 != null) {
         for (int var6 = 0; var6 < var5.getSlots(); var6++) {
            ItemStack var4 = var5.getStackInSlot(var6);
            if (!var4.isEmpty()) {
               var1.add(var4.copy());
            }
         }
      }

      return var1;
   }

   private static void equipVisual(Zombie var0, ServerPlayer var1) {
      for (EquipmentSlot var5 : new EquipmentSlot[]{
         EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND
      }) {
         ItemStack var6 = var1.getItemBySlot(var5);
         if (!var6.isEmpty()) {
            var0.setItemSlot(var5, var6.copy());
         }
      }
   }

   private static ListTag writeItems(List<ItemStack> var0, Provider var1) {
      ListTag var2 = new ListTag();

      for (ItemStack var4 : var0) {
         Tag var5 = var4.save(var1);
         if (var5 != null) {
            var2.add(var5);
         }
      }

      return var2;
   }

   private static List<ItemStack> readItems(ListTag var0, Provider var1) {
      ArrayList var2 = new ArrayList();

      for (int var3 = 0; var3 < var0.size(); var3++) {
         ItemStack var4 = ItemStack.parseOptional(var1, var0.getCompound(var3));
         if (!var4.isEmpty()) {
            var2.add(var4);
         }
      }

      return var2;
   }
}
