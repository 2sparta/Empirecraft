package com.otectus.immersivesmithing.util;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.neoforged.neoforge.common.conditions.ICondition;

import java.util.List;

/**
 * 1.21.1 conditions are codecs, so a hand-read JSON file tests its own {@code conditions} array by decoding it
 * with {@link ICondition#LIST_CODEC} instead of calling the removed {@code CraftingHelper.processConditions}.
 */
public final class Conditions {
    public static boolean test(JsonObject json, String key, ICondition.IContext context) {
        JsonElement element = json.get(key);
        if (element == null || !element.isJsonArray()) return true;
        List<ICondition> conditions = ICondition.LIST_CODEC.parse(JsonOps.INSTANCE, element)
                .resultOrPartial(error -> { }).orElse(List.of());
        for (ICondition condition : conditions) {
            if (!condition.test(context)) return false;
        }
        return true;
    }

    private Conditions() {}
}
