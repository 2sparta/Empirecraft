package ua.empirecraft.content;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

/** Data-only policy: readable before Minecraft registries exist, so optional mixins can use it too. */
public final class Policy {
    public static final Set<String> BLOCKS;
    public static final Set<String> ENTITIES;
    public static final Set<String> REPLACED;

    static {
        try (var stream = Policy.class.getResourceAsStream("/empirecraft-content-policy.json")) {
            if (stream == null) {
                throw new IOException("Missing content policy");
            }
            var data = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            BLOCKS = ids(data, "blocks");
            ENTITIES = ids(data, "entities");
            REPLACED = ids(data, "replacements");
        } catch (IOException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    private static Set<String> ids(com.google.gson.JsonObject data, String key) {
        var result = new HashSet<String>();
        if (data.has(key)) {
            var value = data.get(key);
            if (value.isJsonArray()) {
                for (var row : value.getAsJsonArray()) {
                    result.add(row.getAsString());
                }
            } else if (value.isJsonObject()) {
                result.addAll(value.getAsJsonObject().keySet());
            }
        }
        return Set.copyOf(result);
    }

    public static boolean blocked(String id) {
        return id != null && REPLACED.contains(id);
    }

    private Policy() {}
}
