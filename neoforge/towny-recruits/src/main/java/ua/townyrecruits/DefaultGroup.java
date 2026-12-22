package ua.townyrecruits;

import com.talhanation.recruits.RecruitEvents;
import com.talhanation.recruits.entities.AbstractRecruitEntity;
import com.talhanation.recruits.world.RecruitsGroup;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Recruits hired without a group (the town menu's hire passes none) were invisible to every command screen: the
 * screens order groups, and a recruit in no group belongs to none of them. Such a recruit joins its owner's
 * "Infantry" group (Villager Recruits' first base group), or the owner's first group.
 */
public final class DefaultGroup {
    private DefaultGroup() {}

    /** The group a groupless recruit of this player joins, or null when the groups are not loaded yet. */
    static RecruitsGroup of(ServerPlayer player) {
        if (RecruitEvents.recruitsGroupsManager == null) return null;
        List<RecruitsGroup> groups = RecruitEvents.recruitsGroupsManager.getPlayerGroups(player);
        for (RecruitsGroup group : groups) if (!group.isDisabled() && "Infantry".equals(group.getName())) return group;
        for (RecruitsGroup group : groups) if (!group.isDisabled()) return group;
        return groups.isEmpty() ? null : groups.get(0);
    }

    /** Puts one recruit into the player's default group; true if it was groupless and now is not. */
    public static boolean assign(ServerPlayer player, AbstractRecruitEntity recruit) {
        if (recruit.getGroup() != null || !player.getUUID().equals(recruit.getOwnerUUID())) return false;
        RecruitsGroup group = of(player);
        if (group == null) return false;
        recruit.setGroupUUID(group.getUUID());
        RecruitEvents.recruitsGroupsManager.addMember(group.getUUID(), recruit.getUUID(), (ServerLevel) recruit.getCommandSenderWorld());
        return true;
    }

    /** Every groupless recruit of the player within 128 blocks joins the default group (recruits hired before this fix). */
    public static int adopt(ServerPlayer player) {
        int moved = 0;
        for (AbstractRecruitEntity recruit : player.serverLevel().getEntitiesOfClass(AbstractRecruitEntity.class,
                player.getBoundingBox().inflate(128.0), r -> r.getGroup() == null && player.getUUID().equals(r.getOwnerUUID())))
            if (assign(player, recruit)) moved++;
        if (moved > 0) RecruitEvents.recruitsGroupsManager.broadCastGroupsToPlayer(player);
        return moved;
    }
}
