package com.otectus.immersivesmithing.minigame;

import com.otectus.immersivesmithing.util.Parse;
import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.api.IEquipmentClassifier;
import com.otectus.immersivesmithing.api.ImmersiveSmithingAPI;
import com.otectus.immersivesmithing.registry.ModTags;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.TridentItem;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.Tags;

/** Decides which equipment is smithable and which anvil pattern family an item uses. */
public final class EquipmentClassifier {
    public static final ResourceLocation SWORD = ImmersiveSmithing.id("sword");
    public static final ResourceLocation AXE = ImmersiveSmithing.id("axe");
    public static final ResourceLocation PICKAXE = ImmersiveSmithing.id("pickaxe");
    public static final ResourceLocation SHOVEL = ImmersiveSmithing.id("shovel");
    public static final ResourceLocation HOE = ImmersiveSmithing.id("hoe");
    public static final ResourceLocation GENERIC_TOOL = ImmersiveSmithing.id("generic_tool");
    public static final ResourceLocation HELMET = ImmersiveSmithing.id("helmet");
    public static final ResourceLocation CHESTPLATE = ImmersiveSmithing.id("chestplate");
    public static final ResourceLocation LEGGINGS = ImmersiveSmithing.id("leggings");
    public static final ResourceLocation BOOTS = ImmersiveSmithing.id("boots");
    public static final ResourceLocation SHIELD = ImmersiveSmithing.id("shield");
    public static final ResourceLocation GENERIC_WEAPON = ImmersiveSmithing.id("generic_weapon");
    public static final ResourceLocation GENERIC_ARMOR = ImmersiveSmithing.id("generic_armor");
    public static final ResourceLocation GENERIC_EQUIPMENT = ImmersiveSmithing.id("generic_equipment");

    /** Closest anvil pattern family for an item. Integrations and pattern category tags take precedence. */
    public static ResourceLocation classify(ItemStack stack) {
        for (IEquipmentClassifier classifier : ImmersiveSmithingAPI.classifiers()) {
            try {
                ResourceLocation id = classifier.classify(stack);
                if (id != null) return id;
            } catch (RuntimeException e) {
                ImmersiveSmithing.LOGGER.debug("Equipment classifier failed for {}: {}", stack, e.toString());
            }
        }
        ResourceLocation byCategory = PatternRegistry.anvilPatternForCategories(stack);
        if (byCategory != null) return byCategory;

        Item item = stack.getItem();
        if (item instanceof SwordItem || stack.is(ItemTags.SWORDS)) return SWORD;
        if (item instanceof PickaxeItem || stack.is(ItemTags.PICKAXES)) return PICKAXE;
        if (item instanceof AxeItem || stack.is(ItemTags.AXES)) return AXE;
        if (item instanceof ShovelItem || stack.is(ItemTags.SHOVELS)) return SHOVEL;
        if (item instanceof HoeItem || stack.is(ItemTags.HOES)) return HOE;
        EquipmentSlot armorSlot = armorSlot(stack);
        if (armorSlot != null) {
            return switch (armorSlot) {
                case HEAD -> HELMET;
                case CHEST -> CHESTPLATE;
                case LEGS -> LEGGINGS;
                case FEET -> BOOTS;
                default -> GENERIC_ARMOR;
            };
        }
        if (isShield(stack)) return SHIELD;
        // 1.21 dropped ToolActions; the dig tier and tier tags carry the same information.
        if (stack.is(ItemTags.SWORDS) || stack.is(net.minecraft.tags.ItemTags.create(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "tools/sword")))) return SWORD;
        if (stack.is(net.minecraft.tags.ItemTags.create(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "tools/pickaxe")))) return PICKAXE;
        if (stack.is(net.minecraft.tags.ItemTags.create(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "tools/axe")))) return AXE;
        if (stack.is(net.minecraft.tags.ItemTags.create(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "tools/shovel")))) return SHOVEL;
        if (stack.is(net.minecraft.tags.ItemTags.create(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "tools/hoe")))) return HOE;
        if (item instanceof DiggerItem || item instanceof ShearsItem || stack.is(Tags.Items.TOOLS)) return GENERIC_TOOL;
        if (item instanceof TieredItem || hasAttackDamage(stack)) return GENERIC_WEAPON;
        if (stack.is(Tags.Items.ARMORS)) return GENERIC_ARMOR;
        return GENERIC_EQUIPMENT;
    }

    /**
     * Whether an item may be considered by automatic detection at all. Recipe analysis still has to find a
     * single metal family before anything is generated.
     */
    public static boolean isCandidate(ItemStack stack) {
        if (stack.isEmpty() || ImmersiveSmithingAPI.isExcluded(stack)) return false;
        if (stack.is(ModTags.NON_SMITHABLE_EQUIPMENT)) return false;
        if (stack.is(ModTags.SMITHABLE_EQUIPMENT) || stack.is(ModTags.SMITHABLE_SHIELDS)) return true;
        Item item = stack.getItem();
        if (stack.getMaxStackSize() != 1 || !stack.isDamageableItem()) return false;
        if (item instanceof ProjectileWeaponItem || item instanceof FishingRodItem || item instanceof TridentItem) return false;
        if (stack.is(Tags.Items.TOOLS_BOW) || stack.is(Tags.Items.TOOLS_CROSSBOW)
                || stack.is(Tags.Items.TOOLS_FISHING_ROD) || stack.is(Tags.Items.TOOLS_SPEAR)) return false;
        if (isShield(stack)) return !stack.is(ModTags.NON_SMITHABLE_SHIELDS);
        return item instanceof TieredItem
                || item instanceof DiggerItem
                || item instanceof ShearsItem
                || armorSlot(stack) != null
                || stack.is(Tags.Items.TOOLS)
                || stack.is(Tags.Items.ARMORS)
                || stack.is(ItemTags.TOOLS)
                || stack.is(ItemTags.SWORDS)
                || stack.canPerformAction(ItemAbilities.PICKAXE_DIG)
                || stack.canPerformAction(ItemAbilities.AXE_DIG)
                || stack.canPerformAction(ItemAbilities.SHOVEL_DIG);
    }

    /** {@link #whyNotCandidate} for items that are no equipment at all (they stack or never wear): not worth a report line. */
    public static final String NOT_EQUIPMENT = "not equipment: it stacks or does not wear";

    /** Why automatic detection does not consider an item, or null when it does ({@link #isCandidate}). */
    @org.jetbrains.annotations.Nullable
    public static String whyNotCandidate(ItemStack stack) {
        if (isCandidate(stack)) return null;
        if (stack.isEmpty()) return NOT_EQUIPMENT;
        if (ImmersiveSmithingAPI.isExcluded(stack)) return "excluded from smithing by another mod (API exclusion)";
        if (stack.is(ModTags.NON_SMITHABLE_EQUIPMENT)) return "tagged #" + ModTags.NON_SMITHABLE_EQUIPMENT.location();
        Item item = stack.getItem();
        if (stack.getMaxStackSize() != 1 || !stack.isDamageableItem()) return NOT_EQUIPMENT;
        if (item instanceof ProjectileWeaponItem || item instanceof FishingRodItem || item instanceof TridentItem
                || stack.is(Tags.Items.TOOLS_BOW) || stack.is(Tags.Items.TOOLS_CROSSBOW)
                || stack.is(Tags.Items.TOOLS_FISHING_ROD) || stack.is(Tags.Items.TOOLS_SPEAR)) {
            return "bows, crossbows, fishing rods and tridents are forged only when tagged #" + ModTags.SMITHABLE_EQUIPMENT.location();
        }
        if (isShield(stack)) return "tagged #" + ModTags.NON_SMITHABLE_SHIELDS.location();
        return "not recognised as a weapon, tool, armour piece or shield (tag it #" + ModTags.SMITHABLE_EQUIPMENT.location() + ")";
    }

    /** The datapack switch behind {@link #whyNotCandidate}, for the report's selectors; null when no tag or exclusion decided. */
    @org.jetbrains.annotations.Nullable
    public static String candidacySelector(ItemStack stack) {
        if (stack.isEmpty() || isCandidate(stack)) return null;
        if (ImmersiveSmithingAPI.isExcluded(stack)) return "API exclusion";
        if (stack.is(ModTags.NON_SMITHABLE_EQUIPMENT)) return "#" + ModTags.NON_SMITHABLE_EQUIPMENT.location();
        if (isShield(stack) && stack.is(ModTags.NON_SMITHABLE_SHIELDS)) return "#" + ModTags.NON_SMITHABLE_SHIELDS.location();
        return null;
    }

    /**
     * Shields, including anything that blocks like one. A weapon that can also block (Epic Knights' swords) stays a
     * weapon: it deals attack damage of its own, so quality scales that damage.
     */
    public static boolean isShield(ItemStack stack) {
        var role = com.otectus.immersivesmithing.compat.epicknights.EpicEquipment.role(stack);
        if (role == com.otectus.immersivesmithing.compat.epicknights.EpicEquipment.Role.WEAPON) return false;
        if (role == com.otectus.immersivesmithing.compat.epicknights.EpicEquipment.Role.SHIELD) return true;
        if (stack.getItem() instanceof ShieldItem || stack.is(Tags.Items.TOOLS_SHIELD) || stack.is(ModTags.SMITHABLE_SHIELDS)) return true;
        return stack.is(Items.SHIELD) || (stack.is(Tags.Items.TOOLS_SHIELD) && !hasOwnAttackDamage(stack));
    }

    /** Main-hand attack damage the item itself grants. Read without firing ItemAttributeModifierEvent (safe inside it). */
    public static boolean hasOwnAttackDamage(ItemStack stack) {
        return attributeAmount(stack, EquipmentSlot.MAINHAND, Attributes.ATTACK_DAMAGE) > 0;
    }

    public static EquipmentSlot armorSlot(ItemStack stack) {
        if (stack.getItem() instanceof ArmorItem armor) return armor.getEquipmentSlot();
        Equipable equipable = Equipable.get(stack);
        if (equipable != null && equipable.getEquipmentSlot().getType() == EquipmentSlot.Type.ARMOR
                && attributeAmount(stack, equipable.getEquipmentSlot(), Attributes.ARMOR) > 0) {
            return equipable.getEquipmentSlot();
        }
        return null;
    }

    private static boolean hasAttackDamage(ItemStack stack) {
        return attributeAmount(stack, EquipmentSlot.MAINHAND, Attributes.ATTACK_DAMAGE) != 0;
    }

    /** Sum of one attribute's modifiers the stack carries for a slot, read from its data components. */
    private static double attributeAmount(ItemStack stack, EquipmentSlot slot, net.minecraft.world.entity.ai.attributes.Attribute attribute) {
        double[] total = {0};
        stack.forEachModifier(slot, (holder, modifier) -> {
            if (holder.value() == attribute) total[0] += modifier.amount();
        });
        return total[0];
    }

    private EquipmentClassifier() {}
}
