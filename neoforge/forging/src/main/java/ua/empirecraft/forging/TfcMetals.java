package ua.empirecraft.forging;

import java.util.*;
import com.google.gson.*;

/** Rewrites metal ingredients of Epic Knights addons to TFC metals and the pack's steel nugget. */
public final class TfcMetals {
    private static final Map<String, String> TAGS = tags();
    private static final Map<String, String> ITEMS = items();
    private TfcMetals() {}

    private static void metal(Map<String, String> map, String name, String ingot, String sheet, String doubleIngot, String nugget) {
        for (String ns : List.of("c", "forge")) {
            map.put(ns + ":ingots/" + name, ingot);
            map.put(ns + ":plates/" + name, sheet);
            map.put(ns + ":double_ingots/" + name, doubleIngot);
            map.put(ns + ":nuggets/" + name, nugget);
        }
    }

    private static Map<String, String> tags() {
        Map<String, String> map = new LinkedHashMap<>();
        metal(map, "steel", "tfc:metal/ingot/steel", "tfc:metal/sheet/steel", "tfc:metal/double_ingot/steel",
            "empirecraft_armory:steel_nugget");
        metal(map, "bronze", "tfc:metal/ingot/bronze", "tfc:metal/sheet/bronze", "tfc:metal/double_ingot/bronze",
            "tfc:metal/ingot/bronze");
        metal(map, "iron", "tfc:metal/ingot/wrought_iron", "tfc:metal/sheet/wrought_iron",
            "tfc:metal/double_ingot/wrought_iron", "minecraft:iron_nugget");
        metal(map, "gold", "tfc:metal/ingot/gold", "tfc:metal/sheet/gold", "tfc:metal/double_ingot/gold",
            "minecraft:gold_nugget");
        metal(map, "copper", "tfc:metal/ingot/copper", "tfc:metal/sheet/copper", "tfc:metal/double_ingot/copper",
            "create:copper_nugget");
        metal(map, "tin", "tfc:metal/ingot/tin", "tfc:metal/sheet/tin", "tfc:metal/double_ingot/tin",
            "antiquelegacy:tin_nugget");
        metal(map, "silver", "tfc:metal/ingot/silver", "tfc:metal/sheet/silver", "tfc:metal/double_ingot/silver",
            "tfc:metal/ingot/silver");
        map.put("c:silver_ingots", "tfc:metal/ingot/silver");
        map.put("c:steel_ingots", "tfc:metal/ingot/steel");
        map.put("c:bronze_ingots", "tfc:metal/ingot/bronze");
        map.put("c:iron_ingots", "tfc:metal/ingot/wrought_iron");
        map.put("c:gold_ingots", "tfc:metal/ingot/gold");
        map.put("c:copper_ingots", "tfc:metal/ingot/copper");
        map.put("c:tin_ingots", "tfc:metal/ingot/tin");
        return Map.copyOf(map);
    }

    private static Map<String, String> items() {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("magistuarmory:steel_ingot", "tfc:metal/ingot/steel");
        map.put("magistuarmory:steel_nugget", "empirecraft_armory:steel_nugget");
        map.put("antiquelegacy:bronze_ingot", "tfc:metal/ingot/bronze");
        map.put("antiquelegacy:bronze_nugget", "tfc:metal/ingot/bronze");
        map.put("antiquelegacy:bronze_plate", "tfc:metal/sheet/bronze");
        map.put("antiquelegacy:tin_ingot", "tfc:metal/ingot/tin");
        map.put("antiquelegacy:copper_nugget", "create:copper_nugget");
        return Map.copyOf(map);
    }

    public static JsonElement rewrite(JsonElement value) {
        if (!value.isJsonObject()) return value;
        JsonObject recipe = value.getAsJsonObject().deepCopy();
        if (recipe.has("key") && recipe.get("key").isJsonObject()) {
            JsonObject key = recipe.getAsJsonObject("key");
            for (String name : new ArrayList<>(key.keySet())) key.add(name, ingredient(key.get(name)));
        }
        for (String field : List.of("ingredients", "ingredient", "base", "addition", "template", "input"))
            if (recipe.has(field)) recipe.add(field, ingredient(recipe.get(field)));
        return recipe;
    }

    private static JsonElement ingredient(JsonElement value) {
        if (value.isJsonArray()) {
            JsonArray copy = new JsonArray();
            for (JsonElement child : value.getAsJsonArray()) copy.add(ingredient(child));
            return copy;
        }
        if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
            String mapped = ITEMS.get(value.getAsString());
            return mapped == null ? value.deepCopy() : new JsonPrimitive(mapped);
        }
        if (value.isJsonObject()) {
            JsonObject object = value.getAsJsonObject();
            String tag = object.has("tag") && object.get("tag").isJsonPrimitive() ? object.get("tag").getAsString() : null;
            if (tag != null && TAGS.containsKey(tag)) return item(TAGS.get(tag));
            String id = object.has("item") && object.get("item").isJsonPrimitive() ? object.get("item").getAsString() : null;
            if (id != null && ITEMS.containsKey(id)) return item(ITEMS.get(id));
        }
        return value.deepCopy();
    }

    private static JsonObject item(String id) {
        JsonObject object = new JsonObject();
        object.addProperty("item", id);
        return object;
    }
}
