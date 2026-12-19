package ua.townyrecruits.client;

import com.talhanation.recruits.client.ClientManager;
import com.talhanation.recruits.client.gui.CommandScreen;
import com.talhanation.recruits.world.RecruitsGroup;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered;
import net.neoforged.neoforge.client.event.InputEvent.Key;
import net.neoforged.neoforge.client.event.InputEvent.MouseScrollingEvent;
import net.neoforged.neoforge.client.event.InputEvent.MouseButton.Pre;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import ua.townyrecruits.tactics.TacticalMath;
import ua.townyrecruits.tactics.TacticalNetwork;
import ua.townyrecruits.tactics.TacticalOrder;
import ua.townyrecruits.tactics.TacticalPlanner;

@EventBusSubscriber(
   modid = "townyrecruits",
   value = {Dist.CLIENT}
)
public final class ClientTactics {
   public static final List<AbstractWidget> bombButtons = new ArrayList<>();
   public static boolean hasBombs;
   private static boolean active;
   private static boolean validHit;
   private static TacticalOrder.Mode mode;
   private static TacticalOrder.Formation shape;
   private static List<UUID> groups = List.of();
   private static List<UUID> inspectedGroups = List.of();
   private static float yaw;
   private static boolean tight;
   private static double width = 1.0;
   private static final List<TacticalOrder.Waypoint> waypoints = new ArrayList<>();
   private static final List<TacticalPlanner.Preview> confirmed = new ArrayList<>();
   private static TacticalOrder confirmedOrder;
   private static int sequence;
   private static int requested;
   private static int ticks;
   private static int lastRequest = -20;
   private static int inspectedAt = -20;
   private static TacticalOrder displayedOrder;
   private static TacticalOrder pendingOrder;
   private static TacticalPlanner.Preview preview;
   private static Vec3 anchor;
   private static ResourceKey<Level> dimension;

   private ClientTactics() {
   }

   public static boolean active() {
      return active;
   }

   private static List<UUID> selectedGroups() {
      return ClientManager.groups
         .stream()
         .filter(var0 -> !var0.isDisabled() && !var0.removed && var0.getCount() > 0)
         .<UUID>map(RecruitsGroup::getUUID)
         .limit(16L)
         .toList();
   }

   public static void issue(CommandScreen var0, TacticalOrder.Mode var1) {
      List var2 = selectedGroups();
      if (!var2.isEmpty()) {
         TacticalOrder var3 = new TacticalOrder(
            var1,
            TacticalOrder.Formation.KEEP,
            var2,
            var0.player.position(),
            0.0F,
            false,
            width,
            TacticalCategory.speed(),
            TacticalCategory.leash(),
            TacticalCategory.distance(),
            List.of()
         );
         TacticalNetwork.send(new TacticalNetwork.Request(++sequence, 1, var3));
      }
   }

   public static void begin(CommandScreen var0, TacticalOrder.Mode var1, TacticalOrder.Formation var2, boolean var3) {
      if (var1.action()) {
         issue(var0, var1);
      } else {
         groups = selectedGroups();
         if (!groups.isEmpty()) {
            Minecraft var4 = Minecraft.getInstance();
            mode = var1;
            shape = var2;
            tight = var3;
            waypoints.clear();
            confirmed.clear();
            confirmedOrder = null;
            yaw = TacticalMath.wrap(var0.player.getYRot());
            active = true;
            invalidate();
            dimension = var0.player.getCommandSenderWorld().dimension();
            lastRequest = ticks - 10;
            var0.player.closeContainer();
         }
      }
   }

   public static void inspect(List<RecruitsGroup> var0) {
      Minecraft var1 = Minecraft.getInstance();
      if (var1.player != null) {
         List var2 = var0.stream().filter(var0x -> !var0x.isDisabled()).map(RecruitsGroup::getUUID).limit(16L).toList();
         if (!var2.equals(inspectedGroups)) {
            inspectedGroups = var2;
            hasBombs = false;
         }

         if (!var2.isEmpty() && ticks - inspectedAt >= 10) {
            inspectedAt = ticks;
            TacticalOrder var3 = new TacticalOrder(TacticalOrder.Mode.MOVE, TacticalOrder.Formation.KEEP, var2, var1.player.position(), 0.0F, false);
            TacticalNetwork.send(new TacticalNetwork.Request(0, 2, var3));
         }
      }
   }

   public static void receive(TacticalPlanner.Preview var0) {
      if (var0.sequence() == 0) {
         hasBombs = var0.hasBombs();
      } else if (active
         && var0.sequence() == requested
         && pendingOrder != null
         && anchor != null
         && validHit
         && !(Math.abs(TacticalMath.wrap(var0.yaw() - yaw)) > 1.0F)
         && !(var0.anchor().distanceTo(anchor) > 0.6)
         && var0.formation() == shape
         && !(Math.abs(var0.width() - width) > 0.001)
         && (mode != TacticalOrder.Mode.ROUTE || var0.points() == waypoints.size() + 1)) {
         preview = var0;
         displayedOrder = pendingOrder;
         PreviewRenderer.rebuild(var0, confirmed);
      }
   }

   private static void invalidate() {
      preview = null;
      displayedOrder = null;
      pendingOrder = null;
      PreviewRenderer.clear();
      lastRequest = ticks - 10;
      if (active && mode == TacticalOrder.Mode.ROUTE && !confirmed.isEmpty()) {
         PreviewRenderer.rebuild(confirmed.get(confirmed.size() - 1), confirmed.subList(0, confirmed.size() - 1));
      }
   }

   public static void cancel() {
      active = false;
      preview = null;
      displayedOrder = null;
      pendingOrder = null;
      anchor = null;
      validHit = false;
      PreviewRenderer.clear();
      waypoints.clear();
      confirmed.clear();
      confirmedOrder = null;
   }

   @SubscribeEvent
   public static void tick(ClientTickEvent.Post var0) {
         Minecraft var1 = Minecraft.getInstance();
         ticks++;
         if (var1.player != null && var1.level != null) {
            if (var1.screen instanceof CommandScreen) {
               inspect(ClientManager.groups);

               for (AbstractWidget var3 : bombButtons) {
                  var3.visible = hasBombs && TacticalCategory.bombPage();
               }
            }

            if (active) {
               if (dimension.equals(var1.level.dimension()) && var1.screen == null && var1.player.isAlive()) {
                  Vec3 var6 = var1.player.getEyePosition(1.0F);
                  Vec3 var7 = var6.add(var1.player.getViewVector(1.0F).scale(96.0));
                  BlockHitResult var4 = var1.level.clip(new ClipContext(var6, var7, Block.COLLIDER, Fluid.NONE, var1.player));
                  validHit = var4.getType() == Type.BLOCK;
                  anchor = validHit ? var4.getLocation() : var7;
                  if (preview != null && (preview.anchor().distanceTo(anchor) > 0.6 || Math.abs(TacticalMath.wrap(preview.yaw() - yaw)) > 1.0F)) {
                     invalidate();
                  }

                  if (validHit && ticks - lastRequest >= 10 && (mode != TacticalOrder.Mode.ROUTE || waypoints.size() < 8)) {
                     lastRequest = ticks;
                     requested = ++sequence;
                     ArrayList var5 = new ArrayList<>(waypoints);
                     if (mode == TacticalOrder.Mode.ROUTE) {
                        var5.add(new TacticalOrder.Waypoint(anchor, yaw, shape, width));
                     }

                     pendingOrder = new TacticalOrder(
                        mode,
                        shape,
                        groups,
                        anchor,
                        yaw,
                        tight,
                        width,
                        TacticalCategory.speed(),
                        TacticalCategory.leash(),
                        TacticalCategory.distance(),
                        List.copyOf(var5)
                     );
                     TacticalNetwork.send(new TacticalNetwork.Request(requested, 0, pendingOrder));
                  }
               } else {
                  cancel();
               }
            }
         } else {
            cancel();
            hasBombs = false;
            inspectedGroups = List.of();
            bombButtons.clear();
         }
   }

   @SubscribeEvent(
      priority = EventPriority.HIGHEST
   )
   public static void mouse(Pre var0) {
      if (active && Minecraft.getInstance().screen == null) {
         if (var0.getButton() == 0 || var0.getButton() == 1) {
            var0.setCanceled(true);
            if (var0.getAction() == 1) {
               if (var0.getButton() == 1) {
                  cancel();
               } else {
                  if (validHit && preview != null && displayedOrder != null) {
                     if (mode == TacticalOrder.Mode.ROUTE) {
                        if (waypoints.size() >= 8) {
                           return;
                        }

                        confirmedOrder = displayedOrder;
                        waypoints.add(new TacticalOrder.Waypoint(displayedOrder.anchor(), yaw, shape, width));
                        confirmed.add(preview);
                        invalidate();
                     } else {
                        TacticalNetwork.send(new TacticalNetwork.Request(++sequence, 1, displayedOrder));
                        cancel();
                     }
                  }
               }
            }
         }
      }
   }

   @SubscribeEvent(
      priority = EventPriority.HIGHEST
   )
   public static void scroll(MouseScrollingEvent var0) {
      if (active && Minecraft.getInstance().screen == null) {
         var0.setCanceled(true);
         width = Math.max(0.6, Math.min(3.0, (double)Math.round((width + Math.signum(var0.getScrollDeltaY()) * 0.1) * 10.0) / 10.0));
         invalidate();
      }
   }

   @SubscribeEvent
   public static void key(Key var0) {
      if (active && var0.getAction() != 0) {
         if (var0.getKey() != 263 && var0.getKey() != 262) {
            if (mode != TacticalOrder.Mode.ROUTE || var0.getKey() != 265 && var0.getKey() != 264) {
               if (mode == TacticalOrder.Mode.ROUTE && var0.getKey() == 259 && !waypoints.isEmpty()) {
                  waypoints.remove(waypoints.size() - 1);
                  confirmed.remove(confirmed.size() - 1);
                  confirmedOrder = confirmed.isEmpty() ? null : orderForConfirmed();
                  invalidate();
               } else if (mode == TacticalOrder.Mode.ROUTE && (var0.getKey() == 257 || var0.getKey() == 335) && confirmedOrder != null) {
                  TacticalNetwork.send(new TacticalNetwork.Request(++sequence, 1, confirmedOrder));
                  cancel();
               } else if (var0.getKey() == 256) {
                  cancel();
               }
            } else {
               shape = TacticalOrder.Formation.values()[Math.floorMod(
                  shape.ordinal() + (var0.getKey() == 265 ? 1 : -1), TacticalOrder.Formation.values().length
               )];
               invalidate();
            }
         } else {
            yaw = TacticalMath.wrap(yaw + (float)(var0.getKey() == 263 ? -15 : 15));
            invalidate();
         }
      }
   }

   private static TacticalOrder orderForConfirmed() {
      TacticalOrder.Waypoint var0 = waypoints.get(waypoints.size() - 1);
      return new TacticalOrder(
         mode,
         var0.formation(),
         groups,
         var0.anchor(),
         var0.yaw(),
         tight,
         var0.width(),
         TacticalCategory.speed(),
         TacticalCategory.leash(),
         TacticalCategory.distance(),
         List.copyOf(waypoints)
      );
   }

   @SubscribeEvent(
      priority = EventPriority.HIGHEST
   )
   public static void interaction(InteractionKeyMappingTriggered var0) {
      if (active) {
         var0.setCanceled(true);
         var0.setSwingHand(false);
      }
   }

   @SubscribeEvent
   public static void hud(net.neoforged.neoforge.client.event.RenderGuiEvent.Post var0) {
      if (active) {
         Minecraft var1 = Minecraft.getInstance();
         MutableComponent var2 = Component.translatable(
            mode == TacticalOrder.Mode.ROUTE ? "tactics.townyrecruits.route_controls" : "tactics.townyrecruits.controls"
         );
         TacticalPlanner.Preview var3 = preview == null && mode == TacticalOrder.Mode.ROUTE && waypoints.size() == 8
            ? confirmed.get(confirmed.size() - 1)
            : preview;
         long var4 = var3 == null ? 0L : var3.validCount();
         String var6 = var3 == null ? "tactics.townyrecruits.waiting" : "tactics.townyrecruits.count";
         GuiGraphics var7 = var0.getGuiGraphics();
         int var8 = var1.getWindow().getGuiScaledHeight() - 90;
         var7.drawString(var1.font, var2, 12, var8, 16777215);
         var7.drawString(
            var1.font,
            Component.translatable(mode == TacticalOrder.Mode.ROUTE ? "tactics.townyrecruits.route_help" : "tactics.townyrecruits.cancel_controls"),
            12,
            var8 + 12,
            14540253
         );
         var7.drawString(
            var1.font,
            Component.translatable(
               mode == TacticalOrder.Mode.ROUTE ? "tactics.townyrecruits.route_settings" : "tactics.townyrecruits.settings",
               new Object[]{
                  TacticalCategory.label("formation", shape.name()),
                  String.format(Locale.ROOT, "%.1f", width),
                  TacticalCategory.label("speed", TacticalCategory.speed().name()),
                  waypoints.size()
               }
            ),
            12,
            var8 + 24,
            16777215
         );
         var7.drawString(
            var1.font,
            Component.translatable(var6, new Object[]{var4, var3 == null ? 0 : var3.markers().size()}),
            12,
            var8 + 36,
            var4 > 0L ? 5635959 : 16737894
         );
         if (var3 != null) {
            var3.markers()
               .stream()
               .filter(var0x -> !var0x.valid())
               .findFirst()
               .ifPresent(var3x -> var7.drawString(var1.font, TacticalCategory.label("failure", var3x.failure().name()), 12, var8 + 48, 16751001));
         }
      }
   }
}
