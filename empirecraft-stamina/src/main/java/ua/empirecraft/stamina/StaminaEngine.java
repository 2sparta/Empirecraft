package ua.empirecraft.stamina;

import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.ShieldBlockEvent;
import net.minecraftforge.event.entity.player.ArrowLooseEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The tick that turns movement, blows and weather into a breath bar. */
public final class StaminaEngine {
    private static final UUID SPEED_ID = UUID.fromString("6f1a55a8-4e0e-4a5f-9d1e-0a1b6f0c1d01");
    private static final UUID ATTACK_SPEED_ID = UUID.fromString("6f1a55a8-4e0e-4a5f-9d1e-0a1b6f0c1d02");
    private static final UUID JOG_ID = UUID.fromString("6f1a55a8-4e0e-4a5f-9d1e-0a1b6f0c1d03");
    private static final UUID SPRINT_ID = UUID.fromString("6f1a55a8-4e0e-4a5f-9d1e-0a1b6f0c1d04");

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            StaminaData.reset(player);
            Net.sync(player);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            StaminaData.reset(player);
            Net.sync(player);
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Player player = event.player;
        if (player.level().isClientSide) return;

        CompoundTag tag = player.getPersistentData();
        if (!tag.contains("ec_ready")) {
            tag.putBoolean("ec_ready", true);
            StaminaData.reset(player);
        }

        boolean moving = player.getDeltaMovement().horizontalDistanceSqr() > 0.0025;
        boolean sprinting = player.isSprinting() && moving;
        boolean jogging = StaminaData.jog(player) && moving && !sprinting && !player.isCrouching() && !player.isInWater();
        boolean sneaking = player.isCrouching() && moving;
        boolean swimming = player.isInWater() && (player.isSwimming() || moving);
        boolean climbing = player.onClimbable() && moving;
        // Sprint outranks the trot: the two never add up into one faster gait.
        if (sprinting && StaminaData.jog(player)) {
            StaminaData.jog(player, false);
            applyPenalties(player);
        }

        double load = Weight.load(player);
        double weight = Weight.costMultiplier(player);
        double terrain = Weight.terrain(player) * Weight.slope(player);
        double cost = 0.0;

        if (sprinting) cost += StaminaConfig.SPRINT_COST.get() / 20.0 * weight * terrain;
        if (jogging) cost += StaminaConfig.JOG_COST.get() / 20.0 * weight * terrain;
        if (sneaking) cost += StaminaConfig.SNEAK_COST.get() / 20.0 * weight;
        if (swimming) cost += StaminaConfig.SWIM_COST.get() / 20.0 * weight * (player.isUnderWater() ? 1.4 : 1.0);
        if (climbing) cost += StaminaConfig.CLIMB_COST.get() / 20.0 * weight;
        if (player.isBlocking() && player.getUseItem().getItem() instanceof ShieldItem) {
            cost += StaminaConfig.SHIELD_HOLD.get() / 20.0;
        }
        if (player.isUsingItem() && player.getUseItem().getItem() instanceof BowItem) {
            cost += StaminaConfig.BOW_DRAW.get() / 20.0;
        }

        if (cost > 0) {
            StaminaData.spend(player, cost);
        } else if (!StaminaData.inCombat(player)) {
            double regen = moving ? StaminaConfig.REGEN_WALK.get() : (sneaking ? StaminaConfig.REGEN_SNEAK.get() : StaminaConfig.REGEN_IDLE.get());
            regen *= recoveryMultiplier(player);
            StaminaData.stamina(player, StaminaData.stamina(player) + regen / 20.0);
        }

        // long-term fatigue
        if (sprinting) StaminaData.addFatigue(player, StaminaConfig.FATIGUE_SPRINT.get() / 20.0);
        if (Weight.heavy(player) && (sprinting || jogging)) StaminaData.addFatigue(player, StaminaConfig.FATIGUE_HEAVY_LOAD.get() / 20.0);
        if (Lso.overheating(player)) StaminaData.addFatigue(player, StaminaConfig.FATIGUE_HEAT.get() / 20.0 * (Lso.burning(player) ? 3.0 : 1.0));
        if (Visor.isClosed(player.getItemBySlot(EquipmentSlot.HEAD))) StaminaData.addFatigue(player, StaminaConfig.VISOR_FATIGUE.get() / 20.0);

        if (player.isSleeping()) {
            StaminaData.addFatigue(player, -StaminaConfig.FATIGUE_SLEEP.get() / 20.0);
            if (StaminaData.fatigue(player) <= 0.0) StaminaData.stamina(player, StaminaData.max());
        } else if (!moving && !StaminaData.inCombat(player)) {
            StaminaData.addFatigue(player, -StaminaConfig.FATIGUE_REST.get() / 20.0);
            if (nearFire(player)) StaminaData.addFatigue(player, -StaminaConfig.FATIGUE_FIRE.get() / 20.0);
        } else if (moving && !sprinting) {
            StaminaData.addFatigue(player, -StaminaConfig.FATIGUE_WALK.get() / 20.0);
        }

        // the bar can never stand above the ceiling the fatigue left
        if (StaminaData.stamina(player) > StaminaData.ceiling(player)) {
            StaminaData.stamina(player, StaminaData.ceiling(player));
        }

        if (StaminaData.exhausted(player) && (sprinting || jogging)) {
            player.setSprinting(false);
            StaminaData.jog(player, false);
        }

        applyPenalties(player);
        if (player.tickCount % 2 == 0) Net.sync((ServerPlayer) player);
    }

    /** Visor, heat, cold and hunger all slow the breath back down. */
    public static double recoveryMultiplier(Player player) {
        double factor = 1.0;
        if (Visor.isClosed(player.getItemBySlot(EquipmentSlot.HEAD))) factor *= StaminaConfig.VISOR_REGEN.get();
        String state = Lso.state(player);
        if ("HEAT_STROKE".equals(state)) factor *= StaminaConfig.BURNING_REGEN.get();
        else if ("HOT".equals(state)) factor *= StaminaConfig.HEAT_REGEN.get();
        else if ("COLD".equals(state) || "FROSTBITE".equals(state)) factor *= StaminaConfig.COLD_REGEN.get();
        if (player.getFoodData().getFoodLevel() < 6) factor *= StaminaConfig.HUNGER_REGEN.get();
        if (Lso.thirst(player) < 0.3) factor *= StaminaConfig.HUNGER_REGEN.get();
        return factor;
    }

    private static boolean nearFire(Player player) {
        var level = player.level();
        var pos = player.blockPosition();
        for (var p : net.minecraft.core.BlockPos.betweenClosed(pos.offset(-4, -1, -4), pos.offset(4, 2, 4))) {
            if (level.getBlockState(p).getBlock() instanceof BaseFireBlock) return true;
            if (level.getBlockState(p).is(net.minecraft.tags.BlockTags.CAMPFIRES)) return true;
        }
        return false;
    }

    /** Slowness and a weaker swing instead of a frozen character. */
    public static void applyPenalties(Player player) {
        boolean exhausted = StaminaData.exhausted(player);
        boolean winded = StaminaData.winded(player);
        boolean jog = StaminaData.jog(player);

        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(SPEED_ID);
            speed.removeModifier(JOG_ID);
            speed.removeModifier(SPRINT_ID);
            if (exhausted) {
                speed.addTransientModifier(new AttributeModifier(SPEED_ID, "empirecraft_stamina_exhausted",
                        StaminaConfig.EXHAUST_SPEED.get() - 1.0, AttributeModifier.Operation.MULTIPLY_TOTAL));
            } else if (winded) {
                speed.addTransientModifier(new AttributeModifier(SPEED_ID, "empirecraft_stamina_winded",
                        StaminaConfig.WINDED_SPEED.get() - 1.0, AttributeModifier.Operation.MULTIPLY_TOTAL));
            } else if (jog && !player.isSprinting()) {
                speed.addTransientModifier(new AttributeModifier(JOG_ID, "empirecraft_stamina_jog",
                        StaminaConfig.JOG_SPEED_BONUS.get(), AttributeModifier.Operation.MULTIPLY_BASE));
            }
            if (player.isSprinting() && !exhausted) {
                speed.addTransientModifier(new AttributeModifier(SPRINT_ID, "empirecraft_stamina_sprint",
                        StaminaConfig.SPRINT_SPEED_BONUS.get(), AttributeModifier.Operation.MULTIPLY_BASE));
            }
        }
        AttributeInstance attack = player.getAttribute(Attributes.ATTACK_SPEED);
        if (attack != null) {
            attack.removeModifier(ATTACK_SPEED_ID);
            if (exhausted) {
                attack.addTransientModifier(new AttributeModifier(ATTACK_SPEED_ID, "empirecraft_stamina_exhausted",
                        StaminaConfig.EXHAUST_ATTACK_SPEED.get() - 1.0, AttributeModifier.Operation.MULTIPLY_TOTAL));
            }
        }
    }

    @SubscribeEvent
    public static void onJump(LivingEvent.LivingJumpEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide) return;
        double price = StaminaConfig.JUMP_COST.get() * Weight.costMultiplier(player);
        if (StaminaData.has(player, price)) {
            StaminaData.spend(player, price);
            StaminaData.addFatigue(player, StaminaConfig.FATIGUE_HIT.get() * 0.5);
        } else if (event.isCancelable()) {
            event.setCanceled(true);
        }
    }

    /** A piece shows its weight; leggings also show what it costs to run in them. */
    @SubscribeEvent
    public static void tooltip(net.minecraftforge.event.entity.player.ItemTooltipEvent event) {
        net.minecraft.world.item.ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof net.minecraft.world.item.ArmorItem armor)) return;
        EquipmentSlot slot = armor.getEquipmentSlot();
        double weight = Weight.piece(stack, slot);
        if (weight <= 0.0) return;
        event.getToolTip().add(Component.translatable("tooltip.empirecraft_stamina.weight",
                String.format(java.util.Locale.ROOT, "%.1f", weight)).withStyle(ChatFormatting.GRAY));
        if (slot == EquipmentSlot.LEGS) {
            double share = weight / Math.max(1.0, StaminaConfig.WEIGHT_DIVISOR.get());
            event.getToolTip().add(Component.translatable("tooltip.empirecraft_stamina.legs",
                    Long.toString(Math.round(share * 100.0))).withStyle(ChatFormatting.DARK_GREEN));
        }
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) return;
        double damage = attackDamage(player.getMainHandItem());
        double price = damage < 5.0 ? StaminaConfig.ATTACK_LIGHT.get()
                : damage < 9.0 ? StaminaConfig.ATTACK_ONE_HAND.get()
                : StaminaConfig.ATTACK_HEAVY.get();
        price *= 1.0 + 0.15 * StaminaData.fatigue(player) / 100.0;
        StaminaData.spend(player, price);
        StaminaData.addFatigue(player, StaminaConfig.FATIGUE_HIT.get());
        StaminaData.markCombat(player, StaminaConfig.REGEN_COMBAT_DELAY.get());
    }

    private static double attackDamage(ItemStack stack) {
        double damage = 0.0;
        for (var entry : stack.getAttributeModifiers(EquipmentSlot.MAINHAND).entries()) {
            if (entry.getKey() == Attributes.ATTACK_DAMAGE) damage += entry.getValue().getAmount();
        }
        return damage;
    }

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide) return;
        if (victim instanceof Player player) {
            StaminaData.spend(player, StaminaConfig.HURT_BASE.get() + StaminaConfig.HURT_SCALE.get() * event.getAmount());
            StaminaData.markCombat(player, StaminaConfig.REGEN_COMBAT_DELAY.get());
        }
        if (event.getSource().getEntity() instanceof Player attacker && StaminaData.exhausted(attacker)) {
            event.setAmount((float) (event.getAmount() * StaminaConfig.EXHAUST_DAMAGE.get()));
        }
    }

    @SubscribeEvent
    public static void onShieldBlock(ShieldBlockEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide) return;
        double price = StaminaConfig.SHIELD_HIT_BASE.get() + StaminaConfig.SHIELD_HIT_SCALE.get() * event.getBlockedDamage();
        if (StaminaData.exhausted(player) && player.getRandom().nextFloat() < 0.5f) {
            event.setCanceled(true);
            return;
        }
        StaminaData.spend(player, price);
    }

    @SubscribeEvent
    public static void onArrow(ArrowLooseEvent event) {
        if (event.getEntity().level().isClientSide) return;
        StaminaData.spend(event.getEntity(), StaminaConfig.ARROW_COST.get());
    }

    @SubscribeEvent
    public static void onMining(PlayerInteractEvent.LeftClickBlock event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) return;
        ItemStack tool = player.getMainHandItem();
        double price = tool.getItem() instanceof AxeItem ? StaminaConfig.MINING_AXE.get()
                : tool.getItem() instanceof PickaxeItem ? StaminaConfig.MINING_PICK.get() : 0.6;
        StaminaData.spend(player, price);
        StaminaData.markCombat(player, 1);
    }

    @SubscribeEvent
    public static void onEat(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide) return;
        if (event.getItem().isEdible()) {
            StaminaData.addFatigue(player, -StaminaConfig.FATIGUE_FOOD.get());
            StaminaData.stamina(player, StaminaData.stamina(player) + 10.0);
        }
    }

    public StaminaEngine() {}
}
