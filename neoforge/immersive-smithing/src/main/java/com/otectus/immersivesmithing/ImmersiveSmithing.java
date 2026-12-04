package com.otectus.immersivesmithing;

import net.neoforged.fml.loading.FMLEnvironment;
import com.mojang.logging.LogUtils;
import com.otectus.immersivesmithing.client.ClientSetup;
import com.otectus.immersivesmithing.config.ClientConfig;
import com.otectus.immersivesmithing.config.ServerConfig;
import com.otectus.immersivesmithing.config.ServerConfigSource;
import com.otectus.immersivesmithing.network.ModNetwork;
import com.otectus.immersivesmithing.registry.ModBlockEntities;
import com.otectus.immersivesmithing.registry.ModBlocks;
import com.otectus.immersivesmithing.registry.ModCreativeTabs;
import com.otectus.immersivesmithing.registry.ModItems;
import com.otectus.immersivesmithing.registry.ModLootModifiers;
import com.otectus.immersivesmithing.registry.ModParticles;
import com.otectus.immersivesmithing.registry.ModRecipeSerializers;
import com.otectus.immersivesmithing.registry.ModRecipeTypes;
import com.otectus.immersivesmithing.registry.ModSounds;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.javafmlmod.FMLJavaModLoadingContext;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.slf4j.Logger;

@Mod(ImmersiveSmithing.MOD_ID)
public class ImmersiveSmithing {
    public static final String MOD_ID = "immersive_smithing";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ImmersiveSmithing(IEventBus modBus, net.neoforged.fml.ModContainer container) {

        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modBus);
        ModRecipeTypes.RECIPE_TYPES.register(modBus);
        ModRecipeSerializers.RECIPE_SERIALIZERS.register(modBus);
        ModSounds.SOUNDS.register(modBus);
        ModParticles.PARTICLES.register(modBus);
        ModCreativeTabs.TABS.register(modBus);
        ModLootModifiers.LOOT_MODIFIERS.register(modBus);

        // Used by built-in data before any datapack loads, so it is registered with the mod.
        net.neoforged.neoforge.common.crafting.CraftingHelper.register(com.otectus.immersivesmithing.compat.ModVersionCondition.Serializer.INSTANCE);

        container.registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);

        modBus.addListener(ModNetwork::register);
        modBus.addListener(ImmersiveSmithing::onConfigReloading);
        if (FMLEnvironment.dist.isClient()) { ClientSetup.init(modBus); }
    }


    /**
     * Forge's file watcher reloaded the world's server config on its own thread (world mode applies the values live, as
     * before). Only logged: recipe and integration options take effect with the rebuild of {@code /immersivesmithing reload}.
     */
    private static void onConfigReloading(final ModConfigEvent.Reloading event) {
        ModConfig config = event.getConfig();
        if (config.getType() != ModConfig.Type.SERVER || !config.getModId().equals(MOD_ID) || ServerLifecycleHooks.getCurrentServer() == null) return;
        if (ServerConfigSource.mode() == ServerConfigSource.Mode.SHARED) {
            LOGGER.info("Immersive Smithing: {} changed, but it is inactive: the shared file {} is in use",
                    config.getFileName(), ServerConfigSource.sharedPath());
        } else {
            LOGGER.info("Immersive Smithing: {} changed; run /immersivesmithing reload to apply recipe and integration options",
                    config.getFileName());
        }
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MOD_ID, path);
    }
}
