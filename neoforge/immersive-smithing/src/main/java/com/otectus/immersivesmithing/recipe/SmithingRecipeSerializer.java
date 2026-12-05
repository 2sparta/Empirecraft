package com.otectus.immersivesmithing.recipe;

import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.util.Buf;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.otectus.immersivesmithing.minigame.ForgePattern;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.neoforge.common.crafting.CraftingHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * JSON format:
 * <pre>
 * {
 *   "type": "immersive_smithing:smithing",
 *   "material": "minecraft:iron",
 *   "metal_units": 27,
 *   "auxiliary": [{"ingredient": {"item": "minecraft:stick"}, "count": 2}],
 *   "result": {"item": "minecraft:iron_pickaxe"},
 *   "forge_pattern": "immersive_smithing:standard",
 *   "anvil_pattern": "immersive_smithing:pickaxe",
 *   "keep_base_data": true,
 *   "process_profile": "immersive_smithing:straight_blade"
 * }
 * </pre>
 * {@code forge_pattern} is still read for compatibility but no longer used; {@code process_profile} is optional (the anvil
 * pattern, then the equipment classifier, choose one otherwise).
 * <pre>
 * </pre>
 */
public class SmithingRecipeSerializer implements RecipeSerializer<SmithingRecipe> {

    private static final ResourceLocation UNKNOWN_ID = ResourceLocation.fromNamespaceAndPath(ImmersiveSmithing.MOD_ID, "unnamed_smithing");

    private static final Codec<SmithingRecipe> JSON_CODEC = Codec.PASSTHROUGH.flatXmap(
            dynamic -> {
                try {
                    JsonElement element = dynamic.convert(JsonOps.INSTANCE).getValue();
                    if (!element.isJsonObject()) return DataResult.error(() -> "Smithing recipe must be a JSON object");
                    return DataResult.success(decodeJson(UNKNOWN_ID, element.getAsJsonObject()));
                } catch (RuntimeException e) {
                    return DataResult.error(e::getMessage);
                }
            },
            recipe -> DataResult.success(new Dynamic<>(JsonOps.INSTANCE, toJson(recipe))));

    private static final MapCodec<SmithingRecipe> CODEC = MapCodec.assumeMapUnsafe(JSON_CODEC);

    @Override
    public MapCodec<SmithingRecipe> codec() {
        return CODEC;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, SmithingRecipe> streamCodec() {
        return StreamCodec.of(this::encode, SmithingRecipeSerializer::decode);
    }

    private static SmithingRecipe decodeJson(ResourceLocation id, JsonObject json) {
        ResourceLocation family = ResourceLocation.parse(GsonHelper.getAsString(json, "material"));
        int units = epicPolicy(json) ? 1 : GsonHelper.getAsInt(json, "metal_units");
        if (units <= 0) throw new JsonParseException("metal_units must be positive");
        List<AuxiliaryIngredient> aux = new ArrayList<>();
        if (json.has("auxiliary")) {
            for (JsonElement e : GsonHelper.getAsJsonArray(json, "auxiliary")) {
                aux.add(AuxiliaryIngredient.fromJson(GsonHelper.convertToJsonObject(e, "auxiliary")));
            }
        }
        ItemStack result = parseStack(GsonHelper.getAsJsonObject(json, "result"));
        if (result.isEmpty()) throw new JsonParseException("Smithing recipe result is empty");
        ResourceLocation forgePattern = json.has("forge_pattern")
                ? ResourceLocation.parse(GsonHelper.getAsString(json, "forge_pattern")) : ForgePattern.STANDARD;
        ResourceLocation anvilPattern = json.has("anvil_pattern")
                ? ResourceLocation.parse(GsonHelper.getAsString(json, "anvil_pattern")) : null;
        return new SmithingRecipe(id, family, units, aux, result, forgePattern, anvilPattern, false, null)
                .keepBaseData(GsonHelper.getAsBoolean(json, "keep_base_data", true))
                .resolveEpicSource(epicPolicy(json))
                .sources(ids(json, "replaces"), ids(json, "derived_from"))
                .processProfile(json.has("process_profile") ? ResourceLocation.parse(GsonHelper.getAsString(json, "process_profile")) : null);
    }

    private static boolean epicPolicy(JsonObject json) {
        if (!json.has("source_policy")) return false;
        if (!GsonHelper.getAsString(json, "source_policy").equals("epic_knights")) {
            throw new JsonParseException("Unknown source_policy (expected epic_knights)");
        }
        return true;
    }

    private static List<ResourceLocation> ids(JsonObject json, String key) {
        if (!json.has(key)) return List.of();
        List<ResourceLocation> out = new ArrayList<>();
        for (JsonElement e : GsonHelper.getAsJsonArray(json, key)) out.add(ResourceLocation.parse(GsonHelper.convertToString(e, key)));
        return out;
    }

    private static ItemStack parseStack(JsonObject json) {
        JsonObject copy = json.deepCopy();
        if (copy.has("item") && !copy.has("id")) copy.add("id", copy.remove("item"));
        return ItemStack.CODEC.parse(JsonOps.INSTANCE, copy)
                .getOrThrow(error -> new JsonParseException("Invalid item stack: " + error));
    }

    private static JsonElement stackJson(ItemStack stack) {
        return ItemStack.CODEC.encodeStart(JsonOps.INSTANCE, stack).getOrThrow();
    }

    private static JsonElement toJson(SmithingRecipe recipe) {
        JsonObject json = new JsonObject();
        json.addProperty("material", recipe.family().toString());
        json.addProperty("metal_units", recipe.metalUnits());
        if (!recipe.auxiliary().isEmpty()) {
            JsonArray aux = new JsonArray();
            for (AuxiliaryIngredient ingredient : recipe.auxiliary()) {
                JsonObject entry = new JsonObject();
                entry.add("ingredient", CraftingHelper.makeIngredientCodec(false)
                        .encodeStart(JsonOps.INSTANCE, ingredient.ingredient()).getOrThrow());
                entry.addProperty("count", ingredient.count());
                if (ingredient.consumesEquipment()) entry.addProperty("consume_equipment", true);
                aux.add(entry);
            }
            json.add("auxiliary", aux);
        }
        json.add("result", stackJson(recipe.result()));
        json.addProperty("forge_pattern", recipe.forgePattern().toString());
        if (recipe.explicitAnvilPattern() != null) json.addProperty("anvil_pattern", recipe.explicitAnvilPattern().toString());
        if (recipe.processProfile() != null) json.addProperty("process_profile", recipe.processProfile().toString());
        json.addProperty("keep_base_data", recipe.keepsBaseData());
        if (!recipe.replaces().isEmpty()) {
            JsonArray replaces = new JsonArray();
            recipe.replaces().forEach(id -> replaces.add(id.toString()));
            json.add("replaces", replaces);
        }
        return json;
    }

    private void encode(RegistryFriendlyByteBuf buf, SmithingRecipe recipe) {
        buf.writeResourceLocation(recipe.getId());
        buf.writeResourceLocation(recipe.family());
        buf.writeVarInt(recipe.metalUnits());
        buf.writeVarInt(recipe.auxiliary().size());
        recipe.auxiliary().forEach(a -> a.write(buf));
        Buf.writeItem(buf, recipe.result());
        buf.writeResourceLocation(recipe.forgePattern());
        buf.writeBoolean(recipe.explicitAnvilPattern() != null);
        if (recipe.explicitAnvilPattern() != null) buf.writeResourceLocation(recipe.explicitAnvilPattern());
        buf.writeBoolean(recipe.isAuto());
        buf.writeBoolean(recipe.sourceRecipe() != null);
        if (recipe.sourceRecipe() != null) buf.writeResourceLocation(recipe.sourceRecipe());
        buf.writeBoolean(recipe.keepsBaseData());
        buf.writeVarInt(recipe.recoverableUnits());
        buf.writeVarInt(recipe.addedContentUnits());
        buf.writeBoolean(recipe.processProfile() != null);
        if (recipe.processProfile() != null) buf.writeResourceLocation(recipe.processProfile());

        Buf.writeComponent(buf, recipe.familyName());
        buf.writeVarInt(recipe.metalDisplay().size());
        for (List<ItemStack> alternatives : recipe.metalDisplay()) {
            buf.writeVarInt(alternatives.size());
            alternatives.forEach(stack -> Buf.writeItem(buf, stack));
        }
        buf.writeResourceLocation(recipe.anvilPattern());
    }

    private static SmithingRecipe decode(RegistryFriendlyByteBuf buf) {
        ResourceLocation id = buf.readResourceLocation();
        ResourceLocation family = buf.readResourceLocation();
        int units = buf.readVarInt();
        int auxCount = buf.readVarInt();
        List<AuxiliaryIngredient> aux = new ArrayList<>(auxCount);
        for (int i = 0; i < auxCount; i++) aux.add(AuxiliaryIngredient.read(buf));
        ItemStack result = Buf.readItem(buf);
        ResourceLocation forgePattern = buf.readResourceLocation();
        ResourceLocation anvilPattern = buf.readBoolean() ? buf.readResourceLocation() : null;
        boolean auto = buf.readBoolean();
        ResourceLocation source = buf.readBoolean() ? buf.readResourceLocation() : null;
        SmithingRecipe recipe = new SmithingRecipe(id, family, units, aux, result, forgePattern, anvilPattern, auto, source);
        recipe.keepBaseData(buf.readBoolean()).recoverableUnits(buf.readVarInt()).addedContentUnits(buf.readVarInt());
        recipe.processProfile(buf.readBoolean() ? buf.readResourceLocation() : null);

        Component familyName = Buf.readComponent(buf);
        int slots = buf.readVarInt();
        List<List<ItemStack>> display = new ArrayList<>(slots);
        for (int i = 0; i < slots; i++) {
            int n = buf.readVarInt();
            List<ItemStack> alternatives = new ArrayList<>(n);
            for (int j = 0; j < n; j++) alternatives.add(Buf.readItem(buf));
            display.add(List.copyOf(alternatives));
        }
        ResourceLocation resolved = buf.readResourceLocation();
        recipe.setDisplay(familyName, List.copyOf(display), resolved);
        return recipe;
    }
}
