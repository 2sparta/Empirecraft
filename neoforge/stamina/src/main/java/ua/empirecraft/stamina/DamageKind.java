package ua.empirecraft.stamina;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;

/**
 * What a weapon does to a body: cuts, pierces or blunts. The class name of the item
 * decides first (TFC, Immersive and the Chinese set all name their weapons plainly),
 * then the vanilla tags, so a new weapon from any mod still lands in a category.
 */
public enum DamageKind {
    CUTTING("cutting"),
    PIERCING("piercing"),
    BLUNT("blunt");

    public final String key;

    DamageKind(String key) { this.key = key; }

    private static final String[] PIERCING_WORDS = {
            "spear", "lance", "pike", "halberd", "trident", "knife", "dagger", "dirk", "stiletto", "rapier",
            "arrow", "bolt", "javelin", "pilum", "bayonet", "estoc", "nail", "awl", "pick"};
    private static final String[] BLUNT_WORDS = {
            "mace", "hammer", "maul", "club", "cudgel", "staff", "baton", "warhammer", "mallet", "flail",
            "morningstar", "scepter", "rod", "stick", "bat", "broom"};
    private static final String[] CUTTING_WORDS = {
            "sword", "saber", "sabre", "katana", "scimitar", "falchion", "scythe", "glaive", "axe", "hatchet",
            "cleaver", "knife_blade", "machete", "cutlass", "shashka", "khopesh", "dao", "jian"};

    /** The kind of harm a stack does, or null when it is not a weapon at all. */
    public static DamageKind of(ItemStack stack) {
        if (stack.isEmpty()) return null;
        if (attackDamage(stack) <= 0.0) return null;
        if (stack.is(ItemTags.SWORDS)) return CUTTING;
        if (stack.is(ItemTags.AXES)) return CUTTING;
        if (stack.getItem() instanceof net.minecraft.world.item.MaceItem) return BLUNT;
        if (stack.is(ItemTags.PICKAXES)) return PIERCING;
        if (stack.getItem() instanceof TridentItem) return PIERCING;
        String name = path(stack);
        for (String word : PIERCING_WORDS) if (name.contains(word)) return PIERCING;
        for (String word : BLUNT_WORDS) if (name.contains(word)) return BLUNT;
        for (String word : CUTTING_WORDS) if (name.contains(word)) return CUTTING;
        return BLUNT;
    }

    private static String path(ItemStack stack) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id == null ? "" : id.getPath().toLowerCase(java.util.Locale.ROOT);
    }

    public static double attackDamage(ItemStack stack) {
        double[] damage = {0.0};
        stack.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            if (attribute.is(Attributes.ATTACK_DAMAGE)) damage[0] += modifier.amount();
        });
        return damage[0];
    }
}
