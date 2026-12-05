package ua.empirecraft.packfixes.mixin.client;

import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.empirecraft.packfixes.TabContents;

/**
 * Fancy Tab Sections only fills a section once the tag update resolved its item list.
 * Anything that reads the tab before that (JEI) sees only placeholder slots.
 */
@Mixin(targets="net.mcexpanded.fancytabsections.FTSInternal",remap=false)
public abstract class FancyTabResolveMixin {
    @Inject(method="applyItems",at=@At("HEAD"))
    private static void empirecraft$resolveFirst(CreativeModeTab tab,CallbackInfo callback) {
        TabContents.ensureResolved(tab);
    }
}
