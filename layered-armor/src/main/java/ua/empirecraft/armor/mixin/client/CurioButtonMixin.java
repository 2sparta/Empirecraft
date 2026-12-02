package ua.empirecraft.armor.mixin.client;

import net.minecraftforge.client.event.ScreenEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.empirecraft.armor.client.CuriosTab;

/** The Curios tab would hang over the opened layer panel, so it stays hidden until the panel is folded away. */
@Mixin(targets="top.theillusivec4.curios.client.gui.GuiEventHandler",remap=false)
public abstract class CurioButtonMixin {
    @Inject(method="onInventoryGuiInit",at=@At("RETURN"),remap=false)
    private void empirecraft$keepClearOfPanel(ScreenEvent.Init.Post event,CallbackInfo ci) {
        CuriosTab.align(event.getScreen());
    }
}
