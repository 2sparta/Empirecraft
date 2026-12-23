package ua.empirecraft.diplomacy.client;

import net.minecraft.client.Minecraft;
import ua.empirecraft.diplomacy.DocView;

/** Entry points for the server's messages; only ever loaded on the client. */
public final class ClientHooks {
    private ClientHooks() {}

    public static void signature(byte[] ink) {
        Minecraft.getInstance().setScreen(new SignatureScreen(ink));
    }

    public static void name(String surname, String name, String patronymic) {
        Minecraft.getInstance().setScreen(new NameScreen(surname, name, patronymic));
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
