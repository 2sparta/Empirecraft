package ua.townyrecruits;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

@EventBusSubscriber(modid = "townyrecruits", bus = EventBusSubscriber.Bus.GAME)
public final class AppearanceEvents {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    private static final ModConfigSpec.DoubleValue DWARFS = BUILDER.defineInRange("dwarfChance", 0.05, 0.0, 1.0);
    private static final ModConfigSpec.DoubleValue GIANTS = BUILDER.defineInRange("giantChance", 0.05, 0.0, 1.0);
    private static final ModConfigSpec.DoubleValue TONE = BUILDER.defineInRange("otherToneChance", 0.08, 0.0, 1.0);
    static final ModConfigSpec CONFIG = BUILDER.build();
    /** PlayerRenderer draws players at this scale; the recruit renderer does not, so at 1.0 recruits stand taller. */
    public static final double PLAYER_SCALE = 0.9375;
    private static final Appearance LOOKS = new Appearance();
    private static final ResourceLocation HEIGHT_ID = ResourceLocation.fromNamespaceAndPath("townyrecruits", "height");

    /** Hired: the recruit takes the look of the country's culture, unless it already has one of that culture's skins. */
    static void hired(AbstractRecruitEntity recruit, java.util.UUID country) {
        String culture = people(country);
        int skin = ((Appearance.SyncedSkin) recruit).townyrecruits$getSkin();
        if (!Appearance.drawn(culture) || culture.equals(Appearance.culture(skin))) return;
        skin = LOOKS.skin(culture, TONE.get());
        recruit.getPersistentData().putInt("TRSkin", skin);
        ((Appearance.SyncedSkin) recruit).townyrecruits$setSkin(skin);
    }

    /** The culture of the nearest player's country: a recruit who comes to it already looks the way it will when hired. */
    private static String nearby(AbstractRecruitEntity recruit) {
        var player = recruit.level().getNearestPlayer(recruit, 96);
        if (player == null) return "";
        return ua.empirecraft.townyforge.api.Countries.of(player.getUUID())
                .map(c -> people(c.id())).orElse("");
    }

    /** What the country's recruits look and sound like: its culture, and for a band simply bandits. */
    private static String people(java.util.UUID country) {
        return ua.empirecraft.townyforge.api.Stats.view(country).bandit() ? Appearance.BANDIT : ua.empirecraft.townyforge.api.States.of(country).culture();
    }

    @SubscribeEvent
    public static void joined(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof AbstractRecruitEntity recruit)) return;
        var data = recruit.getPersistentData();
        int skin = data.getInt("TRSkin");
        if (!data.contains("TRSkin") || skin < 0 || skin >= Appearance.SKIN_COUNT) {
            skin = LOOKS.skin(nearby(recruit), TONE.get());
            data.putInt("TRSkin", skin);
        }
        ((Appearance.SyncedSkin) recruit).townyrecruits$setSkin(skin);
        if (recruit.getOwnerUUID() != null) // cutthroats hired before bands had skins of their own
            ua.empirecraft.townyforge.api.Countries.of(recruit.getOwnerUUID()).map(ua.empirecraft.townyforge.api.Countries.Country::id)
                    .filter(c -> Appearance.BANDIT.equals(people(c))).ifPresent(c -> hired(recruit, c));

        double height = data.getDouble("TRStature"); // a new key: recruits from before roll their height once
        if (!(height >= 0.5 && height <= 1.5)) {
            height = LOOKS.height(DWARFS.get(), GIANTS.get());
            data.putDouble("TRStature", height);
            data.remove("TRHeight");
        }
        // Vanilla synchronizes SCALE and applies it to both the model and the hitbox.
        var attribute = recruit.getAttribute(Attributes.SCALE);
        if (attribute != null) {
            attribute.removeModifier(HEIGHT_ID);
            attribute.addTransientModifier(new AttributeModifier(
                    HEIGHT_ID, height * PLAYER_SCALE - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            recruit.refreshDimensions();
        }
    }
}
