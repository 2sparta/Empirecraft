package ua.empirecraft.diplomacy;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The name people see: over a head, in the chat and in the list of players it is the name of the hero with the game
 * nick in brackets, «Філіп 3 (2sparta)». The nick always stays there, so nobody can pass for somebody else.
 */
public final class Nameplates {
    /** The client's own copy, filled by the server: a client draws the plates by itself. */
    private static final Map<UUID, String> SEEN = new ConcurrentHashMap<>();

    private Nameplates() {}

    /** Client side. An empty name brings the nick back. */
    public static void learn(Map<UUID, String> names) {
        names.forEach((player, name) -> {
            if (name.isEmpty()) SEEN.remove(player);
            else SEEN.put(player, name);
        });
    }

    static void name(PlayerEvent.NameFormat event) {
        UUID player = event.getEntity().getUUID();
        String name = event.getEntity().level().isClientSide ? SEEN.getOrDefault(player, "") : People.shown(player);
        if (!name.isEmpty()) event.setDisplayname(plate(name, event.getUsername()));
    }

    static void tab(PlayerEvent.TabListNameFormat event) {
        String name = People.shown(event.getEntity().getUUID());
        if (!name.isEmpty()) event.setDisplayName(plate(name, event.getEntity().getName()));
    }

    private static Component plate(String name, Component nick) {
        return Component.literal(name).append(" (").append(nick).append(")");
    }

    static void joined(ServerPlayer player) {
        DiploData data = Papers.data();
        if (data == null) return;
        Map<UUID, String> all = new HashMap<>();
        data.people.keySet().forEach(one -> all.put(one, People.shown(one)));
        send(player, all);
        refresh(player.getUUID());
    }

    /** The name changed: everybody in the game sees the new one at once. */
    static void refresh(UUID who) {
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        ServerPlayer player = server.getPlayerList().getPlayer(who);
        if (player == null) return;
        player.refreshDisplayName();
        player.refreshTabListName();
        Map<UUID, String> one = Map.of(who, People.shown(who));
        for (ServerPlayer other : server.getPlayerList().getPlayers()) send(other, one);
    }

    private static void send(ServerPlayer to, Map<UUID, String> names) {
        if (!names.isEmpty() && Net.reachable(to, Net.Names.TYPE)) PacketDistributor.sendToPlayer(to, new Net.Names(names));
    }
}
