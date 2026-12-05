package ua.posters;

import com.simibubi.create.content.schematics.SchematicItem;
import com.simibubi.create.content.schematics.table.SchematicTableBlockEntity;
import com.simibubi.create.content.schematics.table.SchematicTableMenu;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class PosterNetwork {
   private static final Map<ServerPlayer, Long> LAST = new WeakHashMap<>();

   private PosterNetwork() {}

   public static void register(RegisterPayloadHandlersEvent event) {
      var registrar = event.registrar("3");
      registrar.playToServer(Request.TYPE, Request.STREAM_CODEC, PosterNetwork::onRequest);
      registrar.playToClient(Result.TYPE, Result.STREAM_CODEC, PosterNetwork::onResult);
   }

   private static void onResult(Result result, IPayloadContext context) {
      context.enqueueWork(() -> PosterClient.result(result));
   }

   private static void reply(ServerPlayer player, Request request, String error, boolean printed, CompoundTag drawing) {
      PacketDistributor.sendToPlayer(player, new Result(request.container, request.serial, error, printed, drawing));
   }

   private static void onRequest(Request request, IPayloadContext context) {
      if (!(context.player() instanceof ServerPlayer player)) {
         return;
      }
      context.enqueueWork(() -> handle(player, request));
   }

   private static void handle(ServerPlayer player, Request request) {
      if (!(player.containerMenu instanceof SchematicTableMenu menu)
         || menu.containerId != request.container
         || !menu.stillValid(player)
         || menu.contentHolder == null
         || !menu.contentHolder.canPlayerUse(player)) {
         reply(player, request, "table", false, null);
         return;
      }
      if (menu.contentHolder.isUploading) {
         reply(player, request, "upload", false, null);
         return;
      }
      long now = System.nanoTime();
      Long last = LAST.get(player);
      if (last != null && now - last < 400_000_000L) {
         reply(player, request, "wait", false, null);
         return;
      }
      LAST.put(player, now);
      if (request.mask == 0 || (request.mask & -64) != 0) {
         reply(player, request, "views", false, null);
         return;
      }
      ItemStack schematic = menu.contentHolder.inventory.getStackInSlot(1);
      if (!(schematic.getItem() instanceof SchematicItem)) {
         schematic = player.getMainHandItem();
      }
      if (!(schematic.getItem() instanceof SchematicItem)) {
         schematic = player.getOffhandItem();
      }
      if (!(schematic.getItem() instanceof SchematicItem)) {
         reply(player, request, "schematic", false, null);
         return;
      }
      String title = request.title.strip().replaceAll("[\\p{Cntrl}§]", "");
      if (title.isBlank()) {
         String file = schematic.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString("File");
         if (file.isEmpty()) {
            file = schematic.getHoverName().getString();
         }
         title = file.endsWith(".nbt") ? file.substring(0, file.length() - 4) : file;
      }
      if (title.length() > 64) {
         title = title.substring(0, 64);
      }
      PosterOptions options;
      try {
         options = new PosterOptions(request.size, request.scale, request.muted);
      } catch (IllegalArgumentException invalid) {
         reply(player, request, "options", false, null);
         return;
      }
      CompoundTag drawing;
      try {
         drawing = SchematicDrawing.create(schematic, request.mask, title, options);
      } catch (SchematicDrawing.Failure failure) {
         reply(player, request, failure.code, false, null);
         return;
      }
      if (!DrawingData.fits(drawing)) {
         reply(player, request, "scale", false, drawing);
         return;
      }
      if (request.print) {
         var inventory = player.getInventory();
         boolean creative = player.getAbilities().instabuild;
         if (!creative && (count(inventory, Items.PAPER) < options.paper() || count(inventory, Items.INK_SAC) < options.ink())) {
            reply(player, request, "materials", false, drawing);
            return;
         }
         if (inventory.items.stream().noneMatch(ItemStack::isEmpty)) {
            reply(player, request, "inventory", false, drawing);
            return;
         }
         if (!creative) {
            consume(inventory, Items.PAPER, options.paper());
            consume(inventory, Items.INK_SAC, options.ink());
         }
         ItemStack poster = new ItemStack(CreatePosters.ITEM.get());
         PosterItem.setDrawing(poster, drawing);
         if (!inventory.add(poster)) {
            reply(player, request, "inventory", false, drawing);
            return;
         }
         inventory.setChanged();
      }
      reply(player, request, "", request.print, drawing);
   }

   static int count(net.minecraft.world.entity.player.Inventory inventory, Item item) {
      int total = 0;
      for (ItemStack stack : inventory.items) {
         if (stack.is(item)) {
            total += stack.getCount();
         }
      }
      return total;
   }

   static void consume(net.minecraft.world.entity.player.Inventory inventory, Item item, int amount) {
      for (ItemStack stack : inventory.items) {
         if (stack.is(item)) {
            int taken = Math.min(amount, stack.getCount());
            stack.shrink(taken);
            amount -= taken;
            if (amount == 0) {
               return;
            }
         }
      }
   }

   public record Request(int container, int serial, int mask, String title, boolean print, int size, int scale,
                         boolean muted) implements CustomPacketPayload {
      public static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("create_posters", "request"));
      public static final StreamCodec<RegistryFriendlyByteBuf, Request> STREAM_CODEC = StreamCodec.of(
         (buf, value) -> {
            buf.writeInt(value.container);
            buf.writeInt(value.serial);
            buf.writeByte(value.mask);
            buf.writeUtf(value.title, 64);
            buf.writeBoolean(value.print);
            buf.writeByte(value.size);
            buf.writeByte(value.scale);
            buf.writeBoolean(value.muted);
         },
         buf -> new Request(buf.readInt(), buf.readInt(), buf.readUnsignedByte(), buf.readUtf(64), buf.readBoolean(),
            buf.readUnsignedByte(), buf.readUnsignedByte(), buf.readBoolean())
      );

      @Override
      public Type<? extends CustomPacketPayload> type() {
         return TYPE;
      }
   }

   public record Result(int container, int serial, String error, boolean printed,
                        CompoundTag drawing) implements CustomPacketPayload {
      public static final Type<Result> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("create_posters", "result"));
      public static final StreamCodec<RegistryFriendlyByteBuf, Result> STREAM_CODEC = StreamCodec.of(
         (buf, value) -> {
            buf.writeInt(value.container);
            buf.writeInt(value.serial);
            buf.writeUtf(value.error, 32);
            buf.writeBoolean(value.printed);
            buf.writeNbt(value.drawing);
         },
         buf -> new Result(buf.readInt(), buf.readInt(), buf.readUtf(32), buf.readBoolean(), buf.readNbt())
      );

      @Override
      public Type<? extends CustomPacketPayload> type() {
         return TYPE;
      }
   }
}
