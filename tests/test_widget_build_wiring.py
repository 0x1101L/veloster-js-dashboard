"""Host contract tests for build and preview wiring of widget_canvas sources."""
import unittest
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


class WidgetBuildWiringTests(unittest.TestCase):
    def test_build_py_collects_widget_canvas_sources_for_dashboard(self):
        build_source = (ROOT / "scripts/build.py").read_text(encoding="utf-8")
        self.assertIn('if args.app == "dashboard":', build_source)
        self.assertIn('"engines" / "widget_canvas" / "src"', build_source)
        engine_files = sorted((ROOT / "engines/widget_canvas/src").rglob("*.java"))
        self.assertGreaterEqual(len(engine_files), 29)
        canvas = ROOT / "engines/widget_canvas/src/com/veloster/dashboard/engine/canvas"
        self.assertEqual(list(canvas.glob("*.java")), [])
        for package in ("core", "material", "style", "widget", "renderer", "plugins", "tree", "layout", "screen"):
            self.assertTrue(list((canvas / package).glob("*.java")), package)
        self.assertFalse((ROOT / "shared/src/com/veloster/dashboard/widget").exists())
        for path in engine_files:
            contents = path.read_text(encoding="utf-8")
            self.assertNotRegex(contents, r"import\s+com\.veloster\.dashboard\.(theme|vehicle|view)(?:\.|;)")
            self.assertNotIn("clipPath", contents)

    def test_preview_tools_collect_widget_adapters_and_engine_sources(self):
        for rel in ("tools/js_ui_preview.py", "tools/layout_editor_preview.py"):
            source = (ROOT / rel).read_text(encoding="utf-8")
            self.assertNotIn("shared/src/com/veloster/dashboard/widget", source)
            self.assertIn("apps/dashboard/src/main/java/com/veloster/dashboard/view/widget", source)
            self.assertIn("engines/widget_canvas/src", source)


if __name__ == "__main__":
    unittest.main()
