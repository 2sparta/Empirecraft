package ua.empirecraft.flora;

import net.dries007.tfc.common.blocks.soil.FarmlandBlock;
import net.dries007.tfc.util.climate.Climate;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.village.WandererTradesEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import de.artemis.floraexpansion.common.block.FlaxBlock;
import de.artemis.floraexpansion.common.registry.ModBlocks;
import de.artemis.floraexpansion.common.registry.ModItems;

@Mod.EventBusSubscriber(modid = "floraexpansion")
public final class PackRules {
    private static final TagKey<Block> BASKET_GATHERABLE = BlockTags.create(
            ResourceLocation.fromNamespaceAndPath("floraexpansion", "basket_gatherable"));

    private PackRules() {}

    public static void display(CreativeModeTab.Output output) {
        var tag = ItemTags.create(
                ResourceLocation.fromNamespaceAndPath("floraexpansion", "empirecraft_visible"));
        ForgeRegistries.ITEMS.tags().getTag(tag).forEach(output::m_246326_);
    }

    public static boolean useNativeCropHarvest(BlockState state) {
        return !(state.m_60734_() instanceof net.dries007.tfc.common.blocks.crop.CropBlock);
    }

    public static boolean mayHarvest(UseOnContext context) {
        Level level = context.m_43725_();
        Player player = context.m_43723_();
        if (player == null || level.f_46443_) return false;
        BlockPos pos = context.m_8083_();
        BlockState state = level.m_8055_(pos);
        Block block = state.m_60734_();
        if (!(block instanceof BushBlock || block instanceof CocoaBlock || block instanceof CaveVines)
                && !state.m_204336_(BASKET_GATHERABLE)) return true;
        if (!mayBreak(level, pos, state, player)) return false;
        if (state.m_60734_() instanceof FlaxBlock && state.m_61143_(FlaxBlock.HALF)
                == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER) {
            return mayBreak(level, pos.m_7495_(), level.m_8055_(pos.m_7495_()), player);
        }
        return true;
    }

    private static boolean mayBreak(Level level, BlockPos pos, BlockState state, Player player) {
        return level.m_7966_(player, pos) && !player.m_5833_()
                && !MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, player));
    }

    public static boolean mayGrow(BlockState state, ServerLevel level, BlockPos pos) {
        if (state.m_61143_(FlaxBlock.WILD)) return true;
        BlockPos soil = pos.m_7495_();
        if (!(level.m_8055_(soil).m_60734_() instanceof FarmlandBlock)) return true;
        float temperature = Climate.getTemperature(level, pos);
        return temperature >= 5 && temperature <= 27 && FarmlandBlock.getHydration(level, soil) >= 20;
    }

    public static void litter(ServerLevel level, BlockPos from) {
        if (Math.floorMod(from.hashCode(), 16) != 0) return;
        BlockState litter = ModBlocks.LEAF_LITTER.get().m_49966_();
        BlockPos candidate = from.m_7495_();
        for (int depth = 0; depth < 10 && candidate.m_123342_() > level.m_141937_(); depth++) {
            if (!level.m_8055_(candidate).m_60795_()) return;
            if (litter.m_60710_(level, candidate)) {
                level.m_7731_(candidate, litter, 3);
                return;
            }
            candidate = candidate.m_7495_();
        }
    }

    @SubscribeEvent
    public static void flaxSeeds(WandererTradesEvent event) {
        var emerald = ForgeRegistries.ITEMS.getValue(ResourceLocation.fromNamespaceAndPath("minecraft", "emerald"));
        VillagerTrades.ItemListing flax = (trader, random) -> new MerchantOffer(
                new ItemStack(emerald, 2), new ItemStack(ModItems.FLAX_SEEDS.get(), 2), 4, 1, 0.05f);
        event.getRareTrades().add(flax);
    }
}
