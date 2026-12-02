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

/** The curio slots this pack actually uses, laid out like the normal Curios panel: two columns. */
public final class CuriosPanel {
    public static final int COLUMNS=2;
    private static final String[] LAYOUT={"head","necklace","back","body","bracelet","hands","ring","belt","charm"};
    private static final Map<String,ResourceLocation> EMPTY=new HashMap<>();
    /** One panel cell: the curio type and the stack worn there. */
    public static final class Entry {
        public final String id;
        public final ItemStack stack;
        Entry(String id,ItemStack stack){this.id=id;this.stack=stack;}
    }
    private CuriosPanel() {}
    /** Array, not List: the offline mixin harness reads helper signatures and cannot resolve JDK metadata. */
    public static Entry[] of(Player player) {
        List<Entry> out=new ArrayList<>();
        if(player==null||!Wardrobe.present())return new Entry[0];
        ICuriosItemHandler handler=CuriosApi.getCuriosInventory(player).resolve().orElse(null);
        if(handler==null)return new Entry[0];
        for(String id:LAYOUT) {
            ICurioStacksHandler stacks=handler.getStacksHandler(id).orElse(null);
            if(stacks==null||stacks.getSlots()<=0)continue;
            for(int i=0;i<stacks.getSlots();i++)out.add(new Entry(id,stacks.getStacks().getStackInSlot(i)));
        }
        return out.toArray(new Entry[0]);
    }
    public static int rows(int count){return (count+1)/2;}
    /** Panel height with the curio section attached; Math lives here so the mixin body stays metadata-clean. */
    public static int panelBottom(int rows){return Math.max(68,10+3*18+6+rows*18+2);}
    /** Left inset that centres the two-column block under the four-column layer grid. */
    public static int inset(){return 18;}
    public static Component label(String id){return Component.translatable("curios.identifier.".concat(id));}
    /** Empty slot as Curios draws it: its own 16x16 glyph texture. */
    public static void drawIcon(GuiGraphics gui,int x,int y,String id) {
        ResourceLocation tex=EMPTY.get(id);
        if(tex==null) {
            tex=new ResourceLocation("curios","textures/slot/empty_".concat(id).concat("_slot.png"));
            EMPTY.put(id,tex);
        }
        gui.blit(tex,x,y,0,0,16,16,16,16);
    }
}
