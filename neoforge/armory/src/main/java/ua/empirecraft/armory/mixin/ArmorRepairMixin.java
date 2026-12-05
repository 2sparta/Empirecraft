package ua.empirecraft.armory.mixin;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RepairItemRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.empirecraft.armory.Parts;
/** Combining damaged pieces must not erase poor quality into untagged baseline armor. */
@Mixin(value=RepairItemRecipe.class,remap=false)
public abstract class ArmorRepairMixin {
    @Inject(method="assemble",at=@At("RETURN"),require=1)
    private void armory$keepRepairQuality(CraftingInput grid,HolderLookup.Provider registries,CallbackInfoReturnable<ItemStack> cir){
        var result=cir.getReturnValue();if(!(result.getItem() instanceof ArmorItem))return;ItemStack weakest=ItemStack.EMPTY;int minimum=5;
        for(int i=0;i<grid.size();i++){var s=grid.getItem(i);if(!(s.getItem() instanceof ArmorItem))continue;int quality=Parts.data(s).contains("ForgingQuality")?Parts.quality(s):2;if(quality<minimum){minimum=quality;weakest=s;}}
        if(weakest.isEmpty())return;double wear=(double)result.getDamageValue()/Math.max(1,result.getMaxDamage());
        var source=Parts.data(weakest);
        if(source.contains("ForgingQuality"))Parts.work(result,"ForgingQuality",Parts.QUALITY.get(minimum));
        if(source.contains(Parts.DATA)){var data=Parts.data(result);data.put(Parts.DATA,source.getCompound(Parts.DATA).copy());Parts.data(result,data);}
        result.setDamageValue((int)Math.floor(wear*result.getMaxDamage()));
    }
}
