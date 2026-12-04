package ua.empirecraft.civic;

import com.wdiscute.starcatcher.bobentity.FishingBobEntity;
import com.wdiscute.starcatcher.fish.FishApi;
import com.wdiscute.starcatcher.fish.FishProperties;
import com.wdiscute.starcatcher.registry.SCDataAttachments;
import java.lang.reflect.Method;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.LoggerFactory;

/**
 * City fishing tournaments are settled inside the Bukkit bridge plugin, not over the network:
 * the tick glue below only binds to that plugin, catches arrive through {@link #caught}.
 */
@Mod(CivicEvents.ID)
public final class CivicEvents {
    public static final String ID = "empirecraft_civic";
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger("EmpirecraftCivic");
    private static long ticks;
    private static Object plugin;
    private static Method deliver;

    public CivicEvents(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(CivicEvents::tick);
    }

    private static void tick(ServerTickEvent.Post event) {
        if (++ticks % 100 != 0) {
            return;
        }
        try {
            Object manager = Class.forName("org.bukkit.Bukkit").getMethod("getPluginManager").invoke(null);
            Object next = manager.getClass().getMethod("getPlugin", String.class)
                    .invoke(manager, "EmpirecraftFeudal");
            if (next == null || !Boolean.TRUE.equals(next.getClass().getMethod("isEnabled").invoke(next))) {
                plugin = null;
                deliver = null;
                return;
            }
            String version = ModList.get().getModContainerById("starcatcher").orElseThrow()
                    .getModInfo().getVersion().toString();
            if (Boolean.TRUE.equals(next.getClass().getMethod("fishingBridgeReady", String.class)
                    .invoke(next, version))) {
                deliver = next.getClass().getMethod("fishingCatch", UUID.class, UUID.class, String.class,
                        long.class, double.class, double.class, double.class);
                plugin = next;
            }
        } catch (ClassNotFoundException ignored) {
        } catch (ReflectiveOperationException error) {
            if (ticks % 1200 == 0) {
                LOG.error("Cannot bind city fishing tournaments", error);
            }
        }
    }

    public static void caught(Player player, FishProperties fish, float percentile) {
        if (!(player instanceof ServerPlayer serverPlayer) || plugin == null || deliver == null
                || !Float.isFinite(percentile) || percentile < 0 || percentile > 100) {
            return;
        }
        try {
            if (!fish.catchInfo().fishEntryType().toString().equals("FISH")) {
                return;
            }
            var attachment = SCDataAttachments.get(player, SCDataAttachments.FISHING_BOB);
            if (attachment.isEmpty()) {
                return;
            }
            UUID id = attachment.getUuid();
            Entity bobber = serverPlayer.serverLevel().getEntity(id);
            if (!(bobber instanceof Projectile projectile) || projectile.getOwner() != player
                    || bobber.isRemoved()
                    || !(bobber instanceof FishingBobEntity fishingBob)
                    || fishingBob.fpToFish != fish) {
                return;
            }
            double grams = fish.sizeWeight().getWeightForPercentile(percentile);
            if (!Double.isFinite(grams) || grams < 0 || grams > 10_000_000) {
                return;
            }
            var key = FishApi.getKey(serverPlayer.level(), fish);
            if (key == null) {
                return;
            }
            deliver.invoke(plugin, player.getUUID(), id, key.toString(), Math.round(grams * 1000),
                    bobber.getX(), bobber.getY(), bobber.getZ());
        } catch (ReflectiveOperationException | RuntimeException error) {
            LOG.error("City fishing catch could not be recorded for {}", player.getUUID(), error);
        }
    }
}
