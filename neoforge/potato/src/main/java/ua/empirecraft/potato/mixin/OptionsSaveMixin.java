package ua.empirecraft.potato.mixin;

import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.empirecraft.potato.OriginalOptions;

@Mixin(Options.class)
public abstract class OptionsSaveMixin {
    @Unique private OriginalOptions potato$token;

    /** While vanilla writes options.txt, the render policy must hand back the player's own values. */
    @Inject(method = "save", at = @At("HEAD"))
    private void potato$beforeSave(CallbackInfo info) {
        potato$token = OriginalOptions.read();
    }

    @Inject(method = "save", at = @At("RETURN"))
    private void potato$afterSave(CallbackInfo info) {
        if (potato$token != null) {
            potato$token.close();
            potato$token = null;
        }
    }
}
