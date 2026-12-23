import importlib.util
from pathlib import Path
import unittest

spec = importlib.util.spec_from_file_location("publish_catalog", Path(__file__).resolve().parents[1] / "publish_catalog.py")
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)

class CatalogTest(unittest.TestCase):
    def test_only_a_later_version_replaces_the_preview_entry(self):
        current = {"schemaVersion": 1, "stable": {"versionCode": 2}, "preview": {"versionCode": 5}}
        released = {"schemaVersion": 1, "stable": None, "preview": {"versionCode": 6}}
        self.assertEqual({"schemaVersion": 1, "stable": {"versionCode": 2}, "preview": {"versionCode": 6}}, module.newer(current, released))
        self.assertIsNone(module.newer(released, released))
        self.assertIsNone(module.newer(released, current))
        self.assertEqual(6, module.newer({"schemaVersion": 1, "stable": None, "preview": None}, released)["preview"]["versionCode"])

if __name__ == "__main__":
    unittest.main()
