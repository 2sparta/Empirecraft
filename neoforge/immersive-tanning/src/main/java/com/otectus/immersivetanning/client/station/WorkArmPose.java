package com.otectus.immersivetanning.client.station;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/**
 * What watchers see of a player working a station: the arm holding the knife or awl reaches forward and down to the
 * work instead of hanging at the side. A simplified pose; the tool itself is drawn at the work by the station.
 */
public final class WorkArmPose {
    /** NeoForge 21.1 moved custom arm poses behind enum extensions, so working hands reuse the item pose. */
    public static final HumanoidModel.ArmPose WORKING = HumanoidModel.ArmPose.ITEM;

    public static final IClientItemExtensions TOOL = new IClientItemExtensions() {
        @Override
        public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
            return ClientWork.working(entity.getId()) ? WORKING : null;
        }
    };

    private WorkArmPose() {}
}
