package ua.empirecraft.trim;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;

/** Content trim: blocked mobs never enter a level, removed items are swapped where the game asks for them. */
@Mod(ContentTrim.ID)
public final class ContentTrim {
    public static final String ID = "empirecraft_content_trim";
    public static final Set<String> MOBS;
    public static final Map<String, String> REPLACEMENTS;

    static {
        MOBS = new HashSet<>();
        for (var id : read("/blocked-mobs.json").getAsJsonArray()) {
            MOBS.add(id.getAsString());
        }
        var replacements = new HashMap<String, String>();
        for (var row : read("/removed-content.json").getAsJsonObject().getAsJsonObject("replacements").entrySet()) {
            replacements.put(row.getKey(), row.getValue().getAsString());
        }
        REPLACEMENTS = Map.copyOf(replacements);
    }

    static com.google.gson.JsonElement read(String path) {
        try (var stream = ContentTrim.class.getResourceAsStream(path)) {
            if (stream == null) {
                throw new IOException("Missing resource " + path);
            }
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
        } catch (IOException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    public ContentTrim(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, this::join);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ZombieFlowerCleanup::onChunkLoad);
    }

    private void join(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(event.getEntity().getType());
        if (id != null && MOBS.contains(id.toString())) {
            event.setCanceled(true);
        }
    }
}
