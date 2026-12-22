package ua.townyrecruits.tactics;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import java.util.List;
import ua.townyrecruits.MilitarySystem;

public final class TacticalOrders {
   private TacticalOrders() {
   }

   public static void replaceMovement(AbstractRecruitEntity var0) {
      MilitarySystem.clearStraggler(var0);
      TacticalRoutes.forget(var0);
      TacticalMovement.cancel(var0);
      TacticalCombat.cancel(var0);
   }

   public static void interruptMovement(AbstractRecruitEntity var0) {
      TacticalRoutes.forget(var0);
      if (TacticalMovement.moving(var0)) {
         TacticalMovement.cancel(var0);
      }

      TacticalCombat.stopManoeuvre(var0);
   }

   /** Follow, protect: whatever the tactics layer held the recruit to (a front, a distance, a march) ends. */
   public static void follow(AbstractRecruitEntity r) {
      replaceMovement(r);
      FirePoint.clear(r);
      r.holdFormation = false;
      r.isInFormation = false;
   }

   public static void nativeMovement(List<AbstractRecruitEntity> var0) {
      var0.forEach(TacticalOrders::replaceMovement);
   }

   public static void cancel(AbstractRecruitEntity var0) {
      replaceMovement(var0);
      TacticalFire.hold(var0, true);
      var0.stopUsingItem();
      var0.setShouldBlock(false);
      var0.setTarget(null);
      var0.setFollowState(3);
      var0.setHoldPos(TacticalActor.position(var0));
      TacticalActor.stop(var0);
   }

   public static void leave(AbstractRecruitEntity var0) {
      TacticalRoutes.forget(var0);
      TacticalMovement.cancel(var0);
      TacticalCombat.cancel(var0);
      TacticalFire.forget(var0);
      var0.getPersistentData().remove("TRLagAt");
   }
}
