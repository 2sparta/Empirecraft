package ua.empirecraft.content.mixin;

import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "com.tacz.guns.resource.manager.CommonDataManager", remap = false)
public interface TaczDataManagerAccessor {
    @Accessor("networkCache")
    Map<Object, String> empirecraft$getNetworkCache();

    @Accessor("networkCache")
    void empirecraft$setNetworkCache(Map<Object, String> cache);
}
