package ua.townyrecruits.mixin;

import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Countries, alliances, wars and land belong to the towns mod: the Recruits screens cannot change them. */
@Mixin(
   targets = {"com.talhanation.recruits.network.MessageCreateTeam", "com.talhanation.recruits.network.MessageSaveTeamSettings", "com.talhanation.recruits.network.MessageLeaveTeam", "com.talhanation.recruits.network.MessageRemoveFromTeam", "com.talhanation.recruits.network.MessageSendJoinRequestTeam", "com.talhanation.recruits.network.MessageAddPlayerToTeam", "com.talhanation.recruits.network.MessageAddRecruitToTeam", "com.talhanation.recruits.network.MessageAssignGroupToPlayer", "com.talhanation.recruits.network.MessageChangeDiplomacyStatus", "com.talhanation.recruits.network.MessageSendTreaty", "com.talhanation.recruits.network.MessageAnswerTreaty", "com.talhanation.recruits.network.MessageAddEmbargo", "com.talhanation.recruits.network.MessageAddEmbargoFaction", "com.talhanation.recruits.network.MessageRemoveEmbargo", "com.talhanation.recruits.network.MessageUpdateClaim", "com.talhanation.recruits.network.MessageDeleteClaim"},
   remap = false
)
public abstract class PacketMixin {
   @Inject(
      method = {"executeServerSide"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void townyOnly(IPayloadContext context, CallbackInfo var1) {
      var1.cancel();
      context.player().sendSystemMessage(Component.literal(
            "§e[Рекрути] Тут це не змінюється: держави, жителі, альянси, війни й землі керуються тільки через /t."));
   }
}
