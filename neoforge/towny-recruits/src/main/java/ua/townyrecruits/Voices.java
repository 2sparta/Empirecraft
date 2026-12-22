package ua.townyrecruits;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Human voices instead of the villager's. Villager Recruits picks the villager sounds by a client option that a
 * dedicated server never has, so recruits kept them there. What each event sounds like is set in sounds.json;
 * the spoken ones stay silent until recordings are added there.
 */
@EventBusSubscriber(modid = "townyrecruits", bus = EventBusSubscriber.Bus.GAME)
public final class Voices {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, "townyrecruits");
    public static final DeferredHolder<SoundEvent, SoundEvent> HURT = voice("hurt"), DEATH = voice("death"), HIRE = voice("hire"),
            ORDER = voice("order"), ATTACK = voice("attack"), DOWNED = voice("downed"), REVIVED = voice("revived");
    private static final int ORDER_PAUSE = 40, ATTACK_PAUSE = 200;
    /** Game time of the last spoken line: one voice answers for a squad, not all of it at once. */
    private static final Map<LivingEntity, Long> LAST = new WeakHashMap<>();

    private Voices() {}

    private static DeferredHolder<SoundEvent, SoundEvent> voice(String name) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("townyrecruits", "voice." + name);
        return SOUNDS.register("voice." + name, () -> SoundEvent.createVariableRangeEvent(id));
    }

    public static void say(LivingEntity recruit, DeferredHolder<SoundEvent, SoundEvent> line) {
        recruit.level().playSound(null, recruit.getX(), recruit.getEyeY(), recruit.getZ(), line.get(), recruit.getSoundSource(),
                1F, 0.92F + recruit.getRandom().nextFloat() * 0.16F);
    }

    /** The recruit nearest to the commander acknowledges the order. */
    public static void ordered(ServerPlayer commander, List<AbstractRecruitEntity> recruits) {
        AbstractRecruitEntity nearest = null;
        for (AbstractRecruitEntity r : recruits)
            if (r.isAlive() && r.level() == commander.level() && !Knockout.downed(r)
                    && (nearest == null || r.distanceToSqr(commander) < nearest.distanceToSqr(commander))) nearest = r;
        if (nearest != null && due(commander, commander.level().getGameTime(), ORDER_PAUSE)) say(nearest, ORDER);
    }

    @SubscribeEvent
    public static void target(LivingChangeTargetEvent event) {
        if (!(event.getEntity() instanceof AbstractRecruitEntity r) || r.level().isClientSide() || Knockout.downed(r)) return;
        if (event.getNewAboutToBeSetTarget() == null || r.getTarget() != null || r.getRandom().nextInt(4) != 0) return;
        LivingEntity squad = r.getOwner() == null ? r : r.getOwner();
        if (due(squad, r.level().getGameTime(), ATTACK_PAUSE)) say(r, ATTACK);
    }

    private static boolean due(LivingEntity who, long now, int pause) {
        Long last = LAST.get(who);
        if (last != null && now >= last && now - last < pause) return false;
        LAST.put(who, now);
        return true;
    }
}
