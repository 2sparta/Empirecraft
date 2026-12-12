package ua.empirecraft.flora;

import de.artemis.floraexpansion.common.block.FlaxBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.village.WandererTradesEvent;

/**
 * Pack rules on top of Flora Expansion: climate-gated flax, claiming-safe basket
 * harvesting, the trimmed creative tab and flax seeds at the wandering trader.
 */
@Mod(FloraRules.ID)
public final class FloraRules {
    public static final String ID = "empirecraft_flora";
    public static final String FLORA = "floraexpansion";
    private static final TagKey<Item> VISIBLE =
            ItemTags.create(ResourceLocation.fromNamespaceAndPath(FLORA, "empirecraft_visible"));
    private static final TagKey<Item> HIDDEN =
            ItemTags.create(ResourceLocation.fromNamespaceAndPath(FLORA, "empirecraft_hidden"));
    private static final net.minecraft.tags.TagKey<Block> TFC_FARMLAND =
            net.minecraft.tags.BlockTags.create(ResourceLocation.fromNamespaceAndPath("tfc", "farmlands"));

    public FloraRules(IEventBus modBus) {
        modBus.addListener(this::creative);
        NeoForge.EVENT_BUS.addListener(this::wanderer);
    }

    private void creative(BuildCreativeModeTabContentsEvent event) {
        if (!FLORA.equals(event.getTabKey().location().getNamespace())) return;
        // Items the pack cut entirely (hand mill, cactus armour) must not be obtainable from the tab.
        BuiltInRegistries.ITEM.getTag(HIDDEN).ifPresent(tag -> tag.forEach(holder ->
                event.remove(new ItemStack(holder), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS)));
        BuiltInRegistries.ITEM.getTag(VISIBLE).ifPresent(tag -> {
            var present = new java.util.HashSet<Item>();
            event.getParentEntries().forEach(stack -> present.add(stack.getItem()));
            tag.forEach(holder -> {
                if (!present.add(holder.value())) return;
                event.accept(new ItemStack(holder));
            });
        });
    }

    private void wanderer(WandererTradesEvent event) {
        Item seeds = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(FLORA, "flax_seeds"));
        if (seeds == Items.AIR) return;
        VillagerTrades.ItemListing listing = (trader, random) -> new MerchantOffer(
                new net.minecraft.world.item.trading.ItemCost(Items.EMERALD, 2),
                new ItemStack(seeds, 2), 4, 1, 0.05f);
        event.getRareTrades().add(listing);
    }

    /** Wild flax is climate-gated: below 5 °C, above 27 °C or under 20 hydration it stops ripening. */
    public static boolean mayGrow(BlockState state, ServerLevel level, BlockPos pos) {
        if (!state.hasProperty(FlaxBlock.WILD) || state.getValue(FlaxBlock.WILD)) return true;
        BlockPos soil = pos.below();
        if (!level.getBlockState(soil).is(TFC_FARMLAND)) return true;
        float temperature = net.dries007.tfc.util.climate.Climate.getInstantTemperature(level, pos);
        int hydration = net.dries007.tfc.common.blocks.soil.FarmlandBlock.getInstantHydration(level, soil);
        return temperature >= 5 && temperature <= 27 && hydration >= 20;
    }

    /** Basket harvesting may not bypass claim protection, including the upper flax half. */
    public static boolean mayHarvest(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null || level.isClientSide) return false;
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();
        if (!(block instanceof FlaxBlock)
                && !(block instanceof net.minecraft.world.level.block.BushBlock)
                && !(block instanceof net.minecraft.world.level.block.CocoaBlock)
                && !(block instanceof net.minecraft.world.level.block.CaveVines)) return true;
        if (!mayBreak(level, pos, state, player)) return false;
        if (block instanceof FlaxBlock && state.getValue(FlaxBlock.HALF) == DoubleBlockHalf.UPPER) {
            BlockPos lower = pos.below();
            return mayBreak(level, lower, level.getBlockState(lower), player);
        }
        return true;
    }

    private static boolean mayBreak(Level level, BlockPos pos, BlockState state, Player player) {
        return level.mayInteract(player, pos)
                && !NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, player)).isCanceled();
    }
}
