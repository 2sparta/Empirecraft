package ua.townyrecruits;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BannerPatternLayers;import net.minecraft.world.phys.Vec3;

public final class RegimentalBanners {
   public static final int MAX_LAYERS = 16;

   private RegimentalBanners() {
   }

   public static RegimentalBanners.Design fallback(UUID var0) {
      return new RegimentalBanners.Design(Math.floorMod(var0.hashCode(), 16), List.of());
   }

   public static RegimentalBanners.Design design(MilitaryData var0, UUID var1) {
      return var0.banners.getOrDefault(var1, fallback(var1));
   }

   public static RegimentalBanners.Design from(ItemStack var0) {
      if (!var0.isEmpty() && var0.getItem() instanceof BannerItem var1) {
         BannerPatternLayers var2 = var0.get(DataComponents.BANNER_PATTERNS);
         List<RegimentalBanners.Layer> var3 = new ArrayList<>();
         if (var2 != null) {
            if (var2.layers().size() > 16) {
               return null;
            }

            for (BannerPatternLayers.Layer var4 : var2.layers()) {
               var3.add(new RegimentalBanners.Layer(var4.pattern().unwrapKey().get().location().toString(), var4.color().getId()));
            }
         }

         RegimentalBanners.Design var7 = new RegimentalBanners.Design(var1.getColor().getId(), List.copyOf(var3));
         return var7.sane() ? var7 : null;
      } else {
         return null;
      }
   }

   public static boolean carrying(MilitaryData var0, UUID var1, AbstractRecruitEntity var2) {
      return var1 != null
         && var2.getIsOwned()
         && var2.isAlive()
         && var2.getUUID().equals(var0.bearers.get(var1))
         && design(var0, var1).equals(from(var2.getOffhandItem()));
   }

   static AbstractRecruitEntity lookedAt(MilitarySystem var0, MilitaryData.Regiment var1, ServerPlayer var2) {
      Vec3 var3 = var2.getEyePosition(1.0F);
      Vec3 var4 = var3.add(var2.getViewVector(1.0F).scale(16.0));
      return var0.bridge
         .loaded
         .stream()
         .filter(
            var5 -> var5.getIsOwned()
                  && var5.isAlive()
                  && var5.getCommandSenderWorld() == var2.getCommandSenderWorld()
                  && var0.data.companies.containsKey(var5.getGroup())
                  && var0.data.companies.get(var5.getGroup()).regiment().equals(var1.id())
                  && var5.getBoundingBox().inflate(0.25).clip(var3, var4).isPresent()
                  && var2.hasLineOfSight(var5)
         )
         .min(Comparator.comparingDouble(var2::distanceToSqr))
         .orElseThrow(() -> new IllegalArgumentException("Наведіться на бійця цього полку в межах 16 блоків."));
   }

   public static void set(MilitarySystem var0, MilitaryData.Regiment var1, ServerPlayer var2) {
      RegimentalBanners.Design var3 = from(var2.getMainHandItem());
      if (var3 == null) {
         throw new IllegalArgumentException("Тримайте в основній руці прапор Minecraft (до 16 візерунків).");
      } else {
         var0.data.banners.put(var1.id(), var3);
         var0.data.setDirty();
      }
   }

   public static void assign(MilitarySystem var0, MilitaryData.Regiment var1, ServerPlayer var2) {
      AbstractRecruitEntity var3 = lookedAt(var0, var1, var2);
      equip(var0.data, var1.id(), var2, var3);
   }

   public static void equip(MilitaryData var0, UUID var1, ServerPlayer var2, AbstractRecruitEntity var3) {
      if (MoraleSystem.routing(var3)) {
         throw new IllegalArgumentException("Боєць утікає й не приймає знамено.");
      } else {
         RegimentalBanners.Design var4 = design(var0, var1);
         if (!var4.equals(from(var3.getOffhandItem()))) {
            if (!var3.getOffhandItem().isEmpty()) {
               throw new IllegalArgumentException("Звільніть другу руку рекрута; його спорядження не буде замінено.");
            }

            ItemStack var5 = var2.getMainHandItem();
            if (!var4.equals(from(var5))) {
               throw new IllegalArgumentException("Тримайте прапор із зареєстрованим дизайном полку або спочатку задайте /nation regiment banner <полк>.");
            }

            ItemStack var6 = var5.copy();
            var6.setCount(1);
            var3.setItemInHand(InteractionHand.OFF_HAND, var6);
            var5.shrink(1);
         }

         var0.bearers.put(var1, var3.getUUID());
         var0.setDirty();
      }
   }

   public static record Design(int base, List<RegimentalBanners.Layer> layers) {
      public boolean sane() {
         return this.base >= 0
            && this.base < 16
            && this.layers != null
            && this.layers.size() <= 16
            && this.layers.stream().allMatch(var0 -> var0 != null && var0.sane());
      }

      public CompoundTag save() {
         CompoundTag var1 = new CompoundTag();
         var1.putInt("base", this.base);
         ListTag var2 = new ListTag();

         for (RegimentalBanners.Layer var4 : this.layers) {
            CompoundTag var5 = new CompoundTag();
            var5.putString("pattern", var4.pattern());
            var5.putInt("color", var4.color());
            var2.add(var5);
         }

         var1.put("layers", var2);
         return var1;
      }

      public static RegimentalBanners.Design load(CompoundTag var0) {
         ListTag var1 = var0.getList("layers", 10);
         if (var1.size() > 16) {
            return null;
         } else {
            ArrayList var2 = new ArrayList();

            for (int var3 = 0; var3 < var1.size(); var3++) {
               CompoundTag var4 = var1.getCompound(var3);
               var2.add(new RegimentalBanners.Layer(var4.getString("pattern"), var4.getInt("color")));
            }

            RegimentalBanners.Design var5 = new RegimentalBanners.Design(var0.getInt("base"), List.copyOf(var2));
            return var5.sane() ? var5 : null;
         }
      }
   }

   public static record Layer(String pattern, int color) {
      public boolean sane() {
         return this.pattern != null && this.pattern.matches("[a-z0-9_:/.-]{1,48}") && this.color >= 0 && this.color < 16;
      }
   }
}
