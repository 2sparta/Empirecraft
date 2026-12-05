package com.otectus.immersivetanning.registry;

import com.otectus.immersivetanning.ImmersiveTanning;
import com.otectus.immersivetanning.recipe.HideMountingRecipe;
import com.otectus.immersivetanning.recipe.LeatherworkingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class ModRecipeTypes {
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(BuiltInRegistries.RECIPE_TYPE, ImmersiveTanning.MOD_ID);

    public static final DeferredHolder<RecipeType<?>, RecipeType<LeatherworkingRecipe>> LEATHERWORKING = RECIPE_TYPES.register("leatherworking",
            () -> RecipeType.simple(ImmersiveTanning.id("leatherworking")));

    public static final DeferredHolder<RecipeType<?>, RecipeType<HideMountingRecipe>> HIDE_MOUNTING = RECIPE_TYPES.register("hide_mounting",
            () -> RecipeType.simple(ImmersiveTanning.id("hide_mounting")));

    private ModRecipeTypes() {}
}
