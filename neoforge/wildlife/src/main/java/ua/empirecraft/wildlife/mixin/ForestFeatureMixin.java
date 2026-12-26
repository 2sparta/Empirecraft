package ua.empirecraft.wildlife.mixin;

import java.util.List;
import net.dries007.tfc.util.EnvironmentHelpers;
import net.dries007.tfc.client.overworld.SolarCalculator;
import net.dries007.tfc.world.chunkdata.ChunkData;
import net.dries007.tfc.world.feature.tree.ForestConfig;
import net.dries007.tfc.world.feature.tree.ForestFeature;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.empirecraft.wildlife.Geo;
import ua.empirecraft.wildlife.WorldGates;

/** Forests are made of the trees of their region, not of every tree the climate would suit. */
@Mixin(value = ForestFeature.class, remap = false)
public class ForestFeatureMixin {
    @Inject(method = "getTrees", at = @At("RETURN"), cancellable = true)
    private void empirecraft$nativeTrees(ChunkData data, ForestConfig config, BlockPos pos, WorldGenLevel level,
                                         CallbackInfoReturnable<List<ForestConfig.Entry>> result) {
        List<ForestConfig.Entry> entries = result.getReturnValue();
        int region = Geo.regionAt(pos.getX(), pos.getZ());
        if (entries.isEmpty() || region < 0) return;
        List<ForestConfig.Entry> kept = WorldGates.nativeTrees(entries, region);
        if (kept.isEmpty()) {
            // the same reckoning as TFC's own
            float rainVariance = data.getRainVariance(pos) * (SolarCalculator.getInNorthernHemisphere(pos, level.getLevel()) ? 1 : -1);
            float temperature = EnvironmentHelpers.adjustAvgTempForElev(pos.getY(), data.getAverageSeaLevelTemp(pos));
            kept = WorldGates.nearestTrees(config, region, temperature, data.getAverageGroundwater(pos), rainVariance, pos.getY());
        }
        result.setReturnValue(kept);
    }
}
