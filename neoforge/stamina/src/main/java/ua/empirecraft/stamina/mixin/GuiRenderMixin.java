package ua.empirecraft.stamina.mixin;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.empirecraft.stamina.client.StaminaClient;

/**
 * The HUD is skipped under F1, but a closed visor is a sight penalty, not decoration,
 * so it is drawn from the tail of the same method that draws the HUD.
 */
@Mixin(value = Gui.class, remap = false)
public abstract class GuiRenderMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private void empirecraft$visorOverlay(GuiGraphics graphics, DeltaTracker delta, CallbackInfo callback) {
        StaminaClient.visorOverlay(graphics);
    }
}
