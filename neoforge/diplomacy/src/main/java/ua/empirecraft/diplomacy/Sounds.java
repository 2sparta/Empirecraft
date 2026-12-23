package ua.empirecraft.diplomacy;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Paper, quill, wax and the archive's chest, heard by everybody near. */
public final class Sounds {
    static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, Diplomacy.MODID);
    private static final DeferredHolder<SoundEvent, SoundEvent> STAMP = sound("seal_stamp"), QUILL = sound("quill"),
            OPEN = sound("paper_open"), FOLD = sound("paper_fold"), ARCHIVE = sound("chest_archive");

    private Sounds() {}

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, SoundEvent::createVariableRangeEvent);
    }

    static void paper(ServerPlayer player) {
        play(player, OPEN.get(), 0.6f);
    }

    static void fold(ServerPlayer player) {
        play(player, FOLD.get(), 0.6f);
    }

    static void quill(ServerPlayer player) {
        play(player, QUILL.get(), 0.8f);
    }

    static void stamp(ServerPlayer player) {
        play(player, STAMP.get(), 0.9f);
    }

    public static void archive(ServerPlayer player) {
        play(player, ARCHIVE.get(), 0.8f);
    }

    private static void play(ServerPlayer player, SoundEvent sound, float volume) {
        player.serverLevel().playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, volume, 0.95f + player.getRandom().nextFloat() * 0.1f);
    }
}
