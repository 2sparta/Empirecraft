package ua.empirecraft.workshop.mixin;

import me.mss1r.siegeworks.menu.CastingMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import ua.empirecraft.workshop.*;

@Mixin(value = CastingMenu.class, remap = false)
public abstract class CastingMenuMixin extends AbstractContainerMenu implements CastAccess {
    @Shadow @Final private Inventory inventory;
    @Shadow @Final private BlockPos pos;
    @Shadow @Final private DataSlot caliber;
    @Unique private DataSlot workshop$progress, workshop$duration, workshop$status;

    protected CastingMenuMixin(MenuType<?> type, int id) { super(type, id); }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void init(int id, Inventory inventory, BlockPos pos, CallbackInfo ci) {
        workshop$progress = addDataSlot(DataSlot.standalone());
        workshop$duration = addDataSlot(DataSlot.standalone());
        workshop$status = addDataSlot(DataSlot.standalone());
    }

    @Override public BlockPos workshop$position() { return pos; }
    @Override public int workshop$progress() { return workshop$progress.get(); }
    @Override public int workshop$duration() { return workshop$duration.get(); }
    @Override public int workshop$status() { return workshop$status.get(); }

    @Override public void workshop$diameter(int value) {
        if (inventory.player.level() instanceof ServerLevel level && CastJobs.get(level).jobs.containsKey(pos)) return;
        if (CastRules.validDiameter(value) && workshop$status() == 0) caliber.set(value);
    }

    @Override public void broadcastChanges() {
        workshop$sync();
        super.broadcastChanges();
    }

    @Unique private void workshop$sync() {
        if (workshop$status == null || !(inventory.player.level() instanceof ServerLevel level)) return;
        var job = CastJobs.get(level).jobs.get(pos);
        if (job != null) caliber.set(job.diameter);
        workshop$status.set(job == null ? 0 : job.ready() ? 2 : 1);
        workshop$progress.set(job == null ? 0 : job.progress);
        workshop$duration.set(job == null ? 0 : job.duration);
    }

    @Inject(method = "canCast", at = @At("HEAD"), cancellable = true)
    private void canCast(CallbackInfoReturnable<Boolean> result) {
        if (inventory.player.level() instanceof ServerLevel level) {
            var data = CastJobs.get(level);
            var job = data.jobs.get(pos);
            result.setReturnValue(job != null ? job.ready()
                    : data.canStart(inventory.player, ((CastingMenu) (Object) this).recipe(), caliber.get()));
        } else if (workshop$status() != 0) {
            result.setReturnValue(workshop$status() == 2);
        }
    }

    @Inject(method = "clickMenuButton", at = @At("HEAD"), cancellable = true)
    private void click(Player player, int button, CallbackInfoReturnable<Boolean> result) {
        if (player != inventory.player || player.level().isClientSide()
                || !(player.level() instanceof ServerLevel level) || !stillValid(player)) {
            result.setReturnValue(false);
            return;
        }
        workshop$sync();
        if (button != 2) {
            if (workshop$status() != 0) result.setReturnValue(false);
            return;
        }
        var data = CastJobs.get(level);
        var job = data.jobs.get(pos);
        boolean accepted;
        if (job != null) {
            accepted = data.collect(pos, player);
        } else {
            accepted = data.start(level, pos, player, ((CastingMenu) (Object) this).recipe(), caliber.get());
            if (!accepted) player.displayClientMessage(Component.translatable("workshop.casting.need_fuel"), true);
        }
        workshop$sync();
        broadcastChanges();
        result.setReturnValue(accepted);
    }
}
