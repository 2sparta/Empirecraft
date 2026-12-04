package ua.empirecraft.stamina.client;

import de.maxhenkel.voicechat.api.ForgeVoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.OpenALSoundEvent;
import java.lang.reflect.Method;
import ua.empirecraft.stamina.StaminaMod;

/**
 * Simple Voice Chat plays speech through its own OpenAL sources, so the helmet reaches them through
 * the mod's OpenAL event: once Simple Voice Chat has set its own gains, ours multiplies them down.
 */
@ForgeVoicechatPlugin
public final class VoiceChatMuffle implements VoicechatPlugin {
    private static Method sourceGainGet;
    private static Method sourceGainSet;
    private static boolean looked;

    @Override
    public String getPluginId() {
        return "empirecraft_stamina";
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(OpenALSoundEvent.Post.class, this::onSound);
    }

    private void onSound(OpenALSoundEvent.Post event) {
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist != net.minecraftforge.api.distmarker.Dist.CLIENT) return;
        float factor = Muffle.voice(event.getPosition().getX(), event.getPosition().getY(), event.getPosition().getZ());
        if (factor >= 0.999f) return;
        if (!look()) return;
        try {
            int source = event.getSource();
            float gain = (float) sourceGainGet.invoke(null, source, alGain());
            sourceGainSet.invoke(null, source, alGain(), gain * factor);
        } catch (Throwable error) {
            StaminaMod.LOG.debug("Could not attenuate voice chat", error);
        }
    }

    /** OpenAL minus its constants: reflection keeps the build free of an LWJGL dependency. */
    private static boolean look() {
        if (looked) return sourceGainGet != null;
        looked = true;
        try {
            Class<?> al = Class.forName("org.lwjgl.openal.AL10");
            sourceGainGet = al.getMethod("alGetSourcef", int.class, int.class);
            sourceGainSet = al.getMethod("alSourcef", int.class, int.class, float.class);
            alGainField = al.getField("AL_GAIN").getInt(null);
        } catch (Throwable error) {
            sourceGainGet = null;
        }
        return sourceGainGet != null;
    }

    private static int alGainField;
    private static int alGain() { return alGainField; }

    public VoiceChatMuffle() {}
}
