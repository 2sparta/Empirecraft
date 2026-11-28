package ua.empirecraft.packfixes.mixin.client;

import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.empirecraft.packfixes.TabGuard;

/**
 * Forge validates stacks from a tab's own generator but not the ones mods add through
 * BuildCreativeModeTabContentsEvent; a count != 1 stack there crashes the creative inventory.
 */
@Mixin(targets="net.minecraft.world.item.CreativeModeTab$ItemDisplayBuilder",remap=false)
public abstract class CreativeTabStackGuardMixin {
    @Inject(method="m_246267_",at=@At("HEAD"),cancellable=true)
    private void empirecraft$dropBadStack(ItemStack stack,CreativeModeTab.TabVisibility visibility,CallbackInfo callback) {
        if(TabGuard.bad(stack)) callback.cancel();
    }
}
