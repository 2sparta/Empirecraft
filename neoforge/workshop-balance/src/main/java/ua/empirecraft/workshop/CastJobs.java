package ua.empirecraft.workshop;

import java.util.*;
import me.mss1r.siegeworks.item.crafting.CastingRecipe;
import me.mss1r.siegeworks.registry.SiegeworksBlocks;
import me.mss1r.siegeworks.gameplay.advancement.SiegeAdvancement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** Paid batches belong to the table, survive restarts and never tick unloaded chunks.
 * The native table has no block entity; dimension SavedData also supports already placed tables.
 */
public final class CastJobs extends SavedData {
    public static final String NAME = "empirecraft_casting_jobs";
    public static final SavedData.Factory<CastJobs> FACTORY = new SavedData.Factory<>(CastJobs::new, CastJobs::load);
    public final Map<BlockPos,Job> jobs = new HashMap<>();

    public static final class Job {
        public final ItemStack result;
        public final List<ItemStack> metal;
        public final int duration, diameter;
        public int progress;
        Job(ItemStack result, List<ItemStack> metal, int duration, int diameter) {
            this.result = result; this.metal = metal; this.duration = duration; this.diameter = diameter;
        }
        public boolean ready() { return progress >= duration; }
    }

    public static CastJobs get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    public static CastJobs load(CompoundTag nbt, HolderLookup.Provider registries) {
        var data = new CastJobs();
        for (var raw : nbt.getList("jobs", Tag.TAG_COMPOUND)) {
            var tag = (CompoundTag) raw;
            var metal = new ArrayList<ItemStack>();
            for (var item : tag.getList("metal", Tag.TAG_COMPOUND)) {
                var stack = ItemStack.parseOptional(registries, (CompoundTag) item);
                if (!stack.isEmpty()) metal.add(stack);
            }
            var result = ItemStack.parseOptional(registries, tag.getCompound("result"));
            int ticks = tag.getInt("duration");
            if (result.isEmpty() || ticks < 200 || ticks > 12000 || metal.isEmpty()) continue;
            int diameter = tag.getInt("diameter");
            if (!CastRules.validDiameter(diameter)) diameter = 120;
            var job = new Job(result, metal, ticks, diameter);
            job.progress = Math.max(0, Math.min(ticks, tag.getInt("progress")));
            data.jobs.put(BlockPos.of(tag.getLong("pos")), job);
        }
        return data;
    }

    @Override public CompoundTag save(CompoundTag nbt, HolderLookup.Provider registries) {
        var entries = new ListTag();
        jobs.forEach((pos, job) -> {
            var tag = new CompoundTag();
            tag.putLong("pos", pos.asLong());
            tag.put("result", job.result.save(registries));
            tag.putInt("duration", job.duration);
            tag.putInt("progress", job.progress);
            tag.putInt("diameter", job.diameter);
            var metal = new ListTag();
            job.metal.forEach(s -> metal.add(s.save(registries)));
            tag.put("metal", metal);
            entries.add(tag);
        });
        nbt.put("jobs", entries);
        return nbt;
    }

    public void tick(ServerLevel level) {
        var entries = jobs.entrySet().iterator();
        boolean changed = false;
        while (entries.hasNext()) {
            var entry = entries.next();
            var pos = entry.getKey();
            var job = entry.getValue();
            if (!level.isLoaded(pos)) continue;
            if (!level.getBlockState(pos).is(SiegeworksBlocks.CASTING_TABLE.get())) {
                var drops = job.ready() ? List.of(job.result) : job.metal;
                for (var stack : drops)
                    Containers.dropItemStack(level, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, stack.copy());
                entries.remove();
                changed = true;
            } else if (!job.ready()) {
                job.progress++;
                changed = true;
            }
        }
        if (changed) setDirty();
    }

    public static boolean materials(Player player, CastingRecipe recipe, int diameter) {
        return plan(player, recipe, diameter, false) != null;
    }

    private record Plan(List<ItemStack> next, List<ItemStack> metal, List<ItemStack> remainders, int duration) {}

    private static Plan plan(Player player, CastingRecipe recipe, int diameter, boolean fuel) {
        if (recipe == null || !CastRules.validDiameter(diameter)) return null;
        int cost = recipe.batch(diameter).cost();
        if (cost < 1 || cost > 100000) return null;
        var next = new ArrayList<ItemStack>();
        for (int slot = 0; slot < 36; slot++) next.add(player.getInventory().getItem(slot).copy());
        var paid = new ArrayList<ItemStack>();
        int remaining = cost;
        for (var stack : next)
            if (remaining > 0 && recipe.ingredient.test(stack)) {
                int count = Math.min(remaining, stack.getCount());
                paid.add(stack.copyWithCount(count));
                stack.shrink(count);
                remaining -= count;
            }
        if (remaining > 0) return null;
        int duration = CastRules.duration(cost), heat = duration;
        var remainders = new ArrayList<ItemStack>();
        if (fuel) for (var stack : next) {
            if (stack.isEmpty()) continue;
            int burn = stack.getBurnTime(RecipeType.SMELTING);
            if (burn <= 0) continue;
            while (heat > 0 && !stack.isEmpty()) {
                var rest = stack.getCraftingRemainingItem();
                if (!rest.isEmpty()) remainders.add(rest);
                stack.shrink(1);
                heat -= burn;
            }
            if (heat <= 0) break;
        }
        if (fuel && heat > 0) return null;
        return new Plan(next, paid, remainders, duration);
    }

    public boolean canStart(Player player, CastingRecipe recipe, int diameter) {
        return plan(player, recipe, diameter, true) != null;
    }

    public boolean start(ServerLevel level, BlockPos pos, Player player, CastingRecipe recipe, int diameter) {
        if (jobs.containsKey(pos) || player.level().isClientSide()) return false;
        var plan = plan(player, recipe, diameter, true);
        if (plan == null) return false;
        var result = recipe.output(diameter);
        if (result.isEmpty()) return false;
        for (int i = 0; i < 36; i++) player.getInventory().setItem(i, plan.next.get(i));
        for (var rest : plan.remainders) ItemHandlerHelper.giveItemToPlayer(player, rest);
        player.getInventory().setChanged();
        jobs.put(pos.immutable(), new Job(result.copy(), plan.metal, plan.duration, diameter));
        setDirty();
        return true;
    }

    public boolean collect(BlockPos pos, Player player) {
        var job = jobs.get(pos);
        if (job == null || !job.ready()) return false;
        // Inventory.add mutates the remainder, so a full inventory leaves the batch safely in the table.
        var rest = job.result.copy();
        player.getInventory().add(rest);
        if (rest.getCount() == job.result.getCount()) return false;
        if (rest.isEmpty()) jobs.remove(pos); else job.result.setCount(rest.getCount());
        player.getInventory().setChanged();
        setDirty();
        SiegeAdvancement.CAST_TO_SIZE.award(player);
        return true;
    }
}
