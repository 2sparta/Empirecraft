package ua.townyrecruits.client;

import com.talhanation.recruits.client.gui.CommandScreen;
import com.talhanation.recruits.client.gui.commandscreen.ICommandCategory;
import com.talhanation.recruits.world.RecruitsGroup;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.gui.widget.ExtendedButton;
import ua.townyrecruits.tactics.TacticalOrder;

public final class TacticalCategory implements ICommandCategory {
   private static TacticalOrder.Formation shape = TacticalOrder.Formation.KEEP;
   private static boolean tight;
   private static int page;
   private static TacticalOrder.Speed speed = TacticalOrder.Speed.NORMAL;
   private static double leash = 2.0;
   private static double distance = 16.0;

   public static TacticalOrder.Speed speed() {
      return speed;
   }

   public static double leash() {
      return leash;
   }

   public static double distance() {
      return distance;
   }

   public Component getToolTipName() {
      return Component.translatable("tactics.townyrecruits.menu");
   }

   public ItemStack getIcon() {
      return new ItemStack(Items.ROTTEN_FLESH);
   }

   public void createButtons(CommandScreen var1, int var2, int var3, List<RecruitsGroup> var4, Player var5) {
      ClientTactics.inspect(var4);
      TacticalOrder.Mode[][] var6 = new TacticalOrder.Mode[][]{
         {
               TacticalOrder.Mode.MARCH,
               TacticalOrder.Mode.MOVE,
               TacticalOrder.Mode.HOLD,
               TacticalOrder.Mode.RETURN,
               TacticalOrder.Mode.ADVANCE,
               TacticalOrder.Mode.RETREAT,
               TacticalOrder.Mode.FACE,
               TacticalOrder.Mode.ROUTE
         },
         {
               TacticalOrder.Mode.HOLD_FRONT,
               TacticalOrder.Mode.RELEASE_FRONT,
               TacticalOrder.Mode.KEEP_DISTANCE,
               TacticalOrder.Mode.CLOSE_DISTANCE,
               TacticalOrder.Mode.FIRE_HOLD,
               TacticalOrder.Mode.FREE_FIRE,
               TacticalOrder.Mode.VOLLEY,
               TacticalOrder.Mode.RANK_FIRE
         },
         {TacticalOrder.Mode.MOVE, TacticalOrder.Mode.HIT_AND_RUN, TacticalOrder.Mode.CAROUSEL, TacticalOrder.Mode.END_MANOEUVRE},
         {TacticalOrder.Mode.BOMB_AREA, TacticalOrder.Mode.BOMB_LINE}
      };
      String[] var7 = new String[]{"movement", "battle", "cavalry", "bombs"};
      List<List<AbstractWidget>> var8 = new ArrayList<>();

      for (int var9 = 0; var9 < var6.length; var9++) {
         var8.add(new ArrayList());
      }

      for (int var14 = 0; var14 < var6.length; var14++) {
         int var140 = var14;
         var1.addRenderableWidget(new ExtendedButton(var2 - 138 + var14 * 70, var3 - 75, 68, 20, label("page", var7[var14]), var2x -> {
            page = var140;

            for (int var3x = 0; var3x < var8.size(); var3x++) {
               for (AbstractWidget var5x : var8.get(var3x)) {
                  var5x.visible = var3x == page && (!ClientTactics.bombButtons.contains(var5x) || ClientTactics.hasBombs);
               }
            }
         }));
      }

      ClientTactics.bombButtons.clear();

      for (int var15 = 0; var15 < var6.length; var15++) {
         for (int var10 = 0; var10 < var6[var15].length; var10++) {
            TacticalOrder.Mode var11 = var6[var15][var10];
            boolean var12 = var15 == 2 && var11 == TacticalOrder.Mode.MOVE;
            ExtendedButton var13 = new ExtendedButton(
               var2 - 135 + var10 % 2 * 140,
               var3 - 49 + var10 / 2 * 24,
               130,
               20,
               var12 ? label("formation", "CAVALRY_WEDGE") : label("mode", var11.name()),
               var3x -> ClientTactics.begin(var1, var11, var12 ? TacticalOrder.Formation.CAVALRY_WEDGE : shape, tight)
            );
            var13.setTooltip(Tooltip.create(Component.translatable("tactics.townyrecruits.tip." + var11.name().toLowerCase(Locale.ROOT))));
            var13.active = var4.stream().anyMatch(var0 -> !var0.isDisabled());
            if (var11.bomb()) {
               ClientTactics.bombButtons.add(var13);
            }

            var13.visible = var15 == page && (!var11.bomb() || ClientTactics.hasBombs);
            ((List)var8.get(var15)).add(var13);
            var1.addRenderableWidget(var13);
         }
      }

      ExtendedButton var16 = new ExtendedButton(var2 - 105, var3 + 50, 210, 20, label("formation", shape.name()), var0 -> {
      });
      var1.addRenderableWidget(var16);
      var1.addRenderableWidget(new ExtendedButton(var2 - 135, var3 + 50, 25, 20, Component.literal("<"), var1x -> {
         shape = TacticalOrder.Formation.values()[Math.floorMod(shape.ordinal() - 1, TacticalOrder.Formation.values().length)];
         var16.setMessage(label("formation", shape.name()));
      }));
      var1.addRenderableWidget(new ExtendedButton(var2 + 110, var3 + 50, 25, 20, Component.literal(">"), var1x -> {
         shape = TacticalOrder.Formation.values()[(shape.ordinal() + 1) % TacticalOrder.Formation.values().length];
         var16.setMessage(label("formation", shape.name()));
      }));
      var16.active = false;
      var1.addRenderableWidget(
         new ExtendedButton(var2 - 40, var3 + 74, 80, 20, Component.translatable("tactics.townyrecruits.tight", new Object[]{tight ? "✓" : "—"}), var0 -> {
            tight = !tight;
            var0.setMessage(Component.translatable("tactics.townyrecruits.tight", new Object[]{tight ? "✓" : "—"}));
         })
      );
      var1.addRenderableWidget(new ExtendedButton(var2 - 135, var3 + 74, 90, 20, label("speed", speed.name()), var1x -> {
         speed = TacticalOrder.Speed.values()[(speed.ordinal() + 1) % TacticalOrder.Speed.values().length];
         var1x.setMessage(label("speed", speed.name()));
         ClientTactics.issue(var1, TacticalOrder.Mode.SPEED);
      }));
      var1.addRenderableWidget(
         new ExtendedButton(var2 + 45, var3 + 74, 90, 20, label("mode", "CANCEL"), var1x -> ClientTactics.issue(var1, TacticalOrder.Mode.CANCEL))
      );
      var1.addRenderableWidget(
         new ExtendedButton(var2 - 135, var3 + 98, 130, 20, Component.translatable("tactics.townyrecruits.leash", new Object[]{(int)leash}), var0 -> {
            leash = next(leash, new double[]{1.0, 2.0, 4.0, 6.0, 8.0, 12.0, 16.0});
            var0.setMessage(Component.translatable("tactics.townyrecruits.leash", new Object[]{(int)leash}));
         })
      );
      var1.addRenderableWidget(
         new ExtendedButton(var2 + 5, var3 + 98, 130, 20, Component.translatable("tactics.townyrecruits.distance", new Object[]{(int)distance}), var0 -> {
            distance = next(distance, new double[]{8.0, 12.0, 16.0, 20.0, 24.0, 32.0});
            var0.setMessage(Component.translatable("tactics.townyrecruits.distance", new Object[]{(int)distance}));
         })
      );
   }

   public static boolean bombPage() {
      return page == 3;
   }

   private static double next(double var0, double[] var2) {
      for (double var6 : var2) {
         if (var6 > var0) {
            return var6;
         }
      }

      return var2[0];
   }

   public static Component label(String var0, String var1) {
      return Component.translatable("tactics.townyrecruits." + var0 + "." + var1.toLowerCase(Locale.ROOT));
   }
}
