package ua.empirecraft.workshop;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Entry point: keeps the casting jobs ticking and carries the diameter typed into the menu. */
@Mod(Workshop.ID)
public final class Workshop {
    public static final String ID = "empirecraft_workshop";

    public Workshop(IEventBus modBus) {
        modBus.addListener(Workshop::payloads);
        NeoForge.EVENT_BUS.addListener((LevelTickEvent.Post event) -> {
            if (event.getLevel() instanceof ServerLevel level) CastJobs.get(level).tick(level);
        });
    }

    private static void payloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(Diameter.TYPE, Diameter.STREAM_CODEC, Diameter::handle);
    }

    public static void diameter(int menu, int value) {
        PacketDistributor.sendToServer(new Diameter(menu, value));
    }

    public record Diameter(int menu, int value) implements CustomPacketPayload {
        public static final Type<Diameter> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(ID, "diameter"));
        public static final StreamCodec<FriendlyByteBuf, Diameter> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Diameter::menu,
                ByteBufCodecs.VAR_INT, Diameter::value,
                Diameter::new);

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public static void handle(Diameter payload, IPayloadContext context) {
            context.enqueueWork(() -> {
                var player = context.player();
                if (player == null) return;
                var menu = player.containerMenu;
                if (menu.containerId == payload.menu() && menu instanceof CastAccess cast)
                    cast.workshop$diameter(payload.value());
            });
        }
    }
}
