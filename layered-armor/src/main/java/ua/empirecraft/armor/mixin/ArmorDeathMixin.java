package ua.empirecraft.armor.mixin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.world.level.GameRules;
import ua.empirecraft.armor.LayerData;
@Mixin(value=Player.class,remap=false)
public abstract class ArmorDeathMixin {
    @Inject(remap=false,method="drop",at=@At("HEAD"),cancellable=true) private void individualDrops(CallbackInfoReturnable<ItemEntity> cir) {
        Player player=(Player)(Object)this;
        if(player.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY))return;
        LayerData.releaseInner(player);
    }
}
