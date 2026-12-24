package ua.empirecraft.armory;
import net.minecraft.core.registries.BuiltInRegistries;

import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;

/** Read-only JEI descriptions of the existing server workshop, never executable crafting recipes. */
public record GunsmithManual(int selection,boolean researched,ItemStack output,List<ItemStack> materials,List<Ingredient> tools,int operations) {
    public ItemStack blueprint(){return stack("empirecraft_forging:"+(selection==6?"wheellock_blueprint":"flintlock_blueprint"),1);}
    private static Object definition(String name)throws ReflectiveOperationException{var field=Class.forName("ua.empirecraft.forging.Gunsmith").getDeclaredField(name);field.setAccessible(true);return field.get(null);}
    private static ItemStack stack(String id,int count){var item=BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));if(item==null||item==Items.AIR)return ItemStack.EMPTY;return new ItemStack(item,count);}
    private static boolean present(String id){return !stack(id,1).isEmpty();}
    private static boolean presentAll(String[] ids){for(var id:ids)if(!present(id))return false;return true;}
    public static List<GunsmithManual> all(){
        try{
            // These are the actual paid costs and tool sequence; copying recipes here would drift.
            var outputs=(String[])definition("OUTPUT");var costs=(String[][])definition("COSTS");var easy=(String[])definition("EASY");var tags=(String[])definition("TOOLS");
            var result=new ArrayList<GunsmithManual>();
            for(int i=0;i<outputs.length;i++){if(!present(outputs[i])||!presentAll(costs[i]))continue;result.add(view(i,false,outputs[i],costs[i],tags));if(i==3||i==6){var shortcut=i==6?(String[])definition("EASY_WHEEL"):easy;if(presentAll(shortcut))result.add(view(i,true,outputs[i],shortcut,tags));}}
            return List.copyOf(result);
        }catch(ReflectiveOperationException e){throw new IllegalStateException("Gunsmith workshop definitions changed; update its JEI adapter",e);}
    }
    private static int operations(int selection,boolean learned){try{return (int)Class.forName("ua.empirecraft.forging.GunsmithRules").getMethod("steps",int.class,boolean.class).invoke(null,selection,learned);}catch(ReflectiveOperationException absent){return learned?3:1;}}
    private static GunsmithManual view(int selection,boolean learned,String output,String[] costs,String[] tags){
        var counts=new LinkedHashMap<String,Integer>();for(var id:costs)counts.merge(id,1,Integer::sum);
        // Starting replaces one held paper. Research's paid papers already include that sheet.
        counts.putIfAbsent("minecraft:paper",1);
        var materials=new ArrayList<ItemStack>();counts.forEach((id,count)->materials.add(stack(id,count)));
        var tools=Arrays.stream(tags).map(id->Ingredient.of(TagKey.create(Registries.ITEM,ResourceLocation.parse(id)))).toList();
        return new GunsmithManual(selection,learned,stack(output,1),List.copyOf(materials),tools,operations(selection,learned));
    }
}
