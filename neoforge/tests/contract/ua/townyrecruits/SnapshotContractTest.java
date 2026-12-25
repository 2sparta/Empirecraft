package ua.townyrecruits;

import java.util.Set;
import ua.empirecraft.townyforge.SnapshotFixture;

/**
 * townyforge → townyrecruits contract. If one side renames or drops a field, hiring, army combat
 * and chest access silently stop working on the server; this test fails instead.
 * Run by neoforge/tests/run_contract_tests.py (also in GitHub Actions).
 */
public final class SnapshotContractTest {
    private static int checks;

    public static void main(String[] args) {
        int[] kept = SnapshotFixture.overlap();
        check(kept[0] == 1 && kept[1] == 1, "shared land stays with the older country: " + kept[0] + " " + kept[1]);
        String json = SnapshotFixture.build();
        TownyAccess.ForgeData data = TownyAccess.parse(json);
        check(data.schema() == 2, "schema is 2, got " + data.schema());
        check(data.towns().size() == 3, "three towns");
        check(data.nations().size() == 3, "three nations");
        check(data.claims().size() == 3, "three claims");
        check(data.residents().size() == 4, "four residents, got " + data.residents().size());

        var kyiv = data.towns().get(SnapshotFixture.KYIV);
        check(kyiv != null && "Kyiv".equals(kyiv.name()), "town name");
        check(SnapshotFixture.RUS.equals(kyiv.nation()), "town nation");
        check(SnapshotFixture.MAYOR.equals(kyiv.mayor()), "town mayor");
        check(kyiv.spawn() != null && kyiv.spawn().y() == 70 && kyiv.spawn().x() == 10.5, "spawn with height");

        var citizen = data.residents().get(SnapshotFixture.CITIZEN);
        check(citizen != null && SnapshotFixture.KYIV.equals(citizen.town()), "resident → town");
        check(citizen.name().equals("p102"), "resident name from the name function");
        check(citizen.nationRanks().isEmpty(), "no ranks in townyforge");

        var rus = data.nations().get(SnapshotFixture.RUS);
        check(SnapshotFixture.KYIV.equals(rus.capital()), "capital");
        check(rus.allies().equals(Set.of(SnapshotFixture.GALICIA)), "active alliance only, got " + rus.allies());
        check(rus.enemies().equals(Set.of(SnapshotFixture.STEPPE)), "war both ways, got " + rus.enemies());
        check(data.nations().get(SnapshotFixture.STEPPE).enemies().equals(Set.of(SnapshotFixture.RUS)), "war is symmetric");
        check(data.nations().get(SnapshotFixture.STEPPE).allies().isEmpty(), "draft treaties are ignored");

        var claim = data.claims().stream().filter(c -> c.x() == 40).findFirst().orElseThrow();
        check(claim.dimension().equals("minecraft:overworld") && claim.z() == 40
                && SnapshotFixture.LVIV.equals(claim.town()), "claim fields");

        // Schema 1 (towns mod 1.1.0) had no residents, allies, enemies or spawn.y: must not crash.
        String legacy = "{\"towns\":{\"" + SnapshotFixture.KYIV + "\":{\"id\":\"" + SnapshotFixture.KYIV
                + "\",\"name\":\"Kyiv\",\"nation\":null,\"mayor\":\"" + SnapshotFixture.MAYOR
                + "\",\"spawn\":{\"dimension\":\"minecraft:overworld\",\"x\":1,\"z\":2}}},"
                + "\"nations\":{},\"claims\":[]}";
        TownyAccess.ForgeData old = TownyAccess.parse(legacy);
        check(old.schema() == 1 && old.residents().isEmpty() && old.towns().size() == 1, "schema 1 still parses");

        try {
            TownyAccess.parse(null);
            check(false, "null snapshot must be rejected");
        } catch (IllegalStateException expected) {
            check(expected.getMessage().contains("not ready"), "clear message when the towns mod has no world");
        }
        // The JourneyMap bridge (empirecraft_townymap) parses the same JSON into its own, older records
        // (schema 1 shape). New fields must be ignored, not break it.
        MapData map = new com.google.gson.Gson().fromJson(json, MapData.class);
        check(map.towns().size() == 3 && map.claims().size() == 3
                && map.towns().get(SnapshotFixture.KYIV).spawn().x() == 10.5, "townymap record shape still reads schema 2");
        System.out.println("CONTRACT_PASS checks=" + checks);
    }

    record MapSpawn(String dimension, double x, double z) {}
    record MapTown(java.util.UUID id, String name, java.util.UUID nation, java.util.UUID mayor, String color, MapSpawn spawn) {}
    record MapNation(java.util.UUID id, String name, java.util.UUID capital, String color) {}
    record MapClaim(String dimension, int x, int z, java.util.UUID town) {}
    record MapData(java.util.Map<java.util.UUID, MapTown> towns, java.util.Map<java.util.UUID, MapNation> nations,
                   java.util.List<MapClaim> claims) {}

    private static void check(boolean ok, String what) {
        checks++;
        if (!ok) throw new AssertionError("FAIL: " + what);
    }
}
