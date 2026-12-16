package ua.townyrecruits.map;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import ua.townyrecruits.RegimentalBanners;

public final class ArmyMapData {
   public static final int MAX_UNITS = 2048;
   public static final int MAX_STYLES = 128;

   private ArmyMapData() {
   }

   public static String text(String var0) {
      if (var0 == null) {
         return "";
      } else {
         String var1 = var0.replaceAll("§.", "").replaceAll("[\\p{Cntrl}\\p{Cf}]", "");
         return var1.length() <= 64 ? var1 : var1.substring(0, Character.isHighSurrogate(var1.charAt(63)) ? 63 : 64);
      }
   }

   public static boolean visible(ArmyMapData.Relation var0, boolean var1, boolean var2, boolean var3) {
      return var1 && (var0 == ArmyMapData.Relation.ALLY || var2 && !var3);
   }

   public static final class Codec {
      private Codec() {
      }

      public static void write(ArmyMapData.Snapshot var0, FriendlyByteBuf var1) {
         var1.writeUtf(var0.dimension().toString(), 128);
         var1.writeLong(var0.sequence());
         var1.writeShort(var0.styles().size());

         for (ArmyMapData.Style var3 : var0.styles()) {
            var1.writeUUID(var3.regiment());
            var1.writeUtf(var3.name(), 64);
            var1.writeByte(var3.banner().base());
            var1.writeByte(var3.banner().layers().size());

            for (RegimentalBanners.Layer var5 : var3.banner().layers()) {
               var1.writeUtf(var5.pattern(), 48);
               var1.writeByte(var5.color());
            }
         }

         var1.writeShort(var0.units().size());

         for (ArmyMapData.Unit var7 : var0.units()) {
            var1.writeUUID(var7.id());
            var1.writeDouble(var7.position().x);
            var1.writeDouble(var7.position().y);
            var1.writeDouble(var7.position().z);
            var1.writeFloat(var7.yaw());
            var1.writeByte(var7.relation().ordinal());
            var1.writeByte(var7.kind().ordinal());
            var1.writeBoolean(var7.regiment() != null);
            if (var7.regiment() != null) {
               var1.writeUUID(var7.regiment());
            }

            var1.writeUtf(var7.nation(), 64);
            var1.writeUtf(var7.group(), 64);
            var1.writeUtf(var7.commander(), 64);
            var1.writeBoolean(var7.bearer());
            var1.writeBoolean(var7.routing());
         }
      }

      public static ArmyMapData.Snapshot read(FriendlyByteBuf var0) {
         ResourceLocation var1 = ResourceLocation.parse(var0.readUtf(128));
         long var2 = var0.readLong();
         int var4 = bound(var0.readUnsignedShort(), 128);
         ArrayList var5 = new ArrayList();
         HashSet var6 = new HashSet();

         for (int var7 = 0; var7 < var4; var7++) {
            UUID var8 = var0.readUUID();
            if (!var6.add(var8)) {
               throw new IllegalArgumentException("Duplicate regiment style");
            }

            String var9 = var0.readUtf(64);
            int var10 = bound(var0.readUnsignedByte(), 15);
            int var11 = bound(var0.readUnsignedByte(), 16);
            ArrayList var12 = new ArrayList();

            for (int var13 = 0; var13 < var11; var13++) {
               RegimentalBanners.Layer var14 = new RegimentalBanners.Layer(var0.readUtf(48), bound(var0.readUnsignedByte(), 15));
               if (!var14.sane()) {
                  throw new IllegalArgumentException("Invalid banner layer");
               }

               var12.add(var14);
            }

            var5.add(new ArmyMapData.Style(var8, var9, new RegimentalBanners.Design(var10, List.copyOf(var12))));
         }

         var4 = bound(var0.readUnsignedShort(), 2048);
         ArrayList var22 = new ArrayList();
         HashSet var23 = new HashSet();

         for (int var24 = 0; var24 < var4; var24++) {
            UUID var25 = var0.readUUID();
            if (!var23.add(var25)) {
               throw new IllegalArgumentException("Duplicate soldier");
            }

            double var26 = var0.readDouble();
            double var27 = var0.readDouble();
            double var15 = var0.readDouble();
            float var17 = var0.readFloat();
            if (!Double.isFinite(var26 + var27 + var15)
               || Math.abs(var26) > 3.0E7
               || Math.abs(var15) > 3.0E7
               || Math.abs(var27) > 4096.0
               || !Float.isFinite(var17)) {
               throw new IllegalArgumentException("Invalid map location");
            }

            ArmyMapData.Relation var18 = ArmyMapData.Relation.values()[bound(var0.readUnsignedByte(), ArmyMapData.Relation.values().length - 1)];
            ArmyMapData.Kind var19 = ArmyMapData.Kind.values()[bound(var0.readUnsignedByte(), ArmyMapData.Kind.values().length - 1)];
            UUID var20 = var0.readBoolean() ? var0.readUUID() : null;
            if (var20 != null && !var6.contains(var20)) {
               throw new IllegalArgumentException("Missing regiment style");
            }

            var22.add(
               new ArmyMapData.Unit(
                  var25,
                  new Vec3(var26, var27, var15),
                  var17,
                  var18,
                  var19,
                  var20,
                  var0.readUtf(64),
                  var0.readUtf(64),
                  var0.readUtf(64),
                  var0.readBoolean(),
                  var0.readBoolean()
               )
            );
         }

         return new ArmyMapData.Snapshot(var1, var2, List.copyOf(var5), List.copyOf(var22));
      }

      private static int bound(int var0, int var1) {
         if (var0 >= 0 && var0 <= var1) {
            return var0;
         } else {
            throw new IllegalArgumentException("Oversized army map packet");
         }
      }
   }

   public static enum Kind {
      INFANTRY,
      PIKE,
      RANGED,
      CAVALRY,
      MOUNTED_RANGED;
   }

   public static enum Relation {
      ALLY(4445807),
      NEUTRAL(15912523),
      ENEMY(15684432);

      public final int color;

      private Relation(int var3) {
         this.color = var3;
      }
   }

   public static record Snapshot(ResourceLocation dimension, long sequence, List<ArmyMapData.Style> styles, List<ArmyMapData.Unit> units) {
   }

   public static record Style(UUID regiment, String name, RegimentalBanners.Design banner) {
   }

   public static record Unit(
      UUID id,
      Vec3 position,
      float yaw,
      ArmyMapData.Relation relation,
      ArmyMapData.Kind kind,
      UUID regiment,
      String nation,
      String group,
      String commander,
      boolean bearer,
      boolean routing
   ) {
   }

   public static final class View {
      private ArmyMapData.Snapshot snapshot;
      private long received;
      private long sequence = -1L;

      public boolean accept(ArmyMapData.Snapshot var1, ResourceLocation var2, long var3) {
         if (var1.dimension().equals(var2) && var1.sequence() > this.sequence) {
            this.snapshot = var1;
            this.sequence = var1.sequence();
            this.received = var3;
            return true;
         } else {
            return false;
         }
      }

      public ArmyMapData.Snapshot current(ResourceLocation var1, long var2) {
         return this.snapshot != null && this.snapshot.dimension().equals(var1) && var2 - this.received <= 100L ? this.snapshot : null;
      }

      public void clear() {
         this.snapshot = null;
         this.sequence = -1L;
         this.received = 0L;
      }
   }
}
