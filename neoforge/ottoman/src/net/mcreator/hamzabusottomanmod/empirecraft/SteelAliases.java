package net.mcreator.hamzabusottomanmod.empirecraft;

import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Routes the mod's steel items onto TFC/armory metal and its blocking shield onto the real shield. */
public final class SteelAliases {
    private SteelAliases() {}

    public static DeferredItem<Item> register(DeferredRegister<Item> register, String name, Supplier<? extends Item> factory) {
        if (name.equals("steel_ingot") || name.equals("steel_nugget")) {
            return DeferredItem.createItem(ResourceLocation.parse(
                name.equals("steel_ingot") ? "tfc:metal/ingot/steel" : "empirecraft_armory:steel_nugget"));
        }
        if (name.equals("ottoman_shield_blocking")) {
            return DeferredItem.createItem(ResourceLocation.parse("hamzabus_ottoman_mod:ottoman_shield"));
        }
        @SuppressWarnings("unchecked")
        DeferredItem<Item> own = (DeferredItem<Item>) (Object) register.register(name, factory);
        return own;
    }
}
