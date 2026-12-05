package com.otectus.immersivejewelry.registry;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.recipe.JewelryDesignRecipe;
import com.otectus.immersivejewelry.recipe.JewelryDesignSerializer;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class ModRecipeSerializers {
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(BuiltInRegistries.RECIPE_SERIALIZER, ImmersiveJewelry.MOD_ID);

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<JewelryDesignRecipe>> JEWELRY_DESIGN = RECIPE_SERIALIZERS.register("jewelry_design",
            JewelryDesignSerializer::new);

    private ModRecipeSerializers() {}
}
