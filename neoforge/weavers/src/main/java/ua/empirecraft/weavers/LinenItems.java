package ua.empirecraft.weavers;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import xox.labvorty.weaversparadise.init.WeaversParadiseCreativeTabs;
import xox.labvorty.weaversparadise.items.clothing.CapeCottonItem;
import xox.labvorty.weaversparadise.items.clothing.LongSleeveCottonItem;
import xox.labvorty.weaversparadise.items.clothing.PantsCottonItem;
import xox.labvorty.weaversparadise.items.clothing.ShirtCottonItem;
import xox.labvorty.weaversparadise.items.clothing.SkirtCottonItem;
import xox.labvorty.weaversparadise.items.materials.CottonClothItem;
import xox.labvorty.weaversparadise.items.materials.CottonPantLegItem;
import xox.labvorty.weaversparadise.items.materials.CottonSleeveLongItem;
import xox.labvorty.weaversparadise.items.materials.CottonSleeveShortItem;
import xox.labvorty.weaversparadise.items.materials.CottonSpoolItem;
import xox.labvorty.weaversparadise.items.materials.CottonUpperwearBaseButtonsItem;
import xox.labvorty.weaversparadise.items.materials.CottonUpperwearBaseItem;
import xox.labvorty.weaversparadise.utilities.WeaversUtilities;

@EventBusSubscriber(modid = "empirecraft_weavers", bus = EventBusSubscriber.Bus.MOD)
public final class LinenItems {
    private static final String NS = "weaversparadise";

    public static final Item LINEN_THREAD = new Item(new Item.Properties());
    public static final Item LINEN_SPOOL = new CottonSpoolItem();
    public static final Item LINEN_CLOTH = new CottonClothItem(0);
    public static final Item LINEN_UPPERWEAR_BASE = new CottonUpperwearBaseItem();
    public static final Item LINEN_UPPERWEAR_BASE_BUTTONS = new CottonUpperwearBaseButtonsItem();
    public static final Item LINEN_SLEEVE_SHORT = new CottonSleeveShortItem();
    public static final Item LINEN_SLEEVE_LONG = new CottonSleeveLongItem();
    public static final Item LINEN_PANT_LEG = new CottonPantLegItem();
    public static final Item SHIRT_LINEN = new ShirtCottonItem();
    public static final Item LONG_SLEEVE_LINEN = new LongSleeveCottonItem();
    public static final Item PANTS_LINEN = new PantsCottonItem();
    public static final Item SKIRT_LINEN = new SkirtCottonItem();
    public static final Item LINEN_CAPE = new CapeCottonItem();

    private LinenItems() {
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(NS, path);
    }

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        if (!event.getRegistryKey().equals(Registries.ITEM)) {
            return;
        }
        event.register(Registries.ITEM, helper -> {
            helper.register(id("linen_thread"), LINEN_THREAD);
            helper.register(id("linen_spool"), LINEN_SPOOL);
            helper.register(id("linen_cloth"), LINEN_CLOTH);
            helper.register(id("linen_upperwear_base"), LINEN_UPPERWEAR_BASE);
            helper.register(id("linen_upperwear_base_buttons"), LINEN_UPPERWEAR_BASE_BUTTONS);
            helper.register(id("linen_sleeve_short"), LINEN_SLEEVE_SHORT);
            helper.register(id("linen_sleeve_long"), LINEN_SLEEVE_LONG);
            helper.register(id("linen_pant_leg"), LINEN_PANT_LEG);
            helper.register(id("shirt_linen"), SHIRT_LINEN);
            helper.register(id("long_sleeve_linen"), LONG_SLEEVE_LINEN);
            helper.register(id("pants_linen"), PANTS_LINEN);
            helper.register(id("skirt_linen"), SKIRT_LINEN);
            helper.register(id("linen_cape"), LINEN_CAPE);
        });
    }

    private static void addQualityVariants(BuildCreativeModeTabContentsEvent event, Item item) {
        for (int q = 0; q <= 10; q++) {
            ItemStack stack = new ItemStack(item);
            final int quality = q;
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt("quality", quality));
            event.accept(stack);
        }
    }

    private static void addClothingVariants(BuildCreativeModeTabContentsEvent event, Item item) {
        List<String> variants = WeaversUtilities.dyeTypes;
        if (variants == null || variants.isEmpty()) {
            ItemStack stack = new ItemStack(item);
            CustomData.update(DataComponents.CUSTOM_DATA, stack, LinenItems::putWhiteDye);
            event.accept(stack);
            return;
        }
        for (String variant : variants) {
            ItemStack stack = new ItemStack(item);
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> putDye(tag, variant));
            event.accept(stack);
        }
    }

    private static void putWhiteDye(CompoundTag tag) {
        putDye(tag, "cotton");
    }

    private static void putDye(CompoundTag tag, String variant) {
        tag.putString("dyeTypeOne", variant);
        tag.putString("dyeTypeTwo", variant);
        tag.putInt("colorPriRedOne", 255);
        tag.putInt("colorPriGreenOne", 255);
        tag.putInt("colorPriBlueOne", 255);
        tag.putInt("colorPriRedTwo", 255);
        tag.putInt("colorPriGreenTwo", 255);
        tag.putInt("colorPriBlueTwo", 255);
        tag.putInt("colorSecRedOne", 255);
        tag.putInt("colorSecGreenOne", 255);
        tag.putInt("colorSecBlueOne", 255);
        tag.putInt("colorSecRedTwo", 255);
        tag.putInt("colorSecGreenTwo", 255);
        tag.putInt("colorSecBlueTwo", 255);
    }

    @SubscribeEvent
    public static void addToTabs(BuildCreativeModeTabContentsEvent event) {
        ResourceLocation tab = event.getTabKey().location();
        if (WeaversParadiseCreativeTabs.QUALITY_MATERIALS_TAB.getId().equals(tab)) {
            addQualityVariants(event, LINEN_CLOTH);
            addQualityVariants(event, LINEN_UPPERWEAR_BASE);
            addQualityVariants(event, LINEN_UPPERWEAR_BASE_BUTTONS);
            addQualityVariants(event, LINEN_SLEEVE_SHORT);
            addQualityVariants(event, LINEN_SLEEVE_LONG);
            addQualityVariants(event, LINEN_PANT_LEG);
            addQualityVariants(event, LINEN_SPOOL);
            event.accept(new ItemStack(LINEN_THREAD));
            return;
        }
        if (WeaversParadiseCreativeTabs.CLOTHING_TAB.getId().equals(tab)) {
            addClothingVariants(event, SHIRT_LINEN);
            addClothingVariants(event, LONG_SLEEVE_LINEN);
            addClothingVariants(event, PANTS_LINEN);
            addClothingVariants(event, SKIRT_LINEN);
            addClothingVariants(event, LINEN_CAPE);
        }
    }
}
