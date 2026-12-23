package ua.empirecraft.townyforge;

import com.google.gson.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import ua.empirecraft.townyforge.api.Rights;

/**
 * The town and nation layer the pack used to take from the Towny plugin:
 * claims, membership and protection live here, and the JourneyMap bridge reads
 * the same state through {@link #integrationSnapshot()} instead of Bukkit.
 */
@Mod(TownyForge.ID)
public final class TownyForge {
    public static final String ID = "townyforge";
    private static MinecraftServer server;
    private static long tick;

    public TownyForge(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(this::started);
        NeoForge.EVENT_BUS.addListener(this::ticking);
        NeoForge.EVENT_BUS.addListener(this::stopping);
        NeoForge.EVENT_BUS.addListener(this::chat);
        NeoForge.EVENT_BUS.addListener(TownCommands::register);
        NeoForge.EVENT_BUS.addListener(EmcDebug::register);
        NeoForge.EVENT_BUS.addListener(ClaimGuard::breakBlock);
        NeoForge.EVENT_BUS.addListener(ClaimGuard::placeBlock);
        NeoForge.EVENT_BUS.addListener(ClaimGuard::rightClick);
        NeoForge.EVENT_BUS.addListener(ClaimGuard::rightClickItem);
        NeoForge.EVENT_BUS.addListener(ClaimGuard::attack);
        NeoForge.EVENT_BUS.addListener(ClaimGuard::touch);
        NeoForge.EVENT_BUS.addListener(ClaimGuard::touchPart);
    }

    public static MinecraftServer server() {
        return server;
    }

    public static TownStore store() {
        MinecraftServer current = server;
        if (current == null) return null;
        return current.overworld().getDataStorage()
                .computeIfAbsent(new net.minecraft.world.level.saveddata.SavedData.Factory<>(
                        TownStore::new, TownStore::load), TownStore.KEY);
    }

    /** Titles ride in front of the message, so other chat mods keep the body intact. */
    private void chat(net.neoforged.neoforge.event.ServerChatEvent event) {
        TownStore store = store();
        if (store == null) return;
        Component prefix = Titles.prefix(store, event.getPlayer().getUUID());
        if (prefix.getString().isEmpty()) return;
        event.setMessage(prefix.copy().append(event.getMessage()));
    }

    private void started(ServerStartedEvent event) {
        server = event.getServer();
        ua.empirecraft.townyforge.stats.TownStats.reload();
    }

    private void stopping(ServerStoppingEvent event) {
        server = null;
        lastTaxDay = Long.MIN_VALUE; // the next world in single player has its own calendar
    }

    /** Marks a day in the market journal and collects town taxes once per in-game day. */
    private static long lastTaxDay = Long.MIN_VALUE;

    /**
     * TFC owns the calendar, so a day is whatever the pack configured — 48 real
     * minutes here. Without TFC the vanilla 24000-tick day is the fallback.
     */
    public static long calendarDay() {
        MinecraftServer current = server;
        if (current == null) return 0;
        return net.neoforged.fml.ModList.get().isLoaded("tfc")
                ? TfcSupport.calendarDay(current) : current.overworld().getDayTime() / 24000L;
    }

    private void ticking(ServerTickEvent.Post event) {
        tick++;
        if (tick % 20 != 0) return;
        TownStore store = store();
        if (store != null) {
            store.expireTreaties(System.currentTimeMillis());
            Fealty.tick(store, System.currentTimeMillis());
            Council.tick(store, System.currentTimeMillis());
            Bonds.tick(store, System.currentTimeMillis());
        }
        long day = calendarDay();
        // Town stats keep their own last day in the world save, so a restart neither skips nor repeats a day.
        ua.empirecraft.townyforge.stats.TownStats stats = ua.empirecraft.townyforge.stats.TownStats.get(event.getServer());
        if (stats.frozen == null && stats.book.lastDay != day) {
            long accrued = stats.book.accrue(day, ua.empirecraft.townyforge.stats.TownStats.settings().catchUpDays);
            stats.setDirty();
            if (accrued > 0) ua.empirecraft.townyforge.stats.TownStats.LOG.info("Town stats: {} day(s) accrued, calendar day {}", accrued, day);
        }
        if (lastTaxDay == Long.MIN_VALUE) {
            lastTaxDay = day;
            return;
        }
        if (day == lastTaxDay) return;
        lastTaxDay = day;
        Provisions.tick(store, day, Provisions.MONTH_LENGTH, event.getServer().getPlayerList().getPlayers());
        EconomyStore economy = Markets.store();
        if (store == null) return;
        if (economy != null) {
            for (TownStore.Town town : store.towns.values()) {
                if (town.tax <= 0) continue;
                for (UUID resident : town.residents) {
                    long paid = Math.min(town.tax, economy.balance(resident, EconomyStore.COIN));
                    if (paid <= 0) continue;
                    economy.debit(resident, EconomyStore.COIN, paid);
                    town.treasury += paid;
                }
            }
        }
        store.setDirty();
        long now = System.currentTimeMillis();
        for (var online : event.getServer().getPlayerList().getPlayers())
            store.lastSeen.put(online.getUUID(), now);
        // Fourteen real days without a lord hands the town to an accepted heir.
        for (TownStore.Town town : store.towns.values()) {
            Long seen = store.lastSeen.get(town.mayor);
            if (seen == null || now - seen < 14L * 24 * 3600 * 1000) continue;
            if (!town.heirAccepted) continue;
            UUID heir = town.heir;
            String name = town.name;
            if (!store.succeed(town)) continue;
            store.lastSeen.put(heir, now);
            event.getServer().getPlayerList().broadcastSystemMessage(
                    net.minecraft.network.chat.Component.literal("Місто " + name + " перейшло до спадкоємця: мер не заходив 14 діб"), false);
        }
        store.setDirty();
    }

    public static boolean mayBuild(ServerPlayer player, ServerLevel level, BlockPos pos) {
        if (player.hasPermissions(2)) return true;
        return mayBuild(player.getUUID(), level, pos);
    }

    /** Same rule for code that only has a player id: PvP, sieges, thrown impacts. */
    public static boolean mayBuild(UUID player, ServerLevel level, BlockPos pos) {
        TownStore.Town owner = townAt(level, pos);
        return owner == null || Rights.may(owner, player, Rights.Right.BUILD);
    }

    /** Tells everybody of the country who is in the game. */
    public static void tell(TownStore.Town town, String text) {
        if (server == null) return;
        for (UUID resident : town.residents) {
            ServerPlayer online = server.getPlayerList().getPlayer(resident);
            if (online != null) online.sendSystemMessage(Component.literal(text));
        }
    }

    /** The town holding this chunk, or null in the wilderness. */
    public static TownStore.Town townAt(ServerLevel level, BlockPos pos) {
        TownStore store = store();
        if (store == null) return null;
        ChunkPos chunk = new ChunkPos(pos);
        return store.townAt(level.dimension().location().toString(), chunk.x, chunk.z);
    }

    /** True when the player's nation is at war with the nation that holds this chunk. */
    public static boolean atWarWith(ServerPlayer player, ServerLevel level, BlockPos pos) {
        TownStore store = store();
        if (store == null) return false;
        TownStore.Town owner = townAt(level, pos);
        TownStore.Town mine = store.townOf(player.getUUID());
        if (owner == null || mine == null) return false;
        return store.atWar(mine.nation, owner.nation);
    }

    public static boolean isClaimed(ServerLevel level, BlockPos pos) {
        return townAt(level, pos) != null;
    }

    /**
     * Version of the {@link #integrationSnapshot()} contract. 1: towns, nations, claims.
     * 2: adds {@code residents}, nation {@code allies}/{@code enemies} and {@code spawn.y}.
     * Readers must ignore fields they do not know; fields are never renamed within a version.
     */
    public static final int SNAPSHOT_SCHEMA = 2;

    /** Towny's JSON view; the bridge and the recruits mod parse it into their own records. */
    public static String integrationSnapshot() {
        TownStore store = store();
        if (store == null) return null;
        return integrationSnapshot(store, TownyForge::playerName);
    }

    /** Name from the server profile cache, or the id when the player was never seen. */
    public static String playerName(UUID id) {
        MinecraftServer current = server;
        var cache = current == null ? null : current.getProfileCache();
        if (cache == null) return id.toString();
        return cache.get(id).map(com.mojang.authlib.GameProfile::getName).orElse(id.toString());
    }

    /** Pure form, so the JSON contract can be checked without a running server. */
    public static String integrationSnapshot(TownStore store, java.util.function.Function<UUID, String> names) {
        JsonObject root = new JsonObject();
        root.addProperty("schema", SNAPSHOT_SCHEMA);
        JsonObject towns = new JsonObject();
        for (TownStore.Town town : store.towns.values()) {
            JsonObject entry = new JsonObject();
            entry.addProperty("id", town.id.toString());
            entry.addProperty("name", town.name);
            UUID alliance = store.alliance(town);
            entry.addProperty("nation", alliance == null ? null : alliance.toString());
            entry.addProperty("mayor", town.mayor.toString());
            entry.addProperty("color", town.color == null ? "" : town.color);
            JsonObject spawn = new JsonObject();
            spawn.addProperty("dimension", town.spawnDimension);
            spawn.addProperty("x", town.spawnX);
            spawn.addProperty("y", town.spawnY);
            spawn.addProperty("z", town.spawnZ);
            entry.add("spawn", spawn);
            towns.add(town.id.toString(), entry);
        }
        root.add("towns", towns);
        JsonObject nations = new JsonObject();
        for (TownStore.Nation nation : store.nations.values()) {
            if (!store.isAlliance(nation)) continue;
            JsonObject entry = new JsonObject();
            entry.addProperty("id", nation.id.toString());
            entry.addProperty("name", nation.name);
            entry.addProperty("capital", nation.capital == null ? null : nation.capital.toString());
            entry.addProperty("color", nation.color == null ? "" : nation.color);
            JsonArray allies = new JsonArray();
            JsonArray enemies = new JsonArray();
            for (TownStore.Treaty treaty : store.treaties.values()) {
                if (!"ACTIVE".equals(treaty.status)) continue;
                UUID other = nation.id.equals(treaty.a) ? treaty.b : nation.id.equals(treaty.b) ? treaty.a : null;
                if (other == null) continue;
                if ("ALLIANCE".equals(treaty.kind)) allies.add(other.toString());
                else if ("WAR".equals(treaty.kind)) enemies.add(other.toString());
            }
            for (UUID other : store.nations.keySet())
                if (!other.equals(nation.id) && store.sameUnion(nation.id, other)) allies.add(other.toString());
            entry.add("allies", allies);
            entry.add("enemies", enemies);
            nations.add(nation.id.toString(), entry);
        }
        root.add("nations", nations);
        JsonObject residents = new JsonObject();
        for (TownStore.Town town : store.towns.values()) {
            for (UUID resident : town.residents) {
                JsonObject entry = new JsonObject();
                entry.addProperty("id", resident.toString());
                entry.addProperty("name", names.apply(resident));
                entry.addProperty("town", town.id.toString());
                entry.add("nationRanks", new JsonArray());
                residents.add(resident.toString(), entry);
            }
        }
        root.add("residents", residents);
        JsonArray claims = new JsonArray();
        for (TownStore.Town town : store.towns.values()) {
            for (String claim : town.claims) {
                String[] parts = claim.split("/");
                if (parts.length != 3) continue;
                JsonObject cell = new JsonObject();
                cell.addProperty("dimension", parts[0]);
                try {
                    cell.addProperty("x", Integer.parseInt(parts[1]));
                    cell.addProperty("z", Integer.parseInt(parts[2]));
                } catch (NumberFormatException skipped) {
                    continue;
                }
                cell.addProperty("town", town.id.toString());
                claims.add(cell);
            }
        }
        root.add("claims", claims);
        return new Gson().toJson(root);
    }

    /**
     * Feudal view: nations stand in for kingdoms, towns for baronies, and each
     * town marks its spawn as a capital or trade point on the map.
     */
    public static String feudalMap() {
        TownStore store = store();
        JsonObject root = new JsonObject();
        JsonArray estates = new JsonArray();
        JsonArray points = new JsonArray();
        if (store != null) {
            for (TownStore.Nation nation : store.nations.values()) {
                if (!store.isAlliance(nation)) continue;
                JsonObject estate = new JsonObject();
                estate.addProperty("id", "n:" + nation.id);
                estate.addProperty("name", nation.name);
                estate.addProperty("kind", nation.stage);
                estate.addProperty("parent", "");
                estates.add(estate);
            }
            for (TownStore.Province province : store.provinces.values()) {
                JsonObject estate = new JsonObject();
                estate.addProperty("id", "p:" + province.id);
                estate.addProperty("name", province.name);
                estate.addProperty("kind", province.kind);
                estate.addProperty("parent", store.isAlliance(store.nations.get(province.nation)) ? "n:" + province.nation : "");
                estates.add(estate);
            }
            for (TownStore.Town town : store.towns.values()) {
                TownStore.Province province = store.provinceOf(town.id);
                String parent = province != null ? "p:" + province.id
                        : store.alliance(town) == null ? "" : "n:" + town.nation;
                JsonObject estate = new JsonObject();
                estate.addProperty("id", "t:" + town.id);
                estate.addProperty("name", town.name);
                estate.addProperty("kind", "BARONY");
                estate.addProperty("parent", parent);
                estates.add(estate);
                JsonObject point = new JsonObject();
                point.addProperty("estate", "t:" + town.id);
                point.addProperty("kind", town.market ? "trade" : "capital");
                point.addProperty("world", town.spawnDimension);
                point.addProperty("x", (int) Math.floor(town.spawnX));
                point.addProperty("z", (int) Math.floor(town.spawnZ));
                point.addProperty("name", town.name);
                points.add(point);
            }
        }
        root.add("estates", estates);
        root.add("points", points);
        return new Gson().toJson(root);
    }
}
