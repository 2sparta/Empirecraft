package com.otectus.immersivesmithing.quality;

import com.otectus.immersivesmithing.util.Parse;
import com.otectus.immersivesmithing.util.StackData;
import net.neoforged.fml.common.EventBusSubscriber;
import com.google.common.collect.Multimap;
import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.api.IShieldSmithingHandler;
import com.otectus.immersivesmithing.api.ISmithingEfficacyHandler;
import com.otectus.immersivesmithing.api.ImmersiveSmithingAPI;
import com.otectus.immersivesmithing.config.ServerConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;

import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Applies quality to arbitrary items without replacing their definitions: attribute differences are added
 * next to the item's own modifiers, mining speed is multiplied from the computed baseline, and durability is
 * converted per damage event (see {@link #adjustDamage}).
 */
@EventBusSubscriber(modid = ImmersiveSmithing.MOD_ID)
public final class QualityHooks {
    private static final Map<EquipmentSlot, net.minecraft.resources.ResourceLocation> ATTACK_IDS = ids("attack_damage");
    private static final Map<EquipmentSlot, net.minecraft.resources.ResourceLocation> ARMOR_IDS = ids("armor");
    private static final Map<EquipmentSlot, net.minecraft.resources.ResourceLocation> TOUGHNESS_IDS = ids("armor_toughness");

    private static Map<EquipmentSlot, net.minecraft.resources.ResourceLocation> ids(String attribute) {
        Map<EquipmentSlot, net.minecraft.resources.ResourceLocation> map = new EnumMap<>(EquipmentSlot.class);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            map.put(slot, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("immersive_smithing",
                    attribute + "_" + slot.getSerializedName()));
        }
        return map;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onAttributeModifiers(ItemAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        Optional<QualityData> data = QualityData.get(stack);
        if (data.isEmpty() || ImmersiveSmithingAPI.isExcluded(stack) || com.otectus.immersivesmithing.compat.epicknights.ExternalWorkflow.owns(stack)) return;
        QualityData quality = data.get();
        double efficacy = QualityCalculator.efficacyMultiplier(quality);
        if (Math.abs(efficacy - 1.0) < 1.0E-6) return;

        try {
            for (ISmithingEfficacyHandler handler : ImmersiveSmithingAPI.efficacyHandlers()) {
                if (handler.handles(stack)) {
                    handler.modifyAttributes(event, quality, efficacy);
                    return;
                }
            }
            if (isShield(stack)) {
                for (IShieldSmithingHandler handler : ImmersiveSmithingAPI.shieldHandlers()) {
                    if (handler.handles(stack)) {
                        handler.applyShieldEfficacy(event, quality, efficacy);
                        return;
                    }
                }
                return; // shields are efficacy-neutral unless a handler says otherwise
            }

            EquipmentSlot slot = net.minecraft.world.entity.LivingEntity.getEquipmentSlotForItem(stack);
            net.minecraft.world.entity.EquipmentSlotGroup group = net.minecraft.world.entity.EquipmentSlotGroup.bySlot(slot);
            java.util.List<net.minecraft.world.item.component.ItemAttributeModifiers.Entry> original = event.getModifiers();

            double armor = additions(original, Attributes.ARMOR);
            if (armor > 0) {
                event.addModifier(Attributes.ARMOR, new AttributeModifier(ARMOR_IDS.get(slot),
                        armor * (efficacy - 1.0), AttributeModifier.Operation.ADD_VALUE), group);
                double toughness = additions(original, Attributes.ARMOR_TOUGHNESS);
                if (toughness > 0 && ServerConfig.get(ServerConfig.SCALE_ARMOR_TOUGHNESS)) {
                    event.addModifier(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(TOUGHNESS_IDS.get(slot),
                            toughness * (efficacy - 1.0), AttributeModifier.Operation.ADD_VALUE), group);
                }
            }

            if (slot == EquipmentSlot.MAINHAND) {
                double damage = additions(original, Attributes.ATTACK_DAMAGE);
                if (damage > 0) {
                    double multiplier = isMiningTool(stack) ? QualityCalculator.toolAttackMultiplier(efficacy) : efficacy;
                    // Scale the full displayed damage (the player's base 1.0 plus the item's bonus).
                    double delta = (damage + 1.0) * (multiplier - 1.0);
                    event.addModifier(Attributes.ATTACK_DAMAGE, new AttributeModifier(ATTACK_IDS.get(slot),
                            delta, AttributeModifier.Operation.ADD_VALUE), group);
                }
            }
        } catch (RuntimeException e) {
            ImmersiveSmithing.LOGGER.debug("Could not apply smithing efficacy to {}: {}", stack, e.toString());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        ItemStack stack = event.getEntity().getMainHandItem();
        Optional<QualityData> data = QualityData.get(stack);
        if (data.isEmpty() || ImmersiveSmithingAPI.isExcluded(stack) || com.otectus.immersivesmithing.compat.epicknights.ExternalWorkflow.owns(stack)) return;
        double efficacy = QualityCalculator.efficacyMultiplier(data.get());
        try {
            for (ISmithingEfficacyHandler handler : ImmersiveSmithingAPI.efficacyHandlers()) {
                if (handler.handles(stack)) {
                    event.setNewSpeed(handler.modifyBreakSpeed(stack, event.getState(), event.getNewSpeed(), efficacy));
                    return;
                }
            }
            if (stack.getDestroySpeed(event.getState()) > 1.0F) {
                event.setNewSpeed((float) (event.getNewSpeed() * efficacy));
            }
        } catch (RuntimeException e) {
            ImmersiveSmithing.LOGGER.debug("Could not apply smithing mining speed to {}: {}", stack, e.toString());
        }
    }

    /**
     * Durability conversion: rather than changing an item's maximum durability (which arbitrary modded items
     * may read directly), each incoming damage point is scaled by 1 / multiplier. The fractional remainder is
     * kept in the stack's quality compound so the conversion is deterministic. Unbreaking and Mending run
     * unchanged on top of this. Called from {@code ItemStackMixin} at the head of {@code ItemStack#hurt}.
     */
    public static int adjustDamage(ItemStack stack, int amount) {
        if (amount <= 0) return amount;
        CompoundTag tag = StackData.tag(stack);
        if (tag == null || !tag.contains(QualityData.ROOT)) return amount;
        Optional<QualityData> data = QualityData.get(stack);
        if (data.isEmpty() || ImmersiveSmithingAPI.isExcluded(stack) || com.otectus.immersivesmithing.compat.epicknights.ExternalWorkflow.owns(stack)) return amount;
        double multiplier = Math.max(0.01, QualityCalculator.durabilityMultiplier(data.get()));
        if (Math.abs(multiplier - 1.0) < 1.0E-6) return amount;
        CompoundTag root = tag.getCompound(QualityData.ROOT);
        double carry = root.getDouble(QualityData.CARRY) + amount / multiplier;
        int applied = (int) Math.floor(carry);
        root.putDouble(QualityData.CARRY, carry - applied);
        return applied;
    }

    private static double additions(java.util.List<net.minecraft.world.item.component.ItemAttributeModifiers.Entry> modifiers, net.minecraft.core.Holder<Attribute> attribute) {
        double sum = 0;
        for (net.minecraft.world.item.component.ItemAttributeModifiers.Entry entry : modifiers) {
            if (entry.attribute().value() == attribute.value()
                    && entry.modifier().operation() == AttributeModifier.Operation.ADD_VALUE) sum += entry.modifier().amount();
        }
        return sum;
    }

    public static boolean isMiningTool(ItemStack stack) {
        return stack.getItem() instanceof DiggerItem
                || stack.canPerformAction(net.neoforged.neoforge.common.ItemAbilities.PICKAXE_DIG)
                || stack.canPerformAction(net.neoforged.neoforge.common.ItemAbilities.AXE_DIG)
                || stack.canPerformAction(net.neoforged.neoforge.common.ItemAbilities.SHOVEL_DIG)
                || stack.canPerformAction(net.neoforged.neoforge.common.ItemAbilities.HOE_DIG);
    }

    /** Shields stay efficacy-neutral; a weapon that can also block is still a weapon (see EquipmentClassifier). */
    public static boolean isShield(ItemStack stack) {
        return com.otectus.immersivesmithing.minigame.EquipmentClassifier.isShield(stack);
    }

    private QualityHooks() {}
}
