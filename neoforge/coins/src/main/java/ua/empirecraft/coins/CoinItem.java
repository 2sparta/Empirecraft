package ua.empirecraft.coins;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** A coin: right-click changes one into ten smaller, Shift + right-click joins ten into one larger. */
public final class CoinItem extends Item {
    public final Coins.Kind kind;

    public CoinItem(Coins.Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide || !(player instanceof ServerPlayer server)) return InteractionResultHolder.success(stack);
        String done = player.isShiftKeyDown() ? Wallet.merge(server, hand) : Wallet.split(server, hand);
        server.displayClientMessage(Component.literal(done), true);
        level.playSound(null, player.blockPosition(), SoundEvents.CHAIN_STEP, SoundSource.PLAYERS, 0.6F, 1.6F);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        String key = "empirecraft_coins.tooltip." + kind.name().toLowerCase(java.util.Locale.ROOT);
        lines.add(Component.translatable(key).withStyle(ChatFormatting.GOLD));
        if (kind.smaller() != null) lines.add(Component.translatable("empirecraft_coins.tooltip.split").withStyle(ChatFormatting.GRAY));
        if (kind.larger() != null) lines.add(Component.translatable("empirecraft_coins.tooltip.merge").withStyle(ChatFormatting.GRAY));
    }
}
