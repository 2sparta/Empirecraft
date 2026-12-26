package ua.empirecraft.atlas.realm.client;

import java.util.UUID;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import ua.empirecraft.atlas.AtlasConfig;
import ua.empirecraft.atlas.realm.Realm;

/** Whose land the player stands on: the country's name across the screen on the way in, a word on the way out. */
public final class HereLayer implements LayeredDraw.Layer {
    /** The server may tell about a new piece of land a moment late: a change counts only after so many ticks. */
    private static final int SURE = 12;
    private static final long SHOWN = 4200, IN = 350, OUT = 900;

    private static Realm here;
    private static UUID next;
    private static int waited;
    private static boolean settled;
    private static String title = "", under = "";
    private static int color;
    private static long since;

    /** The country under the player's feet, or null. */
    public static Realm here() {
        return here;
    }

    public static void clear() {
        here = null;
        next = null;
        waited = 0;
        settled = false;
        title = "";
    }

    public static void tick(Minecraft client) {
        var player = client.player;
        Realm now = RealmBook.INSTANCE.at(client.level.dimension().location().toString(), player.chunkPosition().x, player.chunkPosition().z);
        UUID id = now == null ? null : now.id(), old = here == null ? null : here.id();
        if (java.util.Objects.equals(id, old)) {
            here = now; // the same country may have a new name or colour
            waited = 0;
            settled = true;
            return;
        }
        if (!java.util.Objects.equals(id, next)) {
            next = id;
            waited = 0;
        }
        if (++waited < SURE) return;
        waited = 0;
        Realm left = here;
        here = now;
        if (now != null) say(now.name().replace('_', ' '), now.own() ? "Ваша держава" : "Земля держави", now.color());
        else if (settled && left != null) say("Вільні землі", "Ви покинули державу «" + left.name().replace('_', ' ') + "»", 0xB9AE9C);
        settled = true;
    }

    private static void say(String what, String below, int tint) {
        title = what;
        under = below;
        color = tint;
        since = System.currentTimeMillis();
    }

    @Override
    public void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft client = Minecraft.getInstance();
        long age = System.currentTimeMillis() - since;
        if (title.isEmpty() || age > SHOWN || client.player == null || client.options.hideGui || client.screen != null || !AtlasConfig.get().landName) return;
        double shown = Math.min(1, Math.min(age / (double) IN, (SHOWN - age) / (double) OUT));
        double x = graphics.guiWidth() / 2.0, y = Math.max(58, graphics.guiHeight() * 0.24);
        double size = Math.min(17, 17 * graphics.guiWidth() * 0.8 / Math.max(1, Lettering.width(title, 17)));
        double half = Math.max(70, Lettering.width(title, size) / 2 + 26);
        int band = Brush.alpha(0xA0120A05, shown), line = Brush.alpha(0xFF000000 | color, shown);
        int clearBand = band & 0xFFFFFF, clearLine = line & 0xFFFFFF;
        double top = y - size - 9, bottom = y + 17;
        Brush.Quads quads = new Brush.Quads(graphics, null);
        for (int side = -1; side <= 1; side += 2) {
            quads.corner(x, top, 0, 0, band).corner(x, bottom, 0, 0, band).corner(x + side * half, bottom, 0, 0, clearBand).corner(x + side * half, top, 0, 0, clearBand);
            for (double at : new double[] {top, bottom}) quads.corner(x, at - 0.75, 0, 0, line).corner(x, at + 0.75, 0, 0, line)
                    .corner(x + side * half, at + 0.75, 0, 0, clearLine).corner(x + side * half, at - 0.75, 0, 0, clearLine);
        }
        quads.end();
        Lettering.draw(graphics, title, x, y, size, 0.5, Brush.alpha(0xFFF8EED6, shown), Brush.alpha(0xD8160C05, shown));
        if (shown > 0.05) graphics.drawCenteredString(client.font, under, (int) x, (int) y + 5, Brush.alpha(0xFFD9C79A, shown));
    }
}
