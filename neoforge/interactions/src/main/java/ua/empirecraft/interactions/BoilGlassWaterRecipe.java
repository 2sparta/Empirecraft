package ua.empirecraft.interactions;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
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
 *
 * <p>It has to be a real {@link AbstractCookingRecipe}: JEI collects every {@link RecipeType#SMELTING}
 * recipe and casts it to that class for the furnace tab, and a plain {@code Recipe} there kills the
 * client on connect with a ClassCastException.
 */
public final class BoilGlassWaterRecipe extends AbstractCookingRecipe {
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
        DeferredRegister.create(Registries.RECIPE_SERIALIZER, "empirecraft_interactions");
    private static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<BoilGlassWaterRecipe>> SERIALIZER =
        SERIALIZERS.register("boil_glass_water", Serializer::new);

    private final SmeltingRecipe base;

    public static void register(IEventBus bus) {
        SERIALIZERS.register(bus);
    }

    private BoilGlassWaterRecipe(SmeltingRecipe base) {
        // The result is produced by assemble()/getResultItem(), which need the registry lookup.
        super(RecipeType.SMELTING, base.getGroup(), base.category(), base.getIngredients().get(0), ItemStack.EMPTY,
            base.getExperience(), base.getCookingTime());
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
