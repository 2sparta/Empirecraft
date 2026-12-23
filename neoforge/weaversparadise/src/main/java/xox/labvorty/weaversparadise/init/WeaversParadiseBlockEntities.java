package xox.labvorty.weaversparadise.init;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityType.BlockEntitySupplier;
import net.minecraft.world.level.block.entity.BlockEntityType.Builder;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.capabilities.Capabilities.ItemHandler;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import xox.labvorty.weaversparadise.blocks.entities.BlahajBlockEntity;
import xox.labvorty.weaversparadise.blocks.entities.ClothBlockEntity;
import xox.labvorty.weaversparadise.blocks.entities.ClothcraftingStationBlockEntity;
import xox.labvorty.weaversparadise.blocks.entities.DyeingBarrelBlockEntity;
import xox.labvorty.weaversparadise.blocks.entities.DyemakingBlockEntity;
import xox.labvorty.weaversparadise.blocks.entities.PlushieBlockEntity;

@EventBusSubscriber
public class WeaversParadiseBlockEntities {
   public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, "weaversparadise");
   public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<?>> CLOTHCRAFTING_STATION_BE = register(
      "clothcrafting_station", WeaversParadiseBlocks.CLOTHCRAFTING_STATION, ClothcraftingStationBlockEntity::new
   );
   public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<?>> DYEMAKING_BE = register(
      "dyemaking", WeaversParadiseBlocks.DYEMAKING_BLOCK, DyemakingBlockEntity::new
   );
   public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<?>> DYEING_BARREL_BE = register(
      "dyeing", WeaversParadiseBlocks.DYEING_BARREL_BLOCK, DyeingBarrelBlockEntity::new
   );
   public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PlushieBlockEntity>> PLUSHIE_BE = BLOCK_ENTITIES.register(
      "plushie", () -> Builder.of(PlushieBlockEntity::new, new Block[]{(Block)WeaversParadiseBlocks.PLUSHIE.get()}).build(null)
   );
   public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BlahajBlockEntity>> BLAHAJ_BE = BLOCK_ENTITIES.register(
      "blahaj", () -> Builder.of(BlahajBlockEntity::new, new Block[]{(Block)WeaversParadiseBlocks.BLAHAJ.get()}).build(null)
   );
   public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ClothBlockEntity>> CLOTH_BE = BLOCK_ENTITIES.register(
      "cloth",
      () -> Builder.of(
            ClothBlockEntity::new,
            new Block[]{
               (Block)WeaversParadiseBlocks.COTTON_CLOTH_BLOCK.get(),
               (Block)WeaversParadiseBlocks.SILK_CLOTH_BLOCK.get(),
               (Block)WeaversParadiseBlocks.WOOL_CLOTH_BLOCK.get()
            }
         )
         .build(null)
   );

   private static DeferredHolder<BlockEntityType<?>, BlockEntityType<?>> register(
      String registryname, DeferredHolder<Block, Block> block, BlockEntitySupplier<?> supplier
   ) {
      return BLOCK_ENTITIES.register(registryname, () -> Builder.of(supplier, new Block[]{(Block)block.get()}).build(null));
   }

}
