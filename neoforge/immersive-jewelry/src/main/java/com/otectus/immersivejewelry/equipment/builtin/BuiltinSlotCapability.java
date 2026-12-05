package com.otectus.immersivejewelry.equipment.builtin;

import com.otectus.immersivejewelry.ImmersiveJewelry;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/** Registers the built-in slots capability (mod bus). */
@EventBusSubscriber(modid = ImmersiveJewelry.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class BuiltinSlotCapability {

    @SubscribeEvent
    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        BuiltinSlots.register(event);
    }

    private BuiltinSlotCapability() {}
}
