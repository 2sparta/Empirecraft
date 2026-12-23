package ua.townyrecruits;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Recruits can be knocked out instead of dying, like players with Downed State. A lethal hit downs a recruit with
 * a configured chance: it lies on the ground, cannot move or fight and bleeds out. Its owner or a teammate revives it
 * by holding Shift + right click. Any hit on a downed recruit that would kill it kills it: enemies finish it off.
 */
@EventBusSubscriber(modid = "townyrecruits", bus = EventBusSubscriber.Bus.GAME)
public final class Knockout {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    private static final ModConfigSpec.DoubleValue CHANCE = BUILDER
            .comment("Chance that a lethal hit knocks a recruit out instead of killing it (0..1)")
            .defineInRange("chance", 0.6, 0.0, 1.0); // a new key: servers keep the old 0.35 under the old one
    private static final ModConfigSpec.IntValue BLEEDOUT = BUILDER
            .comment("Seconds a knocked out recruit lives before it bleeds out")
            .defineInRange("bleedoutSeconds", 60, 5, 600);
    private static final ModConfigSpec.DoubleValue GRACE = BUILDER
            .comment("Seconds after the fall when nothing hurts the recruit: otherwise the next blow of the same fight finished it at once")
            .defineInRange("graceSeconds", 4.0, 0.0, 60.0);
    private static final ModConfigSpec.IntValue REVIVE = BUILDER
            .comment("Seconds of holding Shift + right click to revive")
            .defineInRange("reviveSeconds", 3, 1, 30);
    private static final ModConfigSpec.DoubleValue HEALTH = BUILDER
            .comment("Share of max health a revived recruit gets back")
            .defineInRange("reviveHealth", 0.3, 0.05, 1.0);
    static final ModConfigSpec CONFIG = BUILDER.build();

    /** Ticks left before bleeding out; present while the recruit is down. */
    public static final String TAG = "TRDowned";
    private static final String GRACE_TAG = "TRDownedSafe";
    private static final ResourceLocation STILL = ResourceLocation.fromNamespaceAndPath("townyrecruits", "downed");
    /** Clicks repeat every 4 ticks while the button is held; a longer gap means the player let go. */
    private static final int GAP = 10;
    private static final Map<UUID, Rescue> RESCUES = new HashMap<>();

    private record Rescue(UUID recruit, int progress, long last) {}

    private Knockout() {}

    public static boolean downed(AbstractRecruitEntity r) {
        return r.level().isClientSide() ? r.getPose() == Pose.SLEEPING : r.getPersistentData().contains(TAG);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void damage(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof AbstractRecruitEntity r) || r.level().isClientSide()) return;
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        if (downed(r)) {
            if (r.level().getGameTime() < r.getPersistentData().getLong(GRACE_TAG)) event.setNewDamage(0F);
            return;
        }
        if (event.getNewDamage() < r.getHealth()) return;
        if (r.getRandom().nextDouble() >= CHANCE.get()) return;
        event.setNewDamage(Math.max(0F, r.getHealth() - 1F));
        down(r);
    }

    static void down(AbstractRecruitEntity r) {
        r.getPersistentData().putInt(TAG, BLEEDOUT.get() * 20);
        r.getPersistentData().putLong(GRACE_TAG, r.level().getGameTime() + (long) (GRACE.get() * 20));
        hold(r);
        Voices.say(r, Voices.DOWNED);
        Player owner = r.getOwner();
        if (owner != null) tell(owner, Component.literal("§c" + r.getName().getString()
                + " впав і стікає кров'ю. Shift + ПКМ, щоб підняти."), true);
    }

    private static void hold(AbstractRecruitEntity r) {
        r.stopUsingItem();
        r.setTarget(null);
        r.setAggressive(false);
        r.getNavigation().stop();
        r.setPose(Pose.SLEEPING);
        var speed = r.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && !speed.hasModifier(STILL))
            speed.addTransientModifier(new AttributeModifier(STILL, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    static void revive(AbstractRecruitEntity r, Player rescuer) {
        r.getPersistentData().remove(TAG);
        var speed = r.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(STILL);
        r.setPose(Pose.STANDING);
        r.setHealth(Math.max(1F, (float) (r.getMaxHealth() * HEALTH.get())));
        r.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, 1));
        r.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 0));
        Voices.say(r, Voices.REVIVED);
        if (rescuer != null) tell(rescuer, Component.literal("§aВи підняли " + r.getName().getString()), true);
    }

    @SubscribeEvent
    public static void tick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof AbstractRecruitEntity r) || r.level().isClientSide() || !r.isAlive()) return;
        var data = r.getPersistentData();
        if (!data.contains(TAG)) return;
        int left = data.getInt(TAG) - 1;
        data.putInt(TAG, left);
        if (r.getPose() != Pose.SLEEPING || r.getTarget() != null) hold(r);
        // Bleeding and moaning: it lies like a dead body, so show that it lives.
        if (left % 20 == 0) ((ServerLevel) r.level()).sendParticles(ParticleTypes.DAMAGE_INDICATOR, r.getX(), r.getY() + 0.5, r.getZ(), 2, 0.3, 0.1, 0.3, 0.0);
        if (left % 200 == 100) Voices.say(r, Voices.DOWNED);
        if (left > 0) return;
        Player owner = r.getOwner();
        if (owner != null) tell(owner, Component.literal("§c" + r.getName().getString()
                + " стік кров'ю."), false);
        // The tag stays: this hit must not knock it out again.
        r.kill();
    }

    @SubscribeEvent
    public static void joined(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof AbstractRecruitEntity r)) return;
        r.goalSelector.addGoal(-1, new Still(r));
        r.targetSelector.addGoal(-1, new Still(r));
        if (downed(r)) hold(r);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof AbstractRecruitEntity r) || !downed(r)) return;
        // A downed recruit opens no menus.
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        Player player = event.getEntity();
        if (r.level().isClientSide() || event.getHand() != InteractionHand.MAIN_HAND) return;
        if (!mayRevive(player, r)) {
            tell(player, Component.literal("§7Це не ваш рекрут."), true);
            return;
        }
        if (!player.isShiftKeyDown()) {
            tell(player, Component.literal("§eЗатисніть Shift + ПКМ, щоб підняти рекрута."), true);
            return;
        }
        long now = ((ServerLevel) r.level()).getGameTime();
        Rescue prev = RESCUES.get(player.getUUID());
        int progress = prev != null && prev.recruit().equals(r.getUUID()) && now - prev.last() <= GAP
                ? prev.progress() + (int) (now - prev.last()) : 0;
        int need = REVIVE.get() * 20;
        if (progress >= need) {
            RESCUES.remove(player.getUUID());
            revive(r, player);
            return;
        }
        RESCUES.put(player.getUUID(), new Rescue(r.getUUID(), progress, now));
        tell(player, Component.literal("§eПіднімаю: §a" + (progress * 100 / need) + "%"), true);
    }

    /** Same as displayClientMessage on a real player; FakePlayer (tests, other mods) drops displayClientMessage. */
    private static void tell(Player player, Component text, boolean bar) {
        if (player instanceof net.minecraft.server.level.ServerPlayer sp) sp.sendSystemMessage(text, bar);
        else player.displayClientMessage(text, bar);
    }

    static boolean mayRevive(Player player, AbstractRecruitEntity r) {
        if (player.getUUID().equals(r.getOwnerUUID())) return true;
        return r.getTeam() != null && r.getTeam() == player.getTeam();
    }

    /** Takes every flag first, so no other goal moves, looks, jumps, targets or fights while the recruit is down. */
    static final class Still extends Goal {
        private final AbstractRecruitEntity r;

        Still(AbstractRecruitEntity r) {
            this.r = r;
            setFlags(EnumSet.allOf(Flag.class));
        }

        @Override
        public boolean canUse() {
            return downed(r);
        }

        @Override
        public boolean isInterruptable() {
            return false;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            r.getNavigation().stop();
            r.setTarget(null);
        }
    }
}
