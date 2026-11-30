#!/usr/bin/env python3
"""Check the installed Flora release and the integration data."""
import hashlib
import json
import zipfile

from build import DATA, NAME, REPO, VERSION


def main():
    jar = REPO / "mods" / NAME
    server = REPO / "server/mods" / NAME
    payload = jar.read_bytes()
    sha = hashlib.sha256(payload).hexdigest()
    assert server.read_bytes() == payload
    for path in (jar, server):
        assert path.with_suffix(".jar.sha256").read_text().split()[0] == sha
    lock = json.loads((REPO / "modpack-lock.json").read_text())
    adm = json.loads((REPO / "server/config/admanticheat/idfile/admanticheat_id_list.json").read_text())
    for entries in (lock["mods"], adm["modIds"]):
        row = next(row for row in entries if row["id"] == "floraexpansion")
        assert (row["sha256"], row["version"]) == (sha, VERSION)

    with zipfile.ZipFile(jar) as archive:
        assert archive.testzip() is None
        paths = set(archive.namelist())
        assert {path.removeprefix(DATA + "forge/biome_modifier/") for path in paths
                if path.startswith(DATA + "forge/biome_modifier/")} == {"add_wild_flax.json", "add_needle_litter.json"}
        assert all(DATA + "recipes/" + name + ".json" not in paths for name in (
            "linen_fabric", "linen_thread", "stone_mill", "salt_tub", "create/salt", "wooden_water_bucket",
        ))
        crop_soils = json.loads(archive.read(DATA + "tags/blocks/crop_soils.json"))
        assert "#tfc:farmland" in crop_soils["values"]
        for name in ("basket", "linen"):
            advancement = json.loads(archive.read(DATA + f"advancements/nature/{name}.json"))
            parent = advancement["parent"].split(":", 1)[1]
            assert DATA + f"advancements/{parent}.json" in paths
        mixins = json.loads(archive.read("empirecraft.flora.mixins.json"))
        assert mixins["package"] == "ua.empirecraft.flora.mixin"
        assert "ua/empirecraft/flora/mixin/SeasonalLitter.class" in paths
        hidden = json.loads(archive.read("data/c/tags/items/hidden_from_recipe_viewers.json"))
        assert {"id": "floraexpansion:linen_thread", "required": False} in hidden["values"]
        assert all(entry["id"] != "floraexpansion:flax_seeds" for entry in hidden["values"])
        salt = json.loads(archive.read(DATA + "recipes/tfc/evaporate_salt_water.json"))
        assert salt["item_output"][0]["item"] == "tfc:powder/salt"
    print("PASS Flora release checksums, TFC farmland, selected world generation, migrations and seasonal mixin")


if __name__ == "__main__":
    main()
