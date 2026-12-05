package com.otectus.immersivetanning.registry;

import com.otectus.immersivetanning.ImmersiveTanning;
import com.otectus.immersivetanning.recipe.HideMountingRecipeSerializer;
import com.otectus.immersivetanning.recipe.LeatherConversionRecipe;
import com.otectus.immersivetanning.recipe.LeatherworkingRecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class ModRecipeSerializers {
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS = DeferredRegister.create(BuiltInRegistries.RECIPE_SERIALIZER, ImmersiveTanning.MOD_ID);

    public static final DeferredHolder<RecipeSerializer<?>, LeatherworkingRecipeSerializer> LEATHERWORKING = RECIPE_SERIALIZERS.register("leatherworking",
            LeatherworkingRecipeSerializer::new);

    public static final DeferredHolder<RecipeSerializer<?>, SimpleCraftingRecipeSerializer<LeatherConversionRecipe>> LEATHER_CONVERSION = RECIPE_SERIALIZERS.register("leather_conversion",
            () -> new SimpleCraftingRecipeSerializer<>(LeatherConversionRecipe::new));

    public static final DeferredHolder<RecipeSerializer<?>, HideMountingRecipeSerializer> HIDE_MOUNTING = RECIPE_SERIALIZERS.register("hide_mounting",
            HideMountingRecipeSerializer::new);

    private ModRecipeSerializers() {}
}
