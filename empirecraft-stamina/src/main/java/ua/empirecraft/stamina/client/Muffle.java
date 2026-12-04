package ua.empirecraft.stamina.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import ua.empirecraft.stamina.StaminaConfig;
import ua.empirecraft.stamina.Visor;

/**
 * A helmet is not a wall, but it is a bucket over the ears: sounds behind the wearer and to the side
 * arrive duller, and a closed visor dulls everything. The same rule drives the voice chat plugin.
 */
public final class Muffle {
    /** How much of the sound still gets through, 0..1. */
    public static float volume(SoundInstance sound) {
        if (!StaminaConfig.MUFFLE_ENABLED.get()) return 1.0f;
        Player player = Minecraft.getInstance().player;
        if (player == null) return 1.0f;
        if (sound.getSource() == SoundSource.MASTER || sound.getSource() == SoundSource.MUSIC) return 1.0f;

        boolean closed = Visor.isClosed(player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD));
        if (player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).isEmpty()) return 1.0f;

        double reach = closed ? StaminaConfig.MUFFLE_CLOSED_VOLUME.get() : StaminaConfig.MUFFLE_OPEN_VOLUME.get();
        double behind = closed ? StaminaConfig.MUFFLE_CLOSED_REAR.get() : StaminaConfig.MUFFLE_OPEN_REAR.get();
        return (float) blend(player, sound.getX(), sound.getY(), sound.getZ(), sound.isRelative(), reach, behind);
    }

    public static float pitch(SoundInstance sound) {
        if (!StaminaConfig.MUFFLE_ENABLED.get()) return 1.0f;
        Player player = Minecraft.getInstance().player;
        if (player == null) return 1.0f;
        if (!Visor.isClosed(player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD))) return 1.0f;
        if (sound.getSource() == SoundSource.MASTER || sound.getSource() == SoundSource.MUSIC) return 1.0f;
        return StaminaConfig.MUFFLE_CLOSED_PITCH.get().floatValue();
    }

    /** Voice chat calls this with the speaker's position; relative sounds count as straight ahead. */
    public static float voice(double x, double y, double z) {
        if (!StaminaConfig.MUFFLE_ENABLED.get()) return 1.0f;
        Player player = Minecraft.getInstance().player;
        if (player == null) return 1.0f;
        boolean closed = Visor.isClosed(player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD));
        double reach = closed ? StaminaConfig.MUFFLE_CLOSED_VOLUME.get() : StaminaConfig.MUFFLE_OPEN_VOLUME.get();
        double behind = closed ? StaminaConfig.MUFFLE_CLOSED_REAR.get() : StaminaConfig.MUFFLE_OPEN_REAR.get();
        return (float) blend(player, x, y, z, false, reach, behind);
    }

    /**
     * Front keeps the full value, behind drops to the rear value, and the change happens across the
     * half circle at the sides so a sound does not jump when the wearer turns.
     */
    private static double blend(Player player, double x, double y, double z, boolean relative, double front, double rear) {
        if (relative) return front;
        Vec3 eye = player.getEyePosition();
        Vec3 direction = new Vec3(x - eye.x, y - eye.y, z - eye.z);
        if (direction.lengthSqr() < 0.01) return front;
        Vec3 look = player.getViewVector(1.0f);
        double facing = direction.normalize().dot(look);
        double behind = Math.max(0.0, Math.min(1.0, (0.2 - facing) / 1.2));
        return front + (rear - front) * behind;
    }

    private Muffle() {}
}
