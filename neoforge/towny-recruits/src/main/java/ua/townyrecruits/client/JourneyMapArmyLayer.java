package ua.townyrecruits.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.Map.Entry;
import java.util.function.Function;
import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.client.display.Displayable;
import journeymap.api.v2.client.display.MarkerOverlay;
import journeymap.api.v2.client.model.MapImage;
import journeymap.api.v2.client.model.TextProperties;
import journeymap.api.v2.client.display.Context.UI;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import ua.townyrecruits.TownyRecruits;
import ua.townyrecruits.map.ArmyMapData;

public final class JourneyMapArmyLayer implements ArmyMapClient.Layer {
   private final IClientAPI api;
   private final JourneyMapArmyLayer.Icons icons;
   private final Function<String, String> text;
   private final Map<String, MarkerOverlay> markers = new HashMap<>();

   public JourneyMapArmyLayer(IClientAPI var1, JourneyMapArmyLayer.Icons var2, Function<String, String> var3) {
      this.api = var1;
      this.icons = var2;
      this.text = var3;
   }

   private String word(String var1) {
      return this.text.apply("map.townyrecruits." + var1);
   }

   @Override
   public void update(ArmyMapData.Snapshot var1) {
      HashSet var2 = new HashSet();
      Map<UUID, List<ArmyMapData.Unit>> var3 = new HashMap<>();
      ResourceKey var4 = ResourceKey.create(Registries.DIMENSION, var1.dimension());

      try {
         for (ArmyMapData.Unit var6 : var1.units()) {
            String var7 = this.word("relation." + var6.relation().name().toLowerCase(Locale.ROOT))
               + " · "
               + this.word("kind." + var6.kind().name().toLowerCase(Locale.ROOT));
            if (!var6.nation().isEmpty()) {
               var7 = var7 + " · " + var6.nation();
            }

            if (!var6.group().isEmpty()) {
               var7 = var7 + " · " + var6.group();
            }

            if (!var6.commander().isEmpty()) {
               var7 = var7 + " · " + this.word("commander") + ": " + var6.commander();
            }

            if (var6.routing()) {
               var7 = var7 + " · " + this.word("routing");
            }

            this.marker("unit/" + var6.id(), BlockPos.containing(var6.position()), var4, this.icons.unit(var6), var7, "", 90, var2);
            if (var6.regiment() != null) {
               var3.computeIfAbsent(var6.regiment(), var0 -> new ArrayList<>()).add(var6);
            }
         }

         for (ArmyMapData.Style var13 : var1.styles()) {
            List var15 = (List)var3.get(var13.regiment());
            if (var15 != null && !var15.isEmpty()) {
               ArmyMapData.Unit var8 = flagAnchor(var15);
               String var9 = var13.name() + " · " + this.word("visible") + ": " + var15.size() + " · " + this.word(var8.bearer() ? "bearer" : "regiment");
               this.marker(
                  "regiment/" + var13.regiment(),
                  BlockPos.containing(var8.position()),
                  var4,
                  this.icons.flag(var13, var8.relation()),
                  var9,
                  var13.name(),
                  100,
                  var2
               );
            }
         }
      } catch (Exception var10) {
         TownyRecruits.LOG.debug("Army map overlay update failed", var10);
      }

      Iterator var12 = this.markers.entrySet().iterator();

      while (var12.hasNext()) {
         Entry var14 = (Entry)var12.next();
         if (!var2.contains(var14.getKey())) {
            this.api.remove((Displayable)var14.getValue());
            var12.remove();
         }
      }
   }

   public static ArmyMapData.Unit flagAnchor(List<ArmyMapData.Unit> var0) {
      Optional<ArmyMapData.Unit> var1 = var0.stream().filter(ArmyMapData.Unit::bearer).min(Comparator.comparing(ArmyMapData.Unit::id));
      if (var1.isPresent()) {
         return (ArmyMapData.Unit)var1.get();
      } else {
         TreeMap<String, List<ArmyMapData.Unit>> var2 = new TreeMap<>();

         for (ArmyMapData.Unit var4 : var0) {
            var2.computeIfAbsent((int)Math.floor(var4.position().x / 32.0) + ":" + (int)Math.floor(var4.position().z / 32.0), var0x -> new ArrayList<>())
               .add(var4);
         }

         return var2.values()
            .stream()
            .max(Comparator.comparingInt(List::size))
            .orElseThrow()
            .stream()
            .min(Comparator.comparing(ArmyMapData.Unit::id))
            .orElseThrow();
      }
   }

   private void marker(String var1, BlockPos var2, ResourceKey<Level> var3, MapImage var4, String var5, String var6, int var7, Set<String> var8) throws Exception {
      MarkerOverlay var9 = this.markers.computeIfAbsent(var1, var2x -> new MarkerOverlay("townyrecruits", var2, var4));
      var9.setPoint(var2).setIcon(var4);
      var9.setDimension(var3)
         .setTitle(var5)
         .setLabel(var6)
         .setDisplayOrder(var7)
         .setOverlayGroupName(this.word("layer"))
         .setActiveUIs(new UI[]{UI.Fullscreen, UI.Minimap})
         .setTextProperties(
            new TextProperties().setActiveUIs(new UI[]{UI.Fullscreen}).setColor(16777215).setScale(0.7F).setOffsetY(-15).setBackgroundOpacity(0.7F)
         );
      var9.flagForRerender();
      this.api.show(var9);
      var8.add(var1);
   }

   @Override
   public void clear() {
      this.api.removeAll("townyrecruits");
      this.markers.clear();
      this.icons.clear();
   }

   @Override
   public void reload() {
      this.clear();
   }

   public interface Icons {
      MapImage unit(ArmyMapData.Unit var1);

      MapImage flag(ArmyMapData.Style var1, ArmyMapData.Relation var2);

      void clear();
   }
}
