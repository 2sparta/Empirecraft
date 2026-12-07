package ua.empirecraft.corpsearmor;

import de.maxhenkel.corpse.corelib.death.Death;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import ua.empirecraft.armor.LayerData;

/** Shared surgery on a death record: layers become separate entries and back. */
public final class DeathOps {

    /** Replace each worn layered piece with its separate layers, outer last. */
    public static void spread(Death death) {
        NonNullList<ItemStack> armor = death.getArmorInventory();
        List<ItemStack> flat = new ArrayList<>();
        for (ItemStack worn : armor) flat.addAll(LayerData.pieces(worn));
        for (int i = 0; i < armor.size() && i < flat.size(); i++) armor.set(i, flat.get(i));
        for (int i = armor.size(); i < flat.size(); i++) death.getAdditionalItems().add(flat.get(i));
    }

    /** Fold separate layer entries back into whole layered stacks, one per slot. */
    public static void fold(Death death) {
        NonNullList<ItemStack> armor = death.getArmorInventory();
        NonNullList<ItemStack> extra = death.getAdditionalItems();
        for (int slot = 0; slot < armor.size(); slot++) {
            ItemStack worn = armor.get(slot);
            if (!LayerData.layered(worn)) continue;
            List<ItemStack> want = LayerData.pieces(worn);
            boolean took = false;
            for (int i = 0; i < extra.size() && want.size() > 1; i++) {
                ItemStack candidate = extra.get(i);
                if (LayerData.slot(candidate) != LayerData.slot(worn)) continue;
                if (LayerData.rank(candidate) >= LayerData.rank(worn)) continue;
                List<ItemStack> merged = new ArrayList<>();
                merged.add(candidate);
                for (int j = 0; j < extra.size(); j++) if (j != i) merged.add(extra.get(j));
                extra.clear();
                extra.addAll(merged.subList(1, merged.size()));
                want.add(0, candidate);
                took = true;
            }
            if (took) {
                LayerData.sort(want);
                armor.set(slot, LayerData.wrap(want));
            }
        }
    }

    private DeathOps() {}
}
