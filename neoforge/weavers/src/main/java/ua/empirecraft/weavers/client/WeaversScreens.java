/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.world.inventory.MenuType
 *  net.neoforged.api.distmarker.Dist
 *  net.neoforged.bus.api.SubscribeEvent
 *  net.neoforged.fml.common.EventBusSubscriber
 *  net.neoforged.fml.common.EventBusSubscriber$Bus
 *  net.neoforged.neoforge.client.event.RegisterMenuScreensEvent
 */
package ua.empirecraft.weavers.client;

import net.minecraft.world.inventory.MenuType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import ua.empirecraft.weavers.WeaversTemplates;
import ua.empirecraft.weavers.client.DyemakingScreen;

@EventBusSubscriber(modid="empirecraft_weavers", bus=EventBusSubscriber.Bus.MOD, value={Dist.CLIENT})
public final class WeaversScreens {
    private WeaversScreens() {
    }

    @SubscribeEvent
    public static void register(RegisterMenuScreensEvent registerMenuScreensEvent) {
        registerMenuScreensEvent.register((MenuType)WeaversTemplates.DYEMAKING.get(), DyemakingScreen::new);
    }
}

