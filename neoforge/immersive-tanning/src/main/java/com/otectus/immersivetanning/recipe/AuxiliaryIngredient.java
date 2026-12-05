package com.otectus.immersivetanning.recipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.serialization.JsonOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

/** A non-leather ingredient (string, iron, a chest...) consumed from the leatherworker's inventory when stitching starts. */
public record AuxiliaryIngredient(Ingredient ingredient, int count) {

    public static AuxiliaryIngredient fromJson(JsonObject json) {
        JsonElement element = json.get("ingredient");
        Ingredient ingredient = Ingredient.CODEC.parse(JsonOps.INSTANCE, element)
                .resultOrPartial(com.otectus.immersivetanning.ImmersiveTanning.LOGGER::error)
                .orElseThrow(() -> new JsonParseException("Auxiliary ingredient is invalid"));
        int count = GsonHelper.getAsInt(json, "count", 1);
        if (count <= 0 || count > 64) throw new JsonParseException("Auxiliary count must be 1-64");
        return new AuxiliaryIngredient(ingredient, count);
    }

    public void write(RegistryFriendlyByteBuf buf) {
        Ingredient.CONTENTS_STREAM_CODEC.encode(buf, ingredient);
        buf.writeVarInt(count);
    }

    public static AuxiliaryIngredient read(RegistryFriendlyByteBuf buf) {
        return new AuxiliaryIngredient(Ingredient.CONTENTS_STREAM_CODEC.decode(buf), buf.readVarInt());
    }

    /** A representative stack for display, with this ingredient's count. */
    public ItemStack displayStack() {
        ItemStack[] items = ingredient.getItems();
        if (items.length == 0) return ItemStack.EMPTY;
        return items[0].copyWithCount(count);
    }
}
