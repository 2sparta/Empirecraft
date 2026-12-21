package ua.townyrecruits.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.talhanation.recruits.client.gui.MessengerMainScreen", remap = false)
public abstract class MessengerMainScreenMixin {
    // Embargo is the final widget in setButtons. Keep both preceding buttons intact.
    @Inject(method = "setButtons()V", cancellable = true,
            slice = @Slice(from = @At(value = "FIELD", target =
                    "Lcom/talhanation/recruits/client/gui/MessengerMainScreen;BUTTON_EMBARGOES:Lnet/minecraft/network/chat/Component;")),
            at = @At(value = "INVOKE", target =
                    "Lcom/talhanation/recruits/client/gui/MessengerMainScreen;addRenderableWidget(Lnet/minecraft/client/gui/components/events/GuiEventListener;)Lnet/minecraft/client/gui/components/events/GuiEventListener;"))
    private void hideEmbargo(CallbackInfo ci) {
        ci.cancel();
    }
}
