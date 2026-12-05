package ua.empirecraft.armory;

import net.minecraft.world.item.*;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;
import java.util.*;

/**
 * Shared part metadata. 1.21 has no item NBT and no AttachCapabilitiesEvent, so the
 * forging record lives in the vanilla custom_data component and TFC heat is not
 * attached from code — TFC 1.21 drives heat from data definitions per item.
 */
public final class Parts {
    public static final String DATA="EmpirecraftArmor",TREATMENT="ArmoryTreatment";
    public static final List<String> QUALITY=List.of("poor","well","expert","perfect","master");
    private Parts(){}
    private static CompoundTag tag(ItemStack stack){
        return stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
    }
    public static CompoundTag data(ItemStack stack){return tag(stack);}
    public static void data(ItemStack stack,CompoundTag data){stack.set(DataComponents.CUSTOM_DATA,CustomData.of(data));}
    public static String workString(ItemStack stack,String key){return tag(stack).getString(key);}
    public static int workInt(ItemStack stack,String key){return tag(stack).getInt(key);}
    public static void work(ItemStack stack,String key,String value){var data=tag(stack);data.putString(key,value);data(stack,data);}
    public static void work(ItemStack stack,String key,int value){var data=tag(stack);data.putInt(key,value);data(stack,data);}
    public static int quality(ItemStack s){int i=QUALITY.indexOf(tag(s).getString("ForgingQuality"));return i<0?1:i;}
    public static boolean steel(String metal){return metal.equals("steel")||metal.equals("black_steel");}
    public static float melt(String metal){return switch(metal){case "iron"->1535;case "steel"->1540;case "black_steel"->1485;case "bronze"->950;case "copper"->1080;case "silver"->961;case "gold"->1060;default->1535;};}
    public static int treatment(ItemStack s){return tag(s).getInt(TREATMENT);}
    public static boolean ready(ItemStack s){return true;}
    public static void tooltip(ItemStack s,List<Component> lines){
        ArmorProvenance.tooltip(s,lines);
        if(s.getItem() instanceof PartItem p){
            lines.add(Component.translatable("armory.quality",Component.translatable("armory.quality."+QUALITY.get(quality(s)))).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("armory.metal_cost",Armory.FORMS.get(p.form)).withStyle(ChatFormatting.DARK_GRAY));
        }
    }
    public static ItemStack sample(Item item){
        ItemStack stack=new ItemStack(item);
        CompoundTag data=new CompoundTag();
        data.putString("ForgingQuality","expert");
        stack.set(DataComponents.CUSTOM_DATA,CustomData.of(data));
        return stack;
    }
    public static CompoundTag partRecord(ItemStack s){
        var tag=new CompoundTag();
        tag.putString("id",BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
        tag.putString("quality",QUALITY.get(quality(s)));
        return tag;
    }
}
