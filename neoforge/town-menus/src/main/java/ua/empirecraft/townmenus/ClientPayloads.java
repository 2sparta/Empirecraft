package ua.empirecraft.townmenus;

import com.google.gson.JsonObject;

/** Client-only entry point, reached through DistExecutor so the server never loads screen classes. */
final class ClientPayloads {
    static void apply(TownMenus.Reply packet) {
        LedgerScreen.receive(packet.token(), packet.revision(), TownMenus.JSON.fromJson(packet.json(), JsonObject.class));
    }

    private ClientPayloads() {}
}
