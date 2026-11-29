package ua.empirecraft.weavers;

import oshi.util.tuples.Pair;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import xox.labvorty.weaversparadise.data.tooltip_components.DyeIcon;
import xox.labvorty.weaversparadise.data.tooltip_components.DyeTypeRegistry;

public final class ClientPalette {
    public static void register() {
        for (MedievalDyes.PaletteEntry entry : MedievalDyes.PALETTE) {
            DyeTypeRegistry.registerDyeType(entry.id(),
                    new DyeIcon(MedievalDyes.resource("textures/tooltips/medieval/" + entry.id() + ".png")),
                    Component.m_237115_(entry.translation()),
                    dye -> dye.getComponent().m_6881_().m_130938_(style -> style.m_178520_(entry.base())),
                    color -> color.layer() == 1 ? 0xFF000000 | entry.base() : -1);
        }
    }

    public static Pair<Integer, Integer> clothingColor(String id, int original, int light) {
        return new Pair<>(GeneratedPalette.PATTERNS.contains(id) ? -1 : original, light);
    }

    public static ResourceLocation textile(String id, ResourceLocation texture) {
        if (!MedievalDyes.MOD.equals(texture.m_135827_()) || !GeneratedPalette.PATTERNS.contains(id)
                || !GeneratedPalette.TEXTURES.contains(texture.m_135815_())) return texture;
        return MedievalDyes.resource("textures/medieval/" + id + "/" + texture.m_135815_().substring("textures/".length()));
    }
}
