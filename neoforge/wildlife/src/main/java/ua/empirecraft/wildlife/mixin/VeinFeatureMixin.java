package ua.empirecraft.wildlife.mixin;

import java.util.ArrayList;
import java.util.List;
import net.dries007.tfc.world.feature.vein.IVein;
import net.dries007.tfc.world.feature.vein.IVeinConfig;
import net.dries007.tfc.world.feature.vein.VeinFeature;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.empirecraft.wildlife.Districts;
import ua.empirecraft.wildlife.WorldGates;

/** Our veins start only in chunks of a mining district, the richer the district the more often. */
@Mixin(value = VeinFeature.class, remap = false)
public abstract class VeinFeatureMixin {
    @Shadow
    protected abstract IVein createVein(WorldGenerationContext context, int x, int z, RandomSource random, IVeinConfig config);

    /** Far from every district of the ore there is nothing to look for: this also spares most of the work. */
    @Inject(method = "getNearbyVeins", at = @At("HEAD"), cancellable = true)
    private void empirecraft$nothingNear(WorldGenLevel level, WorldGenerationContext context, ChunkPos pos, int radius,
                                         IVeinConfig config, CallbackInfoReturnable<List<IVein>> result) {
        int ore = WorldGates.oreOf(config);
        if (ore >= 0 && !Districts.near(ore, pos.x, pos.z)) result.setReturnValue(new ArrayList<>(0));
    }

    @Inject(method = "getVeinsAtChunk", at = @At("HEAD"), cancellable = true)
    private void empirecraft$byRichness(WorldGenLevel level, WorldGenerationContext context, int x, int z, List<IVein> veins,
                                        IVeinConfig config, CallbackInfo info) {
        int ore = WorldGates.oreOf(config);
        if (ore < 0) return;
        info.cancel();
        float richness = Districts.richness(ore, x, z);
        if (richness <= 0) return;
        // mixed first: with TFC's plain seeds the first float hardly differs between neighbouring chunks
        RandomSource random = new XoroshiroRandomSource(
                RandomSupport.mixStafford13(level.getSeed() ^ x * 61728364132L),
                RandomSupport.mixStafford13(config.config().seed() ^ z * 16298364123L));
        if (random.nextFloat() * config.config().rarity() < richness) veins.add(createVein(context, x << 4, z << 4, random, config));
    }
}
