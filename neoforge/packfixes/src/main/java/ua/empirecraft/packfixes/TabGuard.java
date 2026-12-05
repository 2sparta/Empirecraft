package ua.empirecraft.packfixes;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;

/** Reports creative-tab stacks left unvalidated by the contributing mod, so the offender can be named. */
public final class TabGuard {
    private static final Set<String> SEEN = ConcurrentHashMap.newKeySet();

    private TabGuard() {}

    public static boolean bad(ItemStack stack) {
        if (stack == null) return false;
        int count = stack.getCount();
        if (count == 1) return false;
        var data = stack.get(DataComponents.CUSTOM_DATA);
        String key = stack.getItem() + "#" + count + "@" + (data == null ? null : data.copyTag());
        if (SEEN.add(key)) {
            System.out.println("[Empirecraft TabGuard] dropped creative-tab stack item=" + stack.getItem()
                + " count=" + count + " nbt=" + (data == null ? null : data.copyTag()));
        }
        return true;
    }
}
