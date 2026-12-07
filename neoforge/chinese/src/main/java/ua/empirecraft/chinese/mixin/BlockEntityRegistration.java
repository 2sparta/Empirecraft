package ua.empirecraft.chinese.mixin;

import java.util.function.Supplier;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import ua.empirecraft.chinese.RegistryAliases;

/** The casting table block entity rides on the armory one. */
@Mixin(targets = "net.mirrorloong.chineseweapons.init.ChineseweaponsModBlockEntities", remap = false)
public class BlockEntityRegistration {
    @SuppressWarnings("unchecked")
    @Redirect(method = "<clinit>", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/registries/DeferredRegister;register(Ljava/lang/String;Ljava/util/function/Supplier;)Lnet/neoforged/neoforge/registries/DeferredHolder;"))
    private static DeferredHolder<BlockEntityType<?>, BlockEntityType<?>> empirecraft$alias(
            DeferredRegister<BlockEntityType<?>> registry, String name,
            Supplier<? extends BlockEntityType<?>> factory) {
        if (RegistryAliases.aliased(name)) return RegistryAliases.blockEntity(name);
        return (DeferredHolder<BlockEntityType<?>, BlockEntityType<?>>) registry.register(name, factory);
    }
}
