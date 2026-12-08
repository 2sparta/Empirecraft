package ua.empirecraft.packfixes.client;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import ua.empirecraft.packfixes.PackFixes;

/**
 * Garden Trails cocoon tooltip. KubeJS 2101 tooltips are declarative only, so the reel length
 * stored by the silk script is shown here instead of from a client script.
 */
@EventBusSubscriber(modid = PackFixes.ID, value = Dist.CLIENT)
public final class GardenTrailsTooltip {
    private static final ResourceLocation SILK_COCOONS = ResourceLocation.fromNamespaceAndPath("gardentrails", "silk_cocoons");
    private static final String LENGTH_KEY = "silk_length";
    private static final int METRES_PER_THREAD = 650;

    private GardenTrailsTooltip() {}

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (!SILK_COCOONS.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))) {
            return;
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return;
        }
        CompoundTag tag = data.copyTag();
        if (!tag.contains(LENGTH_KEY)) {
            return;
        }
        int length = tag.getInt(LENGTH_KEY);
        if (length <= 0) {
            return;
        }
        int threads = Math.max(1, Math.round(length / (float) METRES_PER_THREAD));
        List<Component> lines = event.getToolTip();
        int at = Math.min(1, lines.size());
        lines.add(at, Component.translatable("empirecraft.gardentrails.cocoon_length", length).withStyle(ChatFormatting.GRAY));
        lines.add(at + 1, Component.translatable("empirecraft.gardentrails.cocoon_threads", threads).withStyle(ChatFormatting.DARK_GRAY));
    }
}
