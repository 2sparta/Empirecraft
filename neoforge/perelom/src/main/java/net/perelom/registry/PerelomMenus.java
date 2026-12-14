package net.perelom.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.perelom.world.inventory.GuiplayerhpMenu;

public class PerelomMenus {
   public static final DeferredRegister<MenuType<?>> REGISTRY = DeferredRegister.create(Registries.MENU, "perelom");
   public static final DeferredHolder<MenuType<?>, MenuType<GuiplayerhpMenu>> GUI_PLAYER_HP = REGISTRY.register(
      "guiplayerhp", () -> IMenuTypeExtension.create(GuiplayerhpMenu::new)
   );

   private PerelomMenus() {
   }
}
