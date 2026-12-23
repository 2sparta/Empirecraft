package ua.empirecraft.diplomacy;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Signatures and seals drawn by hand, treaties between countries, petitions, charters and passports.
 *
 * <p>Players: {@code /t menu} → «Підпис» (or {@code /diplo signature}) draws the signature; «Дипломатія» (or
 * {@code /diplo paper}) gives a blank treaty paper; right click with the paper opens it; its «Копія» button or
 * {@code /diplo copy <count>} makes copies.
 * The head of a country and its deputy (api.Ranks) speak for it.
 */
@Mod(Diplomacy.MODID)
public final class Diplomacy {
    public static final String MODID = "empirecraft_diplomacy";
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredItem<Item> SEAL = ITEMS.registerSimpleItem("seal_stamp"), PASSPORT = ITEMS.registerSimpleItem("passport"),
            PETITION = ITEMS.registerSimpleItem("petition"), CHARTER = ITEMS.registerSimpleItem("charter");
    static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("EmpireCraft/diplomacy");

    public Diplomacy(IEventBus modBus) {
        ITEMS.register(modBus);
        Sounds.SOUNDS.register(modBus);
        modBus.addListener(Net::register);
        // The server half needs the nations of townyforge; a client without it only draws the screens.
        if (ModList.get().isLoaded("townyforge")) {
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, net.neoforged.neoforge.event.server.ServerStartedEvent.class, e -> {
                Papers.adoptAdvisers();
                Papers.fillArchives();
            });
            NeoForge.EVENT_BUS.addListener(Diplomacy::commands);
            NeoForge.EVENT_BUS.addListener(Diplomacy::rightClick);
            NeoForge.EVENT_BUS.addListener(Diplomacy::show);
        }
    }

    private static void rightClick(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            // The client must not also use the paper, or the hand swings for nothing.
            if (Papers.docIdOnClient(event.getItemStack()) || Seals.is(event.getItemStack())) {
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
            }
            return;
        }
        if (Seals.is(event.getItemStack())) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            Deeds.look(player, event.getItemStack());
            return;
        }
        UUID id = Papers.docId(event.getItemStack());
        if (id == null) return;
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
        Papers.open(player, id);
    }

    /** A passport in hand and a click on somebody: they see it. */
    private static void show(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof net.minecraft.world.entity.player.Player) || !event.getItemStack().is(PASSPORT.get())
                || Papers.docId(event.getItemStack()) == null) return;
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
        if (event.getEntity() instanceof ServerPlayer from && event.getTarget() instanceof ServerPlayer to)
            Deeds.show(from, to, Papers.docId(event.getItemStack()));
    }

    private static void commands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("diplo")
                .then(Commands.literal("signature").executes(c -> {
                    Papers.openSignature(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("name").executes(c -> {
                    People.open(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("paper").executes(c -> {
                    Papers.giveBlank(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("seal").executes(c -> {
                    ServerPlayer player = c.getSource().getPlayerOrException();
                    Seals.open(player, ua.empirecraft.townyforge.api.Countries.of(player.getUUID())
                            .filter(k -> k.isLeader(player.getUUID())).isPresent());
                    return 1;
                }))
                .then(Commands.literal("letter").executes(c -> {
                    Deeds.letter(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("petition").executes(c -> {
                    Deeds.petition(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("copy").executes(c -> {
                            Papers.copyHeld(c.getSource().getPlayerOrException(), 1);
                            return 1;
                        })
                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 64)).executes(c -> {
                            Papers.copyHeld(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "count"));
                            return 1;
                        }))));
    }
}
