package com.otectus.immersivesmithing.recipe;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.crafting.CraftingHelper;

/**
 * A non-metal ingredient (sticks, leather, gems...) consumed from the smith's inventory when forging starts.
 * With {@code consumesEquipment} the ingredient is a finished piece of equipment that the recipe reworks (a
 * netherite helmet upgraded with a boss metal): it is matched by item regardless of damage or quality, escrowed
 * like any other auxiliary, and replaced by the new piece with the quality of the new forging.
 */
public record AuxiliaryIngredient(Ingredient ingredient, int count, boolean consumesEquipment) {

    private static final Codec<Ingredient> INGREDIENT_CODEC = CraftingHelper.makeIngredientCodec(false);

    public static final StreamCodec<RegistryFriendlyByteBuf, AuxiliaryIngredient> STREAM_CODEC = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC, AuxiliaryIngredient::ingredient,
            ByteBufCodecs.VAR_INT, AuxiliaryIngredient::count,
            ByteBufCodecs.BOOL, AuxiliaryIngredient::consumesEquipment,
            AuxiliaryIngredient::new);

    public AuxiliaryIngredient(Ingredient ingredient, int count) {
        this(ingredient, count, false);
    }

    public static AuxiliaryIngredient fromJson(JsonObject json) {
        Ingredient ingredient = INGREDIENT_CODEC.parse(JsonOps.INSTANCE, json.get("ingredient"))
                .getOrThrow(error -> new JsonParseException("Invalid auxiliary ingredient: " + error));
        int count = GsonHelper.getAsInt(json, "count", 1);
        if (count <= 0) throw new JsonParseException("Auxiliary count must be positive");
        boolean equipment = GsonHelper.getAsBoolean(json, "consume_equipment", false);
        return new AuxiliaryIngredient(ingredient, count, equipment);
    }

    public void write(RegistryFriendlyByteBuf buf) {
        STREAM_CODEC.encode(buf, this);
    }

    public static AuxiliaryIngredient read(RegistryFriendlyByteBuf buf) {
        return STREAM_CODEC.decode(buf);
    }

    /** A representative stack for display, with this ingredient's count. */
    public ItemStack displayStack() {
        ItemStack[] items = ingredient.getItems();
        if (items.length == 0) return ItemStack.EMPTY;
        return items[0].copyWithCount(count);
    }
}
