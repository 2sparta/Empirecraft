package ua.empirecraft.stationprobe;
import java.nio.file.Path;
import java.util.ArrayList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.repository.RepositorySource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraftforge.event.AddPackFindersEvent;
import ua.empirecraft.weavers.MedievalGuide;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import ua.empirecraft.weavers.MedievalDyes;
import xox.labvorty.weaversparadise.blocks.entities.DyemakingBlockEntity;
import xox.labvorty.weaversparadise.gui.menu.DyemakingMenu;
import xox.labvorty.weaversparadise.init.WeaversParadiseBlocks;

@Mod("stationprobe")
public class StationProbe {
    public StationProbe() {
        MinecraftForge.EVENT_BUS.addListener(this::run);
    }

    private void run(ServerStartedEvent event) {
        var sources = new ArrayList<RepositorySource>();
        sources.add(accept -> accept.accept(Pack.m_245429_("empirecraft_builtin_translations", Component.m_237113_("Original"),
                true, id -> new PathPackResources(id, Path.of("legacy-translations"), true),
                PackType.CLIENT_RESOURCES, Pack.Position.TOP, PackSource.f_10528_)));
        MedievalGuide.packs(new AddPackFindersEvent(PackType.CLIENT_RESOURCES, sources::add));
        var repo = new PackRepository(sources.toArray(RepositorySource[]::new));
        repo.m_10506_();
        try (var manager = new MultiPackResourceManager(PackType.CLIENT_RESOURCES, repo.m_10525_())) {
            var entry = MedievalDyes.resource("patchouli_books/weavers_manual/uk_ua/entries/dyemaking/learning_the_basics.json");
            check(manager.m_213713_(entry).orElseThrow().m_215506_().equals("weaversparadise_medieval_guide"),
                    "New guide overrides pinned translation pack");
            var old = MedievalDyes.resource("patchouli_books/weavers_manual/uk_ua/entries/other/pride_flags.json");
            check(manager.m_213713_(old).isEmpty(), "Legacy guide entry removed");
        }
        var server = event.getServer();
        var level = server.m_129880_(Level.f_46428_);
        var player = FakePlayerFactory.getMinecraft(level);
        BlockPos pos = new BlockPos(0, 80, 0);
        level.m_46597_(pos, WeaversParadiseBlocks.DYEMAKING_BLOCK.get().m_49966_());
        player.m_6034_(0.5, 80.5, 0.5);
        var station = (DyemakingBlockEntity) level.m_7702_(pos);
        var menu = new DyemakingMenu(1, player.m_150109_(), new FriendlyByteBuf(Unpooled.buffer()).m_130064_(pos));
        var other = new DyemakingMenu(2, player.m_150109_(), new FriendlyByteBuf(Unpooled.buffer()).m_130064_(pos));
        var output = menu.get().get(0);
        int outputSlot = output.f_40219_;
        for (var entry : MedievalDyes.PALETTE) {
            var recipeId = MedievalDyes.resource("medieval/" + entry.templateId());
            check(server.m_129894_().m_44043_(recipeId).isPresent(), "Crafting recipe " + entry.id());
            station.m_6836_(DyemakingMenu.TEMPLATE, MedievalDyes.template(entry));
            station.m_6836_(DyemakingMenu.BOTTLE, new ItemStack(MedievalDyes.vanilla("glass_bottle"), 2));
            check(menu.get().size() == 12, "Station has template, nine pigments, bottle and result");
            for (int i = 1; i < 9; i++) {
                station.m_6836_(i, new ItemStack(i > 6 && entry.pattern() ? entry.accentItem() : entry.pigmentItem(), 2));
            }
            station.m_6836_(9, ItemStack.f_41583_);
            menu.m_38946_();
            check(output.m_7993_().m_41619_(), "Eight occupied sockets give no result");
            var incorrect = new ItemStack(MedievalDyes.vanilla("dirt"), 2);
            check(!menu.get().get(9).m_5857_(incorrect) && !station.m_7155_(9, incorrect, Direction.UP),
                    "Menu and hopper reject incorrect input");
            if (entry.pattern()) {
                station.m_6836_(9, new ItemStack(entry.pigmentItem(), 2));
                menu.m_38946_();
                check(output.m_7993_().m_41619_(), "Wrong colour in bottom row gives no result");
            }
            var correct = new ItemStack(entry.pattern() ? entry.accentItem() : entry.pigmentItem(), 2);
            check(menu.get().get(9).m_5857_(correct) && station.m_7155_(9, correct, Direction.UP),
                    "Menu and hopper agree on the correct input");
            station.m_6836_(9, correct);
            menu.m_38946_();
            other.m_38946_();
            check(output.m_7993_().m_41784_().m_128461_("dyeType").equals(entry.id()), "Preview " + entry.id());
            menu.m_150399_(outputSlot, 0, ClickType.PICKUP, player);
            check(menu.m_142621_().m_41784_().m_128451_("amount") == 10, "Bottle has ten uses");
            for (int i = 1; i <= 9; i++) {
                check(station.m_8020_(i).m_41613_() == 1, "One pigment consumed from each socket");
            }
            check(station.m_8020_(DyemakingMenu.BOTTLE).m_41613_() == 1, "One bottle consumed");
            check(!other.m_7648_(player, outputSlot).m_41619_(), "Shift-click succeeds");
            check(station.m_8020_(DyemakingMenu.BOTTLE).m_41619_(), "Shift-click consumes a bottle");
            for (int i = 1; i <= 9; i++) {
                check(station.m_8020_(i).m_41619_(), "Shift-click consumes all nine pigments");
            }
            check(menu.m_7648_(player, outputSlot).m_41619_(), "Stale preview cannot be taken");
            check(station.m_8020_(DyemakingMenu.TEMPLATE).m_41613_() == 1, "Template reusable");
            menu.m_142503_(ItemStack.f_41583_);
        }
        var pattern = MedievalDyes.PALETTE.stream().filter(MedievalDyes.PaletteEntry::pattern).findFirst().orElseThrow();
        station.m_6836_(DyemakingMenu.TEMPLATE, MedievalDyes.template(pattern));
        player.m_150109_().m_6836_(9, new ItemStack(pattern.pigmentItem(), 6));
        player.m_150109_().m_6836_(10, new ItemStack(pattern.accentItem(), 3));
        check(!menu.m_7648_(player, outputSlot + 1).m_41619_(), "Shift-click fills base slots");
        check(!menu.m_7648_(player, outputSlot + 2).m_41619_(), "Shift-click fills accent slots");
        for (int i = 1; i <= 9; i++) {
            var stack = station.m_8020_(i);
            check(stack.m_41613_() == 1 && stack.m_150930_(i > 6 ? pattern.accentItem() : pattern.pigmentItem()),
                    "Shift-click distributes one pigment to each correct socket");
        }
        System.out.println("WEAVERS_PROBE_PASS all 20 nine-pigment recipes, input transfer, pickup and shared station");
        server.m_7570_(false);
    }

    private void check(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
