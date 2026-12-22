package ua.empirecraft.diplomacy;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Signatures drawn by hand and treaty papers between nations.
 *
 * <p>Players: {@code /t menu} → «Підпис» (or {@code /diplo signature}) draws the signature; «Дипломатія» (or
 * {@code /diplo paper}) gives a blank treaty paper; right click with the paper opens it; its «Копія» button or
 * {@code /diplo copy <count>} makes copies. Heads of nations:
 * {@code /diplo adviser add|remove <гравець>}, {@code /diplo advisers}.
 */
@Mod(Diplomacy.MODID)
public final class Diplomacy {
    public static final String MODID = "empirecraft_diplomacy";

    public Diplomacy(IEventBus modBus) {
        modBus.addListener(Net::register);
        // The server half needs the nations of townyforge; a client without it only draws the screens.
        if (ModList.get().isLoaded("townyforge")) {
            NeoForge.EVENT_BUS.addListener(Diplomacy::commands);
            NeoForge.EVENT_BUS.addListener(Diplomacy::rightClick);
        }
    }

    private static void rightClick(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            // The client must not also use the paper, or the hand swings for nothing.
            if (Papers.docIdOnClient(event.getItemStack())) {
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
            }
            return;
        }
        UUID id = Papers.docId(event.getItemStack());
        if (id == null) return;
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
        Papers.open(player, id);
    }

    private static void commands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("diplo")
                .then(Commands.literal("signature").executes(c -> {
                    Papers.openSignature(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("paper").executes(c -> {
                    Papers.giveBlank(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("copy").executes(c -> {
                            Papers.copyHeld(c.getSource().getPlayerOrException(), 1);
                            return 1;
                        })
                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 64)).executes(c -> {
                            Papers.copyHeld(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "count"));
                            return 1;
                        })))
                .then(Commands.literal("advisers").executes(c -> {
                    Papers.listAdvisers(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("adviser")
                        .then(Commands.literal("add").then(Commands.argument("player", EntityArgument.player()).executes(c -> {
                            Papers.appoint(c.getSource().getPlayerOrException(), EntityArgument.getPlayer(c, "player"), true);
                            return 1;
                        })))
                        .then(Commands.literal("remove").then(Commands.argument("name", StringArgumentType.word()).executes(c -> {
                            Papers.unappoint(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "name"));
                            return 1;
                        })))));
    }
}
