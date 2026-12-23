package ua.townyrecruits;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import java.util.HashMap;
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
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Human voices instead of the villager's. Villager Recruits picks the villager sounds by a client option that a
 * dedicated server never has, so recruits kept them there. What each event sounds like is in sounds.json, which
 * tools/voices.py writes from the recordings in sounds/voice. A culture may have its own voice for some of the events
 * (sounds/voice/&lt;culture&gt;), bandits have theirs; an event without recordings is spoken with the nearest one that has
 * them. Every recruit has a throat of its own: the pitch follows from its id and height and stays with it for life.
 */
@EventBusSubscriber(modid = "townyrecruits", bus = EventBusSubscriber.Bus.GAME)
public final class Voices {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    private static final ModConfigSpec.DoubleValue HURT_PAUSE = BUILDER
            .comment("Seconds a wounded recruit stays silent after crying out")
            .defineInRange("hurtPauseSeconds", 5.0, 0.0, 600.0);
    private static final ModConfigSpec.BooleanValue CURSES = BUILDER
            .comment("Wounded recruits swear now and then")
            .define("curses", true);
    private static final ModConfigSpec.DoubleValue CULTURE = BUILDER
            .comment("How often a recruit speaks with the voice and war cries of its culture instead of the common ones (0..1)")
            .defineInRange("cultureChance", 0.75, 0.0, 1.0);
    private static final ModConfigSpec.DoubleValue IDLE_PAUSE = BUILDER
            .comment("Seconds between the idle remarks of one squad; 0 keeps recruits silent")
            .defineInRange("idlePauseSeconds", 60.0, 0.0, 3600.0);
    static final ModConfigSpec CONFIG = BUILDER.build();

    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, "townyrecruits");

    /** Something said: the common recordings, those of the cultures, and what to say while there are none. */
    public static final class Line {
        final String name;
        final Line instead;
        final DeferredHolder<SoundEvent, SoundEvent> common;
        final Map<String, DeferredHolder<SoundEvent, SoundEvent>> byCulture = new HashMap<>();

        Line(String name, Line instead) {
            this.name = name;
            this.instead = instead;
            common = voice(name);
            for (String culture : Appearance.BLOCKS.stream().distinct().toList())
                byCulture.put(culture, voice(culture + "." + name));
        }

        SoundEvent sound(String culture, boolean own) {
            var special = byCulture.get(culture);
            if (own && special != null && recorded(culture + "/" + name)) return special.get();
            return recorded(name) || instead == null ? common.get() : instead.sound(culture, own);
        }

        /** There is something to say: in the culture's voice or the common one. */
        boolean exists(String culture) {
            return recorded(name) || culture != null && recorded(culture + "/" + name);
        }
    }

    public static final Line HURT = new Line("hurt", null), DEATH = new Line("death", null), HIRE = new Line("hire", null),
            ORDER = new Line("order", null), ATTACK = new Line("attack", null), DOWNED = new Line("downed", null),
            REVIVED = new Line("revived", null), KILL = new Line("kill", ATTACK), CHARGE = new Line("charge", ATTACK),
            FOLLOW = new Line("follow", ORDER), HOLD = new Line("hold", ORDER), FIRE = new Line("fire", ORDER),
            CURSE = new Line("curse", HURT), IDLE = new Line("idle", null);
    private static final int ORDER_PAUSE = 40, ATTACK_PAUSE = 160, KILL_PAUSE = 60, SQUAD_HURT_PAUSE = 25;
    /** Game time of the last spoken line: one voice answers for a squad, not all of it at once. */
    private static final Map<LivingEntity, Long> LAST = new WeakHashMap<>(), CRIED = new WeakHashMap<>(), CHATTED = new WeakHashMap<>();
    private static final Map<String, Boolean> RECORDED = new HashMap<>();

    private Voices() {}

    private static DeferredHolder<SoundEvent, SoundEvent> voice(String name) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("townyrecruits", "voice." + name);
        return SOUNDS.register("voice." + name, () -> SoundEvent.createVariableRangeEvent(id));
    }

    private static synchronized boolean recorded(String name) {
        return RECORDED.computeIfAbsent(name, n -> Voices.class.getResource("/assets/townyrecruits/sounds/voice/" + n + "_1.ogg") != null);
    }

    private static String culture(LivingEntity recruit) {
        return recruit instanceof AbstractRecruitEntity r ? Appearance.culture(((Appearance.SyncedSkin) r).townyrecruits$getSkin()) : null;
    }

    /** What this recruit's throat gives for the line: in its culture's voice, if there is one. */
    public static SoundEvent sound(LivingEntity recruit, Line line) {
        String culture = culture(recruit);
        // a line only the culture has is always the culture's; bandits speak like bandits
        boolean own = culture != null && (culture.equals(Appearance.BANDIT) || !recorded(line.name) || recruit.getRandom().nextDouble() < CULTURE.get());
        return line.sound(culture, own);
    }

    /** One recruit always speaks with one voice: deeper or higher than the next one, dwarfs high and giants low. */
    public static float pitch(LivingEntity recruit) {
        long bits = recruit.getUUID().getLeastSignificantBits() ^ recruit.getUUID().getMostSignificantBits();
        float own = Math.floorMod(bits * 0x9E3779B97F4A7C15L >>> 40, 21) / 100F - 0.1F;
        double height = recruit.getPersistentData().getDouble("TRStature");
        float body = height > 0.5 && height < 0.95 ? 0.14F : height > 1.05 ? -0.12F : 0F;
        return 1F + own + body + (recruit.getRandom().nextFloat() - 0.5F) * 0.04F;
    }

    public static void say(LivingEntity recruit, Line line) {
        recruit.level().playSound(null, recruit.getX(), recruit.getEyeY(), recruit.getZ(), sound(recruit, line), recruit.getSoundSource(),
                1F, pitch(recruit));
    }

    /** Small talk of a recruit with nothing to do, when somebody is near enough to hear it. */
    public static void idle(AbstractRecruitEntity r) {
        if (r.level().isClientSide() || IDLE_PAUSE.get() <= 0 || r.getTarget() != null || r.isSleeping() || Knockout.downed(r)) return;
        if (!IDLE.exists(culture(r)) || r.level().getNearestPlayer(r, 14) == null) return;
        long now = r.level().getGameTime();
        LivingEntity squad = r.getOwner() == null ? r : r.getOwner();
        int pause = (int) (IDLE_PAUSE.get() * 20);
        if (!quiet(CHATTED, squad, now, pause) || !quiet(LAST, squad, now, 200)) return;
        CHATTED.put(squad, now - r.getRandom().nextInt(pause / 2 + 1)); // not by the clock
        r.level().playSound(null, r.getX(), r.getEyeY(), r.getZ(), sound(r, IDLE), r.getSoundSource(), 0.7F, pitch(r));
    }

    /** The cry of a wounded recruit, or null: it does not cry at every scratch, and a squad does not cry in chorus. */
    public static SoundEvent hurt(AbstractRecruitEntity r) {
        if (r.level().isClientSide() || Knockout.downed(r)) return null;
        long now = r.level().getGameTime();
        LivingEntity squad = r.getOwner();
        if (squad != null && !quiet(CRIED, squad, now, SQUAD_HURT_PAUSE)) return null;
        if (!quiet(CRIED, r, now, (int) (HURT_PAUSE.get() * 20))) return null;
        CRIED.put(r, now);
        if (squad != null) CRIED.put(squad, now);
        return sound(r, CURSES.get() && recorded("curse") && r.getRandom().nextInt(4) == 0 ? CURSE : HURT);
    }

    /** What is answered to a movement order of the command screen. */
    public static Line movement(int state) {
        return switch (state) {
            case 1, 5 -> FOLLOW;
            case 2, 3, 4 -> HOLD;
            default -> ORDER;
        };
    }

    /** The recruit nearest to the commander acknowledges the order. */
    public static void ordered(ServerPlayer commander, List<AbstractRecruitEntity> recruits, Line line) {
        AbstractRecruitEntity nearest = null;
        for (AbstractRecruitEntity r : recruits)
            if (r.isAlive() && r.level() == commander.level() && !Knockout.downed(r)
                    && (nearest == null || r.distanceToSqr(commander) < nearest.distanceToSqr(commander))) nearest = r;
        if (nearest != null && due(commander, commander.level().getGameTime(), ORDER_PAUSE)) say(nearest, line);
    }

    @SubscribeEvent
    public static void target(LivingChangeTargetEvent event) {
        if (!(event.getEntity() instanceof AbstractRecruitEntity r) || r.level().isClientSide() || Knockout.downed(r)) return;
        if (event.getNewAboutToBeSetTarget() == null || r.getTarget() != null || r.getRandom().nextInt(3) != 0) return;
        LivingEntity squad = r.getOwner() == null ? r : r.getOwner();
        if (due(squad, r.level().getGameTime(), ATTACK_PAUSE)) say(r, ATTACK);
    }

    @SubscribeEvent
    public static void killed(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof AbstractRecruitEntity r) || r == event.getEntity() || r.level().isClientSide()
                || !r.isAlive() || Knockout.downed(r) || r.getRandom().nextInt(2) != 0) return;
        LivingEntity squad = r.getOwner() == null ? r : r.getOwner();
        if (due(squad, r.level().getGameTime(), KILL_PAUSE)) say(r, KILL);
    }

    private static boolean quiet(Map<LivingEntity, Long> since, LivingEntity who, long now, int pause) {
        Long last = since.get(who);
        return last == null || now < last || now - last >= pause;
    }

    private static boolean due(LivingEntity who, long now, int pause) {
        if (!quiet(LAST, who, now, pause)) return false;
        LAST.put(who, now);
        return true;
    }
}
