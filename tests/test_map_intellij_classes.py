import hashlib
from pathlib import Path
import runpy
import shutil
import subprocess
import sys
import tempfile
import unittest
import zipfile

scripts = Path(__file__).resolve().parents[1] / "script"
sys.path.insert(0, str(scripts))
try:
    tool = runpy.run_path(str(scripts / "map-intellij-classes"))
finally:
    sys.path.pop(0)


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

    @unittest.skipUnless(shutil.which("javac"), "Requires a JDK")
    def test_exact_member_signatures_and_distinct_statuses(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            (root / "Example.java").write_text("""
                public class Example {
                    public static final long VERSION = 123456789012345L;
                    public int value(int source) { return source; }
                    private static String value(String source) { return source; }
                }
            """)
            subprocess.run(["javac", "--release", "17", "Example.java"], cwd=root, check=True)
            with zipfile.ZipFile(root / "build.jar", "w") as archive:
                archive.write(root / "Example.class", "Example.class")
            digest = hashlib.sha256((root / "build.jar").read_bytes()).hexdigest()
            manifest = {
                "schema_version": 1,
                "product": {"buildNumber": "TEST"},
                "jars": [{"path": "build.jar", "sha256": digest}],
            }
            requests = [
                dict(zip(("class", "kind", "name", "descriptor"), request))
                for request in (
                    ("Example", "field", "VERSION", "J"),
                    ("Example", "method", "value", "(I)I"),
                    ("Example", "method", "value", "(Ljava/lang/String;)Ljava/lang/String;"),
                    ("Example", "method", "value", "()V"),
                    ("Missing", "method", "value", "()V"),
                )
            ]
            rows = {tuple(row[1:5]): row[5:] for row in tool["member_provider_rows"](root, manifest, requests)}
            self.assertEqual(rows[("Example", "field", "VERSION", "J")], ("declared", "build.jar", "build.jar:0x0019"))
            self.assertEqual(rows[("Example", "method", "value", "(I)I")], ("declared", "build.jar", "build.jar:0x0001"))
            self.assertEqual(rows[("Example", "method", "value", "(Ljava/lang/String;)Ljava/lang/String;")][-1], "build.jar:0x000a")
            self.assertEqual(rows[("Example", "method", "value", "()V")], ("not_declared", "build.jar", ""))
            self.assertEqual(rows[("Missing", "method", "value", "()V")], ("class_missing", "", ""))

    @unittest.skipUnless(shutil.which("javac"), "Requires a JDK")
    def test_member_ancestors_cross_jars_without_claiming_vm_visibility(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            (root / "Example.java").write_text("""
                interface Contract { default int marker() { return 7; } }
                class Base { protected Base(int seed) {} private int helper() { return 4; } }
                class Child extends Base implements Contract { Child() { super(5); } }
            """)
            subprocess.run(["javac", "--release", "17", "Example.java"], cwd=root, check=True)
            jars = []
            for name in ("Child", "Base", "Contract"):
                jar = root / (name + ".jar")
                with zipfile.ZipFile(jar, "w") as archive:
                    archive.write(root / (name + ".class"), name + ".class")
                jars.append({"path": jar.name, "sha256": hashlib.sha256(jar.read_bytes()).hexdigest()})
            manifest = {"schema_version": 1, "product": {"buildNumber": "TEST"}, "jars": jars}
            requests = [{"class": "Child", "kind": "method", "name": name, "descriptor": descriptor}
                        for name, descriptor in (("marker", "()I"), ("helper", "()I"),
                                                 ("<init>", "(I)V"), ("missing", "()I"))]
            rows = {row[3]: row[5:] for row in tool["ancestor_provider_rows"](root, manifest, requests)}
            self.assertEqual(rows["marker"], ("ancestor_declaration", "Child.jar", "Contract@Contract.jar:0x0001"))
            self.assertEqual(rows["helper"], ("ancestor_declaration", "Child.jar", "Base@Base.jar:0x0002"))
            self.assertEqual(rows["<init>"], ("not_declared", "Child.jar", ""))
            self.assertEqual(rows["missing"], ("incomplete_ancestry", "Child.jar", ""))


if __name__ == "__main__":
    unittest.main()
