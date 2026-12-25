package ua.empirecraft.townymap;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;

public final class BridgeService {
    private static final String MOD_ID = EmpireTownyMap.MOD_ID;
    private final Map<UUID, Session> sessions = new HashMap<>();
    private MinecraftServer server;
    private TownyAccess towny;
    private ExecutorService worker;
    private KnowledgeStore store;
    private boolean indexing, stopping;
    private long tick, nextRefresh, nextWarning, nextTownyStatus, sourceRevision;
    private String waitingForTowny;
    private Map<MapMode, Map<String, Claims>> source = Map.of();
    private ClaimIndex index;
    private BanditTerritories bandits = BanditTerritories.EMPTY;
    private static BridgeService active;

    BridgeService() { }

    public static void select(UUID player, MapMode mode) {
        // countries belong to the atlas's own map, where they have to be discovered; here only the land itself is told
        if (active != null) active.session(player).mode = mode.environmental() ? mode : MapMode.CLIMATE;
    }
    public static MapMode selected(UUID player) {
        return active == null || !active.sessions.containsKey(player) ? MapMode.CLIMATE : active.sessions.get(player).mode;
    }
    /** Queries never touch Towny and never refresh a remote observation. */
    static MapHistoryNetwork.Reply describe(ServerPlayer player, MapHistoryNetwork.Query query) {
        if (active == null) return null;
        Session session = active.session(player.getUUID());
        if (active.tick < session.queryAt) return null;
        session.queryAt = active.tick + 10;
        int x = query.x(), z = query.z(); String dimension = query.dimension();
        ResourceLocation location = ResourceLocation.tryParse(dimension);
        var chunk = location == null ? null : ClaimKnowledge.Chunk.tryAt(location.toString(), x, z);
        if (chunk == null) return null;
        String currentDimension = player.serverLevel().dimension().location().toString();
        var nearby = active.ownBand(player.getUUID());
        var claims = new ArrayList<>(active.bandits.visible(session.mode, currentDimension, nearby));
        var observation = session.knowledge == null ? null : session.knowledge.at(chunk);
        ClaimKnowledge history = observation == null ? null : ClaimKnowledge.restore(active.bandits.history(
                new ClaimKnowledge.Snapshot(ClaimKnowledge.FORMAT, List.of(observation))));
        var entries = new ArrayList<MapHistoryNetwork.Entry>();
        var level = active.server.getLevel(ResourceKey.create(Registries.DIMENSION, location));
        if (history != null) {
            var labels = session.mode == MapMode.SEASONS
                ? SeasonalForecast.at(history, chunk, x, z, SeasonalForecast.month(level))
                : history.labelsAt(chunk, session.mode, x, z);
            for (var label : labels) {
                if (!ClimateObservations.displayable(label, Set.of())) continue;
                entries.add(new MapHistoryNetwork.Entry(label.name(), label.detail(), label.profile()));
            }
        }
        claims.stream().filter(c -> c.dimension().equals(dimension)
                && c.cells().contains(new ClaimGeometry.Cell(Math.floorDiv(x, c.cellSize()), Math.floorDiv(z, c.cellSize()))))
                .forEach(c -> entries.add(new MapHistoryNetwork.Entry(c.name(), c.detail(), c.profile())));
        if (entries.isEmpty() && (history == null || history.at(chunk) == null))
            return new MapHistoryNetwork.Reply(query.request(), MapHistoryNetwork.Status.UNKNOWN, List.of());
        return new MapHistoryNetwork.Reply(query.request(), entries.isEmpty() ? MapHistoryNetwork.Status.EMPTY : MapHistoryNetwork.Status.KNOWN,
                entries.stream().distinct().limit(32).toList());
    }

    @SubscribeEvent public void started(ServerStartedEvent event) { start(event.getServer()); }
    private void start(MinecraftServer target) {
        if (server == target) return;
        server = target; active = this; stopping = false;
        tick = 0; nextRefresh = 0; nextWarning = 0; sourceRevision = 0;
        waitingForTowny = null; nextTownyStatus = 0;
        sessions.clear(); source = Map.of(); index = null; bandits = BanditTerritories.EMPTY; towny = null; indexing = false;
        store = new KnowledgeStore(target.getWorldPath(LevelResource.ROOT).resolve("empirecraft/claim-knowledge"),
                error -> EmpireTownyMap.LOG.error("Could not save personal claim history; retaining pending data for retry", error));
        worker = Executors.newSingleThreadExecutor(r -> {
            Thread thread = new Thread(r, "EmpireCraft-towny-index"); thread.setDaemon(true); return thread;
        });
    }
    private Session session(UUID player) {
        return sessions.computeIfAbsent(player, ignored -> new Session(tick + 100));
    }
    /** A band's land is a secret: the map shows it to the band alone, however close a stranger comes. */
    private Set<String> ownBand(UUID player) {
        String band = towny == null ? null : towny.band(player);
        return band == null ? Set.of() : Set.of(band);
    }
    private void save(UUID player, Session session) {
        if (session.knowledge != null && session.knowledge.dirty()) {
            store.save(player, session.knowledge.snapshot()); session.knowledge.saved();
        }
    }
    @SubscribeEvent public void stopped(ServerStoppingEvent event) {
        if (event.getServer() != server) return;
        stopping = true;
        sessions.forEach(this::save);
        try { store.close(); } catch (IOException error) { EmpireTownyMap.LOG.error("Personal claim history could not be fully saved", error); }
        server = null; active = null; index = null; bandits = BanditTerritories.EMPTY; source = Map.of(); towny = null; sessions.clear();
        if (worker != null) worker.shutdownNow();
        worker = null; store = null;
    }
    @SubscribeEvent public void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID player = event.getEntity().getUUID(); Session session = sessions.remove(player);
        if (session != null && store != null) save(player, session);
    }
    @SubscribeEvent public void tick(ServerTickEvent.Post event) {
        if (stopping) return;
        if (server == null) {
            MinecraftServer current = ServerLifecycleHooks.getCurrentServer();
            if (current == null || !current.isRunning()) return;
            start(current);
        }
        tick++;
        if (tick >= nextRefresh && !indexing) refresh();
        for (var player : server.getPlayerList().getPlayers()) {
            Session session = session(player.getUUID());
            String dimension = player.serverLevel().dimension().location().toString();
            if (session.knowledge == null && tick >= session.loadAt) {
                try { session.knowledge = store.load(player.getUUID()); }
                catch (IOException error) {
                    session.loadAt = tick + 1200;
                    warn("Could not load personal claim history; leaving its file untouched and retrying", error);
                }
            }
            if (session.knowledge != null) {
                var level = player.serverLevel();
                var center = ClaimKnowledge.Chunk.tryAt(dimension, player.getBlockX(), player.getBlockZ());
                if (center != null) {
                    var currentIndex = index;
                    long now = System.currentTimeMillis();
                    session.survey.visit(center, currentIndex == null ? -1 : sourceRevision, tick, chunk -> {
                        var loaded = level.getChunkSource().getChunkNow(chunk.x(),chunk.z());
                        if (loaded == null) return false;
                        var political = currentIndex == null ? null : currentIndex.observe(chunk);
                        var climate = ClimateObservations.sample(level, loaded, chunk);
                        session.knowledge.survey(chunk, political, climate, now);
                        return true;
                    });
                }
            }
        }
        if (tick % 600 == 0) { sessions.forEach(this::save); store.retryPending(); }
    }

    private void refresh() {
        nextRefresh = tick + EmpireTownyMap.UPDATE_SECONDS.get() * 20L;
        try {
            if (towny == null) towny = new TownyAccess();
            var snapshot = towny.snapshotAll(EmpireTownyMap.INDEPENDENT_TOWNS.get());
            if (waitingForTowny != null) { EmpireTownyMap.LOG.info("Towny is ready; personal map observations resumed"); waitingForTowny = null; }
            if (index != null && source.equals(snapshot)) return;
            var immutable = Map.copyOf(snapshot); var target = server; indexing = true;
            CompletableFuture.supplyAsync(() -> new SourceIndex(new ClaimIndex(immutable), new BanditTerritories(immutable)), worker).whenComplete((built, error) -> target.execute(() -> {
                if (server != target) return;
                indexing = false;
                if (error != null) { index = null; warn("Could not index Towny; personal observations paused", error); return; }
                source = immutable; index = built.permanent(); bandits = built.bandits(); sourceRevision++;
            }));
        } catch (TownyAccess.NotReadyException error) {
            towny = null; index = null; nextRefresh = tick + 20;
            String reason = error.getMessage();
            if (!reason.equals(waitingForTowny)) {
                EmpireTownyMap.LOG.info("Towny bridge waiting: {}. Retrying every second; personal history is retained", reason);
                waitingForTowny = reason; nextTownyStatus = tick + 1200;
            } else if (tick >= nextTownyStatus) {
                EmpireTownyMap.LOG.warn("Towny bridge still waiting: {}. Check Towny's startup log; personal history is retained", reason);
                nextTownyStatus = tick + 1200;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            towny = null; index = null;
            warn("Towny bridge could not read Towny; personal observations paused", error);
        }
    }
    private void warn(String message, Throwable error) {
        if (tick < nextWarning) return;
        nextWarning = tick + 1200; EmpireTownyMap.LOG.warn(message, error);
    }

    private record SourceIndex(ClaimIndex permanent, BanditTerritories bandits) {}
    private static final class Session {
        final long readyAt;
        long loadAt, queryAt = -1;
        MapMode mode = MapMode.CLIMATE;
        final LocalSurvey survey = new LocalSurvey();
        ClaimKnowledge knowledge;
        Session(long readyAt) { this.readyAt = readyAt; }
    }
}
