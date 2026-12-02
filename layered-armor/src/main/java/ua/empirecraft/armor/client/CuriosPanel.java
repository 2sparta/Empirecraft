package ua.empirecraft.armor.client;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import ua.empirecraft.armor.Wardrobe;

/** Curio slots this pack actually fills, laid out like the Curios panel. */
public final class CuriosPanel {
    public static final int COLUMNS=4;
    /** Order follows the normal Curios menu; clothes come after their jewellery equivalents. */
    private static final String[] LAYOUT={"head","necklace","back","cape","body","upperwear","pants","legwear",
        "bracelet","hands","gloves","ring","belt","charm","armor_cosmetics"};
    private static final Map<String,ResourceLocation> ICONS=new HashMap<>();
    private static Entry[] cached=new Entry[0];
    private static long stamp=-1;
    /** One panel cell: the curio type and the stack worn there. */
    public static final class Entry {
        public final String id;
        public final ItemStack stack;
        Entry(String id,ItemStack stack){this.id=id;this.stack=stack;}
    }
    private CuriosPanel() {}
    /** Rebuilt once per player tick: the panel asks for it several times per frame. */
    public static Entry[] of(Player player) {
        if(player==null)return cached=new Entry[0];
        long now=player.tickCount;
        if(now==stamp)return cached;
        stamp=now;
        return cached=read(player);
    }
    public static void invalidate(){stamp=-1;}
    /** Array, not List: the offline mixin harness reads helper signatures and cannot resolve JDK metadata. */
    private static Entry[] read(Player player) {
        List<Entry> out=new ArrayList<>();
        if(!Wardrobe.present())return new Entry[0];
        ICuriosItemHandler handler=CuriosApi.getCuriosInventory(player).resolve().orElse(null);
        if(handler==null)return new Entry[0];
        for(String id:LAYOUT) {
            ICurioStacksHandler stacks=handler.getStacksHandler(id).orElse(null);
            if(stacks==null||stacks.getSlots()<=0)continue;
            for(int i=0;i<stacks.getSlots();i++)out.add(new Entry(id,stacks.getStacks().getStackInSlot(i)));
        }
        return out.toArray(new Entry[0]);
    }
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
