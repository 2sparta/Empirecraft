package ua.empirecraft.flags;

import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.Optional;

/** Naval ensign: the only part of the old Valkyrien Skies ship stack that survives the move to Sable.
 * Mode lives on the block, the ship it belongs to is resolved through the Sable sub-level plot.
 */
@Mod(ShipFlags.ID)
public final class ShipFlags {
    public static final String ID = "empirecraft_flags";
    public static final FlagMode[] MODES = {FlagMode.PIRATE, FlagMode.PEACEFUL, FlagMode.STATE};

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    public static final DeferredRegister<BlockEntityType<?>> TILES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);

    public static final net.neoforged.neoforge.registries.DeferredBlock<FlagBlock> FLAG =
            BLOCKS.register("naval_flag", FlagBlock::new);
    public static final net.neoforged.neoforge.registries.DeferredItem<BlockItem> FLAG_ITEM =
            ITEMS.register("naval_flag", () -> new BlockItem(FLAG.get(), new Item.Properties()));
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<FlagEntity>> TYPE =
            TILES.register("naval_flag", () -> BlockEntityType.Builder.of(FlagEntity::new, FLAG.get()).build(null));

    public ShipFlags(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TILES.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey().location().getPath().equals("functional_blocks")) event.accept(FLAG_ITEM.get());
        });
    }

    /** Sub-level whose plot owns this block, or empty when the flag stands on ordinary ground. */
    public static Optional<SubLevel> shipAt(ServerLevel level, BlockPos pos) {
        var container = SubLevelContainer.getContainer(level);
        if (container == null || !container.inBounds(pos)) return Optional.empty();
        var plot = container.getPlot(new ChunkPos(pos));
        if (plot == null) return Optional.empty();
        var sub = plot.getSubLevel();
        if (sub == null || sub.isRemoved()) return Optional.empty();
        return plot.contains(net.minecraft.world.phys.Vec3.atCenterOf(pos)) ? Optional.of(sub) : Optional.empty();
    }

    /** Flag width follows the hull: a wide ship needs a wide ensign. */
    public static int widthFor(SubLevel ship) {
        var box = ship.boundingBox();
        double length = box.maxX() - box.minX(), beam = box.maxZ() - box.minZ();
        return Math.max(2, Math.min(8, 2 * (int) Math.round(Math.max(2, Math.max(length, beam) / 8.0)) / 2));
    }

    public static final class FlagBlock extends BaseEntityBlock {
        public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

        FlagBlock() {
            super(Properties.of().strength(1.5f).noOcclusion());
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override protected com.mojang.serialization.MapCodec<? extends BaseEntityBlock> codec() {
            return com.mojang.serialization.MapCodec.unit(FlagBlock::new);
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING);
        }

        @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
            return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        }

        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new FlagEntity(pos, state);
        }

        @Override public RenderShape getRenderShape(BlockState state) {
            return RenderShape.ENTITYBLOCK_ANIMATED;
        }

        @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return Block.box(6, 0, 6, 10, 16, 10);
        }

        @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                             Player player, BlockHitResult hit) {
            if (level.isClientSide() || !(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
            if (!(level.getBlockEntity(pos) instanceof FlagEntity flag)) return InteractionResult.PASS;
            var ship = shipAt(server, pos);
            if (ship.isEmpty()) {
                player.displayClientMessage(Component.translatable("flags.need_ship"), true);
                return InteractionResult.FAIL;
            }
            if (!player.isShiftKeyDown()) {
                player.displayClientMessage(Component.translatable("flags.status", flag.mode.name().toLowerCase(),
                        flag.width, ship.get().getUniqueId().toString()), true);
                return InteractionResult.CONSUME;
            }
            flag.mode = MODES[(flag.mode.ordinal() + 1) % MODES.length];
            flag.ship = ship.get().getUniqueId();
            flag.width = widthFor(ship.get());
            flag.effective = flag.visible(server) ? flag.mode : FlagMode.PIRATE;
            flag.changed();
            player.displayClientMessage(Component.translatable("flags.changed", flag.effective.name().toLowerCase()), true);
            return InteractionResult.CONSUME;
        }
    }

    public static final class FlagEntity extends BlockEntity {
        public FlagMode mode = FlagMode.PIRATE, effective = FlagMode.PIRATE;
        public java.util.UUID ship;
        public int width = 2;

        public FlagEntity(BlockPos pos, BlockState state) {
            super(TYPE.get(), pos, state);
        }

        @Override public void loadAdditional(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            mode = FlagMode.parse(tag.getString("Mode"));
            effective = FlagMode.parse(tag.getString("Effective"));
            width = Math.max(2, Math.min(8, tag.getInt("Width")));
            ship = tag.hasUUID("Ship") ? tag.getUUID("Ship") : null;
        }

        @Override protected void saveAdditional(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            tag.putString("Mode", mode.name());
            tag.putString("Effective", effective.name());
            tag.putInt("Width", width);
            if (ship != null) tag.putUUID("Ship", ship);
        }

        /** The ensign is only honest when its cloth is clear; a hidden flag reads as a pirate one. */
        public boolean visible(ServerLevel level) {
            var facing = getBlockState().getValue(FlagBlock.FACING);
            var right = facing.getClockWise();
            int height = Math.max(1, width / 2);
            for (int x = 1; x <= width; x++) {
                for (int y = 0; y < height; y++) {
                    var point = worldPosition.relative(right, x).below(y);
                    if (!level.hasChunkAt(point)) return false;
                    if (!level.getBlockState(point).isAir()) return false;
                }
            }
            return true;
        }

        public void changed() {
            setChanged();
            if (level != null) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            }
        }
    }
}
