package ua.empirecraft.armor.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.empirecraft.armor.LayerInventory;
import ua.empirecraft.armor.LayerInventoryAccess;

/** The Curios wardrobe rebuilds its own slots on every page change; keep the armor views at the end. */
@Mixin(targets="top.theillusivec4.curios.common.inventory.container.CuriosContainer",remap=false)
public abstract class CurioMenuMixin {
    @Inject(method={"<init>","scrollToIndex"},at=@At("RETURN"),remap=false)
    private void empirecraft$attachLayers(CallbackInfo ci) {
        if((Object)this instanceof LayerInventoryAccess access) {
            LayerInventory layers=access.empirecraft$layers();
            if(layers!=null)layers.expanded(true).ensureAttached();
        }
    }
}
