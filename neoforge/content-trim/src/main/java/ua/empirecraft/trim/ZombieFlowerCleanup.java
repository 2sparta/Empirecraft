package ua.empirecraft.trim;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.level.ChunkEvent;

/** The spawn mod is ARR, so its zombified flowers are removed from the world instead of from its code. */
final class ZombieFlowerCleanup {
    private static final Block ZOMBIFIED_FLOWER = BuiltInRegistries.BLOCK.get(
        ResourceLocation.fromNamespaceAndPath("spawn", "zombified_flower")
    );

    private ZombieFlowerCleanup() {
    }

    static void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel().isClientSide() || ZOMBIFIED_FLOWER == Blocks.AIR) {
            return;
        }
        var chunk = event.getChunk();
        var sections = chunk.getSections();
        for (int index = 0; index < sections.length; index++) {
            var section = sections[index];
            if (section == null || section.hasOnlyAir() || !section.getStates().maybeHas(state -> state.is(ZOMBIFIED_FLOWER))) {
                continue;
            }
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        BlockState state = section.getStates().get(x, y, z);
                        if (state.is(ZOMBIFIED_FLOWER)) {
                            section.setBlockState(x, y, z, Blocks.AIR.defaultBlockState(), false);
                        }
                    }
                }
            }
        }
    }
}
