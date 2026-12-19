package ua.townyrecruits;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

public final class MilitaryData extends SavedData {
   public final Map<UUID, MilitaryData.Regiment> regiments = new LinkedHashMap<>();
   public final Map<UUID, MilitaryData.Company> companies = new HashMap<>();
   public final Map<UUID, UUID> members = new HashMap<>();
   public final Map<UUID, MilitaryData.Squad> squads = new HashMap<>();
   public final Map<UUID, RegimentalBanners.Design> banners = new HashMap<>();
   public final Map<UUID, UUID> bearers = new HashMap<>();
   public final Map<UUID, UUID> cities = new HashMap<>();
   public final Map<String, Long> exchangeVersions = new HashMap<>();
   public final Map<UUID, MilitaryData.Loan> loans = new HashMap<>();

   public static MilitaryData get(ServerLevel var0) {
      return (MilitaryData)var0.getDataStorage()
         .computeIfAbsent(
            new net.minecraft.world.level.saveddata.SavedData.Factory<MilitaryData>(MilitaryData::new, (var1, var2) -> load(var1), null),
            "townyrecruits_military"
         );
   }

   public MilitaryData.Squad squad(UUID var1) {
      return this.squads.computeIfAbsent(var1, var0 -> new MilitaryData.Squad());
   }

   public static MilitaryData load(CompoundTag var0) {
      MilitaryData var1 = new MilitaryData();
      ListTag var2 = var0.getList("regiments", 10);

      for (int var3 = 0; var3 < var2.size(); var3++) {
         CompoundTag var4 = var2.getCompound(var3);
         UUID var5 = var4.getUUID("id");
         var1.regiments.put(var5, new MilitaryData.Regiment(var5, var4.getUUID("nation"), var4.getString("name"), var4.getUUID("leader")));
      }

      var2 = var0.getList("companies", 10);

      for (int var15 = 0; var15 < var2.size(); var15++) {
         CompoundTag var23 = var2.getCompound(var15);
         var1.companies.put(var23.getUUID("group"), new MilitaryData.Company(var23.getUUID("regiment"), var23.getUUID("commander")));
      }

      var2 = var0.getList("members", 10);

      for (int var16 = 0; var16 < var2.size(); var16++) {
         CompoundTag var24 = var2.getCompound(var16);
         var1.members.put(var24.getUUID("id"), var24.getUUID("group"));
      }

      var2 = var0.getList("morale", 10);

      for (int var17 = 0; var17 < var2.size(); var17++) {
         CompoundTag var25 = var2.getCompound(var17);
         MilitaryData.Squad var32 = new MilitaryData.Squad();
         var32.morale = MoralePolicy.clamp(var25.getDouble("value"));
         var32.initial = Math.max(0, var25.getInt("initial"));
         var32.lost = Math.max(0, var25.getInt("lost"));
         var32.deaths = Math.max(0, var25.getInt("deaths"));
         var32.deserted = Math.max(0, var25.getInt("deserted"));
         var32.lastLoss = var25.getLong("lastLoss");
         var32.combat = var25.getLong("combat");
         var32.routing = var25.getBoolean("routing");
         var1.squads.put(var25.getUUID("group"), var32);
      }

      for (int var18 = 0; var18 < var2.size(); var18++) {
         CompoundTag var26 = var2.getCompound(var18);
         MilitaryData.Squad var33 = var1.squads.get(var26.getUUID("group"));
         var33.routSize = var26.getInt("routSize");
         var33.escaped = var26.getInt("escaped");
         var33.escapeX = var26.getDouble("escapeX");
         var33.escapeY = var26.getDouble("escapeY");
         var33.escapeZ = var26.getDouble("escapeZ");
         var33.escapeDimension = var26.getString("escapeDimension");
      }

      var2 = var0.getList("heraldry", 10);

      for (int var19 = 0; var19 < var2.size(); var19++) {
         CompoundTag var27 = var2.getCompound(var19);
         UUID var34 = var27.getUUID("regiment");
         RegimentalBanners.Design var6 = RegimentalBanners.Design.load(var27);
         if (var1.regiments.containsKey(var34) && var6 != null) {
            var1.banners.put(var34, var6);
         }
      }

      var2 = var0.getList("bearers", 10);

      for (int var20 = 0; var20 < var2.size(); var20++) {
         CompoundTag var28 = var2.getCompound(var20);
         UUID var35 = var28.getUUID("regiment");
         if (var1.regiments.containsKey(var35)) {
            var1.bearers.put(var35, var28.getUUID("soldier"));
         }
      }

      var2 = var0.getList("cities", 10);

      for (int var21 = 0; var21 < var2.size(); var21++) {
         CompoundTag var29 = var2.getCompound(var21);
         var1.cities.put(var29.getUUID("regiment"), var29.getUUID("town"));
      }

      CompoundTag var22 = var0.getCompound("exchangeVersions");

      for (String var36 : var22.getAllKeys()) {
         var1.exchangeVersions.put(var36, var22.getLong(var36));
      }

      var2 = var0.getList("loans", 10);

      for (int var31 = 0; var31 < var2.size(); var31++) {
         CompoundTag var37 = var2.getCompound(var31);
         MilitaryData.Regiment var38 = new MilitaryData.Regiment(
            var37.getUUID("regiment"), var37.getUUID("originNation"), var37.getString("name"), var37.getUUID("leader")
         );
         UUID var7 = var37.getUUID("group");
         var1.loans
            .put(
               var7,
               new MilitaryData.Loan(
                  var7,
                  var37.getUUID("temporary"),
                  var38,
                  var37.getUUID("town"),
                  var37.getUUID("commander"),
                  var37.getUUID("employer"),
                  var37.getUUID("nation")
               )
            );
      }

      return var1;
   }

   public CompoundTag save(CompoundTag var1, net.minecraft.core.HolderLookup.Provider var9) {
      ListTag var2 = new ListTag();

      for (MilitaryData.Regiment var4 : this.regiments.values()) {
         CompoundTag var5 = new CompoundTag();
         var5.putUUID("id", var4.id());
         var5.putUUID("nation", var4.nation());
         var5.putString("name", var4.name());
         var5.putUUID("leader", var4.leader());
         var2.add(var5);
      }

      var1.put("regiments", var2);
      var2 = new ListTag();

      for (Entry var22 : this.companies.entrySet()) {
         CompoundTag var30 = new CompoundTag();
         var30.putUUID("group", (UUID)var22.getKey());
         var30.putUUID("regiment", ((MilitaryData.Company)var22.getValue()).regiment());
         var30.putUUID("commander", ((MilitaryData.Company)var22.getValue()).commander());
         var2.add(var30);
      }

      var1.put("companies", var2);
      var2 = new ListTag();

      for (Entry var23 : this.members.entrySet()) {
         CompoundTag var31 = new CompoundTag();
         var31.putUUID("id", (UUID)var23.getKey());
         var31.putUUID("group", (UUID)var23.getValue());
         var2.add(var31);
      }

      var1.put("members", var2);
      var2 = new ListTag();

      for (Entry var24 : this.squads.entrySet()) {
         CompoundTag var32 = new CompoundTag();
         MilitaryData.Squad var6 = (MilitaryData.Squad)var24.getValue();
         var32.putUUID("group", (UUID)var24.getKey());
         var32.putDouble("value", var6.morale);
         var32.putInt("initial", var6.initial);
         var32.putInt("lost", var6.lost);
         var32.putInt("deaths", var6.deaths);
         var32.putInt("deserted", var6.deserted);
         var32.putLong("lastLoss", var6.lastLoss);
         var32.putLong("combat", var6.combat);
         var32.putBoolean("routing", var6.routing);
         var2.add(var32);
      }

      for (int var17 = 0; var17 < var2.size(); var17++) {
         CompoundTag var25 = var2.getCompound(var17);
         MilitaryData.Squad var33 = this.squads.get(var25.getUUID("group"));
         var25.putInt("routSize", var33.routSize);
         var25.putInt("escaped", var33.escaped);
         var25.putDouble("escapeX", var33.escapeX);
         var25.putDouble("escapeY", var33.escapeY);
         var25.putDouble("escapeZ", var33.escapeZ);
         var25.putString("escapeDimension", var33.escapeDimension);
      }

      var1.put("morale", var2);
      var2 = new ListTag();

      for (Entry var26 : this.banners.entrySet()) {
         CompoundTag var34 = ((RegimentalBanners.Design)var26.getValue()).save();
         var34.putUUID("regiment", (UUID)var26.getKey());
         var2.add(var34);
      }

      var1.put("heraldry", var2);
      var2 = new ListTag();

      for (Entry var27 : this.bearers.entrySet()) {
         CompoundTag var35 = new CompoundTag();
         var35.putUUID("regiment", (UUID)var27.getKey());
         var35.putUUID("soldier", (UUID)var27.getValue());
         var2.add(var35);
      }

      var1.put("bearers", var2);
      var2 = new ListTag();

      for (Entry var28 : this.cities.entrySet()) {
         CompoundTag var36 = new CompoundTag();
         var36.putUUID("regiment", (UUID)var28.getKey());
         var36.putUUID("town", (UUID)var28.getValue());
         var2.add(var36);
      }

      var1.put("cities", var2);
      CompoundTag var21 = new CompoundTag();
      this.exchangeVersions.forEach((var1x, var2x) -> var21.putLong(var1x, var2x));
      var1.put("exchangeVersions", var21);
      var2 = new ListTag();

      for (MilitaryData.Loan var37 : this.loans.values()) {
         CompoundTag var38 = new CompoundTag();
         var38.putUUID("group", var37.group());
         var38.putUUID("temporary", var37.temporary());
         var38.putUUID("regiment", var37.original().id());
         var38.putUUID("originNation", var37.original().nation());
         var38.putString("name", var37.original().name());
         var38.putUUID("leader", var37.original().leader());
         var38.putUUID("town", var37.town());
         var38.putUUID("commander", var37.commander());
         var38.putUUID("employer", var37.employer());
         var38.putUUID("nation", var37.nation());
         var2.add(var38);
      }

      var1.put("loans", var2);
      return var1;
   }

   public static record Company(UUID regiment, UUID commander) {
   }

   public static record Loan(UUID group, UUID temporary, MilitaryData.Regiment original, UUID town, UUID commander, UUID employer, UUID nation) {
   }

   public static record Regiment(UUID id, UUID nation, String name, UUID leader) {
   }

   public static final class Squad {
      public double morale = 100.0;
      public int initial;
      public int lost;
      public int deaths;
      public int deserted;
      public int routSize;
      public int escaped;
      public double escapeX;
      public double escapeY;
      public double escapeZ;
      public String escapeDimension = "";
      public long lastLoss;
      public long combat;
      public boolean routing;
   }
}
