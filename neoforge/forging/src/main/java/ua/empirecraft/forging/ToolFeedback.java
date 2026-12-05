package ua.empirecraft.forging;

import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.level.BlockEvent;


/** Common-side listeners; no client class loading and no permanent fake 'broken' quality NBT. */
public final class ToolFeedback {
    private static final ToolNoticeGate notices=new ToolNoticeGate();
    private static final Set<String> qualityKeys=Set.of("tooltip.empirecraft.poor","tooltip.empirecraft.well",
        "tooltip.empirecraft.expert","tooltip.empirecraft.perfect","tooltip.empirecraft.master","tooltip.empirecraft.item_broken");
    private ToolFeedback() {}
    public static boolean tool(ItemStack stack){return !stack.isEmpty() && (stack.getItem() instanceof DiggerItem || stack.getItem() instanceof ShearsItem);}
    public static void mining(PlayerEvent.BreakSpeed event){
        var player=event.getEntity();var stack=player.getMainHandItem();
        if(player.isCreative() || !tool(stack))return;
        event.setNewSpeed(EquipmentQuality.broken(stack) ? 0 : MiningRules.speed(EquipmentQuality.quality(stack),event.getNewSpeed()));

    }
    public static void equipment(LivingEquipmentChangeEvent event){
        if(!(event.getEntity() instanceof ServerPlayer player) || event.getSlot()!=EquipmentSlot.MAINHAND && event.getSlot()!=EquipmentSlot.OFFHAND)return;
        ItemStack before=event.getFrom(),after=event.getTo();
        if(tool(before) && tool(after) && before.getItem()==after.getItem() && !EquipmentQuality.broken(before) && EquipmentQuality.broken(after)){
            player.playNotifySound(SoundEvents.ANVIL_LAND,SoundSource.PLAYERS,0.45f,1.4f);
            player.displayClientMessage(Component.translatable("message.empirecraft.tool.broken").withStyle(ChatFormatting.RED).withStyle(ChatFormatting.BOLD),true);
        }
    }
    private static void warn(ServerPlayer player){
        if(!notices.allow(player.getUUID(),System.nanoTime()/1_000_000L))return;
        player.displayClientMessage(Component.translatable("message.empirecraft.tool.cannot_mine").withStyle(ChatFormatting.RED),true);
        player.playNotifySound(SoundEvents.ANVIL_LAND,SoundSource.PLAYERS,0.25f,0.7f);
    }
    public static void leftClick(PlayerInteractEvent.LeftClickBlock event){
        var player=event.getEntity();var stack=player.getMainHandItem();
        if(player.isCreative() || !tool(stack) || !EquipmentQuality.broken(stack))return;
        event.setCanceled(true);
        if(player instanceof ServerPlayer server && (event.getAction()==PlayerInteractEvent.LeftClickBlock.Action.START || event.getAction()==PlayerInteractEvent.LeftClickBlock.Action.CLIENT_HOLD))warn(server);
    }
    public static void breakBlock(BlockEvent.BreakEvent event){
        var player=event.getPlayer();var stack=player.getMainHandItem();
        if(!player.isCreative() && tool(stack) && EquipmentQuality.broken(stack)){
            event.setCanceled(true);if(player instanceof ServerPlayer server)warn(server);
        }
    }
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event){notices.forget(event.getEntity().getUUID());}
    public static void tooltip(ItemTooltipEvent event){
        var stack=event.getItemStack();if(!tool(stack) && !EquipmentQuality.equipment(stack))return;
        var lines=event.getToolTip();
        if(EquipmentQuality.broken(stack)){
            lines.removeIf(line->line.getContents() instanceof TranslatableContents text && qualityKeys.contains(text.getKey()));
            int at=Math.min(1,lines.size());
            lines.add(at++,Component.translatable("tooltip.empirecraft.tool.broken_quality").withStyle(ChatFormatting.RED).withStyle(ChatFormatting.BOLD));
            String quality=EquipmentQuality.quality(stack);
            if(Set.of("poor","well","expert","perfect","master").contains(quality))
                lines.add(at++,Component.translatable("tooltip.empirecraft.tool.repair_quality",Component.translatable("tooltip.empirecraft."+quality)).withStyle(ChatFormatting.GRAY));
            lines.add(at,Component.translatable("tooltip.empirecraft.tool.repair").withStyle(ChatFormatting.GRAY));
        }else if(tool(stack)){
            String quality=EquipmentQuality.quality(stack);
            if(quality.equals("perfect") || quality.equals("master"))lines.add(Component.translatable("tooltip.empirecraft.tool.mining_"+quality).withStyle(ChatFormatting.GRAY));
        }
    }
}
