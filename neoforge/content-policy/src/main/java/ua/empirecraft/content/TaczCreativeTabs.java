package ua.empirecraft.content;

import com.tacz.guns.api.item.GunTabType;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.api.item.gun.AbstractGunItem;
import com.tacz.guns.item.AmmoItem;
import com.tacz.guns.item.AttachmentItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;

/** The single TACZ creative tab that receives every gun, attachment and ammo entry. */
public final class TaczCreativeTabs {
    public static DeferredHolder<CreativeModeTab, CreativeModeTab> OTHER;

    private TaczCreativeTabs() {
    }

    public static void fill(CreativeModeTab.Output output) {
        for (GunTabType type : GunTabType.values()) {
            for (ItemStack stack : AbstractGunItem.fillItemCategory(type)) {
                output.accept(stack);
            }
        }
        for (AttachmentType type : AttachmentType.values()) {
            if (type == AttachmentType.NONE) {
                continue;
            }
            for (ItemStack stack : AttachmentItem.fillItemCategory(type)) {
                output.accept(stack);
            }
        }
        for (ItemStack stack : AmmoItem.fillItemCategory()) {
            output.accept(stack);
        }
    }
}
