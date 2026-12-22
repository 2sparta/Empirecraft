package ua.empirecraft.diplomacy.client;

import net.minecraft.client.Minecraft;
import ua.empirecraft.diplomacy.DocView;

/** Entry points for the server's messages; only ever loaded on the client. */
public final class ClientHooks {
    private ClientHooks() {}

    public static void signature(byte[] ink) {
        Minecraft.getInstance().setScreen(new SignatureScreen(ink));
    }

    public static void document(DocView view) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof DocumentScreen open && open.id().equals(view.id())) open.update(view);
        else mc.setScreen(new DocumentScreen(view));
    }
}
