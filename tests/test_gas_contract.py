import re
import unittest
from pathlib import Path

GAS_FILE = Path(__file__).resolve().parents[1] / "gas" / "doGet.gs"


class TestGasContract(unittest.TestCase):
    def setUp(self):
        self.src = GAS_FILE.read_text(encoding="utf-8")

    def test_lazy_drive_folder_lookup_only_when_photos_exist(self):
        # DriveApp.getFolderById must NOT be called unconditionally before iterating photos
        do_post_match = re.search(r"function doPost\(e\)\s*\{(.*?)^function ", self.src, re.S | re.M)
        self.assertIsNotNone(do_post_match, "doPost function not found")
        do_post_body = do_post_match.group(1)

        # Ensure DriveApp.getFolderById is guarded by photos.length > 0 (or inside if (photos.length > 0))
        folder_pos = do_post_body.find("DriveApp.getFolderById")
        photos_guard_pos = do_post_body.find("photos.length > 0")
        self.assertGreater(photos_guard_pos, -1, "Missing photos.length > 0 guard for DriveApp")
        self.assertGreater(folder_pos, photos_guard_pos, "DriveApp.getFolderById must be inside photos.length > 0 guard")

    def test_has_authorize_helper_with_drive_write(self):
        self.assertIn("function authorize()", self.src, "Missing authorize() helper for Drive OAuth consent")
        auth_match = re.search(r"function authorize\(\)\s*\{(.*?)\}", self.src, re.S)
        self.assertIsNotNone(auth_match)
        self.assertIn("createFile", auth_match.group(1), "authorize() must call createFile to request full drive write scope")

    def test_incremental_since_and_delete_action(self):
        self.assertIn("e.parameter.since", self.src, "doGet must support ?since=YYYY-MM-DD incremental sync")
        self.assertIn("action === 'delete'", self.src, "doPost must support action === 'delete' to remove cloud records")
        self.assertIn("deleteRows", self.src, "delete action must delete matched rows from sheet")


if __name__ == "__main__":
    unittest.main()
