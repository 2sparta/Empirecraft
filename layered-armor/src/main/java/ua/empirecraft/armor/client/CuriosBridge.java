package ua.empirecraft.armor.client;

import java.lang.reflect.Method;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import ua.empirecraft.armor.Wardrobe;

/** Opens the Curios wardrobe from the single armor button, without a hard dependency on Curios. */
public final class CuriosBridge {
    private static final String SCREEN="top.theillusivec4.curios.client.gui.CuriosScreen";
    private static Method send;
    private static Object network;
    private CuriosBridge() {}
    public static boolean screen(Screen screen){return screen!=null&&screen.getClass().getName().startsWith(SCREEN);}
    public static void open(AbstractContainerMenu menu) {
        if(!Wardrobe.present())return;
        try {
            if(send==null) {
                network=Class.forName("top.theillusivec4.curios.common.network.NetworkHandler").getField("INSTANCE").get(null);
                send=network.getClass().getMethod("sendToServer",Object.class);
            }
            var packet=Class.forName("top.theillusivec4.curios.common.network.client.CPacketOpenCurios")
                .getConstructor(ItemStack.class).newInstance(menu.getCarried());
            send.invoke(network,packet);
        }catch(ReflectiveOperationException ignored){}
    }
}
