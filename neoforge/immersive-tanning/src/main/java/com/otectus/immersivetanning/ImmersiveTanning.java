package com.otectus.immersivetanning;

import com.mojang.logging.LogUtils;
import com.otectus.immersivetanning.network.ModNetwork;
import com.otectus.immersivetanning.registry.ModBlockEntities;
import com.otectus.immersivetanning.registry.ModBlocks;
import com.otectus.immersivetanning.registry.ModCreativeTabs;
import com.otectus.immersivetanning.registry.ModItems;
import com.otectus.immersivetanning.registry.ModLootFunctions;
import com.otectus.immersivetanning.registry.ModLootModifiers;
import com.otectus.immersivetanning.registry.ModRecipeSerializers;
import com.otectus.immersivetanning.registry.ModRecipeTypes;
import com.otectus.immersivetanning.registry.ModSounds;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.slf4j.Logger;

@Mod(ImmersiveTanning.MOD_ID)
public class ImmersiveTanning {
    public static final String MOD_ID = "immersive_tanning";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ImmersiveTanning(IEventBus modBus, ModContainer container) {
        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modBus);
        ModRecipeTypes.RECIPE_TYPES.register(modBus);
        ModRecipeSerializers.RECIPE_SERIALIZERS.register(modBus);
        ModSounds.SOUNDS.register(modBus);
        ModLootModifiers.LOOT_MODIFIERS.register(modBus);
        ModLootFunctions.LOOT_FUNCTIONS.register(modBus);
        ModCreativeTabs.TABS.register(modBus);

        container.registerConfig(ModConfig.Type.SERVER, com.otectus.immersivetanning.config.ServerConfig.SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, com.otectus.immersivetanning.config.ClientConfig.SPEC);

        modBus.addListener(this::commonSetup);
        modBus.addListener(ModNetwork::register);
        // Client-only setup lives in its own class, loaded only on the client by the @EventBusSubscriber it declares.
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
