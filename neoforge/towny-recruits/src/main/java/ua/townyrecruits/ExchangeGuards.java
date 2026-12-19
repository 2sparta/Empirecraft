package ua.townyrecruits;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class ExchangeGuards {
   public static final Map<String, String> OWNER_FIELDS = Map.ofEntries(
      Map.entry("MessageAggro", "player"),
      Map.entry("MessageAttack", "playerUuid"),
      Map.entry("MessageBackToMountEntity", "uuid"),
      Map.entry("MessageClearTarget", "uuid"),
      Map.entry("MessageClearUpkeep", "uuid"),
      Map.entry("MessageDismount", "uuid"),
      Map.entry("MessageFaceCommand", "player_uuid"),
      Map.entry("MessageFormationFollowMovement", "player_uuid"),
      Map.entry("MessageMountEntity", "uuid"),
      Map.entry("MessageMovement", "player_uuid"),
      Map.entry("MessageProtectEntity", "uuid"),
      Map.entry("MessageRangedFire", "player"),
      Map.entry("MessageRest", "player"),
      Map.entry("MessageShields", "player"),
      Map.entry("MessageStrategicFire", "player"),
      Map.entry("MessageUpkeepEntity", "player_uuid"),
      Map.entry("MessageUpkeepPos", "player"),
      Map.entry("MessageAssignGroupToCompanion", "ownerUUID"),
      Map.entry("MessageRemoveAssignedGroupFromCompanion", "owner"),
      Map.entry("MessageApplyNoGroup", "owner")
   );
   private static final ClassValue<List<Field>> FIELDS = new ClassValue<List<Field>>() {
      protected List<Field> computeValue(Class<?> var1) {
         ArrayList var2 = new ArrayList();

         for (Field var6 : var1.getDeclaredFields()) {
            if (var6.getType() == UUID.class) {
               var6.setAccessible(true);
               var2.add(var6);
            }
         }

         return List.copyOf(var2);
      }
   };

   private ExchangeGuards() {
   }

   public static boolean authenticOwner(Object var0, UUID var1) {
      String var2 = OWNER_FIELDS.get(var0.getClass().getSimpleName());
      if (var2 == null) {
         return true;
      } else {
         try {
            for (Field var4 : FIELDS.get(var0.getClass())) {
               if (var4.getName().equals(var2)) {
                  return var1 != null && var1.equals(var4.get(var0));
               }
            }
         } catch (IllegalAccessException var5) {
         }

         return false;
      }
   }

   public static boolean controls(AbstractRecruitEntity var0, Player var1) {
      return var1 != null && RegimentExchange.mayControl(var0, var1.getUUID());
   }

   public static boolean packet(Object var0, IPayloadContext var1) {
      ServerPlayer var2 = (ServerPlayer)var1.player();
      if (var2 == null) {
         return false;
      } else if (!authenticOwner(var0, var2.getUUID())) {
         return false;
      } else {
         try {
            String var3 = var0.getClass().getSimpleName();
            boolean var4 = !OWNER_FIELDS.containsKey(var3);
            if (Set.of("MessageAssignGroupToCompanion", "MessageRemoveAssignedGroupFromCompanion").contains(var3)) {
               var4 = true;
            }

            if (var3.equals("MessageAggro")) {
               Field var5 = var0.getClass().getDeclaredField("fromGui");
               var5.setAccessible(true);
               var4 = var5.getBoolean(var0);
            }

            if (!var4) {
               return true;
            } else {
               HashSet var10 = new HashSet();

               for (Field var7 : FIELDS.get(var0.getClass())) {
                  Object var8 = var7.get(var0);
                  if (var8 != null) {
                     var10.add((UUID)var8);
                  }
               }

               for (AbstractRecruitEntity var12 : var2.getCommandSenderWorld()
                  .getEntitiesOfClass(AbstractRecruitEntity.class, var2.getBoundingBox().inflate(128.0), var1x -> var10.contains(var1x.getUUID()))) {
                  if (!controls(var12, var2)) {
                     return false;
                  }
               }

               return true;
            }
         } catch (ReflectiveOperationException var9) {
            return false;
         }
      }
   }
}
