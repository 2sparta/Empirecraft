package com.otectus.immersivejewelry.registry;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.equipment.builtin.JewelrySlotsMenu;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(BuiltInRegistries.MENU, ImmersiveJewelry.MOD_ID);

    /** The built-in jewelry slots, used only when Curios is not the equipment system. */
    public static final DeferredHolder<MenuType<?>, MenuType<JewelrySlotsMenu>> JEWELRY_SLOTS = MENUS.register("jewelry_slots",
            () -> IMenuTypeExtension.create((id, inventory, buf) -> new JewelrySlotsMenu(id, inventory)));

    private ModMenus() {}
}
