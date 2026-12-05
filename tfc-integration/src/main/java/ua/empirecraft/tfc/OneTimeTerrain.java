package ua.empirecraft.tfc;

import java.util.*;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.level.*;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.*;

/** Independent completion flags: old ore and stone passes never reset. */
public final class OneTimeTerrain {
    static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
        DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Integration.ID);
    private static final Codec<RootFertilizer> SOIL_CODEC =
        CompoundTag.CODEC.xmap(tag -> { var fertilizer = new RootFertilizer(); fertilizer.load(tag); return fertilizer; },
            fertilizer -> { var tag = new CompoundTag(); tag.put("RootFertilizer", fertilizer.save()); return tag; });
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<State>> TERRAIN = ATTACHMENTS.register("terrain",
        () -> AttachmentType.builder(State::new).serialize(State.CODEC).build());
    private static final Set<Block> HOSTS=Set.of(Blocks.STONE,Blocks.GRANITE,Blocks.DIORITE,Blocks.ANDESITE,Blocks.DEEPSLATE,Blocks.TUFF);
    public record Deposit(String block,double chance,int size) {}
    public static final List<Deposit> DEPOSITS=List.of(
        new Deposit("antiquelegacy:tin_ore",0.24,8),
        new Deposit("tfc:ore/normal_bismuthinite/granite",0.10,6),
        new Deposit("tfc:ore/normal_garnierite/granite",0.07,6),
        new Deposit("tfc:ore/normal_native_silver/granite",0.07,6),
        new Deposit("tfc:white_kaolin_clay",0.08,8),
        new Deposit("tfc:ore/borax/granite",0.10,6),
        new Deposit("tfc:ore/sylvite/granite",0.12,6),
        new Deposit("tfc:ore/saltpeter/granite",0.12,6),
        new Deposit("tfc:ore/gypsum/granite",0.10,8),
        new Deposit("tfc:ore/bituminous_coal/granite",0.14,10),
        new Deposit("tfc:ore/lignite/granite",0.14,10),
        new Deposit("tfc:ore/ruby/granite",0.025,3),
        new Deposit("tfc:ore/sapphire/granite",0.025,3),
        new Deposit("tfc:ore/topaz/granite",0.025,3),
        new Deposit("tfc:ore/opal/granite",0.025,3),
        new Deposit("tfc:ore/pyrite/granite",0.04,4),
        new Deposit("tfc:ore/amethyst/granite",0.02,3),
        new Deposit("tfc:ore/diamond/granite",0.012,2),
        new Deposit("tfc:ore/emerald/granite",0.012,2),
        new Deposit("tfc:ore/lapis_lazuli/granite",0.025,3));
    public static final class State {
        public static final Codec<State> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("Stones", false).forGetter(state -> state.stones),
            Codec.BOOL.optionalFieldOf("Ores", false).forGetter(state -> state.ores),
            Codec.INT.optionalFieldOf("Materials", 0).forGetter(state -> state.materials),
            Codec.INT.optionalFieldOf("Soils", 0).forGetter(state -> state.soils),
            SOIL_CODEC.optionalFieldOf("RootFertilizer", new RootFertilizer()).forGetter(state -> state.rootFertilizer)
        ).apply(instance, (stones, ores, materials, soils, fertilizer) -> {
            var state = new State();
            state.stones = stones; state.ores = ores; state.materials = materials; state.soils = soils;
            state.rootFertilizer = fertilizer;
            return state;
        }));
        public boolean stones,ores;
        public int materials, soils;
        RootFertilizer rootFertilizer = new RootFertilizer();
    }
    private record Job(ServerLevel level,int x,int z){}
    private final Set<Job> queue=new LinkedHashSet<>();private int ticks;
    public OneTimeTerrain(){
        var bus=NeoForge.EVENT_BUS;
        bus.addListener(this::load);bus.addListener(this::unload);
        bus.addListener(this::tick);bus.addListener((net.neoforged.neoforge.event.level.LevelEvent.Unload e)->queue.removeIf(j->j.level==e.getLevel()));
        bus.addListener((ServerStoppedEvent e)->{queue.clear();ticks=0;});
        bus.addListener((net.neoforged.neoforge.event.RegisterCommandsEvent e)->e.getDispatcher().register(
            net.minecraft.commands.Commands.literal("empireterrain").requires(s->s.hasPermission(2))
                .then(net.minecraft.commands.Commands.literal("here").executes(ctx->{
                    var source=ctx.getSource();var p=BlockPos.containing(source.getPosition());
                    var chunk=source.getLevel().getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4);
                    State state=chunk==null?null:chunk.getData(TERRAIN);
                    source.sendSuccess(()->net.minecraft.network.chat.Component.literal(state==null?"TFC: chunk not loaded":
                        "TFC: Ores="+state.ores+", Stones="+state.stones),false);
                    return state==null?0:1;
                }))));
    }
    private static boolean allowed(ServerLevel level){String id=level.dimension().location().toString();return id.equals("minecraft:overworld")||id.equals("minecraft:world_europe");}
    private void load(ChunkEvent.Load e){
        if(e.getLevel() instanceof ServerLevel level&&e.getChunk() instanceof LevelChunk chunk){
            int x=chunk.getPos().x,z=chunk.getPos().z;
            level.getServer().execute(()->{if(allowed(level))queue.add(new Job(level,x,z));});
        }
    }
    private void unload(ChunkEvent.Unload e){
        if(e.getLevel() instanceof ServerLevel level){int x=e.getChunk().getPos().x,z=e.getChunk().getPos().z;
            level.getServer().execute(()->queue.remove(new Job(level,x,z)));}
    }
    private void tick(ServerTickEvent.Post e){
        if(++ticks%20!=0||queue.isEmpty())return;
        var it=queue.iterator();var job=it.next();it.remove();
        var chunk=job.level.getChunkSource().getChunkNow(job.x,job.z);if(chunk!=null)process(job.level,chunk);
    }
    public static boolean process(ServerLevel level,LevelChunk chunk){
        if(!level.getServer().isSameThread())throw new IllegalStateException("Terrain changes require server thread");
        if(!allowed(level)||!level.getWorldBorder().isWithinBounds(chunk.getPos()))return false;
        State state=chunk.getData(TERRAIN);if(state==null||state.stones&&state.ores)return false;
        int ox=chunk.getPos().getMinBlockX(),oz=chunk.getPos().getMinBlockZ();
        if(!wilderness(level,new BlockPos(ox+8,64,oz+8)))return false;
        long seed=level.getSeed()^chunk.getPos().toLong()^((long)level.dimension().location().hashCode()<<32)^0x544643454d504952L;
        Random random=new Random(seed);
        if(!state.ores){
            for(Deposit deposit:DEPOSITS){
                if(random.nextDouble()>=deposit.chance)continue;
                Block ore=BuiltInRegistries.BLOCK.get(ResourceLocation.parse(deposit.block));
                if(ore==null||ore==Blocks.AIR)throw new IllegalStateException("Missing planned deposit "+deposit.block);
                int x=1+random.nextInt(14),z=1+random.nextInt(14);
                int ceiling=Math.min(64,chunk.getHeight(Heightmap.Types.OCEAN_FLOOR,x,z)-8);
                int bottom=Math.max(level.getMinBuildHeight()+1,-60);if(ceiling<=bottom)continue;
                int y=bottom+random.nextInt(ceiling-bottom+1);
                for(int placed=0,attempt=0;attempt<deposit.size*6&&placed<deposit.size;attempt++){
                    int px=x+random.nextInt(5)-2,pz=z+random.nextInt(5)-2,py=y+random.nextInt(5)-2;
                    if(px<0||px>15||pz<0||pz>15||py<bottom||py>chunk.getHeight(Heightmap.Types.OCEAN_FLOOR,px,pz)-8)continue;
                    BlockPos pos=new BlockPos(ox+px,py,oz+pz);BlockState before=chunk.getBlockState(pos);
                    if(!isHost(before)||chunk.getBlockEntity(pos)!=null)continue;
                    if(level.setBlock(pos,ore.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE))placed++;
                }
            }
            state.ores=true;
        }
        state.stones=true;
        chunk.setUnsaved(true);chunk.setData(TERRAIN,state);return true;
    }
    static RootFertilizer rootFertilizer(ServerLevel level, BlockPos pos) {
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return null;
        var data = chunk.getData(TERRAIN);
        return data == null ? null : data.rootFertilizer;
    }
    static boolean isHost(BlockState state){return HOSTS.contains(state.getBlock());}
    /** Fail closed if Towny's API exists but cannot establish wilderness. */
    private static boolean wilderness(ServerLevel level,BlockPos pos){
        Class<?> bukkit;
        try{bukkit=Class.forName("org.bukkit.Bukkit");}catch(ClassNotFoundException ex){return true;}
        try{
            Object manager=bukkit.getMethod("getPluginManager").invoke(null);
            Object plugin=Class.forName("org.bukkit.plugin.PluginManager").getMethod("getPlugin",String.class).invoke(manager,"Towny");
            if(plugin==null||!(boolean)Class.forName("org.bukkit.plugin.Plugin").getMethod("isEnabled").invoke(plugin))return false;
            Object world=level.getClass().getMethod("getWorld").invoke(level);
            Class<?> location=Class.forName("org.bukkit.Location");
            Object loc=location.getConstructor(Class.forName("org.bukkit.World"),double.class,double.class,double.class)
                .newInstance(world,(double)pos.getX(),(double)pos.getY(),(double)pos.getZ());
            Class<?> api=Class.forName("com.palmergames.bukkit.towny.TownyAPI",true,plugin.getClass().getClassLoader());Object instance=api.getMethod("getInstance").invoke(null);
            return (boolean)api.getMethod("isWilderness",location).invoke(instance,loc);
        }catch(ReflectiveOperationException ex){return false;}
    }
}
