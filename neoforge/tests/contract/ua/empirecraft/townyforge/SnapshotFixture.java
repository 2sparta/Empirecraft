package ua.empirecraft.townyforge;

import java.util.UUID;

/** Builds a small, known world in the real TownStore and renders it through the real snapshot code. */
public final class SnapshotFixture {
    public static final UUID KYIV = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    public static final UUID LVIV = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    public static final UUID HORDE = UUID.fromString("00000000-0000-0000-0000-00000000000c");
    public static final UUID RUS = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    public static final UUID GALICIA = UUID.fromString("00000000-0000-0000-0000-0000000000a2");
    public static final UUID STEPPE = UUID.fromString("00000000-0000-0000-0000-0000000000a3");
    public static final UUID MAYOR = UUID.fromString("00000000-0000-0000-0000-000000000101");
    public static final UUID CITIZEN = UUID.fromString("00000000-0000-0000-0000-000000000102");
    public static final UUID LORD = UUID.fromString("00000000-0000-0000-0000-000000000103");
    public static final UUID KHAN = UUID.fromString("00000000-0000-0000-0000-000000000104");

    private SnapshotFixture() {
    }

    public static String build() {
        TownStore store = new TownStore();
        TownStore.Town kyiv = new TownStore.Town(KYIV, "Kyiv", MAYOR);
        kyiv.residents.add(CITIZEN);
        kyiv.nation = RUS;
        kyiv.spawnX = 10.5;
        kyiv.spawnY = 70;
        kyiv.spawnZ = -3.5;
        kyiv.claims.add(TownStore.claimKey("minecraft:overworld", 0, 0));
        kyiv.claims.add(TownStore.claimKey("minecraft:overworld", 1, 0));
        TownStore.Town lviv = new TownStore.Town(LVIV, "Lviv", LORD);
        lviv.nation = GALICIA;
        lviv.claims.add(TownStore.claimKey("minecraft:overworld", 40, 40));
        TownStore.Town horde = new TownStore.Town(HORDE, "Horde", KHAN);
        horde.nation = STEPPE;
        store.towns.put(KYIV, kyiv);
        store.towns.put(LVIV, lviv);
        store.towns.put(HORDE, horde);
        store.nations.put(RUS, new TownStore.Nation(RUS, "Rus", KYIV));
        store.nations.put(GALICIA, new TownStore.Nation(GALICIA, "Galicia", LVIV));
        store.nations.put(STEPPE, new TownStore.Nation(STEPPE, "Steppe", HORDE));
        TownStore.Treaty alliance = new TownStore.Treaty(UUID.randomUUID(), RUS, GALICIA, "ALLIANCE");
        alliance.status = "ACTIVE";
        TownStore.Treaty war = new TownStore.Treaty(UUID.randomUUID(), STEPPE, RUS, "WAR");
        war.status = "ACTIVE";
        TownStore.Treaty draft = new TownStore.Treaty(UUID.randomUUID(), STEPPE, GALICIA, "ALLIANCE");
        store.treaties.put(alliance.id, alliance);
        store.treaties.put(war.id, war);
        store.treaties.put(draft.id, draft);
        return TownyForge.integrationSnapshot(store, id -> "p" + id.toString().substring(33));
    }

    /** Two countries on one piece of land, as /town new allowed until 1.14.0: how many pieces each keeps after a restart. */
    public static int[] overlap() {
        TownStore store = new TownStore();
        TownStore.Town elder = new TownStore.Town(KYIV, "Kyiv", MAYOR), younger = new TownStore.Town(LVIV, "Lviv", LORD);
        elder.claims.add(TownStore.claimKey("minecraft:overworld", 0, 0));
        younger.claims.add(TownStore.claimKey("minecraft:overworld", 0, 0));
        younger.claims.add(TownStore.claimKey("minecraft:overworld", 0, 1));
        store.towns.put(KYIV, elder);
        store.towns.put(LVIV, younger);
        TownStore read = TownStore.load(store.save(new net.minecraft.nbt.CompoundTag(), null), null);
        return new int[] {read.towns.get(KYIV).claims.size(), read.towns.get(LVIV).claims.size()};
    }
}
