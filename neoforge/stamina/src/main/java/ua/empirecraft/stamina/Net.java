package ua.empirecraft.stamina;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Three tiny packets: bar state down to the HUD, visor and trot orders up to the server. */
public final class Net {
    private Net() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(Sync.TYPE, Sync.CODEC, Sync::handle);
        registrar.playToServer(ToggleVisor.TYPE, ToggleVisor.CODEC, ToggleVisor::handle);
        registrar.playToServer(ToggleJog.TYPE, ToggleJog.CODEC, ToggleJog::handle);
        registrar.playToServer(Swing.TYPE, Swing.CODEC, Swing::handle);
        registrar.playToServer(SprintState.TYPE, SprintState.CODEC, SprintState::handle);
    }

    public static void sync(ServerPlayer player) {
        boolean visor = Visor.isClosed(player.getItemBySlot(EquipmentSlot.HEAD));
        PacketDistributor.sendToPlayer(player,
                new Sync(StaminaData.stamina(player), StaminaData.ceiling(player), StaminaData.fatigue(player), visor));
    }

    public record Sync(double stamina, double ceiling, double fatigue, boolean visor) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(StaminaMod.ID, "sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Sync> CODEC = StreamCodec.composite(
                ByteBufCodecs.DOUBLE, Sync::stamina, ByteBufCodecs.DOUBLE, Sync::ceiling,
                ByteBufCodecs.DOUBLE, Sync::fatigue, ByteBufCodecs.BOOL, Sync::visor, Sync::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }

        static void handle(Sync payload, IPayloadContext context) {
            context.enqueueWork(() -> ClientState.accept(payload));
        }
    }

    public record ToggleVisor() implements CustomPacketPayload {
        public static final ToggleVisor INSTANCE = new ToggleVisor();
        public static final Type<ToggleVisor> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(StaminaMod.ID, "toggle_visor"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ToggleVisor> CODEC = StreamCodec.unit(INSTANCE);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }

        static void handle(ToggleVisor payload, IPayloadContext context) {
            context.enqueueWork(() -> {
                if (!(context.player() instanceof ServerPlayer sender)) return;
                boolean ok = Visor.toggle(sender);
                sender.displayClientMessage(Component.translatable(
                        ok ? (Visor.isClosed(sender.getItemBySlot(EquipmentSlot.HEAD))
                                ? "message.empirecraft_stamina.visor_down" : "message.empirecraft_stamina.visor_up")
                           : "message.empirecraft_stamina.visor_none"), true);
                sync(sender);
            });
        }
    }

    public record ToggleJog() implements CustomPacketPayload {
        public static final ToggleJog INSTANCE = new ToggleJog();
        public static final Type<ToggleJog> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(StaminaMod.ID, "toggle_jog"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ToggleJog> CODEC = StreamCodec.unit(INSTANCE);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }

        static void handle(ToggleJog payload, IPayloadContext context) {
            context.enqueueWork(() -> {
                if (!(context.player() instanceof ServerPlayer sender)) return;
                boolean next = !StaminaData.jog(sender);
                if (next && StaminaData.winded(sender)) next = false;
                StaminaData.jog(sender, next);
                StaminaEngine.applyPenalties(sender);
            });
        }
    }

    public record Swing() implements CustomPacketPayload {
        public static final Swing INSTANCE = new Swing();
        public static final Type<Swing> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(StaminaMod.ID, "swing"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Swing> CODEC = StreamCodec.unit(INSTANCE);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }

        static void handle(Swing payload, IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer sender) StaminaEngine.spendSwing(sender);
            });
        }
    }

    /**
     * The sprint key as the client sees it. A mod can hold the server-side flag back for a whole
     * run, which left sprint free of stamina on the live server while air swings were billed.
     */
    public record SprintState(boolean sprinting) implements CustomPacketPayload {
        public static final Type<SprintState> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(StaminaMod.ID, "sprint_state"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SprintState> CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, SprintState::sprinting, SprintState::new);

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }

        static void handle(SprintState payload, IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer sender) {
                    StaminaData.reportedSprint(sender, payload.sprinting());
                }
            });
        }
    }

    /** Values the HUD reads; filled by {@link Sync}. */    public static final class ClientState {
        public static double stamina = 100.0, ceiling = 100.0, fatigue = 0.0;
        public static boolean visor = false;
        /** False until a server has sent its first state: without it the bar would lie. */
        public static boolean synced = false;
        static void accept(Sync sync) {
            stamina = sync.stamina(); ceiling = sync.ceiling(); fatigue = sync.fatigue(); visor = sync.visor();
            synced = true;
        }
    }
}
