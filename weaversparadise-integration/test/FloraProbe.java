package ua.empirecraft.stationprobe;

import de.artemis.floraexpansion.common.block.FlaxBlock;
import de.artemis.floraexpansion.common.item.BasketHarvestHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import ua.empirecraft.weavers.MedievalDyes;
import xox.labvorty.weaversparadise.data.recipe.ClothcraftingRecipe;
import xox.labvorty.weaversparadise.data.recipe.SpinningJennyRecipe;

@Mod.EventBusSubscriber(modid = "stationprobe")
public final class FloraProbe {
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void run(ServerStartedEvent event) {
        var server = event.getServer();
        var level = server.m_129880_(Level.f_46428_);
        checkLinen(server);
        checkFlax(level, FakePlayerFactory.getMinecraft(level));
    }

    private static void checkLinen(MinecraftServer server) {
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
    }

    private static void checkFlax(ServerLevel level, ServerPlayer player) {
        BlockPos lower = new BlockPos(2, 80, 0);
        var soil = ForgeRegistries.BLOCKS.getValue(ResourceLocation.fromNamespaceAndPath("tfc", "farmland/loam"));
        var crop = (FlaxBlock) ForgeRegistries.BLOCKS.getValue(ResourceLocation.fromNamespaceAndPath("floraexpansion", "flax"));
        var basket = ForgeRegistries.ITEMS.getValue(ResourceLocation.fromNamespaceAndPath("floraexpansion", "basket"));
        level.m_46597_(lower.m_7495_(), soil.m_49966_());
        var flax = crop.m_49966_();
        check(flax.m_60710_(level, lower), "Cultivated flax survives on TFC loam farmland");
        level.m_46597_(lower, flax);
        crop.growCropBy(level, lower, flax, crop.m_7419_());
        BlockPos upper = lower.m_7494_();
        check(level.m_8055_(upper).m_60734_() == crop, "TFC farmland supports both flax halves");
        player.m_21008_(InteractionHand.MAIN_HAND, new ItemStack(basket));
        var context = new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.m_82512_(upper), Direction.UP, upper, false));
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, BlockEvent.BreakEvent.class,
                event -> {
                    if (!event.getPos().equals(lower)) return;
                    event.setCanceled(true);
                });
        check(!BasketHarvestHelper.tryHarvest(context), "Basket honors protection on the lower flax block");
        check(level.m_8055_(lower).m_61143_(FlaxBlock.AGE) == crop.m_7419_(), "Protected crop remains ripe");
        BlockPos open = new BlockPos(3, 80, 0);
        level.m_46597_(open.m_7495_(), soil.m_49966_());
        level.m_46597_(open, flax);
        crop.growCropBy(level, open, flax, crop.m_7419_());
        var allowed = new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.m_82512_(open.m_7494_()), Direction.UP, open.m_7494_(), false));
        check(BasketHarvestHelper.tryHarvest(allowed), "Basket harvests a ripe unprotected flax crop");
        check(level.m_8055_(open).m_61143_(FlaxBlock.AGE) == 0, "Harvest replants the crop");
        System.out.println("WEAVERS_PROBE_PASS Flora recipes, TFC flax cultivation, protected basket harvest and linen production");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
