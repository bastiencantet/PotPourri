import hashlib
from pathlib import Path
import runpy
import tempfile
import unittest
import zipfile

tool = runpy.run_path(str(Path(__file__).resolve().parents[1] / "script/map-intellij-classes"))


class MappingTest(unittest.TestCase):
    def test_duplicates_and_missing_classes(self):
        rows = [{"rank": "1", "class": "Action", "diagnostic": message} for message in (
            "java.lang.NoClassDefFoundError: example/Outer$Inner",
            "java.lang.ClassNotFoundException: example.Outer$Inner",
            "java.lang.NoSuchFieldError: example.Other",
            "java.lang.ClassNotFoundException: example.Missing")]
        requests = tool["missing"](rows)
        self.assertEqual(requests["example.Outer$Inner"], {("1", "Action")})
        self.assertNotIn("example.Other", requests)
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            manifest = {"schema_version": 1, "jars": []}
            for name in ["a.jar", "b.jar"]:
                with zipfile.ZipFile(root / name, "w") as archive:
                    archive.writestr("example/Outer$Inner.class", b"fixture")
                digest = hashlib.sha256((root / name).read_bytes()).hexdigest()
                manifest["jars"].append({"path": name, "sha256": digest})
            found = tool["providers"](root, manifest, requests)
            self.assertEqual(found["example.Outer$Inner"], {"a.jar", "b.jar"})
            self.assertFalse(found["example.Missing"])
            (root / "b.jar").write_bytes(b"changed")
            with self.assertRaisesRegex(ValueError, "Inventory mismatch"):
                tool["providers"](root, manifest, requests)


if __name__ == "__main__":
    unittest.main()
