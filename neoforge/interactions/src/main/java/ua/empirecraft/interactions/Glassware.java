package ua.empirecraft.interactions;

import java.util.Comparator;
import net.dries007.tfc.common.items.GlassBottleItem;
import net.dries007.tfc.common.player.IPlayerInfo;
import net.dries007.tfc.common.player.PlayerBridge;
import net.dries007.tfc.common.player.PlayerInfo;
import net.dries007.tfc.util.data.Drinkable;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import com.farmersrespite.common.crafting.KettlePouringRecipe;
import com.farmersrespite.core.registry.FRRecipeTypes;

public final class Glassware {
    public static final TagKey<Fluid> BOTTLE_FLUIDS = TagKey.create(Registries.FLUID,
        ResourceLocation.fromNamespaceAndPath("empirecraft_interactions", "glass_bottle_fluids"));
    private static final TagKey<Fluid> KETTLE_DRINKS = TagKey.create(Registries.FLUID,
        ResourceLocation.fromNamespaceAndPath("empirecraft_interactions", "kettle_drinks"));
    private static final TagKey<Fluid> FRESH_WATER = TagKey.create(Registries.FLUID,
        ResourceLocation.fromNamespaceAndPath("tfc", "any_fresh_water"));
    private static final String BOILED = "empirecraft_interactions:boiled";
    private static final ResourceLocation RAW_WATER = ResourceLocation.fromNamespaceAndPath("minecraft", "potion");
    private static final ResourceLocation CLEAN_WATER = ResourceLocation.fromNamespaceAndPath("tfc", "clean_water");

    private Glassware() {}

    public static boolean bottle(ItemStack stack) {
        return stack.getItem() instanceof GlassBottleItem;
    }

    private static IFluidHandlerItem handler(ItemStack singleBottle) {
        IFluidHandlerItem cap = singleBottle.getCapability(Capabilities.FluidHandler.ITEM);
        if (cap == null) throw new IllegalArgumentException("Expected a single TFC glass bottle");
        return cap;
    }

    public static FluidStack contents(ItemStack stack) {
        if (!bottle(stack)) return FluidStack.EMPTY;
        IFluidHandlerItem cap = stack.getCapability(Capabilities.FluidHandler.ITEM);
        return cap == null ? FluidStack.EMPTY : cap.getFluidInTank(0);
    }

    public static boolean isKettleDrink(FluidStack fluid) {
        return !fluid.isEmpty() && fluid.getFluid().is(KETTLE_DRINKS);
    }

    public static boolean isFreshWater(FluidStack fluid) {
        return !fluid.isEmpty() && fluid.getFluid().is(FRESH_WATER);
    }

    public static boolean isBoiled(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBoolean(BOILED);
    }

    private static KettlePouringRecipe serving(Level level, FluidStack fluid) {
        if (level == null || !isKettleDrink(fluid)) return null;
        return level.getRecipeManager().getAllRecipesFor(FRRecipeTypes.KETTLE_POURING.get()).stream()
            .map(holder -> holder.value())
            .filter(recipe -> recipe.getFluid().isSame(fluid.getFluid()) && !recipe.getOutput().isEmpty())
            .min(Comparator.comparing((KettlePouringRecipe recipe) -> !recipe.getContainer().test(new ItemStack(Items.GLASS_BOTTLE)))
                .thenComparing(recipe -> recipe.getOutput().getItem().toString())).orElse(null);
    }

    public static ItemStack transfer(Level level, FluidTank tank, ItemStack input, ItemStack output) {
        if (level == null || level.isClientSide) return ItemStack.EMPTY;
        var bottle = input.copyWithCount(1);
        var cap = handler(bottle);
        var inside = cap.getFluidInTank(0);
        var available = tank.getFluid();
        if (inside.isEmpty()) {
            if (available.isEmpty()) return ItemStack.EMPTY;
            var serving = serving(level, available);
            if (serving == null && isKettleDrink(available)) return ItemStack.EMPTY;
            int amount = serving == null ? Math.min(available.getAmount(), cap.getTankCapacity(0)) : serving.getFluidAmount();
            if (amount <= 0 || available.getAmount() < amount || cap.fill(new FluidStack(available.getFluidHolder(), amount, available.getComponentsPatch()), FluidAction.EXECUTE) != amount
                || !fits(output, bottle)) return ItemStack.EMPTY;
            tank.drain(amount, FluidAction.EXECUTE);
        } else {
            // The kettle brews with fresh water; its recipes use Minecraft's water fluid.
            var poured = isFreshWater(inside) ? new FluidStack(Fluids.WATER, inside.getAmount()) : inside;
            if (tank.fill(poured, FluidAction.SIMULATE) != poured.getAmount()) return ItemStack.EMPTY;
            cap.drain(inside.getAmount(), FluidAction.EXECUTE);
            if (!fits(output, bottle)) return ItemStack.EMPTY;
            tank.fill(poured, FluidAction.EXECUTE);
        }
        input.shrink(1);
        return bottle;
    }

    private static boolean fits(ItemStack output, ItemStack result) {
        return output.isEmpty() || ItemStack.isSameItemSameComponents(output, result)
            && output.getCount() < result.getMaxStackSize();
    }

    public static ItemStack boiledWater(ItemStack original) {
        var bottle = original.copyWithCount(1);
        if (!bottle(bottle)) return ItemStack.EMPTY;
        var cap = handler(bottle);
        var water = cap.drain(Integer.MAX_VALUE, FluidAction.EXECUTE);
        if (!isFreshWater(water)) return ItemStack.EMPTY;
        if (cap.fill(water, FluidAction.EXECUTE) != water.getAmount()) return ItemStack.EMPTY;
        CompoundTag tag = bottle.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        tag.putBoolean(BOILED, true);
        bottle.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return bottle;
    }

    public static ItemStack waterDisplay(ItemStack original) {
        var bottle = original.copyWithCount(1);
        if (!bottle(bottle)) return original;
        var cap = handler(bottle);
        cap.fill(new FluidStack(Fluids.WATER, cap.getTankCapacity(0)), FluidAction.EXECUTE);
        return bottle;
    }

    public static boolean drink(ItemStack bottle, Level level, LivingEntity consumer) {
        var fluid = contents(bottle);
        var serving = serving(level, fluid);
        boolean water = isFreshWater(fluid);
        if (serving == null && !water) return false;
        if (!level.isClientSide && consumer instanceof Player player) {
            var cap = handler(bottle);
            if (serving != null) {
                if (fluid.getAmount() < serving.getFluidAmount()) return true;
                ItemStack drink = serving.getOutput().copyWithCount(1);
                applyThirst(player, drink);
                // Use one serving to preserve the original effects, food, stats and advancements.
                // Its return value is the ordinary cup. The player's held stack is still the TFC bottle.
                drink.finishUsingItem(level, player);
                if (!player.getAbilities().instabuild) cap.drain(serving.getFluidAmount(), FluidAction.EXECUTE);
            } else {
                int amount = Math.min(GlassBottleItem.DRINK_AMOUNT, fluid.getAmount());
                Item item = BuiltInRegistries.ITEM.get(isBoiled(bottle) ? CLEAN_WATER : RAW_WATER);
                if (item != Items.AIR) applyThirst(player, new ItemStack(item));
                Drinkable drinkable = Drinkable.get(fluid.getFluid());
                if (drinkable != null) drinkable.onDrink(player, amount);
                if (!player.getAbilities().instabuild) cap.drain(amount, FluidAction.EXECUTE);
            }
        }
        return true;
    }

    public static boolean fullServing(Level level, FluidStack fluid) {
        var serving = serving(level, fluid);
        return serving != null && fluid.getAmount() >= serving.getFluidAmount();
    }

    private static void applyThirst(Player player, ItemStack drink) {
        // TFC owns thirst since LSO was removed; PlayerBridge exposes its PlayerInfo.
        if (player instanceof PlayerBridge bridge) {
            IPlayerInfo info = bridge.tfc$getPlayerInfo();
            // TFC stores thirst as a debt: addThirst drains hydration, it does not restore it.
            info.addThirst(-PlayerInfo.MAX_THIRST / 2.0f);
        }
    }
}
