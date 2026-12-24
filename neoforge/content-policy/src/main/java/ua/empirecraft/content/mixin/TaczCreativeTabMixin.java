package ua.empirecraft.content.mixin;

import java.util.function.Supplier;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import ua.empirecraft.content.TaczCreativeTabs;

/** Registers only TACZ's "other" creative tab; every other TACZ tab reuses it. */
@Mixin(targets = "com.tacz.guns.init.ModCreativeTabs", remap = false)
public class TaczCreativeTabMixin {
    @SuppressWarnings("unchecked")
    @Redirect(method = "<clinit>", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/registries/DeferredRegister;register(Ljava/lang/String;Ljava/util/function/Supplier;)Lnet/neoforged/neoforge/registries/DeferredHolder;"))
    private static DeferredHolder<CreativeModeTab, CreativeModeTab> empirecraft$singleTab(DeferredRegister<CreativeModeTab> registry,
            String name, Supplier<? extends CreativeModeTab> factory) {
        if ("other".equals(name)) {
            DeferredHolder<CreativeModeTab, CreativeModeTab> holder =
                    (DeferredHolder<CreativeModeTab, CreativeModeTab>) registry.register(name, factory);
            TaczCreativeTabs.OTHER = holder;
            return holder;
        }
        return TaczCreativeTabs.OTHER;
    }
}
