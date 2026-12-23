package net.perelom.body.client;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.perelom.body.BodyDamageConfig;
import net.perelom.body.BodyPart;

/** Client-side estimate of how well each body part is armoured, shown on the body screen. */
public final class ArmorProtection {
   public static boolean enabled;
   private static Method piecesMethod;
   private static boolean piecesLookedUp;

   public static final int COL_EXCELLENT = 0x1F8A1F;
   public static final int COL_GOOD = 0x6BD46B;
   public static final int COL_AVERAGE = 0xF2C21B;
   public static final int COL_POOR = 0xE04040;

   public enum Kind {
      MELEE("gui.perelom.armor.type.melee", 1.0F, "protection", 1),
      PROJECTILE("gui.perelom.armor.type.projectile", 0.5F, "projectile_protection", 2),
      EXPLOSION("gui.perelom.armor.type.explosion", 1.0F, "blast_protection", 2),
      BITE("gui.perelom.armor.type.bite", 1.0F, "protection", 1),
      FIRE("gui.perelom.armor.type.fire", 0.0F, "fire_protection", 2),
      FALLING_BLOCK("gui.perelom.armor.type.falling_block", 1.0F, "protection", 1),
      FALL("gui.perelom.armor.type.fall", 0.0F, "feather_falling", 3);

      final String key;
      final float armorFactor;
      final String enchant;
      final int enchantFactor;

      Kind(String key, float armorFactor, String enchant, int enchantFactor) {
         this.key = key;
         this.armorFactor = armorFactor;
         this.enchant = enchant;
         this.enchantFactor = enchantFactor;
      }
   }

   private ArmorProtection() {
   }

   private static float[] slotWeight(BodyPart.BodyGroup group, EquipmentSlot slot) {
      return switch (group) {
         case HEAD -> slot == EquipmentSlot.HEAD ? new float[]{1.0F} : null;
         case BODY -> slot == EquipmentSlot.CHEST ? new float[]{0.8F} : (slot == EquipmentSlot.LEGS ? new float[]{0.2F} : null);
         case LEFT_ARM, RIGHT_ARM -> slot == EquipmentSlot.CHEST ? new float[]{0.5F} : null;
         case LEFT_HAND, RIGHT_HAND -> slot == EquipmentSlot.CHEST ? new float[]{0.15F} : null;
         case LEFT_LEG, RIGHT_LEG -> slot == EquipmentSlot.LEGS ? new float[]{0.8F} : null;
         case LEFT_FOOT, RIGHT_FOOT -> slot == EquipmentSlot.FEET ? new float[]{1.0F} : null;
      };
   }

   private static List<ItemStack> pieces(ItemStack stack) {
      List<ItemStack> out = new ArrayList<>();
      if (stack.isEmpty()) {
         return out;
      }
      try {
         if (!piecesLookedUp) {
            piecesLookedUp = true;
            Class<?> cls = Class.forName("ua.empirecraft.armor.LayerData");
            piecesMethod = cls.getMethod("pieces", ItemStack.class);
         }
         if (piecesMethod != null) {
            Object res = piecesMethod.invoke(null, stack);
            if (res instanceof List<?> list) {
               for (Object o : list) {
                  if (o instanceof ItemStack s && !s.isEmpty()) {
                     out.add(s);
                  }
               }
               if (!out.isEmpty()) {
                  return out;
               }
            }
         }
      } catch (Throwable ignored) {
      }
      CustomData data = stack.get(DataComponents.CUSTOM_DATA);
      if (data != null) {
         CompoundTag tag = data.copyTag();
         ListTag layers = tag.getList("EmpirecraftArmorLayers", Tag.TAG_COMPOUND);
         if (!layers.isEmpty()) {
            Player owner = net.minecraft.client.Minecraft.getInstance().player;
            Level level = owner != null ? owner.level() : null;
            if (level != null) {
               for (int i = 0; i < layers.size(); i++) {
                  ItemStack inner = ItemStack.parse(level.registryAccess(), layers.getCompound(i)).orElse(ItemStack.EMPTY);
                  if (!inner.isEmpty()) {
                     out.add(inner);
                  }
               }
            }
         }
      }
      out.add(stack);
      return out;
   }

   private static int slotDefense(Player player, EquipmentSlot slot) {
      int def = 0;
      for (ItemStack piece : pieces(player.getItemBySlot(slot))) {
         if (piece.getItem() instanceof ArmorItem armor) {
            def += armor.getDefense();
         }
      }
      return def;
   }

   private static int slotEnchant(Player player, EquipmentSlot slot, Kind kind) {
      int epf = 0;
      for (ItemStack piece : pieces(player.getItemBySlot(slot))) {
         ItemEnchantments enchants = piece.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
         for (var entry : enchants.entrySet()) {
            Holder<Enchantment> holder = entry.getKey();
            String path = holder.unwrapKey().map(k -> k.location().getPath()).orElse("");
            int level = entry.getIntValue();
            if (path.equals(kind.enchant)) {
               epf += kind.enchantFactor * level;
            } else if (!path.equals(kind.enchant) && path.equals("protection") && !kind.enchant.equals("protection")) {
               epf += level;
            }
         }
      }
      return epf;
   }

   private static List<ItemStack> curioPieces(Player player, BodyPart.BodyGroup group) {
      List<ItemStack> out = new ArrayList<>();
      if (group != BodyPart.BodyGroup.LEFT_HAND && group != BodyPart.BodyGroup.RIGHT_HAND) {
         return out;
      }
      for (ItemStack stack : net.perelom.body.BodyPartSelector.curioHands(player)) {
         out.addAll(pieces(stack));
      }
      return out;
   }

   private static int listDefense(List<ItemStack> list) {
      int def = 0;
      for (ItemStack piece : list) {
         if (piece.getItem() instanceof ArmorItem armor) {
            def += armor.getDefense();
         }
      }
      return def;
   }

   private static int listEnchant(List<ItemStack> list, Kind kind) {
      int epf = 0;
      for (ItemStack piece : list) {
         ItemEnchantments enchants = piece.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
         for (var entry : enchants.entrySet()) {
            Holder<Enchantment> holder = entry.getKey();
            String path = holder.unwrapKey().map(k -> k.location().getPath()).orElse("");
            int level = entry.getIntValue();
            if (path.equals(kind.enchant)) {
               epf += kind.enchantFactor * level;
            } else if (path.equals("protection") && !kind.enchant.equals("protection")) {
               epf += level;
            }
         }
      }
      return epf;
   }

   public static float defense(Player player, BodyPart.BodyGroup group) {
      float def = listDefense(curioPieces(player, group));
      for (EquipmentSlot slot : EquipmentSlot.values()) {
         float[] w = slotWeight(group, slot);
         if (w != null) {
            def += slotDefense(player, slot) * w[0];
         }
      }
      return def;
   }

   private static final java.util.Set<String> NON_PLATE = java.util.Set.of("chainmail", "rusted", "leather", "linen", "coif", "gambeson", "hat", "cap", "hood");

   /** 1.0 when a closed plate helmet is worn, 0.7 when there is no plate helmet or the visor is raised. */
   public static float headFactor(Player player) {
      boolean plate = false;
      for (ItemStack piece : pieces(player.getItemBySlot(EquipmentSlot.HEAD))) {
         String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(piece.getItem()).toString();
         String ns = id.substring(0, Math.max(0, id.indexOf(':')));
         String path = id.substring(id.indexOf(':') + 1);
         if (ns.equals("epicknights_open_helms")) {
            return 0.7F;
         }
         if (path.contains("helmet")) {
            boolean nonPlate = false;
            for (String w : NON_PLATE) {
               if (path.contains(w)) {
                  nonPlate = true;
                  break;
               }
            }
            if (!nonPlate) {
               plate = true;
            }
         }
      }
      return plate ? 1.0F : 0.7F;
   }

   private static float groupFactor(Player player, BodyPart.BodyGroup group) {
      return group == BodyPart.BodyGroup.HEAD ? headFactor(player) : 1.0F;
   }

   public static float percent(Player player, BodyPart.BodyGroup group) {
      float p = defense(player, group) * groupFactor(player, group) / 10.0F;
      return Math.max(0.0F, Math.min(1.0F, p));
   }

   public static float protection(Player player, BodyPart.BodyGroup group, Kind kind) {
      List<ItemStack> curios = curioPieces(player, group);
      float def = listDefense(curios);
      float epf = listEnchant(curios, kind);
      for (EquipmentSlot slot : EquipmentSlot.values()) {
         float[] w = slotWeight(group, slot);
         if (w != null) {
            def += slotDefense(player, slot) * w[0];
            epf += slotEnchant(player, slot, kind) * w[0];
         }
      }
      def *= groupFactor(player, group);
      float armorPart = Math.min(20.0F, def * 2.0F * kind.armorFactor) / 25.0F;
      float enchPart = Math.min(20.0F, epf) / 25.0F;
      return 1.0F - (1.0F - armorPart) * (1.0F - enchPart);
   }

   public static String ratingKey(float score) {
      if (score >= 0.65F) {
         return "gui.perelom.armor.rating.excellent";
      }
      if (score >= 0.40F) {
         return "gui.perelom.armor.rating.good";
      }
      return score >= 0.20F ? "gui.perelom.armor.rating.average" : "gui.perelom.armor.rating.poor";
   }

   public static int ratingColor(float score) {
      if (score >= 0.65F) {
         return COL_EXCELLENT;
      }
      if (score >= 0.40F) {
         return COL_GOOD;
      }
      return score >= 0.20F ? COL_AVERAGE : COL_POOR;
   }

   public static List<Component> summary(Player player, BodyPart.BodyGroup group) {
      List<Component> lines = new ArrayList<>();
      lines.add(Component.translatable("gui.perelom.armor.percent", Math.round(percent(player, group) * 100.0F)).withColor(ratingColor(percent(player, group))));
      for (Kind kind : Kind.values()) {
         if (kind == Kind.FALL) {
            continue;
         }
         float score = protection(player, group, kind);
         lines.add(Component.translatable(kind.key).append(": ").append(Component.translatable(ratingKey(score))).withColor(ratingColor(score)));
      }
      return lines;
   }

   public static final java.util.Map<BodyPart.BodyGroup, int[]> RECTS = makeRects();

   private static java.util.Map<BodyPart.BodyGroup, int[]> makeRects() {
      java.util.Map<BodyPart.BodyGroup, int[]> map = new java.util.EnumMap<>(BodyPart.BodyGroup.class);
      map.put(BodyPart.BodyGroup.HEAD, new int[]{25, 4, 39, 39});
      map.put(BodyPart.BodyGroup.BODY, new int[]{24, 44, 41, 58});
      map.put(BodyPart.BodyGroup.LEFT_ARM, new int[]{4, 44, 21, 44});
      map.put(BodyPart.BodyGroup.RIGHT_ARM, new int[]{64, 44, 21, 44});
      map.put(BodyPart.BodyGroup.LEFT_LEG, new int[]{24, 103, 21, 44});
      map.put(BodyPart.BodyGroup.RIGHT_LEG, new int[]{44, 103, 21, 44});
      map.put(BodyPart.BodyGroup.LEFT_HAND, new int[]{4, 88, 21, 14});
      map.put(BodyPart.BodyGroup.RIGHT_HAND, new int[]{64, 88, 21, 14});
      map.put(BodyPart.BodyGroup.LEFT_FOOT, new int[]{24, 147, 21, 14});
      map.put(BodyPart.BodyGroup.RIGHT_FOOT, new int[]{44, 147, 21, 14});
      return map;
   }

   public static void renderOverlays(net.minecraft.client.gui.GuiGraphics g, Player player, int left, int top, net.minecraft.client.gui.Font font) {
      if (!enabled || player == null) {
         return;
      }
      for (BodyPart.BodyGroup group : BodyPart.BodyGroup.values()) {
         int[] r = RECTS.get(group);
         if (r == null) {
            continue;
         }
         float p = percent(player, group);
         String text = Math.round(p * 100.0F) + "%";
         int color = ratingColor(p) | 0xFF000000;
         int tx = left + r[0] + (r[2] - font.width(text)) / 2;
         int ty = top + r[1] + (r[3] - 8) / 2;
         g.fill(tx - 2, ty - 1, tx + font.width(text) + 2, ty + 9, 0xC0000000);
         g.drawString(font, text, tx, ty, color, false);
      }
   }

   private static final int BTN_X = 4;
   private static final int BTN_Y = 166 - 20;
   private static final int BTN_W = 14;
   private static final int BTN_H = 14;

   public static boolean isButton(int mouseRelX, int mouseRelY) {
      return mouseRelX >= BTN_X && mouseRelX < BTN_X + BTN_W && mouseRelY >= BTN_Y && mouseRelY < BTN_Y + BTN_H;
   }

   public static void renderButton(net.minecraft.client.gui.GuiGraphics g, int left, int top, int mouseX, int mouseY, net.minecraft.client.gui.Font font) {
      boolean hover = isButton(mouseX - left, mouseY - top);
      int x = left + BTN_X;
      int y = top + BTN_Y;
      g.fill(x, y, x + BTN_W, y + BTN_H, hover ? 0xE6202430 : 0xC0101118);
      int border = enabled ? 0xFF4BAF50 : (hover ? 0xFF8A8F9A : 0xFF3A3F4A);
      g.fill(x, y, x + BTN_W, y + 1, border);
      g.fill(x, y + BTN_H - 1, x + BTN_W, y + BTN_H, border);
      g.fill(x, y, x + 1, y + BTN_H, border);
      g.fill(x + BTN_W - 1, y, x + BTN_W, y + BTN_H, border);
      int shield = enabled ? 0xFF6BD46B : 0xFFC8CCD4;
      int cx = x + BTN_W / 2;
      int[] widths = {8, 8, 8, 8, 8, 6, 4, 2};
      for (int i = 0; i < widths.length; i++) {
         int w = widths[i];
         g.fill(cx - w / 2, y + 3 + i, cx + (w + 1) / 2, y + 4 + i, shield);
      }
   }

   public static void renderButtonTooltip(net.minecraft.client.gui.GuiGraphics g, int left, int top, int mouseX, int mouseY, net.minecraft.client.gui.Font font) {
      if (isButton(mouseX - left, mouseY - top)) {
         Component line = Component.translatable(enabled ? "gui.perelom.armor.button.on" : "gui.perelom.armor.button.off");
         g.renderTooltip(font, line, mouseX, mouseY);
      }
   }
}
