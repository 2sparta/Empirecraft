package ua.empirecraft.wildlife;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(Wildlife.MOD_ID)
public final class Wildlife {
    public static final String MOD_ID = "empirecraft_wildlife";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Wildlife() {
        NeoForge.EVENT_BUS.addListener(this::serverStarting);
        NeoForge.EVENT_BUS.register(new SpawnGate());
        NeoForge.EVENT_BUS.register(new BeastHealth());
        NeoForge.EVENT_BUS.register(new PredatorAggro());
        NeoForge.EVENT_BUS.register(new NearbySpawner());
        NeoForge.EVENT_BUS.register(new PlantSeeder());
    }

    private void serverStarting(net.neoforged.neoforge.event.server.ServerStartingEvent event) {
        Rules.load();
        var level = event.getServer().overworld();
        var spawn = level.getSharedSpawnPos();
        double[] lonLat = Geo.lonLat(spawn.getX() + 0.5, spawn.getZ() + 0.5);
        LOGGER.info("Wildlife geo: spawn {} -> lon/lat {} / realm {}", spawn,
                lonLat == null ? "n/a" : String.format("%.3f, %.3f", lonLat[0], lonLat[1]),
                Geo.name(Geo.realmAt(level, spawn)));
    }
}
