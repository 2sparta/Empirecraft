package ua.empirecraft.townyforge;

import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Gold-backed currencies: the state coin, one coin per nation that prints its
 * own, and gold itself as the fixed side. Balances, reserves and the price
 * journal live in the world, so a restart keeps the market where it stopped.
 */
public final class EconomyStore extends SavedData {
    public static final String KEY = "empirecraft_economy";
    public static final String GOLD = "ЗГ";
    public static final String COIN = "ЗО";
    /** Minor units: one currency unit and one gold ingot are both 1000. */
    public static final long UNIT = 1000L;

    public static final class Coin {
        public final String code;
        public String name;
        public UUID issuer;
        public long reserve;
        public long supply;

        Coin(String code, String name) {
            this.code = code;
            this.name = name;
        }

        double price() {
            return supply <= 0 ? 1.0 : (double) reserve / (double) supply;
        }
    }

    public final Map<String, Coin> coins = new LinkedHashMap<>();
    public final Map<UUID, Map<String, Long>> balances = new LinkedHashMap<>();
    public final List<long[]> journal = new ArrayList<>();

    public EconomyStore() {
        coin(COIN, "Золота монета", 400L * UNIT, 400L * UNIT, null);
    }

    public Coin coin(String code, String name, long reserve, long supply, UUID issuer) {
        Coin coin = coins.get(code);
        if (coin == null) {
            coin = new Coin(code, name);
            coin.reserve = reserve;
            coin.supply = supply;
            coin.issuer = issuer;
            coins.put(code, coin);
            setDirty();
        }
        return coin;
    }

    public Coin coin(String code) {
        return coins.get(code);
    }

    public boolean known(String code) {
        return GOLD.equals(code) || coins.containsKey(code);
    }

    public long balance(UUID player, String code) {
        Map<String, Long> wallet = balances.get(player);
        return wallet == null ? 0L : wallet.getOrDefault(code, 0L);
    }

    public void credit(UUID player, String code, long amount) {
        balances.computeIfAbsent(player, key -> new LinkedHashMap<>()).merge(code, amount, Long::sum);
        setDirty();
    }

    public boolean debit(UUID player, String code, long amount) {
        long have = balance(player, code);
        if (have < amount || amount < 0) return false;
        balances.get(player).put(code, have - amount);
        setDirty();
        return true;
    }

    /** Gold per coin, in the same minor units; a fresh reserve backs coins one to one. */
    public double price(String code) {
        if (GOLD.equals(code)) return 1.0;
        Coin coin = coins.get(code);
        return coin == null ? 1.0 : coin.price();
    }

    public void trade(String code, long coinAmount, long value, boolean buying) {
        Coin coin = coins.get(code);
        if (coin == null) return;
        if (buying) {
            coin.supply += coinAmount;
            coin.reserve += value;
        } else {
            coin.supply = Math.max(0, coin.supply - coinAmount);
            coin.reserve = Math.max(0, coin.reserve - value);
        }
        journal.add(new long[]{System.currentTimeMillis(), Math.round(price(COIN) * 1000.0)});
        while (journal.size() > 720) journal.remove(0);
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Coin coin : coins.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putString("Code", coin.code);
            entry.putString("Name", coin.name);
            if (coin.issuer != null) entry.putUUID("Issuer", coin.issuer);
            entry.putLong("Reserve", coin.reserve);
            entry.putLong("Supply", coin.supply);
            list.add(entry);
        }
        tag.put("Coins", list);
        ListTag wallets = new ListTag();
        for (Map.Entry<UUID, Map<String, Long>> wallet : balances.entrySet()) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Player", wallet.getKey());
            CompoundTag held = new CompoundTag();
            for (Map.Entry<String, Long> amount : wallet.getValue().entrySet()) held.putLong(amount.getKey(), amount.getValue());
            entry.put("Held", held);
            wallets.add(entry);
        }
        tag.put("Wallets", wallets);
        ListTag points = new ListTag();
        for (long[] point : journal) {
            CompoundTag entry = new CompoundTag();
            entry.putLong("At", point[0]);
            entry.putLong("Price", point[1]);
            points.add(entry);
        }
        tag.put("Journal", points);
        return tag;
    }

    public static EconomyStore load(CompoundTag tag, HolderLookup.Provider registries) {
        EconomyStore store = new EconomyStore();
        ListTag list = tag.getList("Coins", CompoundTag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            String code = entry.getString("Code");
            if (code.isBlank()) continue;
            Coin coin = new Coin(code, entry.getString("Name"));
            coin.issuer = entry.hasUUID("Issuer") ? entry.getUUID("Issuer") : null;
            coin.reserve = entry.getLong("Reserve");
            coin.supply = entry.getLong("Supply");
            store.coins.put(code, coin);
        }
        // Worlds written before per-nation coins kept one reserve on the store itself.
        if (!store.coins.containsKey(COIN) && tag.contains("Reserve")) {
            store.coin(COIN, "Золота монета", tag.getLong("Reserve"), tag.getLong("Supply"), null);
        }
        ListTag wallets = tag.getList("Wallets", CompoundTag.TAG_COMPOUND);
        for (int i = 0; i < wallets.size(); i++) {
            CompoundTag entry = wallets.getCompound(i);
            if (!entry.hasUUID("Player")) continue;
            CompoundTag held = entry.getCompound("Held");
            Map<String, Long> wallet = new LinkedHashMap<>();
            for (String code : held.getAllKeys()) wallet.put(code, held.getLong(code));
            if (!wallet.isEmpty()) store.balances.put(entry.getUUID("Player"), wallet);
        }
        ListTag points = tag.getList("Journal", CompoundTag.TAG_COMPOUND);
        for (int i = 0; i < points.size(); i++)
            store.journal.add(new long[]{points.getCompound(i).getLong("At"), points.getCompound(i).getLong("Price")});
        return store;
    }
}
