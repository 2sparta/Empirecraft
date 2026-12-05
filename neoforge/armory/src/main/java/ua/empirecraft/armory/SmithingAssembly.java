package ua.empirecraft.armory;
import net.minecraft.core.registries.BuiltInRegistries;

import com.otectus.immersivesmithing.api.event.ItemSmithedEvent;
import com.otectus.immersivesmithing.api.ImmersiveSmithingAPI;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraft.resources.ResourceLocation;
import com.otectus.immersivesmithing.registry.ModBlocks;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;


@net.neoforged.fml.common.EventBusSubscriber(modid = Armory.ID)
public final class SmithingAssembly {
    private SmithingAssembly() {}

    public static Block anvil() {
        return ModBlocks.SMITHS_ANVIL.get();
    }

    public static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            ImmersiveSmithingAPI.registerRecipeGate((player, recipe) -> {
                if (!(recipe.resultItem() instanceof PartItem part)) return Optional.empty();
                var pattern = Armory.PATTERNS.get(part.form).get();
                if (player.getInventory().contains(new ItemStack(pattern))) return Optional.empty();
                return Optional.of(Component.translatable("armory.smithing_pattern", pattern.getDescription()));
            });
            ImmersiveSmithingAPI.registerMeltVeto(stack -> {
                boolean unmelted = stack.getTags().anyMatch(tag -> {
                    var id = tag.location();
                    return id.getNamespace().equals("forge") && (id.getPath().equals("raw_materials")
                        || id.getPath().startsWith("raw_materials/") || id.getPath().startsWith("storage_blocks/raw_"));
                });
                return unmelted ? Optional.of(Component.translatable("armory.smelt_in_tfc")) : Optional.empty();
            });
        });
    }


    @SubscribeEvent
    public static void finished(ItemSmithedEvent event) {
        if (event.getItem().getItem() instanceof PartItem) {
            // The station only issues a part once its native shaping and quenching is complete.
            var stack = event.getItem();
            Parts.work(stack,"ForgingQuality",Parts.QUALITY.get(event.getQuality().quality().ordinal()));
            Parts.work(stack,Parts.TREATMENT,2);
        }
    }
}
