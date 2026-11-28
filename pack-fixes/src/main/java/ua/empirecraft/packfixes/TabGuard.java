package ua.empirecraft.packfixes;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.item.ItemStack;

/** Reports creative-tab stacks Forge lets through unvalidated, so the offending mod can be named. */
public final class TabGuard {
    private static final Set<String> SEEN = ConcurrentHashMap.newKeySet();

    private TabGuard() {}

    public static boolean bad(ItemStack stack) {
        if (stack == null) return false;
        int count = stack.getCount();
        if (count == 1) return false;
        String key = stack.getItem() + "#" + count + "@" + stack.getTag();
        if (SEEN.add(key)) {
            System.out.println("[Empirecraft TabGuard] dropped creative-tab stack item=" + stack.getItem()
                + " count=" + count + " nbt=" + stack.getTag());
        }
        return true;
    }
}
