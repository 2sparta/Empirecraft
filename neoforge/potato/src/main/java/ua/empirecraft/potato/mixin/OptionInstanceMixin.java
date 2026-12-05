package ua.empirecraft.potato.mixin;

import net.minecraft.client.OptionInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.empirecraft.potato.*;

@Mixin(OptionInstance.class)
public abstract class OptionInstanceMixin<T> implements OptionKey {
    @Unique private String potato$key;
    @Unique private boolean potato$managed;

    // Every OptionInstance constructor takes the translation key as its first String.
    @ModifyVariable(method = "<init>", at = @At("HEAD"), ordinal = 0, argsOnly = true)
    private String potato$rememberKey(String key) {
        potato$key = key;
        potato$managed = key != null && RenderPolicy.KEYS.contains(key);
        return key;
    }

    @Override
    public String potato$key() {
        return potato$key;
    }

    @SuppressWarnings("unchecked")
    @Inject(method = "get", at = @At("RETURN"), cancellable = true)
    private void potato$renderValue(CallbackInfoReturnable<T> info) {
        if (!potato$managed || OriginalOptions.active()) return;
        info.setReturnValue((T) RenderPolicy.value(potato$key, info.getReturnValue(), PotatoState.enabled()));
    }
}
