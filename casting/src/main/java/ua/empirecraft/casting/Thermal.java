package ua.empirecraft.casting;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.dries007.tfc.common.component.heat.HeatCapability;

/**
 * Heat itself is TFC's item component; this class only normalises legacy payloads and
 * mirrors the burn feedback for hot carried items.
 */
public final class Thermal {
    private Thermal() {}
    private static final JsonObject DATA=load();
    private static final TagKey<Item> TONGS=TagKey.create(Registries.ITEM,ResourceLocation.parse("immersive_smithing:tongs"));
    public static final float BURN_TEMPERATURE=80;
    private static JsonObject load(){try(var in=Thermal.class.getResourceAsStream("/thermal.json")){return JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in),StandardCharsets.UTF_8)).getAsJsonObject();}catch(IOException e){throw new ExceptionInInitializerError(e);}}
    public static String id(ItemStack s){return Objects.toString(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()),"");}
    public static boolean legacy(String id){return DATA.getAsJsonObject("legacy").has(id);}
    public static JsonObject material(String id){
        if(id==null||!id.contains(":"))return null;
        if(id.equals("empirecraft_tfc:barrel_blank")||id.equals("tfc_muskets:musket_barrel")||id.equals("tfc_muskets:blunderbuss_barrel"))return DATA.getAsJsonObject("metals").getAsJsonObject("steel");
        if(id.equals("empirecraft_tfc:gun_lock")||id.startsWith(Casting.ID+":arquebus_")||id.equals(Casting.ID+":matchlock"))return DATA.getAsJsonObject("metals").getAsJsonObject("wrought_iron");
        String namespace=id.substring(0,id.indexOf(':'));
        if(!Set.of("minecraft","neoforge","c","tfc","create","createbigcannons","magistuarmory","magistuarmoryaddon","antiquelegacy","darkagesarmory","slavicarmory","epic_knights__japanese_armory",Casting.ID,"empirecraft_tfc","tfc_muskets").contains(namespace))return null;
        String path=id.substring(id.indexOf(':')+1);
        var names=new ArrayList<>(DATA.getAsJsonObject("metals").keySet());names.add("iron");
        names.sort(Comparator.comparingInt(String::length).reversed());
        for(String m:names)if(path.startsWith(m+"_")||path.startsWith(m+"/")||path.endsWith("/"+m))
            return DATA.getAsJsonObject("metals").getAsJsonObject(m.equals("iron")?"wrought_iron":m);
        return null;
    }
    private static CustomData data(ItemStack s){return s.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY);}
    private static void edit(ItemStack s,java.util.function.Consumer<net.minecraft.nbt.CompoundTag> change){CustomData.update(DataComponents.CUSTOM_DATA,s,change);}
    public static ItemStack normalize(ItemStack s){
        if(s.isEmpty())return s;
        String old=id(s);
        if(old.equals("create:dough")||old.equals("farmersdelight:wheat_dough")||old.equals("create:wheat_flour")){
            Item target=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                ResourceLocation.parse(old.endsWith("flour")?"tfc:food/wheat_flour":"tfc:food/wheat_dough"));
            return new ItemStack(target,s.getCount());
        }
        boolean marked=data(s).copyTag().getBoolean("Heated");
        boolean migrate=legacy(old);
        if(!migrate&&!marked){if(data(s).copyTag().contains("HeatedSince"))edit(s,tag->tag.remove("HeatedSince"));return s;}
        float previous=HeatCapability.getTemperature(s);
        if(migrate){
            var nbt=data(s).copyTag();nbt.putString("id",DATA.getAsJsonObject("legacy").get(old).getAsString());
            s=legacyCopy(s,nbt);
        }
        edit(s,tag->{tag.remove("Heated");tag.remove("HeatedSince");});
        if(migrate||marked){
            var heat=HeatCapability.get(s);
            if(heat!=null)heat.setTemperature(Math.max(previous,Math.max(BURN_TEMPERATURE,heat.getWorkingTemperature()*1.1f)));
        }
        return s;
    }
    private static ItemStack legacyCopy(ItemStack original,net.minecraft.nbt.CompoundTag tag){
        Item item=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse(tag.getString("id")));
        ItemStack next=new ItemStack(item,original.getCount());
        tag.remove("id");
        if(!tag.isEmpty())next.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
        return next;
    }
    public static void heatFurnaceOutput(ItemStack s){var heat=HeatCapability.get(s);if(heat==null)return;float temperature=1100;var m=material(id(s));if(m!=null)temperature=Math.min(temperature,m.get("melting").getAsFloat()-1);if(heat.getTemperature()<temperature)heat.setTemperature(temperature);}
    public static boolean quench(ItemStack s){if(HeatCapability.getTemperature(s)<=0)return false;HeatCapability.setTemperature(s,0);return true;}
    public static void player(PlayerTickEvent.Post e){
        var p=e.getEntity();if(p.level().isClientSide)return;
        var inv=p.getInventory();
        for(int i=0;i<inv.getContainerSize();i++){var s=inv.getItem(i);var n=normalize(s);if(n!=s)inv.setItem(i,n);}
        var carried=p.containerMenu.getCarried();var n=normalize(carried);if(n!=carried)p.containerMenu.setCarried(n);
        if(p.tickCount%20!=0||p.isCreative()||p.isSpectator()||p.hasEffect(MobEffects.FIRE_RESISTANCE))return;
        boolean hot=HeatCapability.getTemperature(p.containerMenu.getCarried())>=BURN_TEMPERATURE;
        for(int i=0;!hot&&i<inv.getContainerSize();i++)hot=HeatCapability.getTemperature(inv.getItem(i))>=BURN_TEMPERATURE;
        if(!hot)return;
        var main=p.getMainHandItem();var off=p.getOffhandItem();var tongs=usable(main)?main:usable(off)?off:ItemStack.EMPTY;
        if(tongs.isEmpty())p.hurt(p.damageSources().hotFloor(),1);
        else if(p.tickCount%40==0)tongs.hurtAndBreak(1,p,net.minecraft.world.entity.EquipmentSlot.MAINHAND);
    }
    private static boolean usable(ItemStack s){return s.is(TONGS)&&(!s.isDamageableItem()||s.getDamageValue()<s.getMaxDamage());}
    public static JsonElement canonical(JsonElement value){
        if(value.isJsonPrimitive()&&value.getAsJsonPrimitive().isString()){var v=value.getAsString();return new JsonPrimitive(legacy(v)?DATA.getAsJsonObject("legacy").get(v).getAsString():v);}
        if(value.isJsonArray()){var a=new JsonArray();for(var v:value.getAsJsonArray())a.add(canonical(v));return a;}
        if(value.isJsonObject()){var o=new JsonObject();for(var en:value.getAsJsonObject().entrySet())o.add(en.getKey(),canonical(en.getValue()));return o;}
        return value.deepCopy();
    }
}
