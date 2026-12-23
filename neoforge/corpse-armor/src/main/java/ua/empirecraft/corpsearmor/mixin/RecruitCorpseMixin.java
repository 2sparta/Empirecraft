package ua.empirecraft.corpsearmor.mixin;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import java.util.List;
import net.minecraft.core.HolderLookup;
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
 * A dead recruit's corpse lists every armour layer as its own entry. The outer piece stays in its
 * slot without the layers under it, the inner ones go to the additional items of the corpse.
 * Players need nothing of the kind: empirecraft_armor takes their layers apart before the drops.
 */
@Mixin(targets = "com.talhanation.recruits.compat.corpse.RecruitCorpseSpawner", remap = false)
public abstract class RecruitCorpseMixin {

    @Inject(method = "createDeathTag", at = @At("RETURN"))
    private static void empirecraft$separateLayers(AbstractRecruitEntity recruit, byte pose, CallbackInfoReturnable<CompoundTag> info) {
        CompoundTag death = info.getReturnValue();
        HolderLookup.Provider registries = recruit.registryAccess();
        ListTag inner = death.getList("Items", Tag.TAG_COMPOUND);
        for (String inventory : List.of("ArmorInventory", "MainInventory", "OffHandInventory")) {
            empirecraft$separate(death.getList(inventory, Tag.TAG_COMPOUND), inner, registries);
        }
        if (!inner.isEmpty()) death.put("Items", inner);
    }

    @Unique
    private static void empirecraft$separate(ListTag slots, ListTag inner, HolderLookup.Provider registries) {
        for (int i = 0; i < slots.size(); i++) {
            CompoundTag entry = slots.getCompound(i);
            ItemStack stack = ItemStack.parseOptional(registries, entry);
            if (stack.isEmpty() || !LayerData.layered(stack)) continue;
            List<ItemStack> pieces = LayerData.pieces(stack);
            CompoundTag outer = (CompoundTag) pieces.getLast().save(registries);
            outer.putInt("Slot", entry.getInt("Slot"));
            slots.set(i, outer);
            for (ItemStack piece : pieces.subList(0, pieces.size() - 1)) inner.add(piece.save(registries));
        }
    }
}
