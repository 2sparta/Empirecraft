package ua.empirecraft.armory;
import net.minecraft.core.registries.BuiltInRegistries;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
/** Keep the native crafting grid and JEI category while carrying the complete armor state. */
public final class RestyleRecipes {
    private RestyleRecipes(){}
    public static boolean wrapped(Recipe<?> recipe){return recipe instanceof Shaped||recipe instanceof Shapeless;}
    public static Recipe<?> wrap(Recipe<?> recipe){return recipe instanceof ShapedRecipe r?new Shaped(r):recipe instanceof ShapelessRecipe r?new Shapeless(r):recipe;}
    public static boolean yelek(Item item){var key=BuiltInRegistries.ITEM.getKey(item);return key!=null&&key.getNamespace().equals("hamzabus_ottoman_mod")&&(key.getPath().equals("yelek_chestplate")||key.getPath().endsWith("_ottoman_yelek_chestplate"));}
    static ItemStack preserve(CraftingInput grid,ItemStack result){
        for(int i=0;i<grid.size();i++){var source=grid.getItem(i);if(source.getItem() instanceof ArmorItem){double wear=source.isDamageableItem()?(double)source.getDamageValue()/Math.max(1,source.getMaxDamage()):0;var data=Parts.data(source);if(!data.isEmpty())Parts.data(result,data);if(result.isDamageableItem())result.setDamageValue((int)Math.floor(wear*result.getMaxDamage()));break;}}return result;
    }
    public static final class Shaped extends ShapedRecipe {
        public Shaped(ShapedRecipe r){super(r.getGroup(),r.category(),r.pattern,r.getResultItem(HolderLookup.Provider.create(java.util.stream.Stream.empty())),r.showNotification());}
        @Override public ItemStack assemble(CraftingInput grid,HolderLookup.Provider registries){return preserve(grid,super.assemble(grid,registries));}
        @Override public RecipeSerializer<?> getSerializer(){return Armory.RESTYLE_SHAPED.get();}
    }
    public static final class Shapeless extends ShapelessRecipe {
        public Shapeless(ShapelessRecipe r){super(r.getGroup(),r.category(),r.getResultItem(HolderLookup.Provider.create(java.util.stream.Stream.empty())),NonNullList.copyOf(r.getIngredients()));}
        @Override public ItemStack assemble(CraftingInput grid,HolderLookup.Provider registries){return preserve(grid,super.assemble(grid,registries));}
        @Override public RecipeSerializer<?> getSerializer(){return Armory.RESTYLE_SHAPELESS.get();}
    }
    public static final class ShapedSerializer implements RecipeSerializer<Shaped>{
        // Only generated from live shaped recipes, never read from disk.
        public MapCodec<Shaped> codec(){return ShapedRecipe.Serializer.CODEC.xmap(Shaped::new,r->r);}
        public StreamCodec<RegistryFriendlyByteBuf,Shaped> streamCodec(){return ShapedRecipe.Serializer.STREAM_CODEC.map(Shaped::new,r->r);}
    }
    public static final class ShapelessSerializer implements RecipeSerializer<Shapeless>{
        public MapCodec<Shapeless> codec(){return new ShapelessRecipe.Serializer().codec().xmap(Shapeless::new,r->r);}
        public StreamCodec<RegistryFriendlyByteBuf,Shapeless> streamCodec(){return ShapelessRecipe.Serializer.STREAM_CODEC.map(Shapeless::new,r->r);}
    }
}
