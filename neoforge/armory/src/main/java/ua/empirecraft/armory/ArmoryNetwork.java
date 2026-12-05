package ua.empirecraft.armory;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Vanilla menu buttons encode a signed byte; the armor catalog is much larger than 127. */
public final class ArmoryNetwork {
    private ArmoryNetwork() {}

    public record Selection(int menu, int recipe) implements CustomPacketPayload {
        public static final Type<Selection> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Armory.ID, "selection"));
        public static final StreamCodec<FriendlyByteBuf, Selection> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Selection::menu, ByteBufCodecs.VAR_INT, Selection::recipe, Selection::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void register(IEventBus bus) {
        bus.addListener(RegisterPayloadHandlersEvent.class, event -> {
            PayloadRegistrar registrar = event.registrar("1");
            registrar.playToServer(Selection.TYPE, Selection.CODEC, (selection, context) -> context.enqueueWork(() -> {
                var player = context.player();
                if (player == null || player.isSpectator() || selection.recipe() < 0 || selection.recipe() > 32700) return;
                if (player.containerMenu instanceof WorkshopMenu menu && menu.containerId == selection.menu()
                        && menu.stillValid(player)) menu.clickMenuButton(player, 100 + selection.recipe());
            }));
        });
    }

    public static void select(int menu, int recipe) {
        PacketDistributor.sendToServer(new Selection(menu, recipe));
    }
}
