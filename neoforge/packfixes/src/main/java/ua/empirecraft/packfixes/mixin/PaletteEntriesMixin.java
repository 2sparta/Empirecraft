package ua.empirecraft.packfixes.mixin;

import java.util.List;
import net.minecraft.util.CrudeIncrementalIntIdentityHashBiMap;
import net.minecraft.world.level.chunk.HashMapPalette;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.empirecraft.packfixes.PaletteEntries;

@Mixin(value=HashMapPalette.class,remap=false)
public abstract class PaletteEntriesMixin<T> {
    @Shadow @Final private CrudeIncrementalIntIdentityHashBiMap<T> values;
    @Inject(method="getEntries",at=@At("HEAD"),cancellable=true)
    private void empirecraft$denseEntries(CallbackInfoReturnable<List<T>> callback) {
        var result=PaletteEntries.dense(values);
        if(result!=null)callback.setReturnValue(result);
    }
}
