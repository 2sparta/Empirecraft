package com.otectus.immersivetanning.recipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.otectus.immersivetanning.ImmersiveTanning;
import com.otectus.immersivetanning.hide.HideSize;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;

/**
 * JSON format:
 * <pre>
 * {
 *   "type": "immersive_tanning:hide_mounting",
 *   "ingredient": [{"item": "butchery:cow_skin"}, {"item": "butchery:donkey_skin"}],
 *   "size": "large",
 *   "trait": "immersive_tanning:insulating"
 * }
 * </pre>
 * {@code trait} is optional and names a hide trait (immersive_tanning/hide_traits).
 * <p>
 * 1.21.1 keeps a recipe's id in its {@code RecipeHolder}, not in the recipe, so both codecs build the recipe with a
 * placeholder id that {@link TanningData#idOf} overrides with the holder's.
 */
public class HideMountingRecipeSerializer implements RecipeSerializer<HideMountingRecipe> {

    private static final ResourceLocation UNKNOWN_ID = ResourceLocation.fromNamespaceAndPath(ImmersiveTanning.MOD_ID, "unknown_hide_mounting");

    private static final Codec<HideMountingRecipe> JSON_CODEC = Codec.PASSTHROUGH.flatXmap(
            dynamic -> {
                try {
                    JsonElement element = dynamic.convert(JsonOps.INSTANCE).getValue();
                    if (!element.isJsonObject()) return DataResult.error(() -> "Hide mounting recipe must be a JSON object");
                    return DataResult.success(decodeJson(element.getAsJsonObject()));
                } catch (RuntimeException e) {
                    return DataResult.error(e::getMessage);
                }
            },
            recipe -> DataResult.success(new Dynamic<JsonElement>(JsonOps.INSTANCE, toJson(recipe))));

    private static final MapCodec<HideMountingRecipe> CODEC = MapCodec.assumeMapUnsafe(JSON_CODEC);

    @Override
    public MapCodec<HideMountingRecipe> codec() {
        return CODEC;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, HideMountingRecipe> streamCodec() {
        return StreamCodec.of(this::encode, HideMountingRecipeSerializer::decode);
    }

    public static HideMountingRecipe decodeJson(JsonObject json) {
        Ingredient ingredient = Ingredient.CODEC.decode(JsonOps.INSTANCE, json.get("ingredient"))
                .result().orElseThrow(() -> new JsonParseException("Hide mounting ingredient is invalid")).getFirst();
        if (ingredient.isEmpty()) throw new JsonParseException("Hide mounting ingredient is empty");
        HideSize size = HideSize.byName(GsonHelper.getAsString(json, "size"));
        if (size == null) throw new JsonParseException("size must be small, medium or large");
        ResourceLocation trait = json.has("trait") ? ResourceLocation.parse(GsonHelper.getAsString(json, "trait")) : null;
        return new HideMountingRecipe(UNKNOWN_ID, ingredient, size, trait);
    }

    private static JsonElement toJson(HideMountingRecipe recipe) {
        JsonObject json = new JsonObject();
        json.add("ingredient", Ingredient.CODEC.encodeStart(JsonOps.INSTANCE, recipe.ingredient()).getOrThrow());
        json.addProperty("size", recipe.size().name().toLowerCase(java.util.Locale.ROOT));
        if (recipe.trait() != null) json.addProperty("trait", recipe.trait().toString());
        return json;
    }

    private static HideMountingRecipe decode(RegistryFriendlyByteBuf buf) {
        Ingredient ingredient = Ingredient.CONTENTS_STREAM_CODEC.decode(buf);
        HideSize size = buf.readEnum(HideSize.class);
        ResourceLocation trait = buf.readBoolean() ? buf.readResourceLocation() : null;
        return new HideMountingRecipe(UNKNOWN_ID, ingredient, size, trait);
    }

    private void encode(RegistryFriendlyByteBuf buf, HideMountingRecipe recipe) {
        Ingredient.CONTENTS_STREAM_CODEC.encode(buf, recipe.ingredient());
        buf.writeEnum(recipe.size());
        buf.writeBoolean(recipe.trait() != null);
        if (recipe.trait() != null) buf.writeResourceLocation(recipe.trait());
    }
}
