package ua.empirecraft.armor;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

/**
 * Mittens sit over the gloves, so they keep their own cell and never take the glove one.
 * Weavers Paradise tags the same items for both slots, and a tag cannot take an entry back
 * out, so the glove cell refuses them in code.
 */
public final class MittenCurios implements ICurioItem {
    private static final String[] MITTENS = {
        "weaversparadise:hand_warmers_cotton",
        "weaversparadise:hand_warmers_silk",
        "weaversparadise:hand_warmers_wool"
    };

    @Override
    public boolean canEquip(SlotContext context, ItemStack stack) {
        return !"gloves".equals(context.identifier());
    }

    /** Called after the item registry is filled, so every id resolves. */
    public static void register() {
        for (String id : MITTENS) {
            Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
            if (item != null) CuriosApi.registerCurio(item, new MittenCurios());
        }
    }

    private MittenCurios() {}
}
