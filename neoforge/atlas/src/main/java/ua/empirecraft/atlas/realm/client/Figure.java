package ua.empirecraft.atlas.realm.client;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.player.PlayerModelPart;
import ua.empirecraft.atlas.realm.Realm;

/** The head of a country or the holder of a place drawn as a player, with their own skin even when they are not in the game. */
final class Figure {
    private Figure() {}

    private static final class Doll extends RemotePlayer {
        private final GameProfile profile;

        Doll(ClientLevel level, GameProfile profile) {
            super(level, profile);
            this.profile = profile;
            setPos(0, -4096, 0); // far from everybody: no name over the head
            setNoGravity(true);
        }

        @Override
        public PlayerSkin getSkin() {
            var connection = Minecraft.getInstance().getConnection();
            PlayerInfo online = connection == null ? null : connection.getPlayerInfo(profile.getId());
            return online != null ? online.getSkin() : Minecraft.getInstance().getSkinManager().getInsecureSkin(profile);
        }

        @Override
        public boolean isModelPartShown(PlayerModelPart part) {
            return true;
        }

        @Override
        public boolean shouldShowName() {
            return false;
        }
    }

    private static Doll doll;
    private static UUID who;
    private static String skin = "";

    static void draw(GuiGraphics graphics, Realm.Person person, int left, int top, int right, int bottom, int scale, float mouseX, float mouseY) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        if (doll == null || doll.level() != level || !person.id().equals(who) || !skin.equals(person.skin())) {
            GameProfile profile = new GameProfile(person.id(), person.nick().isEmpty() ? "?" : person.nick());
            if (!person.skin().isEmpty()) profile.getProperties().put("textures",
                    person.signature().isEmpty() ? new Property("textures", person.skin()) : new Property("textures", person.skin(), person.signature()));
            doll = new Doll(level, profile);
            who = person.id();
            skin = person.skin();
        }
        InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, left, top, right, bottom, scale, 0.0625F, mouseX, mouseY, doll);
    }

    static void clear() {
        doll = null;
        who = null;
    }
}
