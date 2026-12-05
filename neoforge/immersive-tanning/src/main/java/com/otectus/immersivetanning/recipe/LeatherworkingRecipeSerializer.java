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
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;

import java.util.ArrayList;
import java.util.List;

/**
 * JSON format:
 * <pre>
 * {
 *   "type": "immersive_tanning:leatherworking",
 *   "leather": 3,
 *   "auxiliary": [{"ingredient": {"item": "minecraft:string"}, "count": 2}],
 *   "result": {"item": "immersive_tanning:leather_chausses"},
 *   "replaces": ["minecraft:leather_leggings"]
 * }
 * </pre>
 * {@code work_pattern} (1.3, optional) names the work pattern: panels, cuts and seams worked at the bench. Without it
 * the seam's work pattern, the seam pattern adapted, or the generic wrap is used. It changes how the piece is worked,
 * never what it costs.
 * {@code seam} is optional; without it the seam follows the result's equipment slot. {@code replaces} is optional: the
 * crafting recipe ids (a list or one id) this recipe takes over, disabled while it is active. It never travels to
 * clients. Protocol 3 adds the work pattern and its size to the recipe's network form.
 * <p>
 * 1.21.1 keeps a recipe's id in its {@code RecipeHolder}, not in the recipe, so the JSON codec builds the recipe with a
 * placeholder id that {@link TanningData#idOf} overrides with the holder's.
 */
public class LeatherworkingRecipeSerializer implements RecipeSerializer<LeatherworkingRecipe> {

    private static final ResourceLocation UNKNOWN_ID = ResourceLocation.fromNamespaceAndPath(ImmersiveTanning.MOD_ID, "unknown_leatherworking");

    private static final Codec<LeatherworkingRecipe> JSON_CODEC = Codec.PASSTHROUGH.flatXmap(
            dynamic -> {
                try {
                    JsonElement element = dynamic.convert(JsonOps.INSTANCE).getValue();
                    if (!element.isJsonObject()) return DataResult.error(() -> "Leatherworking recipe must be a JSON object");
                    return DataResult.success(decodeJson(element.getAsJsonObject()));
                } catch (RuntimeException e) {
                    return DataResult.error(e::getMessage);
                }
            },
            recipe -> DataResult.success(new Dynamic<JsonElement>(JsonOps.INSTANCE, toJson(recipe))));

    private static final MapCodec<LeatherworkingRecipe> CODEC = MapCodec.assumeMapUnsafe(JSON_CODEC);

    @Override
    public MapCodec<LeatherworkingRecipe> codec() {
        return CODEC;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, LeatherworkingRecipe> streamCodec() {
        return StreamCodec.of(this::encode, LeatherworkingRecipeSerializer::decode);
    }

    public static LeatherworkingRecipe decodeJson(JsonObject json) {
        int leather = GsonHelper.getAsInt(json, "leather");
        if (leather <= 0 || leather > 64) throw new JsonParseException("leather must be 1-64");
        List<AuxiliaryIngredient> aux = new ArrayList<>();
        if (json.has("auxiliary")) {
            for (JsonElement e : GsonHelper.getAsJsonArray(json, "auxiliary")) {
                aux.add(AuxiliaryIngredient.fromJson(GsonHelper.convertToJsonObject(e, "auxiliary")));
            }
        }
        ItemStack result = ItemStack.CODEC.parse(JsonOps.INSTANCE, json.get("result"))
                .resultOrPartial(ImmersiveTanning.LOGGER::error)
                .orElseThrow(() -> new JsonParseException("Leatherworking recipe result is invalid"));
        if (result.isEmpty()) throw new JsonParseException("Leatherworking recipe result is empty");
        ResourceLocation seam = json.has("seam") ? ResourceLocation.parse(GsonHelper.getAsString(json, "seam")) : null;
        List<ResourceLocation> replaces = new ArrayList<>();
        if (json.has("replaces")) {
            JsonElement element = json.get("replaces");
            if (element.isJsonArray()) {
                for (JsonElement e : element.getAsJsonArray()) replaces.add(ResourceLocation.parse(GsonHelper.convertToString(e, "replaces")));
            } else {
                replaces.add(ResourceLocation.parse(GsonHelper.convertToString(element, "replaces")));
            }
        }
        LeatherworkingRecipe recipe = new LeatherworkingRecipe(UNKNOWN_ID, leather, aux, result, seam, false, null, replaces);
        if (json.has("work_pattern")) recipe.setWorkPattern(ResourceLocation.parse(GsonHelper.getAsString(json, "work_pattern")));
        return recipe;
    }

    private static JsonElement toJson(LeatherworkingRecipe recipe) {
        JsonObject json = new JsonObject();
        json.addProperty("leather", recipe.leather());
        if (!recipe.auxiliary().isEmpty()) {
            var aux = new com.google.gson.JsonArray();
            for (AuxiliaryIngredient ingredient : recipe.auxiliary()) {
                JsonObject entry = new JsonObject();
                entry.add("ingredient", Ingredient.CODEC.encodeStart(JsonOps.INSTANCE, ingredient.ingredient()).getOrThrow());
                entry.addProperty("count", ingredient.count());
                aux.add(entry);
            }
            json.add("auxiliary", aux);
        }
        json.add("result", ItemStack.CODEC.encodeStart(JsonOps.INSTANCE, recipe.result()).getOrThrow());
        if (recipe.explicitSeam() != null) json.addProperty("seam", recipe.explicitSeam().toString());
        if (!recipe.replaces().isEmpty()) {
            var replaces = new com.google.gson.JsonArray();
            recipe.replaces().forEach(id -> replaces.add(id.toString()));
            json.add("replaces", replaces);
        }
        if (recipe.workPattern() != null) json.addProperty("work_pattern", recipe.workPattern().toString());
        return json;
    }

    private static LeatherworkingRecipe decode(RegistryFriendlyByteBuf buf) {
        int leather = buf.readVarInt();
        int auxCount = buf.readVarInt();
        List<AuxiliaryIngredient> aux = new ArrayList<>(auxCount);
        for (int i = 0; i < auxCount; i++) aux.add(AuxiliaryIngredient.read(buf));
        ItemStack result = net.minecraft.world.item.ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
        ResourceLocation seam = buf.readBoolean() ? buf.readResourceLocation() : null;
        boolean auto = buf.readBoolean();
        ResourceLocation source = buf.readBoolean() ? buf.readResourceLocation() : null;
        LeatherworkingRecipe recipe = new LeatherworkingRecipe(UNKNOWN_ID, leather, aux, result, seam, auto, source);
        recipe.resolveSeam(buf.readResourceLocation());
        if (buf.readBoolean()) recipe.setWorkPattern(buf.readResourceLocation());
        recipe.resolvePattern(buf.readResourceLocation(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
        return recipe;
    }

    private void encode(RegistryFriendlyByteBuf buf, LeatherworkingRecipe recipe) {
        buf.writeVarInt(recipe.leather());
        buf.writeVarInt(recipe.auxiliary().size());
        recipe.auxiliary().forEach(a -> a.write(buf));
        net.minecraft.world.item.ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, recipe.result());
        buf.writeBoolean(recipe.explicitSeam() != null);
        if (recipe.explicitSeam() != null) buf.writeResourceLocation(recipe.explicitSeam());
        buf.writeBoolean(recipe.isAuto());
        buf.writeBoolean(recipe.sourceRecipe() != null);
        if (recipe.sourceRecipe() != null) buf.writeResourceLocation(recipe.sourceRecipe());
        buf.writeResourceLocation(recipe.seam());
        buf.writeBoolean(recipe.workPattern() != null);
        if (recipe.workPattern() != null) buf.writeResourceLocation(recipe.workPattern());
        buf.writeResourceLocation(recipe.resolvedPattern());
        buf.writeVarInt(recipe.patternCuts());
        buf.writeVarInt(recipe.patternPanels());
        buf.writeVarInt(recipe.patternStitches());
    }
}
