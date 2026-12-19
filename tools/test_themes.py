"""Check that appearance stays in the catalog and each scene ships with its artwork."""
from pathlib import Path
import json
import re
import unittest

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "app/src/main/java/dev/gaurav/tasks"
IMAGES = ROOT / "app/src/main/res/drawable-nodpi"


class ThemeBoundaries(unittest.TestCase):
    def test_components_use_roles_instead_of_world_specific_code(self):
        # Adding a world must not add branches or colours to screen code.
        forbidden = re.compile(
            r"\bWorld\.[A-Z_]{2,}\b|\bColor\(\s*0[xX]|\bR\.drawable\.[\w]+_(?:day|night)\b"
        )
        for file in SRC.glob("*.kt"):
            if file.name == "ThemeCatalog.kt":
                continue
            with self.subTest(file=file.name):
                self.assertNotRegex(file.read_text(encoding="utf-8"), forbidden)

    def test_bundled_scenes_have_a_source_and_a_catalog_entry(self):
        catalog = (SRC / "ThemeCatalog.kt").read_text(encoding="utf-8")
        assets = {file.stem for file in IMAGES.glob("*.webp")}
        self.assertTrue(assets)
        self.assertSetEqual(set(re.findall(r"\bArt\.(\w+)", catalog)), assets)
        for asset in sorted(assets):
            with self.subTest(art=asset):
                sidecar = ROOT / "docs/artwork" / (asset + ".webp.json")
                source = json.loads(sidecar.read_text(encoding="utf-8"))
                self.assertTrue(source.get("prompt") or source.get("origin"))


if __name__ == "__main__":
    unittest.main()
