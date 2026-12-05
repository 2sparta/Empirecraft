package ua.empirecraft.packfixes;

import java.lang.reflect.Method;

import net.minecraft.client.Minecraft;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.CreativeModeTab;

/**
 * Fancy Tab Sections fills a tab from section item lists that stay empty until the
 * TagsUpdatedEvent resolves them. JEI builds its ingredient list by reading the tabs
 * before that happens, so Starcatcher items were missing from search until the tab
 * was opened once. Resolving on demand closes the gap.
 *
 * The helper uses reflection so the pack still builds when Fancy Tab Sections is not
 * on the compile classpath and keeps working if the mod is absent at runtime.
 */
public final class TabContents {
    private TabContents() {}

    private static Method refreshAllItems;
    private static boolean missing;

    public static void ensureResolved(CreativeModeTab tab) {
        if (missing) return;
        RegistryAccess access = registryAccess();
        if (access == null) return;
        try {
            Method method = refreshAllItems;
            if (method == null) {
                Class<?> internal = Class.forName("net.mcexpanded.fancytabsections.FTSInternal");
                method = internal.getMethod("refreshAllItems", RegistryAccess.class);
                refreshAllItems = method;
            }
            method.invoke(null, access);
        } catch (ReflectiveOperationException | LinkageError e) {
            missing = true;
        }
    }

    private static RegistryAccess registryAccess() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null) return minecraft.level.registryAccess();
        if (minecraft.getConnection() != null) return minecraft.getConnection().registryAccess();
        return null;
    }
}
