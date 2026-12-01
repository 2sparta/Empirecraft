package ua.empirecraft.armor;

import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;

/** Wardrobe rules: the worn outfit and the layered armor share one body slot. */
public final class Wardrobe {
    private static final Map<Integer,List<String>> OUTFITS=Map.of(
        0,List.of("head"),
        1,List.of("upperwear"),
        2,List.of("pants","legwear"));
    private static Method curiosInventory,handlerStacks,stacks,stackInSlot,slotCount,identifier;
    private static boolean ready;
    private Wardrobe() {}
    public static Component conflict(){return Component.translatableWithFallback("empirecraft.armor.conflict","Take off the clothing on this body part before putting on armor there.");}
    public static boolean present(){return ModList.get().isLoaded("curios");}
    private static void bind() {
        if(ready)return;ready=true;
        try {
            var api=Class.forName("top.theillusivec4.curios.api.CuriosApi");
            curiosInventory=api.getMethod("getCuriosInventory",net.minecraft.world.entity.LivingEntity.class);
            var handler=Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler");
            handlerStacks=handler.getMethod("getStacksHandler",String.class);
            var stacksHandler=Class.forName("top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler");
            stacks=stacksHandler.getMethod("getStacks");
            slotCount=stacksHandler.getMethod("getSlots");
            var dynamic=Class.forName("top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler");
            stackInSlot=dynamic.getMethod("getStackInSlot",int.class);
        }catch(ReflectiveOperationException ignored){}
    }
    private static Object resolve(Object optional) {
        try{return optional.getClass().getMethod("resolve").invoke(optional);}catch(ReflectiveOperationException e){return Optional.empty();}
    }
    /** True when the player wears a clothing piece in the body slot that the armor layer would use. */
    public static boolean outfitWorn(Player player,int body) {
        List<String> slots=OUTFITS.get(body);
        if(slots==null||player==null)return false;
        if(!present())return false;
        bind();
        if(curiosInventory==null)return false;
        try {
            var inventory=resolve(curiosInventory.invoke(null,player));
            if(inventory instanceof Optional<?> found&&found.isPresent()) {
                for(String slot:slots) {
                    var handler=resolve(handlerStacks.invoke(found.get(),slot));
                    if(handler instanceof Optional<?> entry&&entry.isPresent()) {
                        var stacksHandle=stacks.invoke(entry.get());
                        int count=(int)slotCount.invoke(entry.get());
                        for(int i=0;i<count;i++)if(!((ItemStack)stackInSlot.invoke(stacksHandle,i)).isEmpty())return true;
                    }
                }
            }
        }catch(ReflectiveOperationException ignored){}
        return false;
    }
    /** Cancel a curio click that would put clothing on top of a worn armor piece. */
    public static boolean blockOutfit(AbstractContainerMenu menu,int index,ClickType type,Player player) {
        if(index<0||index>=menu.slots.size()||player==null)return false;
        Slot slot=menu.getSlot(index);
        String name=slot.getClass().getName();
        if(!name.startsWith("top.theillusivec4.curios.common.inventory.CurioSlot"))return false;
        if(type!=ClickType.PICKUP&&type!=ClickType.SWAP)return false;
        ItemStack incoming=menu.getCarried();
        if(incoming.isEmpty())return false;
        try {
            if(identifier==null)identifier=slot.getClass().getMethod("getIdentifier");
            String id=(String)identifier.invoke(slot);
            for(var entry:OUTFITS.entrySet()) {
                if(!entry.getValue().contains(id))continue;
                ItemStack armor=player.getItemBySlot(LayerData.SLOTS.get(entry.getKey()));
                if(!armor.isEmpty()&&LayerData.layered(armor))return true;
            }
        }catch(ReflectiveOperationException ignored){}
        return false;
    }
    private static final Map<String,net.minecraft.world.entity.EquipmentSlot> BODY_OF=new HashMap<>();
    private static final Set<String> LOW_LAYER=new HashSet<>(List.of("ring","bracelet","charm","necklace","amulet"));
    static {
        for(String id:List.of("head","headwear","hat"))BODY_OF.put(id,net.minecraft.world.entity.EquipmentSlot.HEAD);
        for(String id:List.of("upperwear","chest"))BODY_OF.put(id,net.minecraft.world.entity.EquipmentSlot.CHEST);
        for(String id:List.of("pants","legwear","legs"))BODY_OF.put(id,net.minecraft.world.entity.EquipmentSlot.LEGS);
        for(String id:List.of("feet","shoes","boots"))BODY_OF.put(id,net.minecraft.world.entity.EquipmentSlot.FEET);
    }
    /** True when the curio in this slot is covered by a higher layer and must not be drawn. */
    public static boolean covered(Player player,String id) {
        if(player==null||id==null)return false;
        String key=id.toLowerCase(Locale.ROOT);
        var body=BODY_OF.get(key);
        if(body!=null&&!player.getItemBySlot(body).isEmpty())return true;
        if(!LOW_LAYER.contains(key))return false;
        return worn(player,"hands")||!player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND).isEmpty();
    }
    private static boolean worn(Player player,String... slots) {
        if(!present())return false;
        bind();
        if(curiosInventory==null)return false;
        try {
            var inventory=resolve(curiosInventory.invoke(null,player));
            if(inventory instanceof Optional<?> found&&found.isPresent()) {
                for(String slot:slots) {
                    var handler=resolve(handlerStacks.invoke(found.get(),slot));
                    if(handler instanceof Optional<?> entry&&entry.isPresent()) {
                        var stacksHandle=stacks.invoke(entry.get());
                        int count=(int)slotCount.invoke(entry.get());
                        for(int i=0;i<count;i++)if(!((ItemStack)stackInSlot.invoke(stacksHandle,i)).isEmpty())return true;
                    }
                }
            }
        }catch(ReflectiveOperationException ignored){}
        return false;
    }
}
