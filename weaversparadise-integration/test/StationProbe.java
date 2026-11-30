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
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.resources.ResourceLocation;
import xox.labvorty.weaversparadise.data.recipe.ClothcraftingRecipe;
import xox.labvorty.weaversparadise.data.recipe.SpinningJennyRecipe;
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
            station.m_6836_(DyemakingMenu.PIGMENT, new ItemStack(entry.pigmentItem(), 2));
            station.m_6836_(DyemakingMenu.ACCENT, ItemStack.f_41583_);
            menu.m_38946_();
            if (entry.pattern()) {
                check(output.m_7993_().m_41619_(), "Pattern waits for accent");
                station.m_6836_(DyemakingMenu.ACCENT, new ItemStack(entry.accentItem(), 2));
                menu.m_38946_();
            }
            other.m_38946_();
            check(output.m_7993_().m_41784_().m_128461_("dyeType").equals(entry.id()), "Preview " + entry.id());
            menu.m_150399_(outputSlot, 0, ClickType.PICKUP, player);
            check(menu.m_142621_().m_41784_().m_128451_("amount") == 10, "Bottle has ten uses");
            check(station.m_8020_(DyemakingMenu.PIGMENT).m_41613_() == 1, "One pigment consumed");
            if (entry.pattern()) check(station.m_8020_(DyemakingMenu.ACCENT).m_41613_() == 1, "Accent consumed");
            check(station.m_8020_(DyemakingMenu.BOTTLE).m_41613_() == 1, "One bottle consumed");
            check(!other.m_7648_(player, outputSlot).m_41619_(), "Shift-click succeeds");
            check(station.m_8020_(DyemakingMenu.BOTTLE).m_41619_(), "Shift-click consumes a bottle");
            check(menu.m_7648_(player, outputSlot).m_41619_(), "Stale preview cannot be taken");
            check(station.m_8020_(DyemakingMenu.TEMPLATE).m_41613_() == 1, "Template reusable");
            menu.m_142503_(ItemStack.f_41583_);
        }
        if (ModList.get().isLoaded("floraexpansion")) checkLinen(server);
        System.out.println("WEAVERS_PROBE_PASS all 20 recipes, previews, normal pickup, shift-click and shared station");
        server.m_7570_(false);
    }

    private void checkLinen(net.minecraft.server.MinecraftServer server) {
        var recipes = server.m_129894_();
        var thread = recipes.m_44043_(MedievalDyes.resource("linen/spin_linen_thread")).orElseThrow();
        var fiber = new ItemStack(ForgeRegistries.ITEMS.getValue(ResourceLocation.fromNamespaceAndPath(
                "floraexpansion", "flax_fiber")));
        check(thread.m_7527_().size() == 4 && thread.m_7527_().stream().allMatch(i -> i.test(fiber)),
                "Linen thread takes four Flora flax fibres");
        var threads = thread.m_8043_(server.m_206579_());
        check(threads.m_41613_() == 2, "Four flax fibres produce two threads");
        var spool = (SpinningJennyRecipe) recipes.m_44043_(MedievalDyes.resource("linen/spool_linen")).orElseThrow();
        check(spool.getInput().test(threads) && spool.getCountRequired() == 2, "Jenny uses linen thread");
        var loom = (ClothcraftingRecipe) recipes.m_44043_(
                MedievalDyes.resource("quality/cloth/cloth_linen_recipe")).orElseThrow();
        check(loom.getIngredient().test(spool.m_8043_(server.m_206579_()))
                && loom.getSpoolCost() == 6 && loom.getSpoolReturnCount() == 6
                && spool.getCatalyst().test(loom.getSpoolReturn()), "Loom returns all linen spools");
        check(loom.getTiers().size() == 11 && loom.getTiers().get(10).result().m_41784_().m_128451_("quality") == 10,
                "Linen cloth uses the woven quality tiers");
        for (String name : new String[]{"cape_linen", "shirt_linen", "long_sleeve_linen", "pants_linen", "skirt_linen"}) {
            check(recipes.m_44043_(MedievalDyes.resource("quality/clothing/craft/" + name + "_recipe")).isPresent(),
                    "Linen sewing recipe " + name);
        }
        for (String name : new String[]{"tfc/evaporate_salt_water", "tfc/spruce_nuts", "basket", "apple_juice"}) {
            check(recipes.m_44043_(ResourceLocation.fromNamespaceAndPath("floraexpansion", name)).isPresent(),
                    "Flora recipe " + name);
        }
        System.out.println("WEAVERS_PROBE_PASS Flora and TFC recipes, linen thread, spools, cloth and five garments");
    }

    private void check(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
