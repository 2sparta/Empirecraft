package ua.empirecraft.armor;

import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.ItemAttributeModifierEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import ua.empirecraft.armor.client.LayerClient;

@Mod(LayeredArmor.ID)
public final class LayeredArmor {
    public static final String ID="empirecraft_armor";
    public static final SimpleChannel NETWORK=NetworkRegistry.newSimpleChannel(new ResourceLocation(ID,"main"),()->"3","3"::equals,"3"::equals);
    public record Toggle(boolean expanded) {}
    /** Server answer so the side panel always mirrors the menu the server actually accepts clicks for. */
    public record State(boolean expanded) {}
    public LayeredArmor() {
        MinecraftForge.EVENT_BUS.register(this);
        net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext.get().getModEventBus()
                .addListener((net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent event) -> event.enqueueWork(MittenCurios::register));
        NETWORK.registerMessage(0,Toggle.class,(packet,buffer)->buffer.writeBoolean(packet.expanded()),buffer->new Toggle(buffer.readBoolean()),(packet,context)->{
            var ctx=context.get();ctx.enqueueWork(()->{
                var player=ctx.getSender();boolean now=false;
                if(player!=null&&player.isAlive()&&!player.isSpectator()&&player.containerMenu instanceof LayerInventoryAccess access&&access.empirecraft$layers()!=null) {
                    var menu=player.containerMenu;
                    access.empirecraft$layers().expanded(packet.expanded()).ensureAttached();
                    menu.broadcastChanges();
                    now=access.empirecraft$layers().expanded();
                }
                if(player!=null)NETWORK.send(PacketDistributor.PLAYER.with(()->player),new State(now));
            });ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_SERVER));
        NETWORK.registerMessage(1,State.class,(packet,buffer)->buffer.writeBoolean(packet.expanded()),buffer->new State(buffer.readBoolean()),(packet,context)->{
            var ctx=context.get();
            ctx.enqueueWork(()->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->LayerClient.receive(packet.expanded())));
            ctx.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    @SubscribeEvent(priority=EventPriority.HIGH) public void use(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickItem event){ArmorUse.use(event);}
    @SubscribeEvent public void tick(net.minecraftforge.event.TickEvent.PlayerTickEvent event) {
        if(event.phase==net.minecraftforge.event.TickEvent.Phase.END&&event.player.tickCount%20==0)CuriosWear.drainPaddingCells(event.player);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public void attributes(ItemAttributeModifierEvent event) {
        var stack=event.getItemStack();if(!LayerData.layered(stack)||event.getSlotType()!=LayerData.slot(stack))return;
        var all=LayerData.pieces(stack);
        for(int layer=0;layer<all.size()-1;layer++)for(var entry:all.get(layer).getAttributeModifiers(event.getSlotType()).entries()) {
            var original=entry.getValue();
            event.addModifier(entry.getKey(),new AttributeModifier(LayerData.modifier(event.getSlotType(),layer,original.getId()),"Empirecraft armor layer",original.getAmount(),original.getOperation()));
        }
    }
    @SubscribeEvent public void tooltip(ItemTooltipEvent event) {
        if(!LayerData.layered(event.getItemStack()))return;
        event.getToolTip().add(Component.translatable("empirecraft.armor.layers"));
        for(var item:LayerData.pieces(event.getItemStack()))event.getToolTip().add(Component.literal(" • ").append(item.getHoverName()));
    }
}
