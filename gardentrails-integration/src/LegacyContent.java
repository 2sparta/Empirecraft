package ua.empirecraft.garden;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.dawnoftime.gardentrails.util.GTBlockStateProperties;

@Mod.EventBusSubscriber(modid = "gardentrails")
public final class LegacyContent {
    private static final TagKey<Item> RETIRED = ItemTags.create(id("empirecraft_retired"));

    private LegacyContent() {}

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath("gardentrails", name);
    }

    public static Item retiredItem() {
        return new Item(new Item.Properties());
    }

    public static boolean retiredCrop(BlockState state) {
        var name = ForgeRegistries.BLOCKS.getKey(state.m_60734_());
        return id("rice").equals(name) || id("maize").equals(name);
    }

    public static boolean retiredGrapevine(BlockState state) {
        return state.m_61143_(GTBlockStateProperties.CLIMBING_PLANT) == GTBlockStateProperties.ClimbingPlant.GRAPE;
    }

    @SubscribeEvent
    public static void rightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getItemStack().m_204117_(RETIRED)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void rightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getItemStack().m_204117_(RETIRED)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void removeRetiredProjectile(EntityJoinLevelEvent event) {
        if (id("feathered_arrow").equals(ForgeRegistries.ENTITY_TYPES.getKey(event.getEntity().m_6095_()))) {
            event.setCanceled(true);
        }
    }
}
