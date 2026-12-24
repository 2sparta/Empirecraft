package ua.empirecraft.content.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.empirecraft.content.NetCache;

@Mixin(targets = "com.tacz.guns.resource.manager.CommonDataManager", remap = false)
public abstract class TaczDataManagerMixin {
    @Inject(method = "apply", at = @At("TAIL"))
    private void empirecraft$dropNullStubs(CallbackInfo callback) {
        TaczDataManagerAccessor accessor = (TaczDataManagerAccessor) this;
        accessor.empirecraft$setNetworkCache(NetCache.dropNullStubs(accessor.empirecraft$getNetworkCache()));
    }
}
