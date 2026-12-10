"""Offline checks for a reproducible, non-executing distribution inventory."""
import hashlib
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from zipfile import ZipFile

SCRIPT = Path(__file__).resolve().parents[1] / "script" / "inventory-intellij"


class DistributionInventory(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.root = Path(temporary.name)
        self.install = self.root / "Test IDE"
        self.install.mkdir()
        self.info = {
            "name": "Example IDE", "version": "2025.2", "buildNumber": "252.42", "productCode": "EX",
            "launch": [{"os": "Linux", "arch": "x86_64", "javaExecutablePath": "jbr/bin/java",
                        "additionalJvmArguments": ["-Dunused=true"]}],
        }
        self.output = self.root / "manifest.json"

    def run_tool(self, *args, succeeds=True):
        result = subprocess.run([sys.executable, SCRIPT, *args], capture_output=True, text=True)
        if succeeds:
            self.assertEqual(result.returncode, 0, result.stderr)
        else:
            self.assertEqual(result.returncode, 2, result.stderr)
            self.assertNotIn("Traceback", result.stderr)
            self.assertEqual(result.stdout, "")
        return result

    def write_info(self, path):
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(json.dumps(self.info), encoding="utf-8")

    def test_platform_and_plugin_paths_and_fingerprints(self):
        plugin = "plugins/sample/lib/shared.jar"
        self.info["layout"] = [
            {"kind": "plugin", "name": "example.plugin", "classPath": [plugin]},
            {"kind": "moduleV2", "name": "example.module", "classPath": [plugin.replace("/", "\\")]},
            {"kind": "pluginAlias", "name": "example.alias"},
        ]
        self.write_info(self.install / "product-info.json")
        jar = self.install / plugin
        jar.parent.mkdir(parents=True)
        with ZipFile(jar, "w") as archive:
            archive.writestr("META-INF/plugin.xml", "<idea-plugin/>")
            archive.writestr("example/Main.class", b"uninterpreted")
        payload = jar.read_bytes()
        platform = self.install / "lib/modules/shared.jar"
        platform.parent.mkdir(parents=True)
        platform.write_bytes(payload)
        (platform.parent / "unrelated.txt").write_text("ignored")
        data = self.run_tool(self.install).stdout
        self.run_tool(self.install, "--output", self.output)
        self.assertEqual(data, self.output.read_text(encoding="utf-8"))
        self.assertNotIn(str(self.install), data)
        manifest = json.loads(data)
        self.assertEqual(manifest["schema_version"], 1)
        self.assertEqual(manifest["product"]["launch"], [
            {"os": "Linux", "arch": "x86_64", "javaExecutablePath": "jbr/bin/java"}
        ])
        first, second = manifest["jars"]
        self.assertEqual(first["path"], "lib/modules/shared.jar")
        self.assertEqual(first["scope"], "platform")
        self.assertIsNone(first["plugin"])
        self.assertEqual(first["providers"], [])
        self.assertEqual(second["path"], plugin)
        self.assertEqual(second["scope"], "plugin")
        self.assertEqual(second["plugin"], "sample")
        self.assertEqual(second["providers"], [
            {"kind": "moduleV2", "name": "example.module"},
            {"kind": "plugin", "name": "example.plugin"},
        ])
        for row in (first, second):
            self.assertEqual(row["size"], len(payload))
            self.assertEqual(row["sha256"], hashlib.sha256(payload).hexdigest())
        platform.write_bytes(b"changed")
        updated = json.loads(self.run_tool(self.install).stdout)["jars"]
        self.assertNotEqual(updated[0]["sha256"], first["sha256"])
        self.assertEqual(updated[1], second)

    def test_macos_bundle_and_contents_match(self):
        contents = self.install / "Contents"
        self.write_info(contents / "Resources/product-info.json")
        (contents / "example.JAR").write_bytes(b"jar")
        (self.install / "outside.jar").write_bytes(b"outside")
        data = self.run_tool(self.install).stdout
        self.assertEqual(data, self.run_tool(contents).stdout)
        self.assertEqual([row["path"] for row in json.loads(data)["jars"]], ["example.JAR"])

    def test_does_not_follow_links(self):
        self.write_info(self.install / "product-info.json")
        outside = self.root / "outside"
        outside.mkdir()
        (outside / "example.jar").write_bytes(b"outside")
        (self.install / "lib").symlink_to(outside, target_is_directory=True)
        (self.install / "linked.jar").symlink_to(outside / "example.jar")
        result = json.loads(self.run_tool(self.install).stdout)
        self.assertEqual(result["skipped"], ["lib", "linked.jar"])
        self.assertEqual(result["jars"], [])

    def test_invalid_metadata_and_output_do_not_modify_installation(self):
        self.run_tool(self.install, succeeds=False)
        path = self.install / "product-info.json"
        for invalid in ("{", "{}", "[]", json.dumps(dict(self.info, layout=[{"classPath": "x"}]))):
            path.write_text(invalid, encoding="utf-8")
            self.run_tool(self.install, "--output", self.output, succeeds=False)
            self.assertFalse(self.output.exists())
        self.write_info(path)
        self.run_tool(self.install, "--output", path, succeeds=False)
        self.assertEqual(json.loads(path.read_text(encoding="utf-8")), self.info)


if __name__ == "__main__":
    unittest.main()
