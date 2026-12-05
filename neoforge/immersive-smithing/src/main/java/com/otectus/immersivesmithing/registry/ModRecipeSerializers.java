package com.otectus.immersivesmithing.registry;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.recipe.SmithingRecipeSerializer;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class ModRecipeSerializers {
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(BuiltInRegistries.RECIPE_SERIALIZER, ImmersiveSmithing.MOD_ID);

    public static final DeferredHolder<RecipeSerializer<?>, SmithingRecipeSerializer> SMITHING = RECIPE_SERIALIZERS.register("smithing",
            SmithingRecipeSerializer::new);

    /** Data conditions moved to codecs in 1.21; {@code mod_version} answers them by our own codec. */
    public static final DeferredRegister<com.mojang.serialization.MapCodec<? extends net.neoforged.neoforge.common.conditions.ICondition>>
            CONDITIONS = DeferredRegister.create(net.neoforged.neoforge.registries.NeoForgeRegistries.CONDITION_SERIALIZERS,
            ImmersiveSmithing.MOD_ID);

    public static final DeferredHolder<com.mojang.serialization.MapCodec<? extends net.neoforged.neoforge.common.conditions.ICondition>,
            com.mojang.serialization.MapCodec<com.otectus.immersivesmithing.compat.ModVersionCondition>> MOD_VERSION =
            CONDITIONS.register("mod_version", () -> com.otectus.immersivesmithing.compat.ModVersionCondition.CODEC);

    private ModRecipeSerializers() {}
}
