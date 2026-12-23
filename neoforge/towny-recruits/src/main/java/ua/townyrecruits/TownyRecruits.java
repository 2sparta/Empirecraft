package ua.townyrecruits;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.ParsedCommandNode;
import com.mojang.logging.LogUtils;
import com.talhanation.recruits.config.RecruitsServerConfig;
import com.talhanation.recruits.entities.AbstractRecruitEntity;
import java.util.List;
import java.util.Set;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.CommandEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import ua.townyrecruits.map.ArmyMapNetwork;
import ua.townyrecruits.tactics.ArcherGoal;
import ua.townyrecruits.tactics.Arms;
import ua.townyrecruits.tactics.RecruitBombs;
import ua.townyrecruits.tactics.TacticalCombat;
import ua.townyrecruits.tactics.TacticalFire;
import ua.townyrecruits.tactics.TacticalMovement;
import ua.townyrecruits.tactics.TacticalNetwork;
import ua.townyrecruits.tactics.TacticalOrders;
import ua.townyrecruits.tactics.TacticalRoutes;

@Mod("townyrecruits")
public final class TownyRecruits {
   public static final Logger LOG = LogUtils.getLogger();

   public TownyRecruits(net.neoforged.bus.api.IEventBus modBus, net.neoforged.fml.ModContainer container) {
      container.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON, AppearanceEvents.CONFIG, "townyrecruits-appearance.toml");
      container.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON, Knockout.CONFIG, "townyrecruits-knockout.toml");
      container.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON, Voices.CONFIG, "townyrecruits-voices.toml");
      Voices.SOUNDS.register(modBus);
      modBus.addListener(TacticalNetwork::init);
      modBus.addListener(ArmyMapNetwork::init);
      NeoForge.EVENT_BUS.register(this);
   }

   @SubscribeEvent
   public void start(ServerStartedEvent var1) {
      forceSettings();
      Bridge.INSTANCE = new Bridge(var1.getServer());
      LOG.info("TownyRecruits loaded. Waiting for Towny; /townyrecruits status");
   }

   /**
    * What hires are paid in: EmpireCraft's gold coins when empirecraft_coins is loaded, otherwise TFC gold ingots
    * (vanilla gold is not obtainable on TerraFirmaCraft), otherwise vanilla gold ingots.
    */
   static String currency() {
      var mods = net.neoforged.fml.ModList.get();
      if (mods.isLoaded("empirecraft_coins")) return "empirecraft_coins:gold_coin";
      return mods.isLoaded("tfc") ? "tfc:metal/ingot/gold" : "minecraft:gold_ingot";
   }

   static void forceSettings() {
      RecruitsServerConfig.RecruitsPayment.set(false);
      RecruitsServerConfig.RecruitCurrency.set(currency());
      RecruitsServerConfig.MaxPlayersInFaction.set(0);
      RecruitsServerConfig.ShouldFactionEditingBeAllowed.set(false);
      RecruitsServerConfig.ShouldFactionManagingBeAllowed.set(false);
      RecruitsServerConfig.AllowClaiming.set(false);
      RecruitsServerConfig.RangedRecruitsNeedArrowsToShoot.set(true);
      if (RecruitsServerConfig.UseAsyncTargetFinding != null) {
         RecruitsServerConfig.UseAsyncTargetFinding.set(false);
      } else {
         LOG.warn("recruits 1.21.1 has no UseAsyncTargetFinding option; skipping");
      }
   }

   @SubscribeEvent
   public void tick(ServerTickEvent.Post var1) {
      TacticalFire.tick();

      {
         if (Bridge.INSTANCE != null) {
            Bridge.INSTANCE.tick();
            Bridge.INSTANCE.military.morale.tick();
            ArmyMapService.tick(Bridge.INSTANCE);
         }

         TacticalRoutes.tick();
      }
   }

   @SubscribeEvent
   public void stop(ServerStoppingEvent var1) {
      TacticalNetwork.clear();
      RegimentExchange.clear();
      if (Guns.lances()) Lances.clear();
      if (Bridge.INSTANCE != null) {
         Bridge.INSTANCE.close();
         Bridge.INSTANCE = null;
      }
   }

   @SubscribeEvent
   public void join(EntityJoinLevelEvent var1) {
      if (var1.getEntity() instanceof AbstractRecruitEntity var2) {
         if (!var1.getLevel().isClientSide()) {
            TacticalMovement.install(var2);
            TacticalCombat.install(var2);
            if (Bridge.INSTANCE != null) {
               Bridge.INSTANCE.military.morale.install(var2);
            }

            RecruitBombs.enforce(var2);
            if (Bridge.INSTANCE != null) {
               Bridge.INSTANCE.loaded.add(var2);
               Bridge.INSTANCE.updateUnit(var2);
            }

            if (Guns.present()) var2.goalSelector.addGoal(0, new GunGoal(var2));
            if (Guns.tyw()) var2.goalSelector.addGoal(0, new TywGunGoal(var2));
            if (Guns.siege()) var2.goalSelector.addGoal(0, new SiegeGuns(var2));
            var2.goalSelector.addGoal(0, new ArcherGoal(var2));
            if (Guns.lances()) var2.goalSelector.addGoal(0, new LanceGoal(var2));
         }
      }
   }

   @SubscribeEvent
   public void leave(EntityLeaveLevelEvent var1) {
      if (var1.getEntity() instanceof AbstractRecruitEntity var2 && !var1.getLevel().isClientSide()) {
         TacticalOrders.leave(var2);
      }

      if (Bridge.INSTANCE != null && var1.getEntity() instanceof AbstractRecruitEntity var4) {
         Bridge.INSTANCE.loaded.remove(var4);
         if (var4.getRemovalReason() == RemovalReason.KILLED || var4.getRemovalReason() == RemovalReason.DISCARDED) {
            Bridge.INSTANCE.data.remove(var4.getUUID());
         }
      }
   }

   @SubscribeEvent
   public void recruitTick(EntityTickEvent.Post var1) {
      if (var1.getEntity() instanceof AbstractRecruitEntity var2 && !var2.getCommandSenderWorld().isClientSide()) {
         if (var2.tickCount % 20 == 0) RecruitBombs.enforce(var2);
         if (var2.tickCount % 5 == 0) {
            Arms.tick(var2);
            Cavalry.tick(var2);
         }
         if (Guns.lances()) Lances.tick(var2);
      }
   }

   @SubscribeEvent
   public void lancer(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post var1) {
      if (!var1.getEntity().level().isClientSide() && Guns.lances()) Lances.tick(var1.getEntity());
   }

   @SubscribeEvent
   public void dismount(net.neoforged.neoforge.event.entity.EntityMountEvent var1) {
      if (var1.getLevel().isClientSide() || !(var1.getEntityMounting() instanceof AbstractRecruitEntity var2)) return;
      if (var1.isDismounting()) Cavalry.dismounted(var1.getEntityBeingMounted());
      else Cavalry.mounted(var2);
   }

   @SubscribeEvent
   public void logout(PlayerLoggedOutEvent var1) {
      TacticalNetwork.logout(var1.getEntity().getUUID());
   }

   @SubscribeEvent(
      priority = EventPriority.LOWEST
   )
   public void death(LivingDeathEvent var1) {
      if (Bridge.INSTANCE != null && var1.getEntity() instanceof AbstractRecruitEntity var2) {
         CompoundTag var7 = var2.getPersistentData();
         long var4 = Bridge.INSTANCE.server.overworld().getGameTime();
         boolean var6 = var1.getSource().getEntity() instanceof LivingEntity
            || var7.contains("TRBattleAt") && var4 >= var7.getLong("TRBattleAt") && var4 - var7.getLong("TRBattleAt") <= 1200L;
         Bridge.INSTANCE.military.morale.casualty(var2, var6);
         Bridge.INSTANCE.data.remove(var2.getUUID());
         Bridge.INSTANCE.military.forget(var2);
      }
   }

   @SubscribeEvent(
      priority = EventPriority.LOWEST
   )
   public void battleDamage(LivingDamageEvent.Pre var1) {
      if (Bridge.INSTANCE != null && Bridge.INSTANCE.ready && !(var1.getNewDamage() <= 0.0F) && var1.getSource().getEntity() instanceof LivingEntity var2) {
         if (!Boolean.FALSE.equals(Bridge.combat(var2, var1.getEntity()))) {
            if (var1.getEntity() instanceof AbstractRecruitEntity var5) {
               Bridge.INSTANCE.military.morale.combat(var5);
            }

            if (var2 instanceof AbstractRecruitEntity var6) {
               Bridge.INSTANCE.military.morale.combat(var6);
            }
         }
      }
   }

   @SubscribeEvent(
      priority = EventPriority.HIGHEST
   )
   public void target(LivingChangeTargetEvent var1) {
      if (var1.getNewAboutToBeSetTarget() != null && Boolean.FALSE.equals(Bridge.combat(var1.getEntity(), var1.getNewAboutToBeSetTarget()))) {
         var1.setCanceled(true);
      }
   }

   @SubscribeEvent(
      priority = EventPriority.HIGHEST
   )
   public void impact(ProjectileImpactEvent var1) {
      if (var1.getProjectile().getOwner() instanceof LivingEntity var2
         && var1.getRayTraceResult() instanceof EntityHitResult var3
         && var3.getEntity() instanceof LivingEntity var4
         && Boolean.FALSE.equals(Bridge.combat(var2, var4))) {
         var1.getProjectile().discard();
         var1.setCanceled(true);
      }
   }

   @SubscribeEvent(
      priority = EventPriority.HIGHEST
   )
   public void damage(LivingIncomingDamageEvent var1) {
      if (var1.getSource().getEntity() instanceof LivingEntity var3 && Boolean.FALSE.equals(Bridge.combat(var3, var1.getEntity()))) {
         var1.setCanceled(true);
      }
   }

   @SubscribeEvent
   public void login(PlayerLoggedInEvent var1) {
      if (Bridge.INSTANCE != null) {
         Bridge.INSTANCE.dirty = true;
      }

      if (var1.getEntity() instanceof net.minecraft.server.level.ServerPlayer var2) {
         DefaultGroup.adopt(var2);
      }
   }

   @SubscribeEvent(
      priority = EventPriority.HIGHEST
   )
   public void nativeCommand(CommandEvent var1) {
      List var2 = var1.getParseResults().getContext().getNodes();
      if (!var2.isEmpty() && Set.of("team", "minecraft:team").contains(((ParsedCommandNode)var2.get(0)).getNode().getName())) {
         var1.setCanceled(true);
         ((CommandSourceStack)var1.getParseResults().getContext().getSource()).sendFailure(Component.literal("Фракціями керує Towny."));
      } else {
         if (var2.size() > 2
            && ((ParsedCommandNode)var2.get(0)).getNode().getName().equals("recruits")
            && ((ParsedCommandNode)var2.get(1)).getNode().getName().equals("admin")
            && Set.of("factionManager", "diplomacyManager", "claimManager", "unitsManager").contains(((ParsedCommandNode)var2.get(2)).getNode().getName())) {
            var1.setCanceled(true);
            ((CommandSourceStack)var1.getParseResults().getContext().getSource())
               .sendFailure(Component.literal("Керуйте державами через /t, лімітами через /townyrecruits."));
         }
      }
   }

   @SubscribeEvent
   public void commands(RegisterCommandsEvent var1) {
      var1.getDispatcher()
         .register(
            (LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal(
                                    "townyrecruits"
                                 )
                                 .requires(var0 -> var0.hasPermission(2)))
                              .then(Commands.literal("status").executes(var0 -> {
                                 Bridge var1x = Bridge.INSTANCE;
                                 ((CommandSourceStack)var0.getSource())
                                    .sendSuccess(() -> Component.literal(var1x == null ? "TownyRecruits: starting" : var1x.status()), false);
                                 return 1;
                              })))
                           .then(Commands.literal("sync").executes(var0 -> {
                              if (Bridge.INSTANCE != null) {
                                 forceSettings();
                                 Bridge.INSTANCE.requestSync();
                              }

                              return 1;
                           })))
                        .then(
                           Commands.literal("census")
                              .executes(
                                 var0 -> {
                                    if (Bridge.INSTANCE == null) {
                                       return 0;
                                    } else {
                                       Bridge.INSTANCE.requestCensus();
                                       ((CommandSourceStack)var0.getSource())
                                          .sendSuccess(
                                             () -> Component.literal("Повторний облік заплановано. Перевірте /townyrecruits status після завершення."), false
                                          );
                                       return 1;
                                    }
                                 }
                              )
                        ))
                     .then(
                        Commands.literal("info")
                           .then(
                              Commands.argument("nation", StringArgumentType.string())
                                 .executes(
                                    var1x -> this.edit((CommandSourceStack)var1x.getSource(), StringArgumentType.getString(var1x, "nation"), null, false)
                                 )
                           )
                     ))
                  .then(
                     Commands.literal("setlimit")
                        .then(
                           Commands.argument("nation", StringArgumentType.string())
                              .then(
                                 Commands.argument("amount", IntegerArgumentType.integer(0, 1000000))
                                    .executes(
                                       var1x -> this.edit(
                                             (CommandSourceStack)var1x.getSource(),
                                             StringArgumentType.getString(var1x, "nation"),
                                             IntegerArgumentType.getInteger(var1x, "amount"),
                                             false
                                          )
                                    )
                              )
                        )
                  ))
               .then(
                  Commands.literal("resetlimit")
                     .then(
                        Commands.argument("nation", StringArgumentType.string())
                           .executes(var1x -> this.edit((CommandSourceStack)var1x.getSource(), StringArgumentType.getString(var1x, "nation"), null, true))
                     )
               )
         );
   }

   int edit(CommandSourceStack var1, String var2, Integer var3, boolean var4) {
      Bridge var5 = Bridge.INSTANCE;
      if (var5 != null && var5.ready) {
         Policy.Nation var6 = var5.snapshot
            .nations()
            .values()
            .stream()
            .filter(var1x -> var1x.name().equalsIgnoreCase(var2) || var1x.id().toString().equalsIgnoreCase(var2))
            .findFirst()
            .orElse(null);
         if (var6 == null) {
            var1.sendFailure(Component.literal("Державу не знайдено: " + var2));
            return 0;
         } else {
            if (var4) {
               var5.data.overrides.remove(var6.id());
            } else if (var3 != null) {
               var5.data.overrides.put(var6.id(), var3);
            }

            if (var4 || var3 != null) {
               var5.data.setDirty();
               var5.syncFactions();
            }

            String var7 = var6.name()
               + ": "
               + var5.count(var6.id())
               + " / "
               + var5.limit(var6.id())
               + " units; towns="
               + var6.towns()
               + "; override="
               + var5.data.overrides.get(var6.id());
            var1.sendSuccess(() -> Component.literal(var7), false);
            return 1;
         }
      } else {
         var1.sendFailure(Component.literal("Towny недоступний"));
         return 0;
      }
   }
}
