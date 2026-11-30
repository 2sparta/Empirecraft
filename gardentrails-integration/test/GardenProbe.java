package ua.empirecraft.gardenprobe;

import java.util.ArrayList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.dawnoftime.gardentrails.registry.GTCreativeModeTabsRegistry;

@Mod("gardenprobe")
public final class GardenProbe {
    public GardenProbe() {
        MinecraftForge.EVENT_BUS.addListener(this::checkContent);
    }

    private void checkContent(ServerStartedEvent event) {
        var creative = new ArrayList<ItemLike>();
        GTCreativeModeTabsRegistry.addOrderedItems(creative::add);
        var listed = creative.stream().map(item -> ForgeRegistries.ITEMS.getKey(item.m_5456_())).toList();
        for (String id : new String[]{"blue_arrow", "green_arrow", "red_arrow", "rotten_arrow", "quetzal_arrow",
                "rice", "wild_grape", "grape_seeds", "maize", "wild_maize", "sake_vat", "fermented_mulberry_juice"}) {
            check(!listed.contains(key(id)), id + " absent from creative");
            var item = ForgeRegistries.ITEMS.getValue(key(id));
            check(item != null && new ItemStack(item).m_204117_(net.minecraft.tags.ItemTags.create(key("empirecraft_retired"))),
                    id + " has a legacy registry entry and retirement tag");
            if (id.endsWith("_arrow")) check(!(item instanceof ArrowItem), id + " cannot be used as ammunition");
        }
        var recipes = event.getServer().m_129894_();
        for (String id : new String[]{"cooked_rice", "seed_from_red_grape", "dried_maize_drying", "sake_fermenting", "red_arrow"}) {
            check(recipes.m_44043_(key(id)).isEmpty(), id + " recipe absent");
        }
        for (String id : new String[]{"grains_and_seeds_mix", "quetzal_offering", "silk_worm_hatchery_drying",
                "camellia_leaves_drying", "rotten_oak_sapling", "mulberry_juice"}) {
            check(recipes.m_44043_(key(id)).isPresent(), id + " recipe loaded");
        }
        for (String id : new String[]{"bon_appetit", "botanist", "two_seeds_one_pot"}) {
            check(event.getServer().m_129889_().m_136041_(key(id)) != null, id + " advancement loaded");
        }
        System.out.println("GARDEN_PROBE_PASS: retired content, replacements, creative tab, and advancements");
        event.getServer().m_7570_(false);
    }

    private static ResourceLocation key(String path) {
        return ResourceLocation.fromNamespaceAndPath("gardentrails", path);
    }

    private static void check(boolean result, String message) {
        if (!result) throw new IllegalStateException(message);
    }
}
