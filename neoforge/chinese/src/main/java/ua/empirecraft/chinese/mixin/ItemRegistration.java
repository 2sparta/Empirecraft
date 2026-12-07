package ua.empirecraft.chinese.mixin;

import java.util.function.Supplier;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import ua.empirecraft.chinese.RegistryAliases;

/** Replaces the removed Chinese Weapons items with the pack's own entries. */
@Mixin(targets = "net.mirrorloong.chineseweapons.init.ChineseweaponsModItems", remap = false)
public class ItemRegistration {
    @SuppressWarnings("unchecked")
    @Redirect(method = "<clinit>", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/registries/DeferredRegister;register(Ljava/lang/String;Ljava/util/function/Supplier;)Lnet/neoforged/neoforge/registries/DeferredHolder;"))
    private static DeferredHolder<Item, Item> empirecraft$alias(DeferredRegister<Item> registry, String name,
            Supplier<? extends Item> factory) {
        if (RegistryAliases.aliased(name)) return RegistryAliases.item(name);
        return (DeferredHolder<Item, Item>) registry.register(name, factory);
    }
}
