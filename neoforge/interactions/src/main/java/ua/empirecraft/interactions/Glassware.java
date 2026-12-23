package ua.empirecraft.interactions;

import com.farmersrespite.common.block.entity.KettleBlockEntity;
import net.dries007.tfc.common.items.GlassBottleItem;
import net.dries007.tfc.common.player.IPlayerInfo;
import net.dries007.tfc.common.player.PlayerInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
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

/** TFC glass bottles as cups for the kettle of Farmer's Respite, and bottles of boiled water. */
public final class Glassware {
    public static final TagKey<Fluid> BOTTLE_FLUIDS = TagKey.create(Registries.FLUID,
        ResourceLocation.fromNamespaceAndPath("empirecraft_interactions", "glass_bottle_fluids"));
    private static final TagKey<Fluid> KETTLE_DRINKS = TagKey.create(Registries.FLUID,
        ResourceLocation.fromNamespaceAndPath("empirecraft_interactions", "kettle_drinks"));
    private static final TagKey<Fluid> FRESH_WATER = TagKey.create(Registries.FLUID,
        ResourceLocation.fromNamespaceAndPath("tfc", "any_fresh_water"));
    private static final String BOILED = "empirecraft_interactions:boiled";
    /** One cup from the kettle, as in Farmer's Respite itself. */
    private static final int SERVING = 250;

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
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(BOILED)
            && isFreshWater(contents(stack));
    }

    /** An emptied bottle is an ordinary bottle again, so it stacks with the others. */
    public static void forgetBoiling(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(BOILED) || !contents(stack).isEmpty()) return;
        CompoundTag tag = data.copyTag();
        tag.remove(BOILED);
        if (tag.isEmpty()) stack.remove(DataComponents.CUSTOM_DATA);
        else stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    /** The cup of Farmer's Respite that holds the same drink: its effects and food are ours too. */
    private static ItemStack cup(FluidStack fluid) {
        if (!isKettleDrink(fluid)) return ItemStack.EMPTY;
        var item = KettleBlockEntity.getItemForFluid(fluid.getFluid());
        return item == null || item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    /**
     * Moves one bottle to or from the kettle and returns the bottle as it is afterwards, or nothing
     * when the move is not possible. The held stack is left alone: the kettle block takes one itself.
     */
    public static ItemStack transfer(Level level, FluidTank tank, ItemStack held) {
        if (level == null || level.isClientSide) return ItemStack.EMPTY;
        var bottle = held.copyWithCount(1);
        var cap = handler(bottle);
        var inside = cap.getFluidInTank(0).copy();
        if (inside.isEmpty()) {
            var available = tank.getFluid();
            if (available.isEmpty()) return ItemStack.EMPTY;
            boolean drink = isKettleDrink(available);
            int amount = drink ? SERVING : Math.min(available.getAmount(), cap.getTankCapacity(0));
            if (available.getAmount() < amount || drink && cup(available).isEmpty()) return ItemStack.EMPTY;
            if (cap.fill(available.copyWithAmount(amount), FluidAction.EXECUTE) != amount) return ItemStack.EMPTY;
            tank.drain(amount, FluidAction.EXECUTE);
        } else {
            // The kettle brews with fresh water; its recipes use Minecraft's water fluid.
            var poured = isFreshWater(inside) ? new FluidStack(Fluids.WATER, inside.getAmount()) : inside;
            if (tank.fill(poured, FluidAction.SIMULATE) != poured.getAmount()) return ItemStack.EMPTY;
            cap.drain(inside.getAmount(), FluidAction.EXECUTE);
            tank.fill(poured, FluidAction.EXECUTE);
            forgetBoiling(cap.getContainer());
        }
        return cap.getContainer();
    }

    public static ItemStack boiledWater(ItemStack original) {
        var bottle = original.copyWithCount(1);
        if (!bottle(bottle) || !isFreshWater(contents(bottle))) return ItemStack.EMPTY;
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
        return cap.getContainer();
    }

    /** Drinks one serving of a kettle drink. Water and everything else is left to TFC. */
    public static boolean drink(ItemStack bottle, Level level, LivingEntity consumer) {
        var fluid = contents(bottle);
        var cup = cup(fluid);
        if (cup.isEmpty()) return false;
        if (level.isClientSide || !(consumer instanceof Player player) || fluid.getAmount() < SERVING) return true;
        // TFC keeps thirst as 0 (parched) to 100 (full); a cup is worth half of it.
        IPlayerInfo.get(player).addThirst(PlayerInfo.MAX_THIRST / 2.0f);
        // Drinking the ordinary cup keeps its effects, food, statistics and advancements.
        // The cup it gives back is dropped: the player holds the TFC bottle.
        cup.finishUsingItem(level, player);
        if (!player.getAbilities().instabuild) handler(bottle).drain(SERVING, FluidAction.EXECUTE);
        return true;
    }

    public static boolean fullServing(FluidStack fluid) {
        return fluid.getAmount() >= SERVING && !cup(fluid).isEmpty();
    }
}
