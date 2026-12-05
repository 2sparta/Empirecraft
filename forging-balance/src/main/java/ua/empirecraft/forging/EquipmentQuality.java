package ua.empirecraft.forging;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;


public final class EquipmentQuality {
    private EquipmentQuality() {}
    public static boolean equipment(ItemStack stack) {
        Item item = stack.getItem();
        return item instanceof ArmorItem || item instanceof TieredItem || item instanceof ProjectileWeaponItem
            || item.getDefaultAttributeModifiers().modifiers().stream().anyMatch(entry -> entry.attribute().is(Attributes.ATTACK_DAMAGE));
    }
    public static boolean broken(ItemStack stack) {
        return stack.isDamageableItem() && stack.getDamageValue() >= stack.getMaxDamage();
    }
    public static String quality(ItemStack stack) {
        return Nbt.of(stack).getString("ForgingQuality");
    }
    /** Existing Empirecraft gear and assembled armor keep their quality modifiers. */
    public static boolean apply(ItemAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        if (!equipment(stack)) return false;
        if (broken(stack)) return true;
        boolean armor = stack.getItem() instanceof ArmorItem;
        Holder<Attribute> attribute = armor ? Attributes.ARMOR : Attributes.ATTACK_DAMAGE;
        double bonus = QualityStats.bonus(quality(stack), !armor);
        // Empty slots and offhand keep their vanilla values: only gear that already carries
        // this attribute gets the quality bonus.
        for (ItemAttributeModifiers.Entry entry : event.getModifiers())
            if (entry.attribute().is(attribute) && bonus != 0.0) {
                EquipmentSlotGroup group = entry.slot();
                ResourceLocation key = ResourceLocation.fromNamespaceAndPath("empirecraft_forging",
                    "quality." + (armor ? "armor." : "weapon.") + group.getSerializedName());
                event.addModifier(attribute, new AttributeModifier(key, bonus, AttributeModifier.Operation.ADD_VALUE), group);
                break;
            }
        return true;
    }
}
