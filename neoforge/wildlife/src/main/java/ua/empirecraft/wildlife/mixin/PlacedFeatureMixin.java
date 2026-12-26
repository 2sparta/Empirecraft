package ua.empirecraft.wildlife.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.empirecraft.wildlife.Districts;
import ua.empirecraft.wildlife.Geo;
import ua.empirecraft.wildlife.Regions;
import ua.empirecraft.wildlife.WorldGates;

/** A plant grows only in its native regions, a deposit of ore lies only in the districts where that ore was mined. */
@Mixin(PlacedFeature.class)
public class PlacedFeatureMixin implements WorldGates.Gated {
    @Unique private Regions empirecraft$regions;
    @Unique private long empirecraft$ores;

    @Override
    public void empirecraft$limit(Regions regions, long ores) {
        empirecraft$regions = regions;
        empirecraft$ores = ores;
    }

    @Inject(method = "placeWithContext", at = @At("HEAD"), cancellable = true)
    private void empirecraft$onlyWhereItBelongs(PlacementContext context, RandomSource random, BlockPos pos,
                                                CallbackInfoReturnable<Boolean> result) {
        if (empirecraft$regions == null && empirecraft$ores == 0) return;
        if (context.getLevel().getLevel().dimension() != Level.OVERWORLD) return;
        if (empirecraft$regions != null && !Geo.allows(empirecraft$regions, Geo.regionAt(pos.getX(), pos.getZ()))
                || empirecraft$ores != 0 && !Districts.mined(empirecraft$ores, pos.getX() >> 4, pos.getZ() >> 4)) {
            result.setReturnValue(false);
        }
    }
}
