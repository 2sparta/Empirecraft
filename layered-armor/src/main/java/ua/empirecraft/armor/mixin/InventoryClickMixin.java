package ua.empirecraft.armor.mixin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.empirecraft.armor.*;
@Mixin(value=AbstractContainerMenu.class,remap=false)
public abstract class InventoryClickMixin {
    @Inject(remap=false,method="m_150399_",at=@At("HEAD"),cancellable=true)
    private void armorLayers(int slot,int button,ClickType click,Player player,CallbackInfo ci){
        LayerInventory layers=((Object)this instanceof LayerInventoryAccess access)?access.empirecraft$layers():null;
        if(Wardrobe.blockOutfit((AbstractContainerMenu)(Object)this,slot,click,player)){if(player!=null)player.displayClientMessage(Wardrobe.conflict(),true);ci.cancel();return;}
        if((layers!=null&&layers.click(slot,button,click,player))||InventoryClicks.handle((AbstractContainerMenu)(Object)this,slot,button,click,player))ci.cancel();
    }
    @Inject(remap=false,method="m_6199_",at=@At("HEAD"))
    private void refreshLayers(CallbackInfo ci){if((Object)this instanceof LayerInventoryAccess access&&access.empirecraft$layers()!=null)access.empirecraft$layers().refresh();}
}
