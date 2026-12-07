package ua.empirecraft.corpsearmor.mixin;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ua.empirecraft.armor.LayerData;

/**
 * A dead recruit's corpse lists every armour layer as its own entry, and quick
 * loot (shift-click) puts the whole layered stack back on in one move.
 */
@Mixin(targets = "com.talhanation.recruits.compat.corpse.RecruitCorpseSpawner", remap = false)
public abstract class RecruitCorpseMixin {

    @Unique
    private static boolean empirecraft$layered(ItemStack stack) {
        return !stack.isEmpty() && LayerData.slot(stack) != null && LayerData.layered(stack);
    }

    @Inject(method = "createDeathTag", at = @At("RETURN"))
    private static void empirecraft$addLayers(AbstractRecruitEntity recruit, byte variant, CallbackInfoReturnable<CompoundTag> info) {
        CompoundTag tag = info.getReturnValue();
        ListTag equipment = tag.getList("Equipment", Tag.TAG_COMPOUND);
        ListTag extra = new ListTag();
        for (int i = 0; i < equipment.size(); i++) {
            CompoundTag piece = equipment.getCompound(i);
            ItemStack stack = ItemStack.parseOptional(recruit.registryAccess(), piece);
            if (!empirecraft$layered(stack)) continue;
            for (ItemStack inner : LayerData.pieces(stack)) {
                if (inner == stack) continue;
                Tag saved = inner.save(recruit.registryAccess());
                extra.add(saved instanceof CompoundTag compound ? compound : new CompoundTag());
            }
        }
        if (!extra.isEmpty()) {
            ListTag main = tag.getList("MainInventory", Tag.TAG_COMPOUND);
            for (Tag piece : extra) main.add(piece);
            tag.put("MainInventory", main);
        }
    }
}
