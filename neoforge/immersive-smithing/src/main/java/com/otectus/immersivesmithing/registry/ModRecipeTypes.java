package com.otectus.immersivesmithing.registry;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.recipe.SmithingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class ModRecipeTypes {
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES =
            DeferredRegister.create(BuiltInRegistries.RECIPE_TYPE, ImmersiveSmithing.MOD_ID);

    public static final DeferredHolder<RecipeType<?>, RecipeType<SmithingRecipe>> SMITHING = RECIPE_TYPES.register("smithing",
            () -> RecipeType.simple(ImmersiveSmithing.id("smithing")));

    private ModRecipeTypes() {}
}
