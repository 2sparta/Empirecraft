package ua.empirecraft.armor.client;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ua.empirecraft.armor.*;
/** Side-panel toggle of the armor layers inside the normal inventory screen. */
@Mod.EventBusSubscriber(modid=LayeredArmor.ID,value=Dist.CLIENT)
public final class LayerClient {
    private LayerClient() {}
    @SubscribeEvent public static void inventory(ScreenEvent.Init.Post event) {
        if(!(event.getScreen() instanceof InventoryScreen screen))return;
        if(!(screen.getMenu() instanceof LayerInventoryAccess access))return;
        LayerInventory state=access.empirecraft$layers();
        if(state==null)return;
        boolean open=state.expanded();
        event.addListener(Button.builder(Component.literal(open?"»":"«"),button->toggle(screen,state))
            .bounds(screen.getGuiLeft()+screen.getXSize()-15,screen.getGuiTop()+5,13,13)
            .tooltip(Tooltip.create(ArmorLabels.button())).build());
    }
    private static void toggle(InventoryScreen screen,LayerInventory state) {
        boolean next=!state.expanded();
        state.expanded(next);
        LayeredArmor.NETWORK.sendToServer(new LayeredArmor.Toggle(next));
        resize(screen);
    }
    /** Applies the authoritative server state; a rejected toggle snaps the panel back. */
    public static void receive(boolean expanded) {
        Minecraft minecraft=Minecraft.getInstance();
        if(!(minecraft.screen instanceof InventoryScreen screen)||!(screen.getMenu() instanceof LayerInventoryAccess access))return;
        LayerInventory state=access.empirecraft$layers();
        if(state==null||state.expanded()==expanded)return;
        state.expanded(expanded);
        resize(screen);
    }
    private static void resize(InventoryScreen screen) {
        Minecraft minecraft=Minecraft.getInstance();
        screen.resize(minecraft,minecraft.getWindow().getGuiScaledWidth(),minecraft.getWindow().getGuiScaledHeight());
    }
}
