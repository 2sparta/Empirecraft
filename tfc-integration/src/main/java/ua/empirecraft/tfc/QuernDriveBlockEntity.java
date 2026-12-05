package ua.empirecraft.tfc;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public final class QuernDriveBlockEntity extends KineticBlockEntity {
    public QuernDriveBlockEntity(BlockPos pos,BlockState state) { this(Integration.DRIVE_ENTITY.get(),pos,state); }
    public QuernDriveBlockEntity(BlockEntityType<?> type,BlockPos pos,BlockState state) { super(type,pos,state); }
    @Override public float calculateStressApplied() { lastStressApplied=4f;return lastStressApplied; }
    /** Side funnels reach the quern below through the drive; registered as a block capability. */
    public net.neoforged.neoforge.items.IItemHandler itemHandler(net.minecraft.core.Direction side){
        if(side==net.minecraft.core.Direction.UP||getLevel()==null||!getLevel().hasChunkAt(getBlockPos().above()))return null;
        var quern=getLevel().getBlockEntity(getBlockPos().above());
        if(quern instanceof net.dries007.tfc.common.blockentities.QuernBlockEntity)
            return getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,getBlockPos().above(),net.minecraft.core.Direction.DOWN);
        return null;
    }
}
