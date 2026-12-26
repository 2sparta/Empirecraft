package ua.empirecraft.diplomacy.client;

import net.minecraft.client.Minecraft;
import ua.empirecraft.diplomacy.DocView;

/** Entry points for the server's messages; only ever loaded on the client. */
public final class ClientHooks {
    private ClientHooks() {}

    public static void signature(byte[] ink) {
        Minecraft.getInstance().setScreen(new SignatureScreen(ink));
    }

    public static void name(ua.empirecraft.diplomacy.Net.OpenName now) {
        Minecraft.getInstance().setScreen(new NameScreen(now));
    }

    public static void names(java.util.Map<java.util.UUID, String> names) {
        ua.empirecraft.diplomacy.Nameplates.learn(names);
        var level = Minecraft.getInstance().level;
        if (level != null) for (var player : level.players()) if (names.containsKey(player.getUUID())) player.refreshDisplayName();
    }

    /** Somebody shows a paper. Nothing already open is ever closed for it. */
    public static void shown(DocView view) {
        boolean free = Minecraft.getInstance().screen == null;
        if (free) document(view);
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(new ua.empirecraft.diplomacy.Net.Shown(view.id(), free));
    }

    public static void seal(byte[] seal, boolean state) {
        Minecraft.getInstance().setScreen(new SealScreen(seal, state));
    }

    public static void document(DocView view) {
        Minecraft mc = Minecraft.getInstance();
        if (view.sheet().equals("seal")) {
            mc.setScreen(new SealScreen(view.seal()));
            return;
        }
        if (view.sheet().equals("passport")) {
            if (mc.screen instanceof PassportScreen open && open.id().equals(view.id())) open.update(view);
            else mc.setScreen(new PassportScreen(view));
            return;
        }
        if (mc.screen instanceof DocumentScreen open && open.id().equals(view.id())) open.update(view);
        else mc.setScreen(new DocumentScreen(view));
    }
}
