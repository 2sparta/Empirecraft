package ua.empirecraft.chinese;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import ua.empirecraft.armory.Profile;

/** Chinese Weapons joins the Empirecraft equipment rules without touching author assets. */
public final class ChineseRules {
    public static final String NS = "chineseweapons";
    private ChineseRules() {}

    public static boolean subject(ItemStack stack) {
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id != null && id.getNamespace().equals(NS);
    }

    public static String combat(String id) {
        if (!id.startsWith(NS + ":")) return null;
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
        if (!(item instanceof ArmorItem armor)) return null;
        return armor.getEquipmentSlot() == EquipmentSlot.HEAD ? "plate" : "mail";
    }

    public static String weapon(String id) {
        if (!id.startsWith(NS + ":")) return null;
        if (id.startsWith(NS + ":wooden_") || id.contains("guduo")) return NS + ":mace";
        if (id.contains("glaive") || id.contains("dagger_axe") || id.contains("halberd")
            || id.contains("saber") || id.contains("javelin")) return NS + ":sword";
        return null;
    }

    public static Profile profile(ItemStack stack) {
        Item item = stack.getItem();
        if (!(item instanceof ArmorItem armor) || !subject(stack)) return null;
        var key = BuiltInRegistries.ITEM.getKey(item);
        if (key == null) return null;
        String id = key.getPath();
        List<String> forms;
        String construction;
        if (armor.getEquipmentSlot() == EquipmentSlot.HEAD) {
            construction = "plate";
            forms = id.contains("face_guard") ? List.of("dome", "nape", "visor") : List.of("dome", "nape");
        } else {
            construction = "lamellar";
            forms = switch (armor.getEquipmentSlot()) {
                case CHEST -> List.of("lamellar_panel", "lamellar_panel", "lamellar_panel", "shoulders");
                case LEGS -> List.of("lamellar_panel", "lamellar_panel", "knees");
                default -> List.of("lamellar_panel", "ankles");
            };
        }
        return new Profile("iron", construction, forms);
    }
}
