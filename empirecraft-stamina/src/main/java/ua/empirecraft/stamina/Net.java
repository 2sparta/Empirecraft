package ua.empirecraft.stamina;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Three tiny packets: bar state down to the HUD, visor and trot orders up to the server. */
public final class Net {
    private static final String VERSION = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(StaminaMod.ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    public static void register() {
        CHANNEL.registerMessage(0, Sync.class, Sync::encode, Sync::decode, Sync::handle);
        CHANNEL.registerMessage(1, ToggleVisor.class, ToggleVisor::encode, ToggleVisor::decode, ToggleVisor::handle);
        CHANNEL.registerMessage(2, ToggleJog.class, ToggleJog::encode, ToggleJog::decode, ToggleJog::handle);
    }

    public static void sync(net.minecraft.server.level.ServerPlayer player) {
        boolean visor = Visor.isClosed(player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD));
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new Sync(StaminaData.stamina(player), StaminaData.ceiling(player), StaminaData.fatigue(player), visor));
    }

    public record Sync(double stamina, double ceiling, double fatigue, boolean visor) {
        public void encode(FriendlyByteBuf buf) {
            buf.writeDouble(stamina); buf.writeDouble(ceiling); buf.writeDouble(fatigue); buf.writeBoolean(visor);
        }
        public static Sync decode(FriendlyByteBuf buf) {
            return new Sync(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readBoolean());
        }
        public void handle(Supplier<net.minecraftforge.network.NetworkEvent.Context> ctx) {
            var context = ctx.get();
            context.enqueueWork(() -> ClientState.accept(this));
            context.setPacketHandled(true);
        }
    }

    public record ToggleVisor() {
        public static void encode(ToggleVisor msg, FriendlyByteBuf buf) {}
        public static ToggleVisor decode(FriendlyByteBuf buf) { return new ToggleVisor(); }
        public static void handle(ToggleVisor msg, Supplier<net.minecraftforge.network.NetworkEvent.Context> ctx) {
            var context = ctx.get();
            context.enqueueWork(() -> {
                var sender = context.getSender();
                if (sender == null) return;
                boolean ok = Visor.toggle(sender);
                sender.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                        ok ? (Visor.isClosed(sender.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD))
                                ? "message.empirecraft_stamina.visor_down" : "message.empirecraft_stamina.visor_up")
                           : "message.empirecraft_stamina.visor_none"), true);
                sync(sender);
            });
            context.setPacketHandled(true);
        }
    }

    public record ToggleJog() {
        public static void encode(ToggleJog msg, FriendlyByteBuf buf) {}
        public static ToggleJog decode(FriendlyByteBuf buf) { return new ToggleJog(); }
        public static void handle(ToggleJog msg, Supplier<net.minecraftforge.network.NetworkEvent.Context> ctx) {
            var context = ctx.get();
            context.enqueueWork(() -> {
                var sender = context.getSender();
                if (sender == null) return;
                boolean next = !StaminaData.jog(sender);
                if (next && StaminaData.winded(sender)) next = false;
                StaminaData.jog(sender, next);
                StaminaEngine.applyPenalties(sender);
            });
            context.setPacketHandled(true);
        }
    }

    /** Values the HUD reads; filled by {@link Sync}. */
    public static final class ClientState {
        public static double stamina = 100.0, ceiling = 100.0, fatigue = 0.0;
        public static boolean visor = false;
        /** False until a server has sent its first state: without it the bar would lie. */
        public static boolean synced = false;
        static void accept(Sync sync) {
            stamina = sync.stamina(); ceiling = sync.ceiling(); fatigue = sync.fatigue(); visor = sync.visor();
            synced = true;
        }
    }

    private Net() {}
}
