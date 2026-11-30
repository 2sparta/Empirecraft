package ua.empirecraft.weavers;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;
import xox.labvorty.weaversparadise.items.clothing.CapeCottonItem;
import xox.labvorty.weaversparadise.items.clothing.LongSleeveCottonItem;
import xox.labvorty.weaversparadise.items.clothing.PantsCottonItem;
import xox.labvorty.weaversparadise.items.clothing.ShirtCottonItem;
import xox.labvorty.weaversparadise.items.clothing.SkirtCottonItem;
import xox.labvorty.weaversparadise.items.materials.CottonClothItem;
import xox.labvorty.weaversparadise.items.materials.CottonPantLegItem;
import xox.labvorty.weaversparadise.items.materials.CottonSleeveLongItem;
import xox.labvorty.weaversparadise.items.materials.CottonSleeveShortItem;
import xox.labvorty.weaversparadise.items.materials.CottonUpperwearBaseButtonsItem;
import xox.labvorty.weaversparadise.items.materials.CottonUpperwearBaseItem;

public final class LinenItems {
    private static RegistryObject<Item> cloth;
    private static final List<RegistryObject<Item>> materials = new ArrayList<>();
    private static final List<RegistryObject<Item>> clothes = new ArrayList<>();

    private LinenItems() {}

    public static void register(DeferredRegister<Item> items) {
        add(items, materials, "linen_thread", () -> new Item(new Item.Properties()));
        add(items, materials, "linen_spool", () -> new Item(new Item.Properties()));
        cloth = add(items, materials, "linen_cloth", CottonClothItem::new);
        add(items, materials, "linen_upperwear_base", CottonUpperwearBaseItem::new);
        add(items, materials, "linen_upperwear_base_buttons", CottonUpperwearBaseButtonsItem::new);
        add(items, materials, "linen_sleeve_short", CottonSleeveShortItem::new);
        add(items, materials, "linen_sleeve_long", CottonSleeveLongItem::new);
        add(items, materials, "linen_pant_leg", CottonPantLegItem::new);

        add(items, clothes, "linen_cape", LinenCape::new);
        add(items, clothes, "shirt_linen", LinenShirt::new);
        add(items, clothes, "long_sleeve_linen", LinenTunic::new);
        add(items, clothes, "pants_linen", LinenPants::new);
        add(items, clothes, "skirt_linen", LinenSkirt::new);
    }

    private static RegistryObject<Item> add(DeferredRegister<Item> items, List<RegistryObject<Item>> tab,
                                            String id, Supplier<Item> type) {
        RegistryObject<Item> item = items.register(id, type);
        tab.add(item);
        return item;
    }

    public static void addMaterials(CreativeModeTab.Output output) {
        materials.forEach(item -> output.m_246342_(item.get().m_7968_()));
    }

    public static void addClothes(CreativeModeTab.Output output) {
        clothes.forEach(item -> output.m_246342_(item.get().m_7968_()));
    }

    public static Item clothing(String id) {
        return clothes.stream().filter(item -> item.getId().m_135815_().equals(id)).findFirst().orElseThrow().get();
    }

    private static boolean repairs(ItemStack stack, ItemStack material) {
        return material.m_150930_(cloth.get())
                && material.m_41784_().m_128451_("quality") >= stack.m_41784_().m_128451_("quality");
    }

    private static CompoundTag natural(CompoundTag tag) {
        for (String key : tag.m_128431_()) {
            if (!key.startsWith("color")) continue;
            if (key.contains("Red")) tag.m_128405_(key, 217);
            else if (key.contains("Green")) tag.m_128405_(key, 201);
            else if (key.contains("Blue")) tag.m_128405_(key, 166);
        }
        return tag;
    }

    private static final class LinenCape extends CapeCottonItem {
        @Override public CompoundTag obtainDefault() { return natural(super.obtainDefault()); }
        @Override public boolean m_6832_(ItemStack stack, ItemStack material) { return repairs(stack, material); }
    }

    private static final class LinenShirt extends ShirtCottonItem {
        @Override public CompoundTag obtainDefault() { return natural(super.obtainDefault()); }
        @Override public boolean m_6832_(ItemStack stack, ItemStack material) { return repairs(stack, material); }
    }

    private static final class LinenTunic extends LongSleeveCottonItem {
        @Override public CompoundTag obtainDefault() { return natural(super.obtainDefault()); }
        @Override public boolean m_6832_(ItemStack stack, ItemStack material) { return repairs(stack, material); }
    }

    private static final class LinenPants extends PantsCottonItem {
        @Override public CompoundTag obtainDefault() { return natural(super.obtainDefault()); }
        @Override public boolean m_6832_(ItemStack stack, ItemStack material) { return repairs(stack, material); }
    }

    private static final class LinenSkirt extends SkirtCottonItem {
        @Override public CompoundTag obtainDefault() { return natural(super.obtainDefault()); }
        @Override public boolean m_6832_(ItemStack stack, ItemStack material) { return repairs(stack, material); }
    }
}
