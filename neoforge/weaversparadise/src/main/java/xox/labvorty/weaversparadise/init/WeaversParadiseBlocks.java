package xox.labvorty.weaversparadise.init;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.OffsetType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredRegister.Blocks;
import xox.labvorty.weaversparadise.blocks.BlahajBlock;
import xox.labvorty.weaversparadise.blocks.CeilingPlantBlock;
import xox.labvorty.weaversparadise.blocks.ChromaFlowerBlock;
import xox.labvorty.weaversparadise.blocks.ChromaticBloom;
import xox.labvorty.weaversparadise.blocks.ClothBlock;
import xox.labvorty.weaversparadise.blocks.ClothcraftingStation;
import xox.labvorty.weaversparadise.blocks.CottonBush;
import xox.labvorty.weaversparadise.blocks.DyeingBarrelBlock;
import xox.labvorty.weaversparadise.blocks.DyemakingBlock;
import xox.labvorty.weaversparadise.blocks.PlushieBlock;
import xox.labvorty.weaversparadise.blocks.SpoolBlock;
import xox.labvorty.weaversparadise.blocks.StarbloomBlock;
import xox.labvorty.weaversparadise.blocks.WildCottonPlant;

public class WeaversParadiseBlocks {
   public static final Blocks BLOCKS = DeferredRegister.createBlocks("weaversparadise");
   public static final DeferredBlock<Block> COTTON_BUSH = BLOCKS.register(
      "cotton_bush",
      () -> new CottonBush(Properties.of().mapColor(MapColor.PLANT).sound(SoundType.CROP).instabreak().noCollission().pushReaction(PushReaction.DESTROY))
   );
   public static final DeferredBlock<Block> WILD_COTTON_PLANT = BLOCKS.register("wild_cotton", WildCottonPlant::new);
   public static final DeferredBlock<Block> CHROMATIC_BLOOM = BLOCKS.register("chromatic_bloom", ChromaticBloom::new);
   public static final DeferredBlock<Block> CHROMA_FLOWER = BLOCKS.register(
      "chroma_flower", () -> new ChromaFlowerBlock(Properties.of().noCollission().instabreak().sound(SoundType.GRASS).offsetType(OffsetType.XZ))
   );
   public static final DeferredBlock<Block> CLOTHCRAFTING_STATION = BLOCKS.register("clothcrafting_station", ClothcraftingStation::new);
   public static final DeferredBlock<Block> DYEMAKING_BLOCK = BLOCKS.register("dyemaking_block", DyemakingBlock::new);
   public static final DeferredBlock<Block> DYEING_BARREL_BLOCK = BLOCKS.register("dyeing_barrel", DyeingBarrelBlock::new);
   public static final DeferredBlock<Block> COTTON_SPOOL_BLOCK = BLOCKS.register("cotton_spool_block", SpoolBlock::new);
   public static final DeferredBlock<Block> COTTON_CLOTH_BLOCK = BLOCKS.register("cotton_cloth_block", ClothBlock::new);
   public static final DeferredBlock<Block> SILK_SPOOL_BLOCK = BLOCKS.register("silk_spool_block", SpoolBlock::new);
   public static final DeferredBlock<Block> SILK_CLOTH_BLOCK = BLOCKS.register("silk_cloth_block", ClothBlock::new);
   public static final DeferredBlock<Block> WOOL_SPOOL_BLOCK = BLOCKS.register("wool_spool_block", SpoolBlock::new);
   public static final DeferredBlock<Block> WOOL_CLOTH_BLOCK = BLOCKS.register("wool_cloth_block", ClothBlock::new);
   public static final DeferredBlock<Block> WITCHROOT = BLOCKS.register(
      "witchroot", () -> new CeilingPlantBlock(Properties.of().noCollission().instabreak().sound(SoundType.GRASS).offsetType(OffsetType.XZ))
   );
   public static final DeferredBlock<PlushieBlock> PLUSHIE = BLOCKS.register(
      "player_plushie", () -> new PlushieBlock(Properties.of().sound(SoundType.WOOL).noOcclusion().strength(0.5F).noTerrainParticles())
   );
   public static final DeferredBlock<Block> STARBLOOM = BLOCKS.register(
      "starbloom", () -> new StarbloomBlock(Properties.of().noCollission().instabreak().sound(SoundType.GRASS).offsetType(OffsetType.XZ))
   );
   public static final DeferredBlock<BlahajBlock> BLAHAJ = BLOCKS.register(
      "blahaj", () -> new BlahajBlock(Properties.of().sound(SoundType.WOOL).noOcclusion().strength(0.5F).noTerrainParticles())
   );
}
