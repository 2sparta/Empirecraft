package ua.empirecraft.stamina;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BaseFireBlock;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.player.ArrowLooseEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The tick that turns movement, blows and weather into a breath bar. */
public final class StaminaEngine {
    private static final ResourceLocation SPEED_ID = ResourceLocation.fromNamespaceAndPath(StaminaMod.ID, "exhausted");
    private static final ResourceLocation ATTACK_SPEED_ID = ResourceLocation.fromNamespaceAndPath(StaminaMod.ID, "attack_exhausted");
    private static final ResourceLocation JOG_ID = ResourceLocation.fromNamespaceAndPath(StaminaMod.ID, "jog");
    private static final ResourceLocation SPRINT_ID = ResourceLocation.fromNamespaceAndPath(StaminaMod.ID, "sprint");
    private static final ResourceLocation JUMP_ID = ResourceLocation.fromNamespaceAndPath(StaminaMod.ID, "no_jump");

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
    public static void onTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) return;

        CompoundTag tag = player.getPersistentData();
        if (!tag.contains("ec_ready")) {
            tag.putBoolean("ec_ready", true);
            StaminaData.reset(player);
        }

        boolean moving = player.getDeltaMovement().horizontalDistanceSqr() > 0.0025;
        // Sprinting into a wall, a ladder or water barely moves the player, but the breath
        // is spent all the same: the delta alone would make that run free. Where a mod keeps
        // the sprint flag from reaching the server, the sprint pace itself is the evidence.
        double speed = player.getDeltaMovement().horizontalDistance();
        boolean sprintPace = moving && !player.isCrouching() && speed > 0.115;
        boolean reportedSprint = StaminaData.reportedSprint(player);
        StaminaData.ageReportedSprint(player);
        boolean sprinting = reportedSprint
                || player.isSprinting()
                && (moving || player.horizontalCollision || player.isInWater() || player.onClimbable())
                || sprintPace;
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

        double sprint = Weight.sprintCost(player);
        double step = Weight.stepCost(player);
        if (sprinting) cost += StaminaConfig.SPRINT_COST.get() / 20.0 * weight * terrain * sprint * step;
        if (jogging) cost += StaminaConfig.JOG_COST.get() / 20.0 * weight * terrain * step;
        if (sneaking) cost += StaminaConfig.SNEAK_COST.get() / 20.0 * weight * step;
        if (swimming) cost += StaminaConfig.SWIM_COST.get() / 20.0 * weight * step * (player.isUnderWater() ? 1.4 : 1.0);
        if (climbing) cost += StaminaConfig.CLIMB_COST.get() / 20.0 * weight * step;
        if (player.isBlocking() && player.getUseItem().getItem() instanceof ShieldItem) {
            cost += StaminaConfig.SHIELD_HOLD.get() / 20.0;
        }
        if (player.isUsingItem() && player.getUseItem().getItem() instanceof BowItem) {
            cost += StaminaConfig.BOW_DRAW.get() / 20.0;
        }

        if (cost > 0) {
            StaminaData.spend(player, cost * Perelom.saving(player));
        } else if (!StaminaData.inCombat(player) || Perelom.adrenaline(player) >= 50.0) {
            double regen = moving ? StaminaConfig.REGEN_WALK.get() : (sneaking ? StaminaConfig.REGEN_SNEAK.get() : StaminaConfig.REGEN_IDLE.get());
            regen *= recoveryMultiplier(player);
            regen *= Perelom.boost(player);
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
        double factor = Weight.headRecovery(player);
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
                speed.addTransientModifier(new AttributeModifier(SPEED_ID,
                        StaminaConfig.EXHAUST_SPEED.get() - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            } else if (winded) {
                speed.addTransientModifier(new AttributeModifier(SPEED_ID,
                        StaminaConfig.WINDED_SPEED.get() - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            } else if (jog && !player.isSprinting()) {
                speed.addTransientModifier(new AttributeModifier(JOG_ID,
                        StaminaConfig.JOG_SPEED_BONUS.get(), AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            }
            if (player.isSprinting() && !exhausted) {
                speed.addTransientModifier(new AttributeModifier(SPRINT_ID,
                        StaminaConfig.SPRINT_SPEED_BONUS.get(), AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            }
        }
        AttributeInstance attack = player.getAttribute(Attributes.ATTACK_SPEED);
        if (attack != null) {
            attack.removeModifier(ATTACK_SPEED_ID);
            if (exhausted) {
                attack.addTransientModifier(new AttributeModifier(ATTACK_SPEED_ID,
                        StaminaConfig.EXHAUST_ATTACK_SPEED.get() - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
        // 1.21 has no cancellable jump event, so the legs are weighted instead
        AttributeInstance jump = player.getAttribute(Attributes.JUMP_STRENGTH);
        if (jump != null) {
            jump.removeModifier(JUMP_ID);
            double price = StaminaConfig.JUMP_COST.get() * Weight.costMultiplier(player);
            if (!StaminaData.has(player, price)) {
                jump.addTransientModifier(new AttributeModifier(JUMP_ID, -0.6, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
    }

    @SubscribeEvent
    public static void onJump(LivingEvent.LivingJumpEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide) return;
        double price = StaminaConfig.JUMP_COST.get() * Weight.costMultiplier(player) * Weight.stepCost(player);
        if (StaminaData.has(player, price)) {
            StaminaData.spend(player, price);
            StaminaData.addFatigue(player, StaminaConfig.FATIGUE_HIT.get() * 0.5);
        }
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) return;
        spendHit(player);
    }

    /** A swing that meets nothing still swings: the client reports it, the server charges it. */
    public static void spendSwing(Player player) {
        spendHit(player);
    }

    private static void spendHit(Player player) {
        double damage = attackDamage(player);
        double price = damage < 5.0 ? StaminaConfig.ATTACK_LIGHT.get()
                : damage < 9.0 ? StaminaConfig.ATTACK_ONE_HAND.get()
                : StaminaConfig.ATTACK_HEAVY.get();
        price *= 1.0 + 0.15 * StaminaData.fatigue(player) / 100.0;
        price *= Weight.strainCost(player);
        StaminaData.spend(player, price);
        StaminaData.addFatigue(player, StaminaConfig.FATIGUE_HIT.get());
        StaminaData.markCombat(player, StaminaConfig.REGEN_COMBAT_DELAY.get());
    }

    /**
     * The blow as the game will actually land it: base attack damage of the player plus
     * whatever the weapon and the armour modifiers add. Reading only the modifiers of the
     * held stack priced every sword as a bare fist, because a weapon's own damage is its
     * base value, not a modifier.
     */
    private static double attackDamage(Player player) {
        return Math.max(1.0, player.getAttributeValue(Attributes.ATTACK_DAMAGE));
    }

    @SubscribeEvent
    public static void onHurt(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide) return;
        if (victim instanceof Player player) {
            StaminaData.spend(player, (StaminaConfig.HURT_BASE.get() + StaminaConfig.HURT_SCALE.get() * event.getAmount())
                    * Weight.strainCost(player));
            StaminaData.markCombat(player, StaminaConfig.REGEN_COMBAT_DELAY.get());
        }
        if (event.getSource().getEntity() instanceof Player attacker && StaminaData.exhausted(attacker)) {
            event.setAmount((float) (event.getAmount() * StaminaConfig.EXHAUST_DAMAGE.get()));
        }
    }

    @SubscribeEvent
    public static void onShieldBlock(LivingShieldBlockEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide) return;
        double price = StaminaConfig.SHIELD_HIT_BASE.get() + StaminaConfig.SHIELD_HIT_SCALE.get() * event.getBlockedDamage();
        if (StaminaData.exhausted(player) && player.getRandom().nextFloat() < 0.5f) {
            event.setBlocked(false);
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
        if (event.getItem().has(net.minecraft.core.component.DataComponents.FOOD)) {
            StaminaData.addFatigue(player, -StaminaConfig.FATIGUE_FOOD.get());
            StaminaData.stamina(player, StaminaData.stamina(player) + 10.0);
        }
    }

    /** Every armour piece states its weight and what that weight does to the breath. */
    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) return;

        if (stack.getItem() instanceof ArmorItem armor) {
            EquipmentSlot slot = armor.getEquipmentSlot();
            double kg = Weight.piece(stack, slot);
            if (kg > 0.0) {
                event.getToolTip().add(Component.translatable("tooltip.empirecraft_stamina.weight", String.format(java.util.Locale.ROOT, "%.1f", kg))
                        .withStyle(ChatFormatting.GRAY));
                String line = switch (slot) {
                    case HEAD -> Visor.isClosed(stack) ? "tooltip.empirecraft_stamina.head_closed" : "tooltip.empirecraft_stamina.head_open";
                    case CHEST -> "tooltip.empirecraft_stamina.chest";
                    case LEGS -> "tooltip.empirecraft_stamina.legs";
                    case FEET -> "tooltip.empirecraft_stamina.feet";
                    default -> null;
                };
                if (line != null) {
                    double perKilo = switch (slot) {
                        case CHEST -> StaminaConfig.CHEST_STRAIN.get();
                        case LEGS -> StaminaConfig.LEGS_SPRINT.get();
                        case FEET -> StaminaConfig.FEET_STEP.get();
                        default -> StaminaConfig.HEAD_OPEN.get();
                    };
                    long percent = switch (slot) {
                        case HEAD -> Math.round((1.0 - Weight.headRecovery(stack)) * 100.0);
                        default -> Math.round(perKilo * kg * 100.0);
                    };
                    event.getToolTip().add(Component.translatable(line, String.valueOf(percent)).withStyle(ChatFormatting.DARK_GREEN));
                }
            }
        }

        DamageKind kind = DamageKind.of(stack);
        if (kind != null) {
            event.getToolTip().add(Component.translatable("tooltip.empirecraft_stamina.damage_" + kind.key)
                    .withStyle(ChatFormatting.DARK_RED));
        }
    }


    public StaminaEngine() {}
}
