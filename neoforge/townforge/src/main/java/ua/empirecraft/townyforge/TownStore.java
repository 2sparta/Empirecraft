package ua.empirecraft.townyforge;

import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Town, nation and claim state, owned by the world instead of a Bukkit plugin.
 * One entry per claim chunk keeps lookups flat, so the map bridge gets a whole
 * snapshot without touching a chunk.
 */
public final class TownStore extends SavedData {
    public static final class Nation {
        public final UUID id;
        public String name;
        public UUID capital;
        public String color = "";
        /** Political rank of the realm, see {@link Politics.Stage}. */
        public String stage = "KINGDOM";
        /** The nation a country gets by itself: it is an alliance only once another country joins. */
        public boolean own;

        Nation(UUID id, String name, UUID capital) {
            this.id = id;
            this.name = name;
            this.capital = capital;
        }
    }

    public static final class Town {
        public final UUID id;
        public String name;
        public UUID mayor;
        public UUID nation;
        public String color = "";
        public boolean market;
        /** Tax per resident per in-game day, in currency minor units. */
        public long tax;
        public long treasury;
        /** Town pantry: hunger units, eaten per claimed chunk every in-game day. */
        public long foodReserve;
        public int hungryDays;
        /** Nominated successor and whether that person accepted the duty. */
        public UUID heir;
        public boolean heirAccepted;
        public String spawnDimension = "minecraft:overworld";
        public double spawnX, spawnZ;
        /** Height of the town spawn; worlds saved before 1.2.0 have none and read as 64. */
        public double spawnY = 64;
        /** Chosen by the head in «Налаштування держави» (ids from api.States); empty until chosen. */
        public String culture = "", religion = "", government = "";
        /** The person the head trusts to run the country with them, see api.Ranks. */
        public UUID deputy;
        /** The country's own names of titles: api.Ranks.Title id to name; absent = the usual one. */
        public final Map<String, String> titles = new LinkedHashMap<>();
        /** Titles given by the head without any land («Воєвода»), see api.Ranks: resident to title. */
        public final Map<UUID, String> honours = new LinkedHashMap<>();
        /** Rights of all residents that differ from the usual ones, see api.Rights: right id to allowed. */
        public final Map<String, Boolean> common = new LinkedHashMap<>();
        /** Rights of single people, residents and guests, stronger than the common ones. */
        public final Map<UUID, Map<String, Boolean>> personal = new LinkedHashMap<>();
        public final Set<UUID> residents = new LinkedHashSet<>();
        public final Set<String> claims = new LinkedHashSet<>();

        Town(UUID id, String name, UUID mayor) {
            this.id = id;
            this.name = name;
            this.mayor = mayor;
            residents.add(mayor);
        }
    }

    public static final String KEY = "empirecraft_towns";

    /** The bridge maps this world name onto the vanilla dimension ids. */
    private static final Map<String, String> WORLD_NAMES = Map.of(
            "world", "minecraft:overworld",
            "DIM-1", "minecraft:the_nether",
            "DIM1", "minecraft:the_end");

    public final Map<UUID, Town> towns = new LinkedHashMap<>();
    public final Map<UUID, Nation> nations = new LinkedHashMap<>();

    /** County or duchy: a named province inside a nation, centred on one town. */
    public static final class Province {
        public final UUID id;
        public String name;
        public String kind;
        public UUID nation;
        public UUID center;

        Province(UUID id, String name, String kind, UUID nation, UUID center) {
            this.id = id;
            this.name = name;
            this.kind = kind;
            this.nation = nation;
            this.center = center;
        }
    }

    public final Map<UUID, Province> provinces = new LinkedHashMap<>();

    /** Treaty or war between two nations; DRAFT waits for the second signature. */
    public static final class Treaty {
        public final UUID id;
        public UUID a, b;
        public String kind;
        public String terms = "";
        public String status = "DRAFT";
        public long ends;

        Treaty(UUID id, UUID a, UUID b, String kind) {
            this.id = id;
            this.a = a;
            this.b = b;
            this.kind = kind;
        }
    }

    public final Map<UUID, Treaty> treaties = new LinkedHashMap<>();

    /** A new draft treaty, already stored; the caller sets its status and terms. */
    /** A new town, already stored; the caller sets where it stands. */
    public Town newTown(String name, UUID mayor) {
        Town town = new Town(UUID.randomUUID(), name, mayor);
        towns.put(town.id, town);
        setDirty();
        return town;
    }

    /** A new nation with this capital; the capital town joins it. */
    public Nation newNation(String name, Town capital) {
        Nation nation = new Nation(UUID.randomUUID(), name, capital.id);
        nations.put(nation.id, nation);
        capital.nation = nation.id;
        setDirty();
        return nation;
    }

    /** A free {@code /nation} name made from a town's name (letters, digits, _ and -, 3 to 24 characters). */
    public String freeName(String town) {
        String base = town == null ? "" : town.replaceAll("[^\\p{L}\\p{N}_\\-]+", "_").replaceAll("^_+|_+$", "");
        if (base.length() > 20) base = base.substring(0, 20);
        while (base.length() < 3) base = base + "_";
        String name = base;
        for (int i = 2; nationByName(name) != null; i++) name = base + "_" + i;
        return name;
    }

    /**
     * A town is a country; a nation is an alliance of countries. A country in no alliance still has a nation of its
     * own underneath, where {@code /diplo} keeps its wars and treaties. Players see it as "no alliance".
     */
    public void wrap(Town town) {
        if (town.nation == null || !nations.containsKey(town.nation)) newNation(freeName(town.name), town).own = true;
    }

    /**
     * True for a nation players founded or joined; a country's own nation alone is not an alliance. One band is never a
     * clan, however its nation came to be: the last band of a clan is free to unite with somebody else.
     */
    public boolean isAlliance(Nation nation) {
        return nation != null && (!nation.own && !ua.empirecraft.townyforge.api.Stats.view(nation.capital).bandit() || townsIn(nation.id) > 1);
    }

    public int townsIn(UUID nation) {
        int n = 0;
        for (Town town : towns.values()) if (nation != null && nation.equals(town.nation)) n++;
        return n;
    }

    /** The alliance the town is in: its nation if other countries are in it too, otherwise null. */
    public UUID alliance(Town town) {
        return town != null && isAlliance(nations.get(town.nation)) ? town.nation : null;
    }

    /** A nation by its own name, or the nation of the country with that name. */
    public Nation realm(String name) {
        Nation nation = nationByName(name);
        if (nation != null) return nation;
        Town town = townByName(name);
        return town == null || town.nation == null ? null : nations.get(town.nation);
    }

    public boolean atWarAny(UUID nation) {
        for (Treaty t : treaties.values())
            if ("WAR".equals(t.kind) && "ACTIVE".equals(t.status) && (t.a.equals(nation) || t.b.equals(nation))) return true;
        return false;
    }

    /** Removes a nation nobody belongs to any more, with its treaties, union seats and provinces. */
    public void dissolveNation(UUID id) {
        nations.remove(id);
        treaties.values().removeIf(t -> id.equals(t.a) || id.equals(t.b));
        for (Union union : unions.values()) {
            union.members.remove(id);
            union.invited.remove(id);
        }
        unions.values().removeIf(union -> union.members.isEmpty());
        for (Province province : List.copyOf(provinces.values()))
            if (id.equals(province.nation)) releaseProvince(province.id);
        setDirty();
    }

    public Treaty newTreaty(UUID a, UUID b, String kind) {
        Treaty treaty = new Treaty(UUID.randomUUID(), a, b, kind);
        treaties.put(treaty.id, treaty);
        setDirty();
        return treaty;
    }

    /** Last time a player was seen online, for the inactivity succession. */
    public final Map<UUID, Long> lastSeen = new LinkedHashMap<>();

    /** Union of nations: charter text, leader nation, invited and joined members. */
    public static final class Union {
        public final UUID id;
        public String name;
        public String kind = "LEAGUE";
        public String charter = "";
        public UUID leader;
        public final Set<UUID> members = new LinkedHashSet<>();
        public final Set<UUID> invited = new LinkedHashSet<>();

        Union(UUID id, UUID leader, String name) {
            this.id = id;
            this.leader = leader;
            this.name = name;
            members.add(leader);
        }
    }

    public final Map<UUID, Union> unions = new LinkedHashMap<>();

    /**
     * Vassal contract between two nations: periodic tribute paid from the vassal
     * capital's treasury to the overlord capital, plus the freedoms the vassal keeps.
     */
    public static final class Fealty {
        public final UUID id;
        public UUID vassal, overlord;
        public String status = "OFFERED";
        public long amount;
        public String code = "ЗО";
        /** Tribute period and the first due date, in real milliseconds. */
        public int periodDays = 7;
        public long signedAt;
        public long nextDue;
        public int misses;
        public long paid;
        public String military = "DEFENSIVE";
        public String alliance = "CONSENT";
        public String diplomacy = "CONSENT";
        public String war = "CONSENT";
        public String vassals = "CONSENT";
        public String note = "";

        Fealty(UUID id, UUID vassal, UUID overlord) {
            this.id = id;
            this.vassal = vassal;
            this.overlord = overlord;
        }
    }

    public final Map<UUID, Fealty> fealties = new LinkedHashMap<>();

    /** Council ballots per nation, see {@link Council.Vote}. */
    public final Map<UUID, Council.Vote> votes = new LinkedHashMap<>();

    /** Town order board, see {@link Orders}. */
    public static final class Order {
        public final UUID id;
        public final UUID town;
        public final UUID issuer;
        public String item = "";
        public int total;
        public int remaining;
        public long reward;
        public String code = "ЗО";
        public long escrow;
        public String status = "OPEN";
        public long created;

        Order(UUID id, UUID town, UUID issuer) {
            this.id = id;
            this.town = town;
            this.issuer = issuer;
        }
    }

    public final Map<UUID, Order> orders = new LinkedHashMap<>();

    /** Town bond issue, see {@link Bonds}. */
    public static final class Bond {
        public final UUID id;
        public final UUID town;
        public final UUID issuer;
        public long face;
        public int percent;
        public int termDays;
        public int offered;
        public int sold;
        public long created;
        public long matures;
        public String status = "OPEN";
        public long unpaid;
        public final Map<UUID, Integer> holders = new LinkedHashMap<>();

        Bond(UUID id, UUID town, UUID issuer) {
            this.id = id;
            this.town = town;
            this.issuer = issuer;
        }
    }

    public final Map<UUID, Bond> bonds = new LinkedHashMap<>();

    public Fealty fealtyOf(UUID vassal) {
        for (Fealty fealty : fealties.values())
            if (fealty.vassal.equals(vassal) && ("ACTIVE".equals(fealty.status) || "OFFERED".equals(fealty.status)))
                return fealty;
        return null;
    }

    public Fealty activeFealty(UUID vassal) {
        Fealty fealty = fealtyOf(vassal);
        return fealty != null && "ACTIVE".equals(fealty.status) ? fealty : null;
    }

    public Union unionOf(UUID nation) {
        if (nation == null) return null;
        for (Union union : unions.values()) if (union.members.contains(nation)) return union;
        return null;
    }

    public Union unionByName(String name) {
        for (Union union : unions.values()) if (union.name.equalsIgnoreCase(name)) return union;
        return null;
    }

    public boolean sameUnion(UUID a, UUID b) {
        Union mine = unionOf(a);
        return mine != null && mine.members.contains(b);
    }

    /** Hands the mayoralty to the heir, keeping the old lord as a resident. */
    public boolean succeed(Town town) {
        if (town.heir == null || !town.heirAccepted || !town.residents.contains(town.heir)) return false;
        town.mayor = town.heir;
        town.heir = null;
        town.heirAccepted = false;
        setDirty();
        return true;
    }

    public Treaty treatyBetween(UUID a, UUID b, java.util.Collection<String> kinds) {
        for (Treaty treaty : treaties.values()) {
            if (!"ACTIVE".equals(treaty.status) || !kinds.contains(treaty.kind)) continue;
            if ((a.equals(treaty.a) && b.equals(treaty.b)) || (a.equals(treaty.b) && b.equals(treaty.a))) return treaty;
        }
        return null;
    }

    public boolean atWar(UUID a, UUID b) {
        return a != null && b != null && !a.equals(b) && treatyBetween(a, b, java.util.Set.of("WAR")) != null;
    }

    /** Wars expire on their own, so a stale treaty cannot keep claims open forever. */
    public void expireTreaties(long now) {
        boolean changed = false;
        for (Treaty treaty : treaties.values()) {
            if ("ACTIVE".equals(treaty.status) && treaty.ends > 0 && now > treaty.ends) {
                treaty.status = "ENDED";
                changed = true;
            }
        }
        if (changed) setDirty();
    }
    public final Map<UUID, UUID> townProvince = new LinkedHashMap<>();

    public Province provinceOf(UUID town) {
        UUID id = townProvince.get(town);
        return id == null ? null : provinces.get(id);
    }

    public Province provinceByName(String name) {
        for (Province province : provinces.values()) if (province.name.equalsIgnoreCase(name)) return province;
        return null;
    }

    public int provinceSize(UUID province) {
        int size = 0;
        for (UUID id : townProvince.values()) if (id.equals(province)) size++;
        return size;
    }

    /** Duchies outrank counties, so a duchy may rename into another name only within its rank. */
    public void releaseProvince(UUID province) {
        townProvince.values().removeIf(id -> id.equals(province));
        provinces.remove(province);
        setDirty();
    }

    public static String claimKey(String dimension, int x, int z) {
        return WORLD_NAMES.getOrDefault(dimension, dimension) + "/" + x + "/" + z;
    }

    /** Ids are matched case-insensitively so a renamed capital keeps its claims. */
    public Town townByName(String name) {
        for (Town town : towns.values()) if (town.name.equalsIgnoreCase(name)) return town;
        return null;
    }

    public Nation nationByName(String name) {
        for (Nation nation : nations.values()) if (nation.name.equalsIgnoreCase(name)) return nation;
        return null;
    }

    public Town townAt(String dimension, int chunkX, int chunkZ) {
        String key = claimKey(dimension, chunkX, chunkZ);
        for (Town town : towns.values()) if (town.claims.contains(key)) return town;
        return null;
    }

    public Town townOf(UUID player) {
        for (Town town : towns.values()) if (town.residents.contains(player)) return town;
        return null;
    }

    public void release(UUID town) {
        UUID province = townProvince.remove(town);
        if (province != null) {
            Province held = provinces.get(province);
            if (held != null && town.equals(held.center)) releaseProvince(province);
        }
        towns.remove(town);
        for (Nation nation : List.copyOf(nations.values())) {
            if (nation.capital != null && nation.capital.equals(town)) {
                UUID heir = towns.values().stream()
                        .filter(candidate -> candidate.nation != null && candidate.nation.equals(nation.id))
                        .map(candidate -> candidate.id).findFirst().orElse(null);
                if (heir == null) nations.remove(nation.id);
                else nation.capital = heir;
            }
        }
        for (Town other : towns.values()) wrap(other);
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag townList = new ListTag();
        for (Town town : towns.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Id", town.id);
            entry.putString("Name", town.name);
            entry.putUUID("Mayor", town.mayor);
            if (town.nation != null) entry.putUUID("Nation", town.nation);
            entry.putString("Color", town.color);
            entry.putBoolean("Market", town.market);
            entry.putLong("Tax", town.tax);
            entry.putLong("Treasury", town.treasury);
            entry.putLong("FoodReserve", town.foodReserve);
            entry.putInt("HungryDays", town.hungryDays);
            if (town.heir != null) entry.putUUID("Heir", town.heir);
            entry.putBoolean("HeirAccepted", town.heirAccepted);
            entry.putString("SpawnDimension", town.spawnDimension);
            entry.putDouble("SpawnX", town.spawnX);
            entry.putDouble("SpawnZ", town.spawnZ);
            entry.putDouble("SpawnY", town.spawnY);
            entry.putString("Culture", town.culture);
            entry.putString("Religion", town.religion);
            entry.putString("Government", town.government);
            if (town.deputy != null) entry.putUUID("Deputy", town.deputy);
            CompoundTag titles = new CompoundTag();
            town.titles.forEach(titles::putString);
            entry.put("Titles", titles);
            CompoundTag honours = new CompoundTag();
            town.honours.forEach((who, title) -> honours.putString(who.toString(), title));
            entry.put("Honours", honours);
            entry.put("Rights", rights(town.common));
            CompoundTag personal = new CompoundTag();
            town.personal.forEach((who, own) -> personal.put(who.toString(), rights(own)));
            entry.put("PersonalRights", personal);
            ListTag residents = new ListTag();
            for (UUID resident : town.residents) residents.add(StringTag.valueOf(resident.toString()));
            entry.put("Residents", residents);
            ListTag claims = new ListTag();
            for (String claim : town.claims) claims.add(StringTag.valueOf(claim));
            entry.put("Claims", claims);
            townList.add(entry);
        }
        tag.put("Towns", townList);
        ListTag nationList = new ListTag();
        for (Nation nation : nations.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Id", nation.id);
            entry.putString("Name", nation.name);
            if (nation.capital != null) entry.putUUID("Capital", nation.capital);
            entry.putString("Color", nation.color);
            entry.putString("Stage", nation.stage);
            entry.putBoolean("Own", nation.own);
            nationList.add(entry);
        }
        tag.put("Nations", nationList);
        ListTag provinceList = new ListTag();
        for (Province province : provinces.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Id", province.id);
            entry.putString("Name", province.name);
            entry.putString("Kind", province.kind);
            if (province.nation != null) entry.putUUID("Nation", province.nation);
            if (province.center != null) entry.putUUID("Center", province.center);
            provinceList.add(entry);
        }
        tag.put("Provinces", provinceList);
        ListTag provinceMembers = new ListTag();
        for (Map.Entry<UUID, UUID> member : townProvince.entrySet()) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Town", member.getKey());
            entry.putUUID("Province", member.getValue());
            provinceMembers.add(entry);
        }
        tag.put("ProvinceMembers", provinceMembers);
        ListTag treatyList = new ListTag();
        for (Treaty treaty : treaties.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Id", treaty.id);
            entry.putUUID("A", treaty.a);
            entry.putUUID("B", treaty.b);
            entry.putString("Kind", treaty.kind);
            entry.putString("Terms", treaty.terms);
            entry.putString("Status", treaty.status);
            entry.putLong("Ends", treaty.ends);
            treatyList.add(entry);
        }
        tag.put("Treaties", treatyList);
        ListTag seen = new ListTag();
        for (Map.Entry<UUID, Long> entry : lastSeen.entrySet()) {
            CompoundTag row = new CompoundTag();
            row.putUUID("Player", entry.getKey());
            row.putLong("At", entry.getValue());
            seen.add(row);
        }
        tag.put("LastSeen", seen);
        ListTag unionList = new ListTag();
        for (Union union : unions.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Id", union.id);
            entry.putString("Name", union.name);
            entry.putString("Kind", union.kind);
            entry.putString("Charter", union.charter);
            if (union.leader != null) entry.putUUID("Leader", union.leader);
            ListTag members = new ListTag();
            for (UUID member : union.members) members.add(StringTag.valueOf(member.toString()));
            entry.put("Members", members);
            ListTag invited = new ListTag();
            for (UUID nation : union.invited) invited.add(StringTag.valueOf(nation.toString()));
            entry.put("Invited", invited);
            unionList.add(entry);
        }
        tag.put("Unions", unionList);
        ListTag fealtyList = new ListTag();
        for (Fealty fealty : fealties.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Id", fealty.id);
            entry.putUUID("Vassal", fealty.vassal);
            entry.putUUID("Overlord", fealty.overlord);
            entry.putString("Status", fealty.status);
            entry.putLong("Amount", fealty.amount);
            entry.putString("Code", fealty.code);
            entry.putInt("PeriodDays", fealty.periodDays);
            entry.putLong("SignedAt", fealty.signedAt);
            entry.putLong("NextDue", fealty.nextDue);
            entry.putInt("Misses", fealty.misses);
            entry.putLong("Paid", fealty.paid);
            entry.putString("Military", fealty.military);
            entry.putString("Alliance", fealty.alliance);
            entry.putString("Diplomacy", fealty.diplomacy);
            entry.putString("War", fealty.war);
            entry.putString("Vassals", fealty.vassals);
            entry.putString("Note", fealty.note);
            fealtyList.add(entry);
        }
        tag.put("Fealties", fealtyList);
        ListTag voteList = new ListTag();
        for (Council.Vote vote : votes.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Id", vote.id);
            entry.putUUID("Nation", vote.nation);
            entry.putUUID("Proposer", vote.proposer);
            entry.putString("Kind", vote.kind);
            entry.putLong("Amount", vote.amount);
            entry.putString("Target", vote.target);
            entry.putLong("Created", vote.created);
            entry.putLong("Ends", vote.ends);
            entry.putString("Status", vote.status);
            CompoundTag ballots = new CompoundTag();
            for (Map.Entry<UUID, Boolean> ballot : vote.ballots.entrySet())
                ballots.putBoolean(ballot.getKey().toString(), ballot.getValue());
            entry.put("Ballots", ballots);
            voteList.add(entry);
        }
        tag.put("Votes", voteList);
        ListTag orderList = new ListTag();
        for (Order order : orders.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Id", order.id);
            entry.putUUID("Town", order.town);
            entry.putUUID("Issuer", order.issuer);
            entry.putString("Item", order.item);
            entry.putInt("Total", order.total);
            entry.putInt("Remaining", order.remaining);
            entry.putLong("Reward", order.reward);
            entry.putString("Code", order.code);
            entry.putLong("Escrow", order.escrow);
            entry.putString("Status", order.status);
            entry.putLong("Created", order.created);
            orderList.add(entry);
        }
        tag.put("Orders", orderList);
        ListTag bondList = new ListTag();
        for (Bond bond : bonds.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Id", bond.id);
            entry.putUUID("Town", bond.town);
            entry.putUUID("Issuer", bond.issuer);
            entry.putLong("Face", bond.face);
            entry.putInt("Percent", bond.percent);
            entry.putInt("TermDays", bond.termDays);
            entry.putInt("Offered", bond.offered);
            entry.putInt("Sold", bond.sold);
            entry.putLong("Created", bond.created);
            entry.putLong("Matures", bond.matures);
            entry.putString("Status", bond.status);
            entry.putLong("Unpaid", bond.unpaid);
            CompoundTag holders = new CompoundTag();
            for (Map.Entry<UUID, Integer> holder : bond.holders.entrySet())
                holders.putInt(holder.getKey().toString(), holder.getValue());
            entry.put("Holders", holders);
            bondList.add(entry);
        }
        tag.put("Bonds", bondList);
        return tag;
    }

    private static CompoundTag rights(Map<String, Boolean> rights) {
        CompoundTag tag = new CompoundTag();
        rights.forEach(tag::putBoolean);
        return tag;
    }

    private static Map<String, Boolean> rights(CompoundTag tag) {
        Map<String, Boolean> rights = new LinkedHashMap<>();
        for (String key : tag.getAllKeys()) rights.put(key, tag.getBoolean(key));
        return rights;
    }

    public static TownStore load(CompoundTag tag, HolderLookup.Provider registries) {
        TownStore store = new TownStore();
        ListTag towns = tag.getList("Towns", CompoundTag.TAG_COMPOUND);
        java.util.Set<String> taken = new java.util.HashSet<>();
        for (int i = 0; i < towns.size(); i++) {
            CompoundTag entry = towns.getCompound(i);
            if (!entry.hasUUID("Id") || !entry.hasUUID("Mayor")) continue;
            Town town = new Town(entry.getUUID("Id"), entry.getString("Name"), entry.getUUID("Mayor"));
            town.residents.clear();
            for (Tag resident : entry.getList("Residents", CompoundTag.TAG_STRING)) {
                try {
                    town.residents.add(UUID.fromString(resident.getAsString()));
                } catch (IllegalArgumentException ignored) {
                }
            }
            town.residents.add(town.mayor);
            // Until 1.14.0 a second country could be founded on land that was already taken: the older one keeps it.
            for (Tag claim : entry.getList("Claims", CompoundTag.TAG_STRING))
                if (taken.add(claim.getAsString())) town.claims.add(claim.getAsString());
            town.nation = entry.hasUUID("Nation") ? entry.getUUID("Nation") : null;
            town.color = entry.getString("Color");
            town.market = entry.getBoolean("Market");
            town.tax = entry.getLong("Tax");
            town.treasury = entry.getLong("Treasury");
            town.foodReserve = entry.getLong("FoodReserve");
            town.hungryDays = entry.getInt("HungryDays");
            town.heir = entry.hasUUID("Heir") ? entry.getUUID("Heir") : null;
            town.heirAccepted = entry.getBoolean("HeirAccepted");
            town.spawnDimension = entry.contains("SpawnDimension") ? entry.getString("SpawnDimension") : "minecraft:overworld";
            town.spawnX = entry.getDouble("SpawnX");
            town.spawnZ = entry.getDouble("SpawnZ");
            if (entry.contains("SpawnY")) town.spawnY = entry.getDouble("SpawnY");
            town.culture = entry.getString("Culture");
            town.religion = entry.getString("Religion");
            town.government = entry.getString("Government");
            town.deputy = entry.hasUUID("Deputy") ? entry.getUUID("Deputy") : null;
            CompoundTag titles = entry.getCompound("Titles");
            for (String key : titles.getAllKeys()) town.titles.put(key, titles.getString(key));
            town.common.putAll(rights(entry.getCompound("Rights")));
            CompoundTag honours = entry.getCompound("Honours");
            for (String key : honours.getAllKeys()) {
                try {
                    town.honours.put(UUID.fromString(key), honours.getString(key));
                } catch (IllegalArgumentException bad) {
                    // not a player: skipped
                }
            }
            CompoundTag personal = entry.getCompound("PersonalRights");
            for (String key : personal.getAllKeys()) {
                try {
                    town.personal.put(UUID.fromString(key), rights(personal.getCompound(key)));
                } catch (IllegalArgumentException ignored) {
                }
            }
            store.towns.put(town.id, town);
        }
        ListTag nations = tag.getList("Nations", CompoundTag.TAG_COMPOUND);
        for (int i = 0; i < nations.size(); i++) {
            CompoundTag entry = nations.getCompound(i);
            if (!entry.hasUUID("Id")) continue;
            Nation nation = new Nation(entry.getUUID("Id"), entry.getString("Name"),
                    entry.hasUUID("Capital") ? entry.getUUID("Capital") : null);
            nation.color = entry.getString("Color");
            nation.stage = Politics.Stage.of(entry.getString("Stage")).name();
            nation.own = entry.getBoolean("Own");
            store.nations.put(nation.id, nation);
        }
        ListTag provinces = tag.getList("Provinces", CompoundTag.TAG_COMPOUND);
        for (int i = 0; i < provinces.size(); i++) {
            CompoundTag entry = provinces.getCompound(i);
            if (!entry.hasUUID("Id")) continue;
            Province province = new Province(entry.getUUID("Id"), entry.getString("Name"), entry.getString("Kind"),
                    entry.hasUUID("Nation") ? entry.getUUID("Nation") : null,
                    entry.hasUUID("Center") ? entry.getUUID("Center") : null);
            store.provinces.put(province.id, province);
        }
        ListTag treaties = tag.getList("Treaties", CompoundTag.TAG_COMPOUND);
        for (int i = 0; i < treaties.size(); i++) {
            CompoundTag entry = treaties.getCompound(i);
            if (!entry.hasUUID("Id") || !entry.hasUUID("A") || !entry.hasUUID("B")) continue;
            Treaty treaty = new Treaty(entry.getUUID("Id"), entry.getUUID("A"), entry.getUUID("B"), entry.getString("Kind"));
            treaty.terms = entry.getString("Terms");
            treaty.status = entry.getString("Status");
            treaty.ends = entry.getLong("Ends");
            store.treaties.put(treaty.id, treaty);
        }
        ListTag unions = tag.getList("Unions", CompoundTag.TAG_COMPOUND);
        for (int i = 0; i < unions.size(); i++) {
            CompoundTag entry = unions.getCompound(i);
            if (!entry.hasUUID("Id") || !entry.hasUUID("Leader")) continue;
            Union union = new Union(entry.getUUID("Id"), entry.getUUID("Leader"), entry.getString("Name"));
            union.kind = entry.getString("Kind");
            union.charter = entry.getString("Charter");
            union.members.clear();
            for (Tag member : entry.getList("Members", CompoundTag.TAG_STRING)) {
                try {
                    union.members.add(UUID.fromString(member.getAsString()));
                } catch (IllegalArgumentException ignored) {
                }
            }
            for (Tag nation : entry.getList("Invited", CompoundTag.TAG_STRING)) {
                try {
                    union.invited.add(UUID.fromString(nation.getAsString()));
                } catch (IllegalArgumentException ignored) {
                }
            }
            store.unions.put(union.id, union);
        }
        ListTag seen = tag.getList("LastSeen", CompoundTag.TAG_COMPOUND);
        for (int i = 0; i < seen.size(); i++) {
            CompoundTag row = seen.getCompound(i);
            if (row.hasUUID("Player")) store.lastSeen.put(row.getUUID("Player"), row.getLong("At"));
        }
        ListTag members = tag.getList("ProvinceMembers", CompoundTag.TAG_COMPOUND);
        for (int i = 0; i < members.size(); i++) {
            CompoundTag entry = members.getCompound(i);
            if (entry.hasUUID("Town") && entry.hasUUID("Province") && store.provinces.containsKey(entry.getUUID("Province")))
                store.townProvince.put(entry.getUUID("Town"), entry.getUUID("Province"));
        }
        for (Town town : store.towns.values()) {
            if (town.nation != null && !store.nations.containsKey(town.nation)) town.nation = null;
        }
        store.unions.values().removeIf(union -> {
            union.members.removeIf(member -> !store.nations.containsKey(member));
            union.invited.removeIf(nation -> !store.nations.containsKey(nation));
            return union.members.isEmpty();
        });
        // worlds saved before every country had its own nation
        for (Town town : List.copyOf(store.towns.values())) store.wrap(town);
        store.treaties.values().removeIf(treaty -> !store.nations.containsKey(treaty.a) || !store.nations.containsKey(treaty.b));
        ListTag fealties = tag.getList("Fealties", CompoundTag.TAG_COMPOUND);
        for (int i = 0; i < fealties.size(); i++) {
            CompoundTag entry = fealties.getCompound(i);
            if (!entry.hasUUID("Id") || !entry.hasUUID("Vassal") || !entry.hasUUID("Overlord")) continue;
            Fealty fealty = new Fealty(entry.getUUID("Id"), entry.getUUID("Vassal"), entry.getUUID("Overlord"));
            fealty.status = entry.getString("Status");
            fealty.amount = entry.getLong("Amount");
            fealty.code = entry.getString("Code");
            fealty.periodDays = entry.getInt("PeriodDays");
            fealty.signedAt = entry.getLong("SignedAt");
            fealty.nextDue = entry.getLong("NextDue");
            fealty.misses = entry.getInt("Misses");
            fealty.paid = entry.getLong("Paid");
            fealty.military = entry.getString("Military");
            fealty.alliance = entry.getString("Alliance");
            fealty.diplomacy = entry.getString("Diplomacy");
            fealty.war = entry.getString("War");
            fealty.vassals = entry.getString("Vassals");
            fealty.note = entry.getString("Note");
            store.fealties.put(fealty.id, fealty);
        }
        store.fealties.values().removeIf(fealty -> !store.nations.containsKey(fealty.vassal) || !store.nations.containsKey(fealty.overlord));
        ListTag votes = tag.getList("Votes", CompoundTag.TAG_COMPOUND);
        for (int i = 0; i < votes.size(); i++) {
            CompoundTag entry = votes.getCompound(i);
            if (!entry.hasUUID("Id") || !entry.hasUUID("Nation") || !entry.hasUUID("Proposer")) continue;
            Council.Vote vote = new Council.Vote(entry.getUUID("Id"), entry.getUUID("Nation"), entry.getUUID("Proposer"));
            vote.kind = entry.getString("Kind");
            vote.amount = entry.getLong("Amount");
            vote.target = entry.getString("Target");
            vote.created = entry.getLong("Created");
            vote.ends = entry.getLong("Ends");
            vote.status = entry.getString("Status");
            CompoundTag ballots = entry.getCompound("Ballots");
            for (String key : ballots.getAllKeys()) {
                try {
                    vote.ballots.put(UUID.fromString(key), ballots.getBoolean(key));
                } catch (IllegalArgumentException ignored) {
                }
            }
            store.votes.put(vote.id, vote);
        }
        store.votes.values().removeIf(vote -> !store.nations.containsKey(vote.nation));
        ListTag orders = tag.getList("Orders", CompoundTag.TAG_COMPOUND);
        for (int i = 0; i < orders.size(); i++) {
            CompoundTag entry = orders.getCompound(i);
            if (!entry.hasUUID("Id") || !entry.hasUUID("Town") || !entry.hasUUID("Issuer")) continue;
            Order order = new Order(entry.getUUID("Id"), entry.getUUID("Town"), entry.getUUID("Issuer"));
            order.item = entry.getString("Item");
            order.total = entry.getInt("Total");
            order.remaining = entry.getInt("Remaining");
            order.reward = entry.getLong("Reward");
            order.code = entry.getString("Code");
            order.escrow = entry.getLong("Escrow");
            order.status = entry.getString("Status");
            order.created = entry.getLong("Created");
            store.orders.put(order.id, order);
        }
        store.orders.values().removeIf(order -> !store.towns.containsKey(order.town));
        ListTag bonds = tag.getList("Bonds", CompoundTag.TAG_COMPOUND);
        for (int i = 0; i < bonds.size(); i++) {
            CompoundTag entry = bonds.getCompound(i);
            if (!entry.hasUUID("Id") || !entry.hasUUID("Town") || !entry.hasUUID("Issuer")) continue;
            Bond bond = new Bond(entry.getUUID("Id"), entry.getUUID("Town"), entry.getUUID("Issuer"));
            bond.face = entry.getLong("Face");
            bond.percent = entry.getInt("Percent");
            bond.termDays = entry.getInt("TermDays");
            bond.offered = entry.getInt("Offered");
            bond.sold = entry.getInt("Sold");
            bond.created = entry.getLong("Created");
            bond.matures = entry.getLong("Matures");
            bond.status = entry.getString("Status");
            bond.unpaid = entry.getLong("Unpaid");
            CompoundTag holders = entry.getCompound("Holders");
            for (String key : holders.getAllKeys()) {
                try {
                    bond.holders.put(UUID.fromString(key), holders.getInt(key));
                } catch (IllegalArgumentException ignored) {
                }
            }
            store.bonds.put(bond.id, bond);
        }
        store.bonds.values().removeIf(bond -> !store.towns.containsKey(bond.town));
        store.provinces.values().removeIf(province -> province.center == null || !store.towns.containsKey(province.center));
        store.townProvince.keySet().removeIf(town -> !store.towns.containsKey(town));
        return store;
    }
}
