package ua.empirecraft.armor.mixin.client;

import net.minecraftforge.client.event.ScreenEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** One wardrobe button: the armor button opens the Curios screen, so Curios' own button is not added. */
@Mixin(targets="top.theillusivec4.curios.client.gui.GuiEventHandler",remap=false)
public abstract class CurioButtonMixin {
    @Inject(method="onInventoryGuiInit",at=@At("HEAD"),cancellable=true,remap=false)
    private void empirecraft$noSecondButton(ScreenEvent.Init.Post event,CallbackInfo ci) {
        if(event.getScreen() instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen)ci.cancel();
    }
}
