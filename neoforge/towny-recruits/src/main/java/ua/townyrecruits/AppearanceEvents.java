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
    private static final ModConfigSpec.DoubleValue HEIGHT = BUILDER.defineInRange("differentHeightChance", 0.3, 0.0, 1.0);
    private static final ModConfigSpec.DoubleValue TONE = BUILDER.defineInRange("otherToneChance", 0.08, 0.0, 1.0);
    static final ModConfigSpec CONFIG = BUILDER.build();
    private static final Appearance LOOKS = new Appearance();
    private static final ResourceLocation HEIGHT_ID = ResourceLocation.fromNamespaceAndPath("townyrecruits", "height");

    @SubscribeEvent
    public static void joined(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof AbstractRecruitEntity recruit)) return;
        var data = recruit.getPersistentData();
        int skin = data.getInt("TRSkin");
        if (!data.contains("TRSkin") || skin < 0 || skin >= Appearance.SKIN_COUNT) {
            skin = LOOKS.skin(TONE.get());
            data.putInt("TRSkin", skin);
        }
        ((Appearance.SyncedSkin) recruit).townyrecruits$setSkin(skin);

        double scale = data.getDouble("TRHeight"); // a new key: recruits from before roll their height once
        if (!(scale >= 0.88 && scale <= 1.12)) {
            scale = LOOKS.scale(HEIGHT.get());
            data.putDouble("TRHeight", scale);
        }
        // Vanilla synchronizes SCALE and applies it to both the model and the hitbox.
        var attribute = recruit.getAttribute(Attributes.SCALE);
        if (attribute != null) {
            attribute.removeModifier(HEIGHT_ID);
            if (scale != 1.0) attribute.addTransientModifier(new AttributeModifier(
                    HEIGHT_ID, scale - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            recruit.refreshDimensions();
        }
    }
}
