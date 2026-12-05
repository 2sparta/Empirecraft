package ua.empirecraft.interactions;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * A smelting recipe that only accepts fresh, unboiled water in a TFC glass bottle and hands back
 * the same bottle marked as boiled.
 */
public final class BoilGlassWaterRecipe implements Recipe<SingleRecipeInput> {
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
        DeferredRegister.create(Registries.RECIPE_SERIALIZER, "empirecraft_interactions");
    private static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<BoilGlassWaterRecipe>> SERIALIZER =
        SERIALIZERS.register("boil_glass_water", Serializer::new);

    private final SmeltingRecipe base;

    public static void register(IEventBus bus) {
        SERIALIZERS.register(bus);
    }

    private BoilGlassWaterRecipe(SmeltingRecipe base) {
        this.base = base;
    }

    @Override
    public boolean matches(SingleRecipeInput input, Level level) {
        var stack = input.item();
        var water = Glassware.contents(stack);
        return Glassware.isFreshWater(water) && !Glassware.isBoiled(stack) && base.matches(input, level);
    }

    @Override
    public ItemStack assemble(SingleRecipeInput input, HolderLookup.Provider registries) {
        var stack = input.item();
        var water = Glassware.contents(stack);
        return Glassware.isFreshWater(water) && !Glassware.isBoiled(stack)
            ? Glassware.boiledWater(stack) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return Glassware.boiledWater(Glassware.waterDisplay(base.getResultItem(registries)));
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return SERIALIZER.get();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return base.canCraftInDimensions(width, height);
    }

    @Override
    public RecipeType<?> getType() {
        return RecipeType.SMELTING;
    }

    private static final class Serializer implements RecipeSerializer<BoilGlassWaterRecipe> {
        private static final MapCodec<BoilGlassWaterRecipe> CODEC =
            RecipeSerializer.SMELTING_RECIPE.codec().xmap(base -> new BoilGlassWaterRecipe(base), recipe -> recipe.base);
        private static final StreamCodec<RegistryFriendlyByteBuf, BoilGlassWaterRecipe> STREAM_CODEC =
            RecipeSerializer.SMELTING_RECIPE.streamCodec().map(base -> new BoilGlassWaterRecipe(base), recipe -> recipe.base);

        @Override
        public MapCodec<BoilGlassWaterRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, BoilGlassWaterRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
