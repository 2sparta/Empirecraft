package com.otectus.immersivejewelry.util;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;

/**
 * Where Forge's {@code DistExecutor} used to be: runs client-only code only on a client, and names no client class itself, so a
 * dedicated server never loads one.
 */
public final class Side {
    public static void whenClient(Runnable action) {
        if (FMLEnvironment.dist == Dist.CLIENT) action.run();
    }

    private Side() {}
}
