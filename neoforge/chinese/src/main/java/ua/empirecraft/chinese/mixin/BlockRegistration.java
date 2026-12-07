package ua.empirecraft.chinese.mixin;

import java.util.function.Supplier;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import ua.empirecraft.chinese.RegistryAliases;

/** Drops the ancient gem ore and the armour casting table blocks. */
@Mixin(targets = "net.mirrorloong.chineseweapons.init.ChineseweaponsModBlocks", remap = false)
public class BlockRegistration {
    @SuppressWarnings("unchecked")
    @Redirect(method = "<clinit>", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/registries/DeferredRegister;register(Ljava/lang/String;Ljava/util/function/Supplier;)Lnet/neoforged/neoforge/registries/DeferredHolder;"))
    private static DeferredHolder<Block, Block> empirecraft$alias(DeferredRegister<Block> registry, String name,
            Supplier<? extends Block> factory) {
        if (RegistryAliases.aliased(name)) return RegistryAliases.block(name);
        return (DeferredHolder<Block, Block>) registry.register(name, factory);
    }
}
