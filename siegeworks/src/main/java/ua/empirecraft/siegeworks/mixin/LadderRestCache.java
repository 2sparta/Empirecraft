package ua.empirecraft.siegeworks.mixin;
import me.mss1r.siegeworks.gameplay.movement.ladder.LadderBody;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
/** A braced but motionless ladder reuses its last result instead of rebuilding obstacles and simulating every tick. */
@Mixin(targets="me.mss1r.siegeworks.gameplay.movement.ladder.LadderBody",remap=false)
public abstract class LadderRestCache {
 @Shadow private double topVs;
 @Shadow private double topVy;
 @Shadow private double footVs;
 @Shadow private double footVy;
 @Unique private LadderBody.Pose ecPose;
 @Unique private Vec3 ecFoot;
 @Unique private double ecLean;
 @Unique private double ecLength;
 @Unique private double ecHeld;
 @Unique private int ecRefresh;
 @Inject(method="tick",at=@At("HEAD"),cancellable=true,require=1)
 private void ecRest(Level level,Entity ladder,Vec3 foot,double lean,double length,Vec3 forward,Vec3 right,double heldLean,int gameTick,CallbackInfoReturnable<LadderBody.Pose> result){
  if(ecPose==null||Double.isNaN(heldLean)||gameTick>=ecRefresh)return;
  if(Double.compare(heldLean,ecHeld)!=0||Double.compare(lean,ecLean)!=0||Double.compare(length,ecLength)!=0)return;
  if(ecFoot==null||!foot.equals(ecFoot))return;
  if(Math.abs(topVs)+Math.abs(topVy)+Math.abs(footVs)+Math.abs(footVy)>1.0E-6)return;
  result.setReturnValue(ecPose);
 }
 @Inject(method="tick",at=@At("RETURN"))
 private void ecRemember(Level level,Entity ladder,Vec3 foot,double lean,double length,Vec3 forward,Vec3 right,double heldLean,int gameTick,CallbackInfoReturnable<LadderBody.Pose> result){
  LadderBody.Pose pose=result.getReturnValue();
  if(pose==null||Double.isNaN(heldLean)){
   ecPose=null;ecFoot=null;ecRefresh=0;
   return;
  }
  ecPose=pose;ecFoot=foot;ecLean=lean;ecLength=length;ecHeld=heldLean;ecRefresh=gameTick+10;
 }
}
