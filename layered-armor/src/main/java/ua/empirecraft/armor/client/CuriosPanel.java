package ua.empirecraft.armor.client;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import top.theillusivec4.curios.api.CuriosApi;

/** Icons and labels for the curio cells of the side panel; the cells themselves are menu slots. */
public final class CuriosPanel {
    public static final int COLUMNS=4;
    private static final Map<String,ResourceLocation> ICONS=new HashMap<>();
    private CuriosPanel() {}
    public static int rows(int count){return (count+COLUMNS-1)/COLUMNS;}
    /** Panel height with the curio section attached; Math lives here so the mixin body stays metadata-clean. */
    public static int panelBottom(int rows){return 10+3*18+6+rows*18+2;}
    public static Component label(String id){return Component.translatable("curios.identifier.".concat(id));}
    /** Empty slot as Curios draws it, using the icon registered for the slot type. */
    public static void drawIcon(GuiGraphics gui,int x,int y,String id) {
        ResourceLocation tex=ICONS.get(id);
        if(tex==null) {
            ResourceLocation icon=CuriosApi.getSlotIcon(id);
            if(icon==null)return;
            tex=new ResourceLocation(icon.getNamespace(),"textures/".concat(icon.getPath()).concat(".png"));
            ICONS.put(id,tex);
        }
        gui.blit(tex,x,y,0,0,16,16,16,16);
    }
}
