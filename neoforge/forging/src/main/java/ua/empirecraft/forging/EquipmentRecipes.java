package ua.empirecraft.forging;

import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import com.google.gson.*;
import net.minecraft.resources.ResourceLocation;

/** Runs inside RecipeManager before deserialization, on every resource reload. */
public final class EquipmentRecipes {
    private EquipmentRecipes() {}
    public static void rewrite(Map<ResourceLocation, JsonElement> recipes) {
        var iterator = recipes.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            if (!entry.getValue().isJsonObject()) continue;
            JsonObject data = entry.getValue().getAsJsonObject().deepCopy();
            if (KnightItems.retiredOutput(data)) { iterator.remove(); continue; }
            data = KnightItems.canonicalPlates(data).getAsJsonObject();
            data = TfcMetals.rewrite(data).getAsJsonObject();
            String type = data.has("type") ? data.get("type").getAsString() : "";
            if (forbidden(data)) iterator.remove();
            else entry.setValue(data);
        }
    }
    public static boolean forbidden(JsonElement value) {
        if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
            String id = value.getAsString();
            return KnightItems.retired(id) || id.equals("minecraft:tipped_arrow");
        }
        if (value.isJsonArray()) for (JsonElement child : value.getAsJsonArray()) if (forbidden(child)) return true;
        if (value.isJsonObject()) for (var child : value.getAsJsonObject().entrySet()) if (forbidden(child.getValue())) return true;
        return false;
    }
}
