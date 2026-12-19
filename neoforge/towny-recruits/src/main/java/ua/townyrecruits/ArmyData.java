package ua.townyrecruits;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import java.util.zip.InflaterInputStream;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

public final class ArmyData extends SavedData {
   public final Map<UUID, ArmyData.Unit> units = new HashMap<>();
   public final Map<UUID, Integer> overrides = new HashMap<>();
   public final Map<UUID, Integer> counts = new HashMap<>();
   public boolean indexed;

   public static ArmyData get(ServerLevel var0) {
      return (ArmyData)var0.getDataStorage().computeIfAbsent(
         new net.minecraft.world.level.saveddata.SavedData.Factory<ArmyData>(ArmyData::new, (var1, var2) -> load(var1), null), "townyrecruits"
      );
   }

   public static ArmyData load(CompoundTag var0) {
      ArmyData var1 = new ArmyData();
      var1.indexed = var0.getBoolean("indexed");
      ListTag var2 = var0.getList("units", 10);

      for (int var3 = 0; var3 < var2.size(); var3++) {
         CompoundTag var4 = var2.getCompound(var3);
         var1.units
            .put(
               var4.getUUID("id"), new ArmyData.Unit(var4.getUUID("owner"), var4.hasUUID("nation") ? var4.getUUID("nation") : null, var4.getBoolean("retired"))
            );
      }

      CompoundTag var6 = var0.getCompound("limits");

      for (String var5 : var6.getAllKeys()) {
         var1.overrides.put(UUID.fromString(var5), var6.getInt(var5));
      }

      var1.recount();
      return var1;
   }

   public CompoundTag save(CompoundTag var1, net.minecraft.core.HolderLookup.Provider var9) {
      var1.putBoolean("indexed", this.indexed);
      ListTag var2 = new ListTag();
      this.units.forEach((var1x, var2x) -> {
         CompoundTag var3x = new CompoundTag();
         var3x.putUUID("id", var1x);
         var3x.putUUID("owner", var2x.owner);
         if (var2x.nation != null) {
            var3x.putUUID("nation", var2x.nation);
         }

         var3x.putBoolean("retired", var2x.retired);
         var2.add(var3x);
      });
      var1.put("units", var2);
      CompoundTag var3 = new CompoundTag();
      this.overrides.forEach((var1x, var2x) -> var3.putInt(var1x.toString(), var2x));
      var1.put("limits", var3);
      return var1;
   }

   void put(UUID var1, ArmyData.Unit var2) {
      if (!var2.equals(this.units.put(var1, var2))) {
         this.recount();
         this.setDirty();
      }
   }

   void remove(UUID var1) {
      if (this.units.remove(var1) != null) {
         this.recount();
         this.setDirty();
      }
   }

   void recount() {
      this.counts.clear();

      for (ArmyData.Unit var2 : this.units.values()) {
         if (!var2.retired && var2.nation != null) {
            this.counts.merge(var2.nation, 1, Integer::sum);
         }
      }
   }

   void reconcile(Policy.Snapshot var1) {
      this.reconcile(var1, Map.of());
   }

   void reconcile(Policy.Snapshot var1, Map<UUID, UUID> var2) {
      boolean var3 = false;

      for (Entry var5 : this.units.entrySet()) {
         ArmyData.Unit var6 = (ArmyData.Unit)var5.getValue();
         if (!var6.retired) {
            UUID var7 = var2.getOrDefault(var5.getKey(), var1.residents().get(var6.owner));
            ArmyData.Unit var8 = var6.nation == null
               ? new ArmyData.Unit(var6.owner, var7, var7 == null)
               : (var1.nations().containsKey(var6.nation) && var6.nation.equals(var7) ? var6 : new ArmyData.Unit(var6.owner, var6.nation, true));
            if (!var8.equals(var6)) {
               var5.setValue(var8);
               var3 = true;
            }
         }
      }

      if (var3) {
         this.recount();
         this.setDirty();
      }
   }

   void indexExisting(Path var1) throws IOException {
      this.indexWorlds(Set.of(var1));
   }

   void indexWorlds(Set<Path> var1) throws IOException {
      if (!this.indexed) {
         HashMap<UUID, ArmyData.Unit> var2 = new HashMap<>();

         for (Path var4 : var1) {
            try (Stream<Path> var5 = Files.walk(var4)) {
               for (Path var7 : var5.filter(
                     var0 -> var0.getFileName().toString().matches("r\\.-?\\d+\\.-?\\d+\\.mca") && var0.getParent().getFileName().toString().equals("entities")
                  )
                  .toList()) {
                  try (RandomAccessFile var8 = new RandomAccessFile(var7.toFile(), "r")) {
                     if (var8.length() != 0L) {
                        if (var8.length() < 8192L) {
                           throw new IOException("Truncated entity region: " + var7);
                        }

                        int[] var9 = new int[1024];

                        for (int var10 = 0; var10 < 1024; var10++) {
                           var9[var10] = var8.readInt();
                        }

                        String[] var34 = var7.getFileName().toString().split("\\.");
                        int var11 = Integer.parseInt(var34[1]);
                        int var12 = Integer.parseInt(var34[2]);

                        for (int var13 = 0; var13 < 1024; var13++) {
                           int var14 = var9[var13] >>> 8;
                           if (var14 != 0) {
                              var8.seek((long)var14 * 4096L);
                              int var15 = var8.readInt();
                              int var16 = var8.readUnsignedByte();
                              InputStream var17;
                              if ((var16 & 128) != 0) {
                                 Path var18 = var7.getParent().resolve("c." + (var11 * 32 + var13 % 32) + "." + (var12 * 32 + var13 / 32) + ".mcc");
                                 var17 = Files.newInputStream(var18);
                                 var16 &= 127;
                              } else {
                                 if (var15 < 1 || var15 > 16777216 || (long)var14 * 4096L + 4L + (long)var15 > var8.length()) {
                                    throw new IOException("Invalid entity region record: " + var7);
                                 }

                                 byte[] var35 = new byte[var15 - 1];
                                 var8.readFully(var35);
                                 var17 = new ByteArrayInputStream(var35);
                              }

                              InputStream var36 = var17;

                              try {
                                 try (
                                    InputStream var19 = switch (var16) {
                                       case 1 -> new GZIPInputStream((InputStream)var36);
                                       case 2 -> new InflaterInputStream((InputStream)var36);
                                       case 3 -> (InputStream)var36;
                                       default -> throw new IOException("Unknown region compression " + var16);
                                    };
                                    DataInputStream var20 = new DataInputStream((InputStream)var19);
                                 ) {
                                    CompoundTag var21 = NbtIo.read(var20, NbtAccounter.create(67108864L));
                                    ListTag var22 = var21.getList("Entities", 10);

                                    for (int var23 = 0; var23 < var22.size(); var23++) {
                                       this.indexEntity(var22.getCompound(var23), var2);
                                    }
                                 }
                              } catch (Throwable var31) {
                                 if (var17 != null) {
                                    try {
                                       var36.close();
                                    } catch (Throwable var26) {
                                       var31.addSuppressed(var26);
                                    }
                                 }

                                 throw var31;
                              }

                              if (var17 != null) {
                                 var17.close();
                              }
                           }
                        }
                     }
                  }
               }
            }
         }

         var2.forEach(this.units::putIfAbsent);
         this.indexed = true;
         this.recount();
         this.setDirty();
      }
   }

   private void indexEntity(CompoundTag var1, Map<UUID, ArmyData.Unit> var2) {
      if (var1.getString("id").startsWith("recruits:")
         && var1.getBoolean("isOwned")
         && var1.hasUUID("OwnerUUID")
         && var1.hasUUID("UUID")
         && (!var1.contains("Health") || var1.getFloat("Health") > 0.0F)) {
         var2.putIfAbsent(var1.getUUID("UUID"), new ArmyData.Unit(var1.getUUID("OwnerUUID"), null, false));
      }

      ListTag var3 = var1.getList("Passengers", 10);

      for (int var4 = 0; var4 < var3.size(); var4++) {
         this.indexEntity(var3.getCompound(var4), var2);
      }
   }

   public static record Unit(UUID owner, UUID nation, boolean retired) {
   }
}
