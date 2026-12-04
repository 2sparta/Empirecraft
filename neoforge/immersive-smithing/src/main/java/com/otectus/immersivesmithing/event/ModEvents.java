package com.otectus.immersivesmithing.event;

import net.neoforged.fml.common.EventBusSubscriber;
import com.otectus.immersivesmithing.ImmersiveSmithing;
import com.otectus.immersivesmithing.api.ImmersiveSmithingAPI;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.InterModProcessEvent;

/** Startup events (mod bus). */
@EventBusSubscriber(modid = ImmersiveSmithing.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class ModEvents {

    @SubscribeEvent
    public static void onProcessIMC(InterModProcessEvent event) {
        ImmersiveSmithingAPI.processIMC(event);
    }

    /** Automation access to the forge and trough, replacing the Forge capability providers. */
    @SubscribeEvent
    public static void onRegisterCapabilities(net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,
                com.otectus.immersivesmithing.registry.ModBlockEntities.SMITHS_FORGE.get(),
                (be, side) -> be.itemHandler(side));
        event.registerBlockEntity(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK,
                com.otectus.immersivesmithing.registry.ModBlockEntities.SMITHS_TROUGH.get(),
                (be, side) -> be.fluidHandler());
    }

    private ModEvents() {}
}
