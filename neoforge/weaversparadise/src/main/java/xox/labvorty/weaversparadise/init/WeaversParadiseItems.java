package xox.labvorty.weaversparadise.init;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemNameBlockItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredRegister.Items;
import xox.labvorty.weaversparadise.items.armor.ArmorLootboxItem;
import xox.labvorty.weaversparadise.items.armor.AstolfoCosmeticItem;
import xox.labvorty.weaversparadise.items.armor.BridgetCosmeticItem;
import xox.labvorty.weaversparadise.items.armor.ExpieCosmeticItem;
import xox.labvorty.weaversparadise.items.armor.FelixCosmeticItem;
import xox.labvorty.weaversparadise.items.armor.GabrielCosmeticItem;
import xox.labvorty.weaversparadise.items.armor.GasterCosmeticItem;
import xox.labvorty.weaversparadise.items.armor.GiselleCosmeticItem;
import xox.labvorty.weaversparadise.items.armor.GriffithCosmeticItem;
import xox.labvorty.weaversparadise.items.armor.JayaUtomoCosmeticItem;
import xox.labvorty.weaversparadise.items.armor.MikkelaCosmeticItem;
import xox.labvorty.weaversparadise.items.armor.MinosPrimeCosmeticItem;
import xox.labvorty.weaversparadise.items.armor.NikoCosmeticItem;
import xox.labvorty.weaversparadise.items.armor.RalseiCosmeticItem;
import xox.labvorty.weaversparadise.items.clothing.BellItem;
import xox.labvorty.weaversparadise.items.clothing.CapItem;
import xox.labvorty.weaversparadise.items.clothing.CapeCottonItem;
import xox.labvorty.weaversparadise.items.clothing.CapeSilkItem;
import xox.labvorty.weaversparadise.items.clothing.CapeWoolItem;
import xox.labvorty.weaversparadise.items.clothing.CatRingItem;
import xox.labvorty.weaversparadise.items.clothing.ChokerItem;
import xox.labvorty.weaversparadise.items.clothing.CottonCropTopLongSleevedItem;
import xox.labvorty.weaversparadise.items.clothing.CottonHoodieItem;
import xox.labvorty.weaversparadise.items.clothing.FishItem;
import xox.labvorty.weaversparadise.items.clothing.HandWarmersCottonItem;
import xox.labvorty.weaversparadise.items.clothing.HandWarmersSilkItem;
import xox.labvorty.weaversparadise.items.clothing.HandWarmersWoolItem;
import xox.labvorty.weaversparadise.items.clothing.HeartItem;
import xox.labvorty.weaversparadise.items.clothing.LeatherGlovesItem;
import xox.labvorty.weaversparadise.items.clothing.LongSleeveCottonItem;
import xox.labvorty.weaversparadise.items.clothing.OverallsItem;
import xox.labvorty.weaversparadise.items.clothing.PantsCottonItem;
import xox.labvorty.weaversparadise.items.clothing.PantsJeansItem;
import xox.labvorty.weaversparadise.items.clothing.PantsSilkItem;
import xox.labvorty.weaversparadise.items.clothing.PantsWoolItem;
import xox.labvorty.weaversparadise.items.clothing.PlateItem;
import xox.labvorty.weaversparadise.items.clothing.PomponHatItem;
import xox.labvorty.weaversparadise.items.clothing.PonchoItem;
import xox.labvorty.weaversparadise.items.clothing.RingItem;
import xox.labvorty.weaversparadise.items.clothing.ShirtCottonItem;
import xox.labvorty.weaversparadise.items.clothing.ShirtSilkItem;
import xox.labvorty.weaversparadise.items.clothing.SkirtCottonItem;
import xox.labvorty.weaversparadise.items.clothing.SweaterWoolItem;
import xox.labvorty.weaversparadise.items.clothing.TShirtItem;
import xox.labvorty.weaversparadise.items.clothing.TankTopItem;
import xox.labvorty.weaversparadise.items.clothing.ThighHighsCottonItem;
import xox.labvorty.weaversparadise.items.clothing.ThighHighsSilkItem;
import xox.labvorty.weaversparadise.items.clothing.ThighHighsWoolItem;
import xox.labvorty.weaversparadise.items.clothing.UshankaItem;
import xox.labvorty.weaversparadise.items.clothing.WoolHoodieItem;
import xox.labvorty.weaversparadise.items.clothing.WoolVestItem;
import xox.labvorty.weaversparadise.items.clothing.defined.DoubleSidedBlockItem;
import xox.labvorty.weaversparadise.items.dye.BottledDyeItem;
import xox.labvorty.weaversparadise.items.dye.DyeCoreItem;
import xox.labvorty.weaversparadise.items.dye.PigmentItem;
import xox.labvorty.weaversparadise.items.flags.AgenderFlagItem;
import xox.labvorty.weaversparadise.items.flags.AroaceFlagItem;
import xox.labvorty.weaversparadise.items.flags.AromanticFlagItem;
import xox.labvorty.weaversparadise.items.flags.AsexualFlagItem;
import xox.labvorty.weaversparadise.items.flags.BisexualFlagItem;
import xox.labvorty.weaversparadise.items.flags.DemiboyFlagItem;
import xox.labvorty.weaversparadise.items.flags.DemigenderFlagItem;
import xox.labvorty.weaversparadise.items.flags.DemigirlFlagItem;
import xox.labvorty.weaversparadise.items.flags.EmptyFlagItem;
import xox.labvorty.weaversparadise.items.flags.GayFlagItem;
import xox.labvorty.weaversparadise.items.flags.GenderfluidFlagItem;
import xox.labvorty.weaversparadise.items.flags.GenderqueerFlagItem;
import xox.labvorty.weaversparadise.items.flags.IntersexFlagItem;
import xox.labvorty.weaversparadise.items.flags.LesbianFlagItem;
import xox.labvorty.weaversparadise.items.flags.NonbinaryFlagItem;
import xox.labvorty.weaversparadise.items.flags.PansexualFlagItem;
import xox.labvorty.weaversparadise.items.flags.PrideFlagItem;
import xox.labvorty.weaversparadise.items.flags.TransFlagItem;
import xox.labvorty.weaversparadise.items.flags.TransfeminineFlagItem;
import xox.labvorty.weaversparadise.items.flags.TransmasculineFlagItem;
import xox.labvorty.weaversparadise.items.food.KozinakiItem;
import xox.labvorty.weaversparadise.items.instruments.MortarAndPestleItem;
import xox.labvorty.weaversparadise.items.instruments.NeedleItem;
import xox.labvorty.weaversparadise.items.instruments.NeedleWithThreadItem;
import xox.labvorty.weaversparadise.items.instruments.PestleItem;
import xox.labvorty.weaversparadise.items.instruments.WeaversShearsItem;
import xox.labvorty.weaversparadise.items.materials.ButtonItem;
import xox.labvorty.weaversparadise.items.materials.ChromaticBloomFruitItem;
import xox.labvorty.weaversparadise.items.materials.ChromaticDustItem;
import xox.labvorty.weaversparadise.items.materials.CottonBollItem;
import xox.labvorty.weaversparadise.items.materials.CottonClothItem;
import xox.labvorty.weaversparadise.items.materials.CottonPantLegItem;
import xox.labvorty.weaversparadise.items.materials.CottonSleeveLongItem;
import xox.labvorty.weaversparadise.items.materials.CottonSleeveShortItem;
import xox.labvorty.weaversparadise.items.materials.CottonSpoolItem;
import xox.labvorty.weaversparadise.items.materials.CottonUpperwearBaseButtonsItem;
import xox.labvorty.weaversparadise.items.materials.CottonUpperwearBaseItem;
import xox.labvorty.weaversparadise.items.materials.CottonUpperwearBaseZipperItem;
import xox.labvorty.weaversparadise.items.materials.EmptySpoolItem;
import xox.labvorty.weaversparadise.items.materials.JeansClothItem;
import xox.labvorty.weaversparadise.items.materials.JeansPantLegItem;
import xox.labvorty.weaversparadise.items.materials.JeansSpoolItem;
import xox.labvorty.weaversparadise.items.materials.LeatherStripsItem;
import xox.labvorty.weaversparadise.items.materials.QualityBlockItem;
import xox.labvorty.weaversparadise.items.materials.RawCottonItem;
import xox.labvorty.weaversparadise.items.materials.SilkClothItem;
import xox.labvorty.weaversparadise.items.materials.SilkPantLegItem;
import xox.labvorty.weaversparadise.items.materials.SilkSleeveLongItem;
import xox.labvorty.weaversparadise.items.materials.SilkSleeveShortItem;
import xox.labvorty.weaversparadise.items.materials.SilkSpoolItem;
import xox.labvorty.weaversparadise.items.materials.SilkUpperwearBaseButtonsItem;
import xox.labvorty.weaversparadise.items.materials.SilkUpperwearBaseItem;
import xox.labvorty.weaversparadise.items.materials.SilkUpperwearBaseZipperItem;
import xox.labvorty.weaversparadise.items.materials.WoolClothItem;
import xox.labvorty.weaversparadise.items.materials.WoolPantLegItem;
import xox.labvorty.weaversparadise.items.materials.WoolSleeveLongItem;
import xox.labvorty.weaversparadise.items.materials.WoolSleeveShortItem;
import xox.labvorty.weaversparadise.items.materials.WoolSpooltem;
import xox.labvorty.weaversparadise.items.materials.WoolUpperwearBaseButtonsItem;
import xox.labvorty.weaversparadise.items.materials.WoolUpperwearBaseItem;
import xox.labvorty.weaversparadise.items.misc.BlahajItem;
import xox.labvorty.weaversparadise.items.misc.PlayerPlushieRenameTokenItem;
import xox.labvorty.weaversparadise.items.misc.PlushieItem;
import xox.labvorty.weaversparadise.items.stencil.DirtStencilItem;
import xox.labvorty.weaversparadise.items.stencil.FlowerStencilItem;
import xox.labvorty.weaversparadise.items.stencil.StarStencilItem;
import xox.labvorty.weaversparadise.items.stencil.StencilBaseItem;
import xox.labvorty.weaversparadise.items.stencil.StencilCheckersItem;
import xox.labvorty.weaversparadise.items.stencil.StencilCheckersSmallItem;
import xox.labvorty.weaversparadise.items.stencil.StencilCrossItem;
import xox.labvorty.weaversparadise.items.stencil.StencilHalfItem;
import xox.labvorty.weaversparadise.items.stencil.StencilLinesBigItem;
import xox.labvorty.weaversparadise.items.stencil.StencilLinesSmallItem;
import xox.labvorty.weaversparadise.items.stencil.StencilLinesVerticalItem;
import xox.labvorty.weaversparadise.items.stencil.StencilPawsItem;

public class WeaversParadiseItems {
   public static final Items ITEMS = DeferredRegister.createItems("weaversparadise");
   public static final DeferredItem<Item> THIGH_HIGHS_COTTON = ITEMS.register("thigh_highs_cotton", ThighHighsCottonItem::new);
   public static final DeferredItem<Item> THIGH_HIGHS_WOOL = ITEMS.register("thigh_highs_wool", ThighHighsWoolItem::new);
   public static final DeferredItem<Item> THIGH_HIGHS_SILK = ITEMS.register("thigh_highs_silk", ThighHighsSilkItem::new);
   public static final DeferredItem<Item> HAND_WARMERS_COTTON = ITEMS.register("hand_warmers_cotton", HandWarmersCottonItem::new);
   public static final DeferredItem<Item> HAND_WARMERS_SILK = ITEMS.register("hand_warmers_silk", HandWarmersSilkItem::new);
   public static final DeferredItem<Item> HAND_WARMERS_WOOL = ITEMS.register("hand_warmers_wool", HandWarmersWoolItem::new);
   public static final DeferredItem<Item> SHIRT_COTTON = ITEMS.register("shirt_cotton", ShirtCottonItem::new);
   public static final DeferredItem<Item> SHIRT_SILK = ITEMS.register("shirt_silk", ShirtSilkItem::new);
   public static final DeferredItem<Item> LONG_SLEEVE_COTTON = ITEMS.register("long_sleeve_cotton", LongSleeveCottonItem::new);
   public static final DeferredItem<Item> SWEATER_WOOL = ITEMS.register("sweater_wool", SweaterWoolItem::new);
   public static final DeferredItem<Item> PONCHO = ITEMS.register("poncho", PonchoItem::new);
   public static final DeferredItem<Item> COTTON_CROP_TOP_LONG_SLEEVED = ITEMS.register("cotton_crop_top_long_sleeved", CottonCropTopLongSleevedItem::new);
   public static final DeferredItem<Item> T_SHIRT = ITEMS.register("t_shirt", TShirtItem::new);
   public static final DeferredItem<Item> TANK_TOP = ITEMS.register("tank_top", TankTopItem::new);
   public static final DeferredItem<Item> WOOL_VEST = ITEMS.register("wool_vest", WoolVestItem::new);
   public static final DeferredItem<Item> COTTON_HOODIE = ITEMS.register("cotton_hoodie", CottonHoodieItem::new);
   public static final DeferredItem<Item> WOOL_HOODIE = ITEMS.register("wool_hoodie", WoolHoodieItem::new);
   public static final DeferredItem<Item> PANTS_JEANS = ITEMS.register("pants_jeans", PantsJeansItem::new);
   public static final DeferredItem<Item> PANTS_COTTON = ITEMS.register("pants_cotton", PantsCottonItem::new);
   public static final DeferredItem<Item> PANTS_SILK = ITEMS.register("pants_silk", PantsSilkItem::new);
   public static final DeferredItem<Item> PANTS_WOOL = ITEMS.register("pants_wool", PantsWoolItem::new);
   public static final DeferredItem<Item> OVERALLS = ITEMS.register("overalls", OverallsItem::new);
   public static final DeferredItem<Item> COTTON_SKIRT = ITEMS.register("skirt_cotton", SkirtCottonItem::new);
   public static final DeferredItem<Item> POMPON_HAT = ITEMS.register("pompon_hat", PomponHatItem::new);
   public static final DeferredItem<Item> CAP = ITEMS.register("cap", CapItem::new);
   public static final DeferredItem<Item> USHANKA = ITEMS.register("ushanka", UshankaItem::new);
   public static final DeferredItem<Item> LEATHER_GLOVES = ITEMS.register("leather_gloves", LeatherGlovesItem::new);
   public static final DeferredItem<Item> CHOKER = ITEMS.register("choker", ChokerItem::new);
   public static final DeferredItem<Item> BELL = ITEMS.register("bell", BellItem::new);
   public static final DeferredItem<Item> HEART = ITEMS.register("heart", HeartItem::new);
   public static final DeferredItem<Item> RING = ITEMS.register("ring", RingItem::new);
   public static final DeferredItem<Item> CAT_RING = ITEMS.register("cat_ring", CatRingItem::new);
   public static final DeferredItem<Item> PLATE = ITEMS.register("plate", PlateItem::new);
   public static final DeferredItem<Item> FISH = ITEMS.register("fish", FishItem::new);
   public static final DeferredItem<Item> COTTON_CAPE = ITEMS.register("cotton_cape", CapeCottonItem::new);
   public static final DeferredItem<Item> SILK_CAPE = ITEMS.register("silk_cape", CapeSilkItem::new);
   public static final DeferredItem<Item> WOOL_CAPE = ITEMS.register("wool_cape", CapeWoolItem::new);
   public static final DeferredItem<Item> ASTOLFO_COSMETICS = ITEMS.register("astolfo_cosmetics", AstolfoCosmeticItem::new);
   public static final DeferredItem<Item> BRIDGET_COSMETICS = ITEMS.register("bridget_cosmetics", BridgetCosmeticItem::new);
   public static final DeferredItem<Item> FELIX_COSMETICS = ITEMS.register("felix_cosmetics", FelixCosmeticItem::new);
   public static final DeferredItem<Item> GRIFFITH_COSMETICS = ITEMS.register("griffith_cosmetics", GriffithCosmeticItem::new);
   public static final DeferredItem<Item> NIKO_COSMETICS = ITEMS.register("niko_cosmetics", NikoCosmeticItem::new);
   public static final DeferredItem<Item> GABRIEL_COSMETICS = ITEMS.register("gabriel_cosmetics", GabrielCosmeticItem::new);
   public static final DeferredItem<Item> GISELLE_COSMETICS = ITEMS.register("giselle_cosmetics", GiselleCosmeticItem::new);
   public static final DeferredItem<Item> MIKKELA_COSMETICS = ITEMS.register("mikkela_cosmetics", MikkelaCosmeticItem::new);
   public static final DeferredItem<Item> EXPIE_COSMETICS = ITEMS.register("expie_cosmetics", ExpieCosmeticItem::new);
   public static final DeferredItem<Item> GASTER_COSMETICS = ITEMS.register("gaster_cosmetics", GasterCosmeticItem::new);
   public static final DeferredItem<Item> RALSEI_COSMETICS = ITEMS.register("ralsei_cosmetics", RalseiCosmeticItem::new);
   public static final DeferredItem<Item> JAYA_UTOMO_COSMETICS = ITEMS.register("jaya_utomo_cosmetics", JayaUtomoCosmeticItem::new);
   public static final DeferredItem<Item> MINOS_PRIME_COSMETICS = ITEMS.register("minos_prime_cosmetics", MinosPrimeCosmeticItem::new);
   public static final DeferredItem<Item> COTTON_UPPERWEAR_BASE = ITEMS.register("cotton_upperwear_base", CottonUpperwearBaseItem::new);
   public static final DeferredItem<Item> COTTON_UPPERWEAR_BASE_BUTTONS = ITEMS.register("cotton_upperwear_base_buttons", CottonUpperwearBaseButtonsItem::new);
   public static final DeferredItem<Item> COTTON_UPPERWEAR_BASE_ZIPPER = ITEMS.register("cotton_upperwear_base_zipper", CottonUpperwearBaseZipperItem::new);
   public static final DeferredItem<Item> COTTON_SLEEVE_SHORT = ITEMS.register("cotton_sleeve_short", CottonSleeveShortItem::new);
   public static final DeferredItem<Item> COTTON_SLEEVE_LONG = ITEMS.register("cotton_sleeve_long", CottonSleeveLongItem::new);
   public static final DeferredItem<Item> COTTON_PANT_LEG = ITEMS.register("cotton_pant_leg", CottonPantLegItem::new);
   public static final DeferredItem<Item> SILK_UPPERWEAR_BASE = ITEMS.register("silk_upperwear_base", SilkUpperwearBaseItem::new);
   public static final DeferredItem<Item> SILK_UPPERWEAR_BASE_BUTTONS = ITEMS.register("silk_upperwear_base_buttons", SilkUpperwearBaseButtonsItem::new);
   public static final DeferredItem<Item> SILK_UPPERWEAR_BASE_ZIPPER = ITEMS.register("silk_upperwear_base_zipper", SilkUpperwearBaseZipperItem::new);
   public static final DeferredItem<Item> SILK_SLEEVE_SHORT = ITEMS.register("silk_sleeve_short", SilkSleeveShortItem::new);
   public static final DeferredItem<Item> SILK_SLEEVE_LONG = ITEMS.register("silk_sleeve_long", SilkSleeveLongItem::new);
   public static final DeferredItem<Item> SILK_PANT_LEG = ITEMS.register("silk_pant_leg", SilkPantLegItem::new);
   public static final DeferredItem<Item> WOOL_UPPERWEAR_BASE = ITEMS.register("wool_upperwear_base", WoolUpperwearBaseItem::new);
   public static final DeferredItem<Item> WOOL_UPPERWEAR_BASE_BUTTONS = ITEMS.register("wool_upperwear_base_buttons", WoolUpperwearBaseButtonsItem::new);
   public static final DeferredItem<Item> WOOL_SLEEVE_SHORT = ITEMS.register("wool_sleeve_short", WoolSleeveShortItem::new);
   public static final DeferredItem<Item> WOOL_SLEEVE_LONG = ITEMS.register("wool_sleeve_long", WoolSleeveLongItem::new);
   public static final DeferredItem<Item> WOOL_PANT_LEG = ITEMS.register("wool_pant_leg", WoolPantLegItem::new);
   public static final DeferredItem<Item> JEANS_PANT_LEG = ITEMS.register("jeans_pant_leg", JeansPantLegItem::new);
   public static final DeferredItem<Item> BASIC_STENCIL = ITEMS.register("base_stencil", StencilBaseItem::new);
   public static final DeferredItem<Item> HALF_STENCIL = ITEMS.register("half_stencil", StencilHalfItem::new);
   public static final DeferredItem<Item> CHECKERS_STENCIL = ITEMS.register("checkers_stencil", StencilCheckersItem::new);
   public static final DeferredItem<Item> CHECKERS_SMALL_STENCIL = ITEMS.register("checkers_small_stencil", StencilCheckersSmallItem::new);
   public static final DeferredItem<Item> LINES_VERTICAL_STENCIL = ITEMS.register("lines_vertical_stencil", StencilLinesVerticalItem::new);
   public static final DeferredItem<Item> LINES_SMALL_STENCIL = ITEMS.register("lines_small_stencil", StencilLinesSmallItem::new);
   public static final DeferredItem<Item> LINES_BIG_STENCIL = ITEMS.register("lines_big_stencil", StencilLinesBigItem::new);
   public static final DeferredItem<Item> CROSS_STENCIL = ITEMS.register("cross_stencil", StencilCrossItem::new);
   public static final DeferredItem<Item> PAWS_STENCIL = ITEMS.register("paws_stencil", StencilPawsItem::new);
   public static final DeferredItem<Item> STAR_STENCIL = ITEMS.register("star_stencil", StarStencilItem::new);
   public static final DeferredItem<Item> DIRT_STENCIL = ITEMS.register("dirt_stencil", DirtStencilItem::new);
   public static final DeferredItem<Item> FLOWER_STENCIL = ITEMS.register("flower_stencil", FlowerStencilItem::new);
   public static final DeferredItem<Item> CHROMATIC_BLOOM = ITEMS.register(
      WeaversParadiseBlocks.CHROMATIC_BLOOM.getId().getPath(),
      () -> new BlockItem((Block)WeaversParadiseBlocks.CHROMATIC_BLOOM.get(), new Properties().rarity(Rarity.RARE))
   );
   public static final DeferredItem<Item> WILD_COTTON_PLANT = ITEMS.register(
      WeaversParadiseBlocks.WILD_COTTON_PLANT.getId().getPath(), () -> new BlockItem((Block)WeaversParadiseBlocks.WILD_COTTON_PLANT.get(), new Properties())
   );
   public static final DeferredItem<Item> CLOTHCRAFTING_STATION = ITEMS.register(
      WeaversParadiseBlocks.CLOTHCRAFTING_STATION.getId().getPath(),
      () -> new BlockItem((Block)WeaversParadiseBlocks.CLOTHCRAFTING_STATION.get(), new Properties())
   );
   public static final DeferredItem<Item> DYEMAKING_BLOCK = ITEMS.register(
      WeaversParadiseBlocks.DYEMAKING_BLOCK.getId().getPath(), () -> new BlockItem((Block)WeaversParadiseBlocks.DYEMAKING_BLOCK.get(), new Properties())
   );
   public static final DeferredItem<Item> DYEING_BARREL_BLOCK = ITEMS.register(
      WeaversParadiseBlocks.DYEING_BARREL_BLOCK.getId().getPath(),
      () -> new BlockItem((Block)WeaversParadiseBlocks.DYEING_BARREL_BLOCK.get(), new Properties())
   );
   public static final DeferredItem<Item> COTTON_SEEDS = ITEMS.register(
      "cotton_seeds", () -> new ItemNameBlockItem((Block)WeaversParadiseBlocks.COTTON_BUSH.get(), new Properties().stacksTo(64).rarity(Rarity.COMMON))
   );
   public static final DeferredItem<Item> COTTON_SPOOL_BLOCK = ITEMS.register(
      WeaversParadiseBlocks.COTTON_SPOOL_BLOCK.getId().getPath(), () -> new BlockItem((Block)WeaversParadiseBlocks.COTTON_SPOOL_BLOCK.get(), new Properties())
   );
   public static final DeferredItem<Item> COTTON_CLOTH_BLOCK = ITEMS.register(
      WeaversParadiseBlocks.COTTON_CLOTH_BLOCK.getId().getPath(),
      () -> new QualityBlockItem((Block)WeaversParadiseBlocks.COTTON_CLOTH_BLOCK.get(), new Properties())
   );
   public static final DeferredItem<Item> SILK_SPOOL_BLOCK = ITEMS.register(
      WeaversParadiseBlocks.SILK_SPOOL_BLOCK.getId().getPath(), () -> new BlockItem((Block)WeaversParadiseBlocks.SILK_SPOOL_BLOCK.get(), new Properties())
   );
   public static final DeferredItem<Item> SILK_CLOTH_BLOCK = ITEMS.register(
      WeaversParadiseBlocks.SILK_CLOTH_BLOCK.getId().getPath(),
      () -> new QualityBlockItem((Block)WeaversParadiseBlocks.SILK_CLOTH_BLOCK.get(), new Properties())
   );
   public static final DeferredItem<Item> WOOL_SPOOL_BLOCK = ITEMS.register(
      WeaversParadiseBlocks.WOOL_SPOOL_BLOCK.getId().getPath(), () -> new BlockItem((Block)WeaversParadiseBlocks.WOOL_SPOOL_BLOCK.get(), new Properties())
   );
   public static final DeferredItem<Item> WOOL_CLOTH_BLOCK = ITEMS.register(
      WeaversParadiseBlocks.WOOL_CLOTH_BLOCK.getId().getPath(),
      () -> new QualityBlockItem((Block)WeaversParadiseBlocks.WOOL_CLOTH_BLOCK.get(), new Properties())
   );
   public static final DeferredItem<Item> WITCHROOT = ITEMS.register(
      WeaversParadiseBlocks.WITCHROOT.getId().getPath(),
      () -> new BlockItem((Block)WeaversParadiseBlocks.WITCHROOT.get(), new Properties().rarity(Rarity.RARE))
   );
   public static final DeferredItem<Item> STARBLOOM = ITEMS.register(
      WeaversParadiseBlocks.STARBLOOM.getId().getPath(),
      () -> new BlockItem((Block)WeaversParadiseBlocks.STARBLOOM.get(), new Properties().rarity(Rarity.RARE))
   );
   public static final DeferredItem<Item> CHROMA_FLOWER = ITEMS.register(
      WeaversParadiseBlocks.CHROMA_FLOWER.getId().getPath(),
      () -> new BlockItem((Block)WeaversParadiseBlocks.CHROMA_FLOWER.get(), new Properties().rarity(Rarity.RARE))
   );
   public static final DeferredItem<Item> FLAG_BASIC = ITEMS.register("flag_base", EmptyFlagItem::new);
   public static final DeferredItem<Item> FLAG_AGENDER = ITEMS.register("flag_agender", AgenderFlagItem::new);
   public static final DeferredItem<Item> FLAG_AROACE = ITEMS.register("flag_aroace", AroaceFlagItem::new);
   public static final DeferredItem<Item> FLAG_AROMANTIC = ITEMS.register("flag_aromantic", AromanticFlagItem::new);
   public static final DeferredItem<Item> FLAG_ASEXUAL = ITEMS.register("flag_asexual", AsexualFlagItem::new);
   public static final DeferredItem<Item> FLAG_BISEXUAL = ITEMS.register("flag_bisexual", BisexualFlagItem::new);
   public static final DeferredItem<Item> FLAG_DEMIBOY = ITEMS.register("flag_demiboy", DemiboyFlagItem::new);
   public static final DeferredItem<Item> FLAG_DEMIGENDER = ITEMS.register("flag_demigender", DemigenderFlagItem::new);
   public static final DeferredItem<Item> FLAG_DEMIGIRL = ITEMS.register("flag_demigirl", DemigirlFlagItem::new);
   public static final DeferredItem<Item> FLAG_GAY = ITEMS.register("flag_gay", GayFlagItem::new);
   public static final DeferredItem<Item> FLAG_GENDERFLUID = ITEMS.register("flag_genderfluid", GenderfluidFlagItem::new);
   public static final DeferredItem<Item> FLAG_GENDERQUEER = ITEMS.register("flag_genderqueer", GenderqueerFlagItem::new);
   public static final DeferredItem<Item> FLAG_INTERSEX = ITEMS.register("flag_intersex", IntersexFlagItem::new);
   public static final DeferredItem<Item> FLAG_LESBIAN = ITEMS.register("flag_lesbian", LesbianFlagItem::new);
   public static final DeferredItem<Item> FLAG_NONBINARY = ITEMS.register("flag_nonbinary", NonbinaryFlagItem::new);
   public static final DeferredItem<Item> FLAG_PANSEXUAL = ITEMS.register("flag_pansexual", PansexualFlagItem::new);
   public static final DeferredItem<Item> FLAG_PRIDE = ITEMS.register("flag_pride", PrideFlagItem::new);
   public static final DeferredItem<Item> FLAG_TRANS = ITEMS.register("flag_trans", TransFlagItem::new);
   public static final DeferredItem<Item> FLAG_TRANSFEMININE = ITEMS.register("flag_transfeminine", TransfeminineFlagItem::new);
   public static final DeferredItem<Item> FLAG_TRANSMASCULINE = ITEMS.register("flag_transmasculine", TransmasculineFlagItem::new);
   public static final DeferredItem<Item> PURE_DYE = ITEMS.register("pure_dye", PigmentItem::new);
   public static final DeferredItem<Item> KOZINAKI = ITEMS.register("kozinaki", KozinakiItem::new);
   public static final DeferredItem<Item> MORTAR_AND_PESTLE = ITEMS.register("mortar_and_pestle", MortarAndPestleItem::new);
   public static final DeferredItem<Item> PESTLE = ITEMS.register("pestle", PestleItem::new);
   public static final DeferredItem<Item> CHROMATIC_BLOOM_FRUIT = ITEMS.register("chromatic_bloom_fruit", ChromaticBloomFruitItem::new);
   public static final DeferredItem<Item> CHROMATIC_DUST = ITEMS.register("chromatic_dust", ChromaticDustItem::new);
   public static final DeferredItem<Item> BOTTLED_DYE = ITEMS.register("bottled_dye", BottledDyeItem::new);
   public static final DeferredItem<Item> DYE_CORE = ITEMS.register("dye_core", DyeCoreItem::new);
   public static final DeferredItem<Item> COTTON_BOLL = ITEMS.register("cotton_boll", CottonBollItem::new);
   public static final DeferredItem<Item> RAW_COTTON = ITEMS.register("raw_cotton", RawCottonItem::new);
   public static final DeferredItem<Item> COTTON_CLOTH = ITEMS.register("cotton_cloth", () -> new CottonClothItem(0));
   public static final DeferredItem<Item> WOOL_CLOTH = ITEMS.register("wool_cloth", () -> new WoolClothItem(0));
   public static final DeferredItem<Item> SILK_CLOTH = ITEMS.register("silk_cloth", () -> new SilkClothItem(0));
   public static final DeferredItem<Item> JEANS_CLOTH = ITEMS.register("jeans_cloth", () -> new JeansClothItem(0));
   public static final DeferredItem<Item> EMPTY_SPOOL = ITEMS.register("empty_spool", EmptySpoolItem::new);
   public static final DeferredItem<Item> COTTON_SPOOL = ITEMS.register("cotton_spool", CottonSpoolItem::new);
   public static final DeferredItem<Item> WOOL_SPOOL = ITEMS.register("wool_spool", WoolSpooltem::new);
   public static final DeferredItem<Item> SILK_SPOOL = ITEMS.register("silk_spool", SilkSpoolItem::new);
   public static final DeferredItem<Item> JEANS_SPOOL = ITEMS.register("jeans_spool", JeansSpoolItem::new);
   public static final DeferredItem<Item> NEEDLE = ITEMS.register("needle", NeedleItem::new);
   public static final DeferredItem<Item> NEEDLE_WITH_THREAD = ITEMS.register("needle_with_thread", NeedleWithThreadItem::new);
   public static final DeferredItem<Item> BUTTON = ITEMS.register("button", ButtonItem::new);
   public static final DeferredItem<Item> PLAYER_PLUSHIE = ITEMS.register(
      WeaversParadiseBlocks.PLUSHIE.getId().getPath(), () -> new PlushieItem((Block)WeaversParadiseBlocks.PLUSHIE.get())
   );
   public static final DeferredItem<Item> PLAYER_PLUSHIE_RENAME_TOKEN = ITEMS.register("player_plushie_rename_token", PlayerPlushieRenameTokenItem::new);
   public static final DeferredItem<Item> LEATHER_STRIPS = ITEMS.register("leather_strips", LeatherStripsItem::new);
   public static final DeferredItem<Item> ARMOR_LOOTBOX = ITEMS.register("armor_lootbox", ArmorLootboxItem::new);
   public static final DeferredItem<Item> WITCHROOT_FRUIT = ITEMS.register("witchroot_fruit", () -> new Item(new Properties().rarity(Rarity.RARE).stacksTo(64)));
   public static final DeferredItem<Item> WITCHROOT_FRUIT_COOKED = ITEMS.register(
      "witchroot_fruit_cooked", () -> new Item(new Properties().rarity(Rarity.RARE).stacksTo(64))
   );
   public static final DeferredItem<Item> STARBLOOM_FRUIT = ITEMS.register("starbloom_fruit", () -> new Item(new Properties().rarity(Rarity.RARE).stacksTo(64)));
   public static final DeferredItem<Item> WEAVERS_SHEARS = ITEMS.register("weavers_shears", WeaversShearsItem::new);
   public static final DeferredItem<DoubleSidedBlockItem> BLAHAJ = ITEMS.register(
      WeaversParadiseBlocks.BLAHAJ.getId().getPath(), () -> new BlahajItem((Block)WeaversParadiseBlocks.BLAHAJ.get())
   );
}
