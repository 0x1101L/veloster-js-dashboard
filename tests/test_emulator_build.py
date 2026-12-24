import sys
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "scripts"))
import build_emulator_apk as emulator


class EmulatorBuildTest(unittest.TestCase):
    def test_changes_apply_to_a_copy_only(self):
        client = ROOT / emulator.APP / "vehicle/VehicleDataClient.java"
        before = client.read_bytes()
        with tempfile.TemporaryDirectory() as folder:
            tree = Path(folder)
            emulator.prepare(tree)
            manifest = (tree / "app/AndroidManifest.xml").read_text(encoding="utf-8")
            self.assertIn('package="com.veloster.dashboard.emulator"', manifest)
            self.assertNotIn("uses-library", manifest)
            self.assertIn("made-up driving", (tree / emulator.APP / "vehicle/VehicleDataClient.java").read_text(encoding="utf-8"))
        self.assertEqual(client.read_bytes(), before)

    def test_vehicle_build_never_reads_the_emulator_client(self):
        self.assertNotIn("emulator", (ROOT / "scripts/build.py").read_text(encoding="utf-8"))


if __name__ == "__main__":
    unittest.main()
