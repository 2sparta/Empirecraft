package ua.empirecraft.forging.mixin;

import net.minecraft.core.registries.BuiltInRegistries;import java.util.Map;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(value=ItemStack.class,remap=false)
public abstract class GunNameMixin {
    private static final Map<String,Integer> EC_YEARS=Map.ofEntries(
        Map.entry("thirtyyearswar:baroque_matchlock_musket",1630),Map.entry("thirtyyearswar:baroque_wheellock_pistol",1630));
    @Inject(method="getHoverName",at=@At("RETURN"),cancellable=true)
    private void empirecraft$datedGun(CallbackInfoReturnable<Component> ci){
        var key=BuiltInRegistries.ITEM.getKey(((ItemStack)(Object)this).getItem());
        Integer year=key==null?null:EC_YEARS.get(key.toString());
        if(year!=null)ci.setReturnValue(Component.translatable("item.empirecraft_forging.dated_gun", ci.getReturnValue(), year));
    }
}
