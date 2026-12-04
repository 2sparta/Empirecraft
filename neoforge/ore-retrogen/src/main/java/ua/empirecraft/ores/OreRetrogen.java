package ua.empirecraft.ores;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.logging.LogUtils;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.slf4j.Logger;

/** Adds the pack's ores to chunks that were generated before those ores existed. */
@Mod(OreRetrogen.ID)
public final class OreRetrogen {
    public static final String ID = "empirecraft_ore_retrogen";
    private static final Logger LOG = LogUtils.getLogger();
    private static final ModConfigSpec SPEC;
    private static final ModConfigSpec.BooleanValue ENABLED;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> DIMENSIONS;
    private static final ModConfigSpec.IntValue SULFUR, ZINC, QUARTZ, MIN_Y, MAX_Y, CLEARANCE, INTERVAL, BUDGET;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        ENABLED = b.define("enabled", true);
        DIMENSIONS = b.comment("Exact dimension IDs. No other worlds are modified.").defineList("dimensions",
                List.of("minecraft:overworld", "minecraft:world_europe"),
                v -> v instanceof String s && ResourceLocation.tryParse(s) != null);
        SULFUR = b.comment("One-time target including ores already present in the height band.")
                .defineInRange("sulfurPerChunk", 30, 0, 256);
        ZINC = b.defineInRange("zincPerChunk", 30, 0, 256);
        QUARTZ = b.comment("Independent one-time quartz-block pass, including chunks completed by version 1.0.0.")
                .defineInRange("quartzPerChunk", 15, 0, 256);
        MIN_Y = b.defineInRange("minY", -64, -2032, 2031);
        MAX_Y = b.defineInRange("maxY", 64, -2032, 2031);
        CLEARANCE = b.comment("Keep ores this far below the surface or seafloor.")
                .defineInRange("surfaceClearance", 8, 1, 64);
        INTERVAL = b.defineInRange("intervalTicks", 5, 1, 1200);
        BUDGET = b.comment("Global budget across all worlds. No chunks are force-loaded.")
                .defineInRange("chunksPerInterval", 1, 1, 8);
        SPEC = b.build();
    }

    public static final net.neoforged.neoforge.registries.DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            net.neoforged.neoforge.registries.DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, ID);

    /** Per-chunk record of what the retrogen already did; travels with the chunk's own save data. */
    public static final java.util.function.Supplier<AttachmentType<ChunkState>> STATE = ATTACHMENTS.register(
            "chunk_state", () -> AttachmentType
            .builder((Supplier<ChunkState>) ChunkState::new)
            .serialize(new net.neoforged.neoforge.attachment.IAttachmentSerializer<CompoundTag, ChunkState>() {
                @Override
                public ChunkState read(net.neoforged.neoforge.attachment.IAttachmentHolder holder, CompoundTag tag,
                        HolderLookup.Provider lookup) {
                    ChunkState state = new ChunkState();
                    state.load(tag);
                    return state;
                }

                @Override
                public CompoundTag write(ChunkState state, HolderLookup.Provider lookup) {
                    return state.save();
                }
            })
            .build());

    public static final class ChunkState {
        boolean complete, quartzComplete;
        int sulfurAdded, zincAdded, quartzAdded;

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putBoolean("Complete", complete);
            tag.putInt("Version", 3);
            tag.putBoolean("QuartzComplete", quartzComplete);
            tag.putInt("QuartzAdded", quartzAdded);
            tag.putInt("SulfurAdded", sulfurAdded);
            tag.putInt("ZincAdded", zincAdded);
            return tag;
        }

        void load(CompoundTag tag) {
            complete = tag.getBoolean("Complete");
            quartzComplete = tag.getBoolean("QuartzComplete");
            quartzAdded = tag.getInt("QuartzAdded");
            sulfurAdded = tag.getInt("SulfurAdded");
            zincAdded = tag.getInt("ZincAdded");
        }
    }

    private record Job(ServerLevel level, int x, int z) {}

    private final LinkedHashSet<Job> pending = new LinkedHashSet<>();
    private int ticks;

    public OreRetrogen(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, SPEC, "empirecraft_ore_retrogen-common.toml");
        ATTACHMENTS.register(modBus);
        NeoForge.EVENT_BUS.addListener(this::loaded);
        NeoForge.EVENT_BUS.addListener(this::unloaded);
        NeoForge.EVENT_BUS.addListener(this::levelUnloaded);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::commands);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> {
            pending.clear();
            ticks = 0;
        });
    }

    private static boolean allowed(ServerLevel level) {
        return ENABLED.get() && DIMENSIONS.get().contains(level.dimension().location().toString());
    }

    private void loaded(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) {
            return;
        }
        int x = chunk.getPos().x, z = chunk.getPos().z;
        level.getServer().execute(() -> {
            if (allowed(level)) {
                pending.add(new Job(level, x, z));
            }
        });
    }

    private void unloaded(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            int x = event.getChunk().getPos().x, z = event.getChunk().getPos().z;
            level.getServer().execute(() -> pending.remove(new Job(level, x, z)));
        }
    }

    private void levelUnloaded(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            level.getServer().execute(() -> pending.removeIf(job -> job.level == level));
        }
    }

    private void tick(ServerTickEvent.Post event) {
        if (++ticks % INTERVAL.get() != 0 || !ENABLED.get()) {
            return;
        }
        for (int n = 0; n < BUDGET.get() && !pending.isEmpty(); n++) {
            var iterator = pending.iterator();
            Job job = iterator.next();
            iterator.remove();
            if (!allowed(job.level)) {
                continue;
            }
            LevelChunk chunk = job.level.getChunkSource().getChunkNow(job.x, job.z);
            if (chunk == null) {
                continue;
            }
            try {
                process(job.level, chunk);
            } catch (Exception error) {
                LOG.error("[OreRetrogen] Failed in {} {},{}; will retry on next load",
                        job.level.dimension().location(), job.x, job.z, error);
            }
        }
    }

    /** Called only on the server thread. Returns false for an already completed chunk. */
    public static boolean process(ServerLevel level, LevelChunk chunk) {
        if (!level.getServer().isSameThread()) {
            throw new IllegalStateException("Ore generation must run on the server thread");
        }
        if (!allowed(level) || !level.getWorldBorder().isWithinBounds(chunk.getPos())) {
            return false;
        }
        ChunkState state = chunk.getData(STATE);
        if (state.complete && state.quartzComplete) {
            return false;
        }
        Block sulfur = requireBlock("sulfur_gunpowder:sulfurore");
        Block zinc = requireBlock("create:zinc_ore");
        Block deepZinc = requireBlock("create:deepslate_zinc_ore");
        int min = Math.max(MIN_Y.get(), level.getMinBuildHeight());
        int max = Math.min(MAX_Y.get(), level.getMaxBuildHeight() - 1);
        if (min > max) {
            throw new IllegalStateException("minY exceeds maxY in this dimension");
        }
        int[] ceiling = new int[256];
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                ceiling[z * 16 + x] = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - CLEARANCE.get();
            }
        }
        int originX = chunk.getPos().getMinBlockX(), originZ = chunk.getPos().getMinBlockZ();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        OrePass.Terrain terrain = new OrePass.Terrain() {
            @Override public int minY() { return min; }
            @Override public int maxY() { return max; }
            @Override public int ceiling(int x, int z) { return ceiling[z * 16 + x]; }

            private BlockPos position(OrePass.Pos p) {
                return cursor.set(originX + p.x(), p.y(), originZ + p.z());
            }

            @Override
            public OrePass.Kind kind(OrePass.Pos p) {
                Block block = chunk.getBlockState(position(p)).getBlock();
                if (block == Blocks.QUARTZ_BLOCK) return OrePass.Kind.QUARTZ;
                if (block == sulfur) return OrePass.Kind.SULFUR;
                if (block == zinc || block == deepZinc) return OrePass.Kind.ZINC;
                if (block == Blocks.DEEPSLATE || block == Blocks.TUFF) return OrePass.Kind.DEEP;
                if (block == Blocks.STONE || block == Blocks.GRANITE || block == Blocks.DIORITE || block == Blocks.ANDESITE) {
                    return OrePass.Kind.STONE;
                }
                return OrePass.Kind.OTHER;
            }

            @Override
            public boolean place(OrePass.Pos p, OrePass.Kind ore, boolean deep) {
                BlockState target = (ore == OrePass.Kind.QUARTZ ? Blocks.QUARTZ_BLOCK
                        : ore == OrePass.Kind.SULFUR ? sulfur : deep ? deepZinc : zinc).defaultBlockState();
                return level.setBlock(position(p), target, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        };
        long seed = level.getSeed() ^ chunk.getPos().toLong()
                ^ ((long) level.dimension().location().hashCode() << 32) ^ 0x53554C465552L;
        OrePass.Result result = OrePass.run(terrain, seed,
                state.complete ? 0 : SULFUR.get(), state.complete ? 0 : ZINC.get(),
                state.quartzComplete ? 0 : QUARTZ.get());
        if (!state.complete) {
            state.sulfurAdded = result.sulfurAdded();
            state.zincAdded = result.zincAdded();
        }
        if (!state.quartzComplete) {
            state.quartzAdded = result.quartzAdded();
        }
        state.complete = true;
        state.quartzComplete = true;
        chunk.setUnsaved(true);
        chunk.setData(STATE, state);
        LOG.debug("[OreRetrogen] {} {}: sulfur +{}, zinc +{}, quartz +{} (previously {}, {}, {})",
                level.dimension().location(), chunk.getPos(), result.sulfurAdded(), result.zincAdded(),
                result.quartzAdded(), result.sulfurExisting(), result.zincExisting(), result.quartzExisting());
        return true;
    }

    private static Block requireBlock(String name) {
        ResourceLocation id = ResourceLocation.tryParse(name);
        if (id == null) {
            throw new IllegalStateException("Bad ore id: " + name);
        }
        return BuiltInRegistries.BLOCK.getOptional(id)
                .orElseThrow(() -> new IllegalStateException("Missing ore block: " + name));
    }

    private void commands(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("empireores")
                .requires(source -> source.hasPermission(2));
        root.then(Commands.literal("status").executes(ctx -> {
            ctx.getSource().sendSuccess(() -> Component.literal("Ore retrogen enabled=" + ENABLED.get()
                    + "; queued=" + pending.size() + "; sulfur=" + SULFUR.get() + "; zinc=" + ZINC.get()
                    + "; quartz=" + QUARTZ.get() + "; dimensions=" + DIMENSIONS.get()), false);
            return 1;
        }));
        root.then(Commands.literal("here").executes(ctx -> {
            var player = ctx.getSource().getPlayerOrException();
            var p = player.chunkPosition();
            LevelChunk chunk = player.serverLevel().getChunkSource().getChunkNow(p.x, p.z);
            ChunkState state = chunk == null ? null : chunk.getData(STATE);
            String message = "Chunk " + p + ": complete=" + (state != null && state.complete)
                    + "; quartzComplete=" + (state != null && state.quartzComplete)
                    + "; added sulfur=" + (state == null ? 0 : state.sulfurAdded)
                    + "; zinc=" + (state == null ? 0 : state.zincAdded)
                    + "; quartz=" + (state == null ? 0 : state.quartzAdded);
            ctx.getSource().sendSuccess(() -> Component.literal(message), false);
            return 1;
        }));
        event.getDispatcher().register(root);
    }
}
