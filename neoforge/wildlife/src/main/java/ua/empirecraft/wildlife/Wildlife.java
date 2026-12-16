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
        Rules.load();
        NeoForge.EVENT_BUS.register(new SpawnGate());
        NeoForge.EVENT_BUS.register(new BeastHealth());
        NeoForge.EVENT_BUS.register(new PredatorAggro());
        NeoForge.EVENT_BUS.register(new NearbySpawner());
        NeoForge.EVENT_BUS.register(new PlantSeeder());
    }
}
