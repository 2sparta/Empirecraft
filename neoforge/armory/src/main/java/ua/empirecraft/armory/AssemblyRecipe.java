package ua.empirecraft.armory;
import net.minecraft.core.registries.BuiltInRegistries;

import com.mojang.serialization.MapCodec;
import com.google.gson.JsonParseException;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

public final class AssemblyRecipe implements Recipe<RecipeInput> {
    private static final Map<RecipeManager,List<AssemblyRecipe>> CATALOG=new WeakHashMap<>();
    public final ResourceLocation id;
    public final ItemStack result;
    public final Profile profile;
    public final Ingredient base;
    public final List<Ingredient> extras;
    public AssemblyRecipe(ResourceLocation id,ItemStack result,Profile profile,Ingredient base,List<Ingredient> extras){this.id=id;this.result=result.copyWithCount(1);this.profile=profile;this.base=base;this.extras=List.copyOf(extras);}
    private static boolean standardMaterial(ItemStack s){
        String path=BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
        if(path.contains("netherite")||path.contains("diamond"))return false;
        if(s.getItem() instanceof ArmorItem)return false;
        return path.contains("ingot")||path.contains("nugget")||path.contains("plate")||path.contains("sheet")||path.contains("chainmail")||path.contains("lamellar")||path.endsWith("_ring")||path.equals("leather_strip")||path.equals("leather")||path.equals("string");
    }
    public static boolean staged(ItemStack result) {
        if (!(result.getItem() instanceof ArmorItem armor) || armor.getMaterial().value() == ArmorMaterials.TURTLE.value()) return false;
        var id = BuiltInRegistries.ITEM.getKey(armor);
        if (id == null) return false;
        String path = id.getPath();
        return !path.endsWith("_decoration") && !path.endsWith("_model")
            && (armor.getDefense() != 0 || armor.getToughness() != 0 || result.getMaxDamage() != 0);
    }
    public static Recipe<?> convert(ResourceLocation id,Recipe<?> recipe,HolderLookup.Provider registries){
        if(recipe==null)return null;
        if(recipe instanceof AssemblyRecipe)return recipe;
        // The leatherworker's bench owns its recipes, including ones that output ArmorItem.
        var typeId = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType());
        if (ResourceLocation.fromNamespaceAndPath("immersive_tanning", "leatherworking").equals(typeId)) return recipe;
        if(RestyleRecipes.wrapped(recipe))return recipe;
        if(recipe instanceof SmithingTrimRecipe||recipe instanceof CustomRecipe)return recipe;
        ItemStack output=recipe.getResultItem(registries);
        if(!(output.getItem() instanceof ArmorItem armor))return recipe;
        var outputId=BuiltInRegistries.ITEM.getKey(armor);
        String path=outputId.getPath();
        if(path.endsWith("_decoration")||path.endsWith("_model")||armor.getDefense()==0&&armor.getToughness()==0&&output.getMaxDamage()==0)return recipe;
        if(recipe instanceof com.otectus.immersivesmithing.recipe.SmithingRecipe && staged(output))return null;
        if(Profile.darkArmor(outputId.toString())){
            List<Ingredient> decoration=new ArrayList<>();
            if(path.startsWith("silvered_"))decoration.add(Ingredient.of(BuiltInRegistries.ITEM
                .get(ResourceLocation.parse("magistuarmory:silver_ingot"))));
            if(path.contains("gilded"))decoration.add(Ingredient.of(Items.GOLD_INGOT));
            return new AssemblyRecipe(id,output,Profile.of(output,recipe),Ingredient.EMPTY,decoration);
        }
        List<ItemStack> sources=new ArrayList<>();boolean cosmetic=false,structural=false;
        for(Ingredient in:recipe.getIngredients())for(ItemStack s:in.getItems())if(s.getItem() instanceof ArmorItem a){
            if(a.getEquipmentSlot()==armor.getEquipmentSlot())sources.add(s);
            if(a.getEquipmentSlot()==armor.getEquipmentSlot()&&a.getDefense()==armor.getDefense()&&a.getToughness()==armor.getToughness()&&(a.getMaterial().value()==armor.getMaterial().value()||RestyleRecipes.yelek(a)&&RestyleRecipes.yelek(armor)))cosmetic=true;else if(a.getEquipmentSlot()==armor.getEquipmentSlot())structural=true;
        }
        // Dye, trims and same-protection restyling keep their original component-preserving routes.
        if(cosmetic&&!structural)return RestyleRecipes.wrap(recipe);
        if(armor.getMaterial().value()==ArmorMaterials.TURTLE.value())return recipe;
        var base=sources.isEmpty()?Ingredient.EMPTY:Ingredient.of(sources.stream());List<Ingredient> extras=new ArrayList<>();
        for(var in:recipe.getIngredients()){
            var options=in.getItems();if(in.isEmpty()||options.length==0)continue;
            if(Arrays.stream(options).allMatch(s->base.test(s)||standardMaterial(s)))continue;
            extras.add(in);
        }
        if(BuiltInRegistries.ITEM.getKey(armor).toString().equals(OttomanCombat.NS+"shishak_helmet")){extras.add(Ingredient.of(Items.GOLD_INGOT));extras.add(Ingredient.of(Items.GOLD_NUGGET));}
        return new AssemblyRecipe(id,output,Profile.of(output,recipe),base,extras);
    }
    public List<Ingredient> stage(int stage){
        List<Ingredient> needs=new ArrayList<>();
        if(stage==0){if(!base.isEmpty())needs.add(base);needs.addAll(extras);needs.add(Ingredient.of(Armory.PARTS.get("padded_lining").get()));}
        else if(stage==1){int end=(profile.forms().size()+1)/2;for(int i=0;i<end;i++)needs.add(Ingredient.of(profile.item(profile.forms().get(i))));}
        else if(stage==2){int start=(profile.forms().size()+1)/2;for(int i=start;i<profile.forms().size();i++)needs.add(Ingredient.of(profile.item(profile.forms().get(i))));}
        else if(stage==3){needs.add(Ingredient.of(Armory.PARTS.get("buckle").get()));if(!profile.construction().equals("padded"))for(int i=0;i<4;i++)needs.add(Ingredient.of(Armory.PARTS.get("rivets").get()));needs.add(Ingredient.of(Items.LEATHER));}
        return needs;
    }
    @Override public boolean matches(RecipeInput input,Level level){return false;}
    @Override public ItemStack assemble(RecipeInput input,HolderLookup.Provider registries){return result.copy();}
    @Override public boolean canCraftInDimensions(int w,int h){return false;}
    @Override public boolean isSpecial(){return true;}
    @Override public ItemStack getResultItem(HolderLookup.Provider registries){return result.copy();}
    @Override public NonNullList<Ingredient> getIngredients(){NonNullList<Ingredient> values=NonNullList.create();for(int s=0;s<4;s++)values.addAll(stage(s));return values;}
    @Override public RecipeSerializer<?> getSerializer(){return Armory.SERIALIZER.get();}
    @Override public RecipeType<?> getType(){return Armory.TYPE.get();}
    public static synchronized void invalidate(RecipeManager manager){CATALOG.remove(manager);}
    public static synchronized List<AssemblyRecipe> all(Level level){return CATALOG.computeIfAbsent(level.getRecipeManager(),m->m.getAllRecipesFor(Armory.TYPE.get()).stream().map(RecipeHolder::value).sorted(Comparator.comparing(r->r.id.toString())).toList());}
    public static AssemblyRecipe byId(Level level,ResourceLocation id){
        return level.getRecipeManager().byKey(id).map(RecipeHolder::value).filter(AssemblyRecipe.class::isInstance).map(AssemblyRecipe.class::cast).orElse(null);
    }
    public static final class Serializer implements RecipeSerializer<AssemblyRecipe>{
        // These recipes are derived from live armor recipes; nothing is ever read from a JSON file.
        @Override public MapCodec<AssemblyRecipe> codec(){return MapCodec.unit(() -> {throw new JsonParseException("Assembly recipes are derived from active armor recipes");});}
        @Override public StreamCodec<RegistryFriendlyByteBuf,AssemblyRecipe> streamCodec(){
            return StreamCodec.composite(
                ItemStack.STREAM_CODEC, r->r.result,
                ByteBufCodecs.STRING_UTF8, r->r.profile.metal(),
                ByteBufCodecs.STRING_UTF8, r->r.profile.construction(),
                ByteBufCodecs.collection(ArrayList::new,ByteBufCodecs.STRING_UTF8), r->new ArrayList<>(r.profile.forms()),
                Ingredient.CONTENTS_STREAM_CODEC, r->r.base,
                ByteBufCodecs.collection(ArrayList::new,Ingredient.CONTENTS_STREAM_CODEC), r->new ArrayList<>(r.extras),
                (result,metal,construction,forms,base,extras)->new AssemblyRecipe(ResourceLocation.parse("empirecraft_armory:derived"),result,new Profile(metal,construction,List.copyOf(forms)),base,extras));
        }
    }
}
