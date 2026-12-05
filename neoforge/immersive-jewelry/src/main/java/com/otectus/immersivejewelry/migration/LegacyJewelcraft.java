package com.otectus.immersivejewelry.migration;

import net.minecraft.core.RegistryAccess;
import com.otectus.immersivejewelry.ImmersiveJewelry;
import com.otectus.immersivejewelry.api.gem.GemDamage;
import com.otectus.immersivejewelry.util.Stacks;
import com.otectus.immersivejewelry.api.gem.GemData;
import com.otectus.immersivejewelry.api.jewelry.JewelryData;
import com.otectus.immersivejewelry.api.jewelry.JewelryNbt;
import com.otectus.immersivejewelry.api.jewelry.MetalRef;
import com.otectus.immersivejewelry.config.CommonConfig;
import com.otectus.immersivejewelry.data.JewelryDefinitions;
import com.otectus.immersivejewelry.data.gem.GemDefinition;
import com.otectus.immersivejewelry.item.JewelryItem;
import com.otectus.immersivejewelry.quality.Workmanship;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Jewelcraft Reforged migration (spec 50). Jewelcraft Reforged used the {@code jewelcraft} namespace with four modular
 * wearable ids, the Jeweler's Bench (block, item, POI) and the Jeweler profession.
 * <ul>
 *   <li>Old {@code jewelcraft:*} ids are not aliased on 1.21.1: NeoForge has no registry aliases and no missing-mapping
 *   event, and the world is recreated for this version.</li>
 *   <li>{@link #convertInPlace} turns the legacy {@code JewelcraftMaterials} compound into Immersive Jewelry data the
 *   first time a stack is read. Names, enchantments and other NBT are untouched; the old compound is kept under
 *   {@code immersive_jewelry.Legacy}, so its inset item can be given back when the stone is removed.</li>
 * </ul>
 * The decorative jewelry box has no successor and becomes a chest. Nothing is ever deleted.
 */
public final class LegacyJewelcraft {
    public static final String NAMESPACE = "jewelcraft";
    public static final String LEGACY_TAG = "JewelcraftMaterials";
    public static final float DEFAULT_QUALITY = 0.65F;

    /** Old {@code JewelcraftMaterials.metal} values to the definitions' metal ids. */
    private static final Map<String, String> METALS = Map.ofEntries(
            Map.entry("silver", "silver"), Map.entry("gold", "gold"), Map.entry("copper", "copper"),
            Map.entry("electrum", "electrum"), Map.entry("bronze", "bronze"), Map.entry("steel", "steel"),
            Map.entry("platinum", "platinum"), Map.entry("titanium", "titanium"));
    /** Old gem ids to the definitions' gem ids. */
    private static final Map<String, String> GEMS = Map.ofEntries(
            Map.entry("diamond", "diamond"), Map.entry("emerald", "emerald"), Map.entry("ruby", "ruby"),
            Map.entry("sapphire", "sapphire"), Map.entry("topaz", "topaz"), Map.entry("amethyst", "amethyst"),
            Map.entry("lapis", "lapis_lazuli"));

    /*
     * Forge's registry aliases and MissingMappingsEvent made old {@code jewelcraft:*} ids resolve to the new ones. NeoForge
     * 1.21 has neither, and the world is being recreated for 1.21.1 anyway, so no mapping is published: a world that still
     * holds the old ids is not carried over. The item data conversion below stays — it works on stacks that exist now.
     */

    // ------------------------------------------------------------------------------------------------ item data

    /** Converts a legacy piece's data on the stack, writing the result back. Idempotent: a stack that already has Immersive
     *  Jewelry data is left alone. */
    public static void convertInPlace(JewelryItem item, ItemStack stack) {
        CompoundTag tag = Stacks.tag(stack);
        if (!tag.contains(LEGACY_TAG, Tag.TAG_COMPOUND)) return;
        convertInPlace(item, tag);
        Stacks.setTag(stack, tag);
    }

    /** Converts a legacy piece's tag in place. Idempotent: a tag that already has Immersive Jewelry data is left alone. */
    public static void convertInPlace(JewelryItem item, CompoundTag tag) {
        if (!tag.contains(LEGACY_TAG, Tag.TAG_COMPOUND) || tag.contains(JewelryNbt.ROOT, Tag.TAG_COMPOUND)) return;
        if (!CommonConfig.get(CommonConfig.ENABLE_LEGACY_CONVERSION)) return;
        CompoundTag legacy = tag.getCompound(LEGACY_TAG);
        JewelryData data = convert(item.form(), legacy);
        CompoundTag root = data.save();
        root.put("Legacy", legacy.copy());
        root.putInt("Version", JewelryNbt.VERSION);
        tag.put(JewelryNbt.ROOT, root);
        tag.remove(LEGACY_TAG);
        if (CommonConfig.get(CommonConfig.DEBUG_LOGGING)) {
            ImmersiveJewelry.LOGGER.info("Converted legacy Jewelcraft {} ({} / {})", item.form(), legacy.getString("metal"), legacy.getString("gem"));
        }
    }

    public static JewelryData convert(ResourceLocation form, CompoundTag legacy) {
        MetalRef metal = MetalRef.of(metalId(legacy.getString("metal")));
        ResourceLocation gemId = gemId(legacy);
        float q = DEFAULT_QUALITY;
        GemData stone = new GemData(gemId, 1F, 1F, q, 0.2F, ImmersiveJewelry.id("round"), q, GemDamage.NONE, 1F);
        return new JewelryData(form, metal, List.of(stone), null, ImmersiveJewelry.id("polished"), q, q,
                Workmanship.compute(q, q, q), 1F, 0, Set.of(), null, true, null);
    }

    public static ResourceLocation metalId(String legacy) {
        String mapped = METALS.get(legacy);
        ResourceLocation id = ResourceLocation.tryParse(mapped != null ? mapped : "forge:" + legacy);
        return id != null ? id : ResourceLocation.fromNamespaceAndPath("minecraft", "iron");
    }

    /** The gem the legacy inset item is a source of, else the legacy gem name mapped, else {@code forge:<name>}. */
    public static ResourceLocation gemId(CompoundTag legacy) {
        if (legacy.contains("inset", Tag.TAG_COMPOUND)) {
            ItemStack inset = Stacks.parse(RegistryAccess.EMPTY, legacy.getCompound("inset"));
            GemDefinition gem = JewelryDefinitions.server().gemForSource(inset);
            if (gem != null) return gem.id();
        }
        String name = legacy.getString("gem");
        String mapped = GEMS.get(name);
        ResourceLocation id = ResourceLocation.tryParse(mapped != null ? mapped : "forge:" + name);
        return id != null ? id : ImmersiveJewelry.id("diamond");
    }

    /** The original inset item of a converted piece, if one was recorded. */
    public static ItemStack legacyInset(ItemStack piece) {
        CompoundTag root = JewelryNbt.root(piece);
        if (root == null || !root.contains("Legacy", Tag.TAG_COMPOUND)) return ItemStack.EMPTY;
        CompoundTag legacy = root.getCompound("Legacy");
        if (!legacy.contains("inset", Tag.TAG_COMPOUND)) return ItemStack.EMPTY;
        ItemStack inset = Stacks.parse(RegistryAccess.EMPTY, legacy.getCompound("inset"));
        if (!inset.isEmpty()) inset.setCount(1);
        return inset;
    }

    private LegacyJewelcraft() {}
}
