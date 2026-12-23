package ua.empirecraft.townymap;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.slf4j.Logger;

@Mod(EmpireTownyMap.MOD_ID)
@EventBusSubscriber(modid = EmpireTownyMap.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public final class EmpireTownyMap {
    public static final String MOD_ID = "empirecraft_townymap";
    static final Logger LOG = LogUtils.getLogger();
    static final ModConfigSpec SPEC;
    static final ModConfigSpec.IntValue UPDATE_SECONDS;
    static final ModConfigSpec.BooleanValue INDEPENDENT_TOWNS;
    static final ModConfigSpec.DoubleValue FILL_OPACITY;
    static final ModConfigSpec.DoubleValue BORDER_WIDTH;
    static {
        var b = new ModConfigSpec.Builder();
        UPDATE_SECONDS = b.comment("Seconds between Towny snapshots. Only the occupied chunk updates personal history.")
                .defineInRange("updateIntervalSeconds", 5, 1, 300);
        INDEPENDENT_TOWNS = b.comment("Also discover visited towns which do not belong to a nation.")
                .define("showIndependentTowns", false);
        FILL_OPACITY = b.defineInRange("fillOpacity", 0.18, 0.0, 1.0);
        BORDER_WIDTH = b.defineInRange("borderWidth", 2.0, 0.0, 10.0);
        SPEC = b.build();
    }

    public EmpireTownyMap(ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, SPEC);
        NeoForge.EVENT_BUS.register(new BridgeService());
    }

    @SubscribeEvent public static void payloads(RegisterPayloadHandlersEvent event) {
        Net.register(event);
        CurrencyNetwork.init(event);
        MarketNetwork.init(event);
        FleetNetwork.init(event);
        MapHistoryNetwork.init(event);
        StrategyNetwork.init(event);
    }

    @SubscribeEvent public static void stopping(ServerStoppingEvent event) { Net.forgetAll(); }
}
