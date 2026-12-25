package ua.empirecraft.atlas;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

/** Small text helpers shared between the map screen, the minimap and the screens. */
final class AtlasText {
    private AtlasText() {
    }

    static String dimension(String id) {
        String path = id;
        int colon = path.indexOf(':');
        if (colon >= 0) {
            path = path.substring(colon + 1);
        }
        return switch (path) {
            case "overworld" -> Component.translatable("atlas.dimension.overworld").getString();
            case "the_nether" -> Component.translatable("atlas.dimension.nether").getString();
            case "the_end" -> Component.translatable("atlas.dimension.end").getString();
            default -> MapTheme.prettify(path);
        };
    }

    static String biome(Minecraft minecraft, int blockX, int blockZ) {
        if (minecraft == null || minecraft.level == null) {
            return "";
        }
        int blockY = minecraft.player != null ? minecraft.player.getBlockY() : 64;
        var holder = minecraft.level.getBiome(new BlockPos(blockX, blockY, blockZ));
        if (holder.unwrapKey().isEmpty()) {
            return "?";
        }
        String namespace = holder.unwrapKey().get().location().getNamespace();
        String path = holder.unwrapKey().get().location().getPath();
        String key = "biome." + namespace + "." + path;
        String translated = Component.translatable(key).getString();
        return translated.equals(key) ? MapTheme.prettify(path) : translated;
    }

    static String coords(int x, int y, int z) {
        return "X: " + x + "  Y: " + y + "  Z: " + z;
    }

    static String time(Level level) {
        long dayTime = level.getDayTime();
        long day = dayTime / 24000L + 1L;
        int ticks = (int) Math.floorMod(dayTime, 24000L);
        int hour = (ticks / 1000 + 6) % 24;
        int minute = (ticks % 1000) * 60 / 1000;
        return Component.translatable("atlas.time.format", day, String.format(java.util.Locale.ROOT, "%02d:%02d", hour, minute)).getString();
    }

    static String facing(float yaw) {
        int index = Math.floorMod((int) Math.round(yaw / 90.0), 4);
        return Component.translatable(switch (index) {
            case 0 -> "atlas.facing.south";
            case 1 -> "atlas.facing.west";
            case 2 -> "atlas.facing.north";
            default -> "atlas.facing.east";
        }).getString();
    }
}
