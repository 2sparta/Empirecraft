package ua.empirecraft.content;

import java.util.HashMap;
import java.util.Map;

/** TACZ sends every resource id to joining clients, including ids whose JSON is our `null` removal stub; drop those. */
public final class NetCache {
    public static Map<Object, String> dropNullStubs(Map<?, String> cache) {
        var kept = new HashMap<Object, String>();
        cache.forEach((id, json) -> {
            if (!"null".equals(json)) {
                kept.put(id, json);
            }
        });
        return kept;
    }

    private NetCache() {}
}
