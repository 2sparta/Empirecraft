#!/usr/bin/env python3
"""Тести для validation/check_server_mods.py: порядок версій як у Maven і перевірки на штучному сервері.

usage: python3 validation/test_check_server_mods.py
"""
import contextlib
import io
import json
import sys
import tempfile
import unittest
import zipfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import check_server_mods as csm  # noqa: E402


class Versions(unittest.TestCase):
    def test_order(self):
        ordered = ["1.0-alpha", "1.0-beta", "1.0-rc1", "1.0-snapshot", "1.0", "1.0-sp", "1.0.1",
                   "1.2", "1.10", "2.0"]
        for low, high in zip(ordered, ordered[1:]):
            self.assertLess(csm.compare_versions(low, high), 0, (low, high))
            self.assertGreater(csm.compare_versions(high, low), 0, (high, low))

    def test_equal(self):
        for a, b in [("1.0", "1.0.0"), ("1", "1.0.0"), ("1.0-ga", "1.0"), ("1.0-final", "1.0"), ("21.1", "21.1.0")]:
            self.assertEqual(csm.compare_versions(a, b), 0, (a, b))

    def test_prerelease_below_release(self):
        # Саме це зламало сервер у PR 275: бета нижча за 0.1.
        self.assertLess(csm.compare_versions("0.1.0-beta.11", "0.1"), 0)
        self.assertFalse(csm.version_in_range("0.1.0-beta.11", "[0.1,)"))
        self.assertTrue(csm.version_in_range("0.1.0-beta.11", "[0.1.0-beta.1,)"))
        self.assertTrue(csm.version_in_range("0.1.0-beta.11", "[0.1.0-beta.11,0.2)"))

    def test_ranges(self):
        cases = [
            ("1.21.1", "[1.21,1.21.1)", False), ("1.21", "[1.21, 1.21.1)", True),
            ("1.21.1", "[1.21]", False), ("1.21.0", "[1.21]", True),
            ("5", "(,5]", True), ("5", "(,5)", False), ("5", "(5,)", False),
            ("3", "[1,2),[3,4)", True), ("2.5", "[1,2),[3,4)", False),
            ("0.0.1", "*", True), ("0.0.1", "", True), ("0.0.1", "9.9", True),  # голий номер — будь-яка
        ]
        for version, spec, expected in cases:
            self.assertEqual(csm.version_in_range(version, spec), expected, (version, spec))

    def test_bad_range(self):
        with self.assertRaises(ValueError):
            csm.version_in_range("1", "[1,2")


def toml(mod_id, version, deps=()):
    lines = ['modLoader="javafml"', 'loaderVersion="[1,)"', 'license="x"',
             "[[mods]]", f'modId="{mod_id}"', f'version="{version}"']
    for dep in deps:
        lines.append(f"[[dependencies.{mod_id}]]")
        lines.extend(f'{k}="{v}"' if isinstance(v, str) else f"{k}={str(v).lower()}" for k, v in dep.items())
    return "\n".join(lines) + "\n"


def jar_bytes(files):
    buffer = io.BytesIO()
    with zipfile.ZipFile(buffer, "w") as archive:
        for name, data in files.items():
            archive.writestr(name, data)
    return buffer.getvalue()


class Server(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.server = Path(self.tmp.name)
        (self.server / "mods").mkdir()
        (self.server / "libraries/net/neoforged/neoforge/21.1.268").mkdir(parents=True)
        self.resolve([])

    def tearDown(self):
        self.tmp.cleanup()

    def resolve(self, rows):
        (self.server / "resolve.json").write_text(json.dumps(rows))

    def mod(self, name, mod_id, version, deps=(), extra=None):
        files = {"META-INF/neoforge.mods.toml": toml(mod_id, version, deps)}
        files.update(extra or {})
        (self.server / "mods" / name).write_bytes(jar_bytes(files))

    def run_check(self, *args):
        out = io.StringIO()
        with contextlib.redirect_stdout(out):
            code = csm.main(["--server", str(self.server), *args])
        return code, out.getvalue()

    def test_pass(self):
        self.mod("a.jar", "a", "1.0", [{"modId": "b", "type": "required", "versionRange": "[2,)"},
                                       {"modId": "minecraft", "type": "required", "versionRange": "[1.21.1,1.22)"},
                                       {"modId": "neoforge", "type": "required", "versionRange": "[21.1.200,)"}])
        self.mod("b.jar", "b", "2.3")
        code, out = self.run_check()
        self.assertEqual(code, 0, out)
        self.assertIn("SERVER_MODS_PASS", out)

    def test_missing_and_wrong_version(self):
        self.mod("a.jar", "a", "1.0", [{"modId": "b", "type": "required", "versionRange": "[3,)"},
                                       {"modId": "c", "mandatory": True, "versionRange": "*"}])
        self.mod("b.jar", "b", "2.3")
        code, out = self.run_check()
        self.assertEqual(code, 1)
        self.assertIn("потрібен b [3,), встановлено 2.3", out)
        self.assertIn("потрібен c *, не встановлено", out)

    def test_client_only_and_legacy_optional(self):
        self.mod("a.jar", "a", "1.0", [{"modId": "jei", "type": "required", "versionRange": "*", "side": "CLIENT"},
                                       {"modId": "old", "mandatory": False, "versionRange": "*"}])
        self.assertEqual(self.run_check()[0], 0)

    def test_optional_present_out_of_range(self):
        self.mod("a.jar", "a", "1.0", [{"modId": "siegeworks", "type": "optional", "versionRange": "[0.1,)"}])
        self.mod("s.jar", "siegeworks", "0.1.0-beta.11")
        code, out = self.run_check()
        self.assertEqual(code, 1)
        self.assertIn("необов'язковий siegeworks має бути [0.1,)", out)

    def test_incompatible_and_discouraged(self):
        self.mod("a.jar", "a", "1.0", [{"modId": "b", "type": "incompatible", "versionRange": "*"},
                                       {"modId": "c", "type": "discouraged", "versionRange": "*"}])
        self.mod("b.jar", "b", "1")
        self.mod("c.jar", "c", "1")
        code, out = self.run_check()
        self.assertEqual(code, 1)
        self.assertIn("несумісний з b", out)
        self.assertIn("WARN", out)

    def test_support_matrix_and_any_version(self):
        self.mod("a.jar", "a", "1.0", [{"modId": "minecraft", "type": "required", "versionRange": "[1.21,1.21.1)"},
                                       {"modId": "neoforge", "type": "required", "versionRange": "[21.0,21.1)"},
                                       {"modId": "b", "type": "required", "versionRange": "[5,)"}])
        self.mod("b.jar", "b", "0.0NONE")
        self.assertEqual(self.run_check()[0], 0)

    def test_jar_in_jar(self):
        inner = jar_bytes({"META-INF/neoforge.mods.toml": toml("lib", "4.2")})
        meta = json.dumps({"jars": [{"path": "META-INF/jarjar/lib.jar"}]})
        self.mod("a.jar", "a", "1.0", [{"modId": "lib", "type": "required", "versionRange": "[4,5)"}],
                 extra={"META-INF/jarjar/lib.jar": inner, "META-INF/jarjar/metadata.json": meta})
        self.assertEqual(self.run_check()[0], 0)

    def test_jar_version_from_manifest(self):
        files = {"META-INF/MANIFEST.MF": "Manifest-Version: 1.0\nImplementation-Version: 3.1\n"}
        self.mod("b.jar", "b", "${file.jarVersion}", extra=files)
        self.mod("a.jar", "a", "1.0", [{"modId": "b", "type": "required", "versionRange": "[3,)"}])
        self.assertEqual(self.run_check()[0], 0)

    def test_unknown_jar(self):
        (self.server / "mods/raw.jar").write_bytes(jar_bytes({"x/Y.class": b"\xca\xfe\xba\xbe"}))
        code, out = self.run_check()
        self.assertEqual(code, 1)
        self.assertIn("raw.jar: немає META-INF/neoforge.mods.toml", out)

    def test_resolve_removed_mod_returns(self):
        self.mod("knockedback-2.0.jar", "knockedback", "2.0")
        self.resolve([{"jar": "knockedback-1.20.1-1.1.2.jar", "key": "knockedback", "kind": "third",
                       "resolution": "REMOVED"}])
        code, out = self.run_check()
        self.assertEqual(code, 1)
        self.assertIn("мод knockedback знову встановлено", out)

    def test_resolve_removed_file_returns(self):
        self.mod("supp-neoforge.jar", "supplementaries", "4")
        self.resolve([{"jar": "supp-1.20.jar", "key": "x", "kind": "third", "resolution": "REMOVED",
                       "mr_file": "supp-neoforge.jar"}])
        code, out = self.run_check()
        self.assertEqual(code, 1)
        self.assertIn("але в server/mods є supp-neoforge.jar", out)

    def test_resolve_replaced_by_fork_with_same_id(self):
        self.mod("reborn.jar", "decorative_blocks", "6")
        self.resolve([{"jar": "decorative_blocks-1.20.1.jar", "key": "decorative_blocks", "kind": "third",
                       "resolution": "REPLACED", "mr_file": "reborn.jar"}])
        code, out = self.run_check("--strict-resolve")
        self.assertEqual(code, 0, out)

    def test_resolve_coverage(self):
        self.mod("a.jar", "a", "1")
        code, out = self.run_check()
        self.assertEqual(code, 0)
        self.assertIn("не описує 1 jar із server/mods: a.jar", out)
        self.assertEqual(self.run_check("--strict-resolve")[0], 1)

    def test_resolve_bad_entry(self):
        self.resolve([{"key": "a"}])
        code, out = self.run_check()
        self.assertEqual(code, 1)
        self.assertIn('потрібні поля "jar" і "kind"', out)


if __name__ == "__main__":
    unittest.main(verbosity=1)
