package ua.empirecraft.armor.client;

import java.util.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import ua.empirecraft.armor.Wardrobe;

/** Every curio slot of the player, in a stable order, for the inventory side panel. */
public final class CuriosPanel {
    private static final String[] ORDER={"ring","bracelet","necklace","charm","hands","belt","back","head","upperwear","pants","feet"};
    /** One visible entry: curio identifier and the equipped stack. */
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
        var handler=CuriosApi.getCuriosInventory(player).resolve().orElse(null);
        if(handler==null)return new Entry[0];
        Set<String> seen=new LinkedHashSet<>(Arrays.asList(ORDER));
        for(String id:ORDER)empirecraft$collect(out,handler,id);
        for(var entry:handler.getCurios().entrySet()) {
            if(seen.contains(entry.getKey()))continue;
            empirecraft$collect(out,handler,entry.getKey());
        }
        return out.toArray(new Entry[0]);
    }
    private static void empirecraft$collect(List<Entry> out,ICuriosItemHandler handler,String id) {
        ICurioStacksHandler stacks=handler.getStacksHandler(id).orElse(null);
        if(stacks==null||stacks.getSlots()<=0)return;
        for(int i=0;i<stacks.getSlots();i++)out.add(new Entry(id,stacks.getStacks().getStackInSlot(i)));
    }
    /** Panel height with the curio section attached; also home to Math so the mixin body stays metadata-clean. */
    public static int panelBottom(int rows) {
        return Math.max(68,10+3*18+6+rows*18+2);
    }
    /** Curio slot tooltip key; string concat lives here so the mixin avoids invokedynamic metadata. */
    public static net.minecraft.network.chat.Component label(String id) {
        return net.minecraft.network.chat.Component.translatable("curios.identifier.".concat(id));
    }
}
