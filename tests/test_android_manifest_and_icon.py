import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
FG_XML = ROOT / "android" / "app" / "src" / "main" / "res" / "drawable" / "ic_launcher_foreground.xml"
MANIFEST_XML = ROOT / "android" / "app" / "src" / "main" / "AndroidManifest.xml"
ANDROID_NS = "{http://schemas.android.com/apk/res/android}"


class TestAndroidManifestAndIcon(unittest.TestCase):
    def test_white_bg_and_centered_blue_cutlery_icon(self):
        bg_tree = ET.parse(ROOT / "android" / "app" / "src" / "main" / "res" / "drawable" / "ic_launcher_background.xml")
        bg_path = bg_tree.find(".//path")
        self.assertIsNotNone(bg_path)
        self.assertEqual(bg_path.get(f"{ANDROID_NS}fillColor"), "#F8FAFC")

        fg_tree = ET.parse(FG_XML)
        paths = fg_tree.findall(".//path")
        self.assertGreaterEqual(len(paths), 2)
        for p in paths:
            self.assertEqual(p.get(f"{ANDROID_NS}strokeColor"), "#0EA5E9")
            self.assertEqual(p.get(f"{ANDROID_NS}strokeLineCap"), "round")

    def test_quick_capture_isolated_task_affinity(self):
        tree = ET.parse(MANIFEST_XML)
        activities = tree.findall(".//activity")
        qc = next((a for a in activities if a.get(f"{ANDROID_NS}name") == ".ui.QuickCaptureActivity"), None)
        self.assertIsNotNone(qc)
        self.assertEqual(qc.get(f"{ANDROID_NS}launchMode"), "singleInstance")
        self.assertEqual(qc.get(f"{ANDROID_NS}taskAffinity"), "com.chileisha.diet.quickcapture")

    def test_foreground_service_declared_and_used(self):
        manifest_text = MANIFEST_XML.read_text(encoding="utf-8")
        self.assertIn("android.permission.FOREGROUND_SERVICE", manifest_text)
        self.assertIn("android.permission.FOREGROUND_SERVICE_DATA_SYNC", manifest_text)
        self.assertIn("androidx.work.impl.foreground.SystemForegroundService", manifest_text)
        self.assertIn('android:foregroundServiceType="dataSync"', manifest_text)

        worker_text = (ROOT / "android" / "app" / "src" / "main" / "java" / "com" / "chileisha" / "diet" / "worker" / "MealUploadWorker.kt").read_text(encoding="utf-8")
        self.assertIn("setForeground(", worker_text)
        self.assertIn("setExpedited(", worker_text)


if __name__ == "__main__":
    unittest.main()
