package ua.empirecraft.worldrules;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.CommandEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;

/**
 * Pack-wide content rules: enchanting and brewing stay closed, Create's doors are not
 * buildable, retired trade templates are pruned and the wandering trader carries seeds.
 */
@Mod(WorldRules.ID)
public final class WorldRules {
    public static final String ID = "empirecraft_world_rules";
    private static final Component CLOSED = Component.translatable("message.empirecraft_world_rules.closed");

    public WorldRules(IEventBus modBus) {
        NeoForge.EVENT_BUS.register(this);
    }

    private static String blockId(BlockState state) {
        ResourceLocation key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return key == null ? null : key.toString();
    }

    private static String itemId(ItemStack stack) {
        if (stack.isEmpty()) return null;
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return key == null ? null : key.toString();
    }

    @SubscribeEvent
    public void beforeStart(ServerAboutToStartEvent event) {
        TradePolicy.initialize();
    }

    @SubscribeEvent
    public void stopped(ServerStoppedEvent event) {
        // nothing held between worlds
    }

    @SubscribeEvent
    public void interact(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().isClientSide()) return;
        String held = itemId(event.getItemStack());
        String target = blockId(event.getLevel().getBlockState(event.getPos()));
        if (ContentPolicy.createDoor(held) || ContentPolicy.createDoor(target)) {
            event.setCanceled(true);
            return;
        }
        if (ContentPolicy.closedStation(target)) {
            event.setCanceled(true);
            event.getEntity().displayClientMessage(CLOSED, true);
        }
    }

    @SubscribeEvent
    public void place(BlockEvent.EntityPlaceEvent event) {
        BlockState placed = event.getPlacedBlock();
        if (placed != null && ContentPolicy.closedStation(blockId(placed))) event.setCanceled(true);
    }

    @SubscribeEvent
    public void command(CommandEvent event) {
        var source = event.getParseResults().getContext().getSource();
        String name = event.getParseResults().getReader().getString().trim();
        if (!name.startsWith("enchant")) return;
        source.sendFailure(CLOSED);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public void villagerTrades(VillagerTradesEvent event) {
        for (var offers : event.getTrades().values()) {
            offers.removeIf(offer -> offer.getClass().getName().equals(
                    "net.minecraft.world.entity.npc.VillagerTrades$EnchantBookForEmeralds"));
        }
    }

    @SubscribeEvent
    public void wandererTrades(net.neoforged.neoforge.event.village.WandererTradesEvent event) {
        SeedMarket.trades(event);
    }
}
