package ua.empirecraft.armor.client;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import ua.empirecraft.armor.LayerInventory;
import ua.empirecraft.armor.LayerInventoryAccess;

/** Keeps the Curios tab out of the way while the armor layer panel is unfolded. */
public final class CuriosTab {
    private static final String BUTTON="top.theillusivec4.curios.client.gui.CuriosButton";
    private CuriosTab() {}
    public static void align(Screen screen) {
        if(!(screen instanceof InventoryScreen inventory))return;
        if(!(inventory.getMenu() instanceof LayerInventoryAccess access))return;
        LayerInventory layers=access.empirecraft$layers();
        boolean hidden=layers!=null&&layers.expanded();
        for(Renderable renderable:inventory.renderables) {
            if(!BUTTON.equals(renderable.getClass().getName()))continue;
            if(renderable instanceof AbstractWidget widget)widget.visible=!hidden;
        }
    }
}
