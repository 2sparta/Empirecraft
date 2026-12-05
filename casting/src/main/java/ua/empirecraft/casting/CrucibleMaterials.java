package ua.empirecraft.casting;

import com.google.gson.*;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.registries.*;
import net.neoforged.bus.api.IEventBus;

/** Two custom molten fluids; their ids are referenced by casting recipes in data. */
public final class CrucibleMaterials {
    private CrucibleMaterials() {}
    static final DeferredRegister<FluidType> TYPES=DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES,Casting.ID);
    static final DeferredRegister<Fluid> FLUIDS=DeferredRegister.create(net.minecraft.core.registries.Registries.FLUID,Casting.ID);
    static final Map<String,DeferredHolder<Fluid,? extends Fluid>> STILL=new HashMap<>();
    static final Map<String,DeferredHolder<Fluid,? extends Fluid>> FLOWING=new HashMap<>();
    static {
        for(String name:new String[]{"andesite_melt","andesite_alloy"}){
            var type=TYPES.register(name,()->new FluidType(FluidType.Properties.create().temperature(1473).density(2500).viscosity(6000)){
                @Override public void initializeClient(java.util.function.Consumer<net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions> c){
                    c.accept(new net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions(){
                        public ResourceLocation getStillTexture(){return ResourceLocation.parse("minecraft:block/lava_still");}
                        public ResourceLocation getFlowingTexture(){return ResourceLocation.parse("minecraft:block/lava_flow");}
                        public int getTintColor(){return name.equals("andesite_melt")?0xffb4a993:0xff999b8e;}
                    });
                }
            });
            var source=FLUIDS.register(name,()->new BaseFlowingFluid.Source(properties(name,type)));
            STILL.put(name,source);
            FLOWING.put(name,FLUIDS.register("flowing_"+name,()->new BaseFlowingFluid.Flowing(properties(name,type))));
        }
    }
    private static BaseFlowingFluid.Properties properties(String name,DeferredHolder<FluidType,? extends FluidType> type){
        return new BaseFlowingFluid.Properties(type::get,()->STILL.get(name).get(),()->FLOWING.get(name).get());
    }
    public static void register(IEventBus bus){TYPES.register(bus);FLUIDS.register(bus);}
    public static String sulfur(String id){return switch(id){case "sulfur_gunpowder:sulfur"->"tfc:powder/sulfur";case "sulfur_gunpowder:rawsulfur"->"tfc:ore/sulfur";case "sulfur_gunpowder:sulfurore"->"tfc:ore/sulfur/andesite";default->id;};}
    public static JsonElement canonical(JsonElement e){if(e.isJsonPrimitive()&&e.getAsJsonPrimitive().isString())return new JsonPrimitive(sulfur(e.getAsString()));if(e.isJsonArray()){var a=new JsonArray();for(var v:e.getAsJsonArray())a.add(canonical(v));return a;}if(e.isJsonObject()){var o=new JsonObject();for(var v:e.getAsJsonObject().entrySet())o.add(v.getKey(),canonical(v.getValue()));return o;}return e.deepCopy();}
    public static boolean furnaceBypass(JsonObject r){
        String type=r.has("type")?r.get("type").getAsString():"";if(!type.contains("smelting")&&!type.contains("blasting"))return false;
        var output=r.get("result");if(output==null)return false;
        String id=output.isJsonPrimitive()?output.getAsString():output.isJsonObject()&&output.getAsJsonObject().has("id")?output.getAsJsonObject().get("id").getAsString():output.isJsonObject()&&output.getAsJsonObject().has("item")?output.getAsJsonObject().get("item").getAsString():"";
        if(!id.contains("ingot")&&!id.contains("nugget"))return false;
        var input=r.get("ingredient");return input==null||!sameInput(input,id);
    }
    private static boolean sameInput(JsonElement input,String id){
        if(input.isJsonArray()){if(input.getAsJsonArray().isEmpty())return false;for(var v:input.getAsJsonArray())if(!sameInput(v,id))return false;return true;}
        if(!input.isJsonObject())return false;var o=input.getAsJsonObject();
        if(o.has("item"))return o.get("item").getAsString().equals(id);
        String material=id.substring(id.indexOf(':')+1).replace("_ingot","").replace("_nugget","");
        if(material.contains("/"))material=material.substring(material.lastIndexOf('/')+1);
        return o.has("tag")&&o.get("tag").getAsString().equals("c:"+(id.contains("nugget")?"nuggets/":"ingots/")+material);
    }
}
