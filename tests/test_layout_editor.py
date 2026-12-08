"""Tests for the isolated Dashboard layout editor model and renderer path."""
import json
import base64
import hashlib
import re
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
import sys
sys.path.insert(0, str(ROOT / "tools"))
from layout_editor_runtime import LayoutEditorModel, _parse_value, _safe_json_path
from layout_schema_validation import SchemaValidationError, _assert_supported_keywords, validate_role
from layout_editor_host import _document
from migrate_graph_text_ids import migrate
from migrate_overview_text_ids import migrate as migrate_overview
from layout_text_elements import CONNECTED, overview_instances


class LayoutEditorModelTests(unittest.TestCase):
    def test_named_renderer_text_is_registered(self):
        # Literal IDs and explicitly composed bases must have editor entries.
        files = (
            ROOT / "apps/dashboard/src/main/java/com/veloster/dashboard/view/f1/ClusterRenderer.java",
            ROOT / "apps/dashboard/src/main/java/com/veloster/dashboard/view/f1/JsClusterRenderer.java",
            ROOT / "apps/dashboard/src/main/java/com/veloster/dashboard/view/performance/PerformanceRenderer.java",
            ROOT / "apps/dashboard/src/main/java/com/veloster/dashboard/view/performance/JsPerformanceRenderer.java",
            ROOT / "apps/dashboard/src/0x1101L/java/com/veloster/dashboard/debugger/view/JsDiagnosticsRenderer.java",
            ROOT / "apps/dashboard/src/main/java/com/veloster/dashboard/view/graph/GraphRenderer.java",
            ROOT / "apps/dashboard/src/main/java/com/veloster/dashboard/view/gauge/GaugeRenderer.java",
            ROOT / "apps/dashboard/src/main/java/com/veloster/dashboard/view/gauge/JsGaugeRenderer.java",
            ROOT / "apps/dashboard/src/main/java/com/veloster/dashboard/view/overview/OverviewCardRenderer.java",
            ROOT / "apps/dashboard/src/main/java/com/veloster/dashboard/view/MediaBar.java",
        )
        registered = set(CONNECTED)
        for file in files:
            for identity in re.findall(r'"((?:f1|diagnostics|performance|shell|gauges|graphs|overview)\.[a-z0-9_.]+)"', file.read_text()):
                if identity.endswith(".") or identity == "overview.card.standard":
                    continue
                self.assertTrue(identity in registered or any(item.startswith(identity + ".") for item in registered),
                                f"{file.name}: text ID {identity} is missing from the editor")

    def test_all_renderer_literal_text_ids_are_registered_or_explicitly_dynamic(self):
        roots = (ROOT / "apps/dashboard/src/main/java/com/veloster/dashboard/view",
                 ROOT / "apps/dashboard/src/0x1101L/java/com/veloster/dashboard/debugger/view")
        registered = set(CONNECTED)
        dynamic_bases = (
            "diagnostics.bindings.source.", "diagnostics.lighting.switch.mode.",
            "diagnostics.vehicle.signal.", "gauges.instance.", "gauges.kind.",
            "graphs.instance.", "overview.card.", "overview.instance.",
            "overview.signal.", "performance.pedal.", "performance.temperature.",
            "performance.tire.", "settings.wallpaper.item", "shell.media.compact.transport.",
            "shell.media.transport.", "shell.menu.",
        )
        for root in roots:
            for file in root.rglob("*.java"):
                identities = re.findall(
                    r'"((?:settings|diagnostics|performance|shell|gauges|graphs|overview|f1)\.[A-Za-z0-9_.]+)"',
                    file.read_text(encoding="utf-8"))
                for identity in identities:
                    if identity == "overview.card.standard":
                        continue  # Scope name, resolved through the scope editor.
                    if identity in ("settings.row.", "settings.back", "settings.apply", "settings.preview"):
                        continue  # Interaction ID prefix, not a text ID.
                    if identity in registered or any(item.startswith(identity + ".") for item in registered):
                        continue
                    self.assertTrue(any(identity.startswith(base) for base in dynamic_bases),
                                    f"{file.relative_to(ROOT)}: unregistered literal text ID {identity}")

    def test_overview_card_options_remain_available_after_signal_changes(self):
        entries = overview_instances([{"id": "custom", "source": 7}])
        for item in ("value", "unit", "value.front_left", "value.left", "value.cluster", "label.tcs", "unit.range"):
            self.assertIn("overview.instance.custom." + item, entries)
        self.assertNotIn("overview.instance.custom.label.front_left", entries)

    def test_wallpaper_names_have_separate_styles_with_shared_inheritance(self):
        self.model.inspect = lambda _: {"wallpaperItems": [{"id": "f1_2_blue", "name": "Blue"},
                                                          {"id": "original:color", "name": "Original"}]}
        self.model.load("f1_2", "fonts")
        self.model.set_property(("textStyles", "scopes", "settings.wallpaper.item", "weight"), 700)
        blue = "settings.wallpaper.item.w_" + hashlib.sha256(b"f1_2_blue").hexdigest() + ".title"
        original = "settings.wallpaper.item.w_" + hashlib.sha256(b"original:color").hexdigest() + ".title"
        self.model.set_property(("textStyles", "elements", blue, "sizeScale"), 120)
        self.model.load("f1_2", "settings")
        root = json.loads(base64.b64decode(_document(self.model).split("\t")[4]))
        def collect(node):
            return [node] + [item for child in node["children"] for item in collect(child)]
        nodes = {tuple(node["path"]): node for node in collect(root)}
        base = ("$fonts", "textStyles", "elements")
        self.assertEqual(nodes[(*base, blue)]["uiLabel"], "Blue (f1_2_blue) · 이름")
        self.assertEqual(nodes[(*base, blue, "sizeScale")]["appliedValue"], 120)
        self.assertEqual(nodes[(*base, blue, "weight")]["appliedValue"], 700)
        self.assertEqual(nodes[(*base, original, "weight")]["appliedValue"], 700)
        self.assertEqual(nodes[(*base, original, "sizeScale")]["appliedValue"], 100)

    def test_overview_id_migration_requires_explicit_handling_of_ambiguous_cards(self):
        original = {"textStyles": {"elements": {"overview.card.tire_pressure.value.0": {"weight": 700},
                                                 "overview.card.dct_temperature.value.0": {"weight": 500},
                                                 "overview.instance.example.value.0": {"sizeScale": 90}}}}
        result, changes, unresolved = migrate_overview(original)
        self.assertEqual(result["textStyles"]["elements"]["overview.card.tire_pressure.value.front_left"], {"weight": 700})
        self.assertEqual(len(changes), 1)
        self.assertEqual(len(unresolved), 2)
        self.assertIn("overview.card.tire_pressure.value.0", original["textStyles"]["elements"])
        with self.assertRaises(ValueError):
            migrate_overview({"textStyles": {"elements": {"overview.card.tire_pressure.value.0": {"weight": 700},
                                                           "overview.card.tire_pressure.value.front_left": {"weight": 500}}}})
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory(prefix="layout-editor-model-")
        self.addCleanup(self.temp.cleanup)
        self.work = Path(self.temp.name)
        self.source = self.work / "source-assets"
        shutil.copytree(ROOT / "apps/dashboard/src/0x1101L/assets", self.source)
        self.source_bytes = (self.source / "themes/f1_2/layouts/overview.json").read_bytes()
        self.model = LayoutEditorModel(self.source, self.work / "assets")

    def use_font_inheritance_fixture(self):
        parent = self.model.working_assets / "themes/f1_2/fonts.json"
        document = json.loads(parent.read_text())
        document["textStyles"]["elements"]["f1.speed.value"].pop("fontId", None)
        parent.write_text(json.dumps(document))
        target = self.model.working_assets / "themes/f1_2_optics/fonts.json"
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(json.dumps(document))
        manifest_path = self.model.working_assets / "themes/f1_2_optics/manifest.json"
        manifest = json.loads(manifest_path.read_text())
        manifest["files"]["fonts"] = "fonts.json"
        manifest_path.write_text(json.dumps(manifest))
        self.model.source_versions[Path("themes/f1_2/fonts.json")] = (
            self.source / "themes/f1_2/fonts.json").read_bytes()
        self.model.source_versions[Path("themes/f1_2_optics/fonts.json")] = None

    def test_shell_shows_inherited_dock_and_footer_controls_from_components(self):
        self.model.load("f1_2_optics", "shell")
        payload = _document(self.model).split("\t")
        root = json.loads(base64.b64decode(payload[4]))
        def collect(node):
            return [node] + [item for child in node["children"] for item in collect(child)]
        nodes = {tuple(node["path"]): node for node in collect(root)}
        side_menu = nodes[("shell", "sideMenuBar")]
        dock_menu = next(child for child in side_menu["children"] if child.get("uiLabel") == "독 설정")
        self.assertEqual([child["path"] for child in dock_menu["children"]], [
            ["$components", "surfaceStyles", "navigationDock"],
            ["$components", "surfaceBlur", "navigationDock"],
        ] + [["$components", "surfaceMaterials", "navigationDock", name]
             for name in ("cornerShape", "chamferCorners", "radius", "topAlpha", "bottomAlpha", "highlight", "shadow")])
        corners = nodes[("$components", "surfaceMaterials", "navigationDock", "chamferCorners")]
        self.assertEqual([child["path"][-1] for child in corners["children"]],
                         ["topLeft", "topRight", "bottomRight", "bottomLeft"])
        self.assertEqual(self.model.role, "shell")
        self.assertEqual(nodes[("$components", "mediaFooter", "containerVisible")]["owner"], "f1_2")
        self.assertEqual(nodes[("$components", "surfaceStyles", "navigationDock")]["value"], "flat")
        self.assertEqual(nodes[("$components", "surfaceBlur", "navigationDock")]["value"], 12)
        self.model.load("f1_2_optics", "components")
        self.model.set_property(("mediaFooter", "containerVisible"), False)
        self.model.set_property(("surfaceMaterials", "navigationDock", "radius"), 12)
        self.model.load("f1_2_optics", "shell")
        self.assertTrue(self.model.dirty)
        updated = json.loads(base64.b64decode(_document(self.model).split("\t")[4]))
        edited = {tuple(node["path"]): node for node in collect(updated)}
        self.assertEqual(edited[("$components", "surfaceMaterials", "navigationDock", "radius")]["value"], 12)
        self.assertFalse(json.loads((self.model.working_assets / "themes/f1_2_optics/components.json").read_text())["mediaFooter"]["containerVisible"])
        self.assertNotIn("mediaFooter", json.loads((self.source / "themes/f1_2_optics/components.json").read_text()))

    def test_connected_typography_is_exposed_in_its_page_and_resets_per_property(self):
        def nodes_for(role):
            self.model.load("f1_2_optics", role)
            root = json.loads(base64.b64decode(_document(self.model).split("\t")[4]))
            def collect(node):
                return [node] + [item for child in node["children"] for item in collect(child)]
            return {tuple(node["path"]): node for node in collect(root)}

        self.use_font_inheritance_fixture()
        self.model.load("f1_2_optics", "fonts")
        f1 = nodes_for("f1")
        self.assertEqual(self.model.role, "f1")
        self.assertIn(("$fonts", "textStyles", "scopes", "f1", "fontId"), f1)
        speed = ("$fonts", "textStyles", "elements", "f1.speed.value", "fontId")
        self.assertFalse(f1[speed]["present"])
        self.assertEqual(f1[speed]["appliedValue"], "pretendard")
        self.assertIn("inter_mono", f1[speed]["enum"])
        self.assertIn("pretendard", f1[speed]["enum"])

        unit = ("$fonts", "textStyles", "elements", "f1.speed.unit", "fontId")
        self.assertFalse(f1[unit]["present"])
        self.model.load("f1_2_optics", "fonts")
        self.model.set_property(("textStyles", "elements", "f1.speed.unit", "fontId"), "inter_mono")
        self.model.set_property(("textStyles", "elements", "f1.speed.unit", "sizeScale"), 110)
        self.model.set_property(("textStyles", "scopes", "f1", "weight"), 600)
        self.model.reset_property(("textStyles", "elements", "f1.speed.unit", "fontId"))
        self.model.save("f1_2_optics")
        result = nodes_for("f1")
        self.assertFalse(result[unit]["present"])
        self.assertEqual(result[("$fonts", "textStyles", "elements", "f1.speed.unit", "sizeScale")]["value"], 110)
        self.assertEqual(result[("$fonts", "textStyles", "scopes", "f1", "weight")]["value"], 600)
        self.assertEqual(result[speed]["appliedValue"], "pretendard")
        self.assertIn(("$fonts", "textStyles", "elements", "shell.clock.top", "fontId"), nodes_for("shell"))
        self.assertIn(("$fonts", "textStyles", "elements", "overview.signal.0.value", "fontId"), nodes_for("overview"))
        self.assertIn(("$fonts", "textStyles", "elements", "graphs.instance.graph_1.value", "fontId"), nodes_for("graphs"))
        self.assertIn(("$fonts", "textStyles", "elements", "diagnostics.tab.carplay", "fontId"), nodes_for("diagnostics"))
        settings = nodes_for("settings")
        self.assertIn(("$fonts", "textStyles", "scopes", "settings", "fontId"), settings)
        self.assertIn(("$fonts", "textStyles", "elements", "settings.ui.title", "fontId"), settings)
        self.assertIn(("$fonts", "textStyles", "elements", "settings.ui.row.menu_position.value", "sizeScale"), settings)
        self.assertIn(("$fonts", "textStyles", "elements", "settings.ui.section.menu", "fontId"), settings)
        self.assertIn(("$fonts", "textStyles", "elements", "settings.overview_order.hint", "fontId"), settings)
        self.assertIn(("$fonts", "textStyles", "elements", "settings.menu_position.message", "fontId"), settings)
        self.assertIn(("$fonts", "textStyles", "elements", "settings.theme.row.theme_f1_2.title", "weight"), settings)
        performance = nodes_for("performance")
        self.assertIn(("$fonts", "textStyles", "elements", "performance.temperature.oil.value", "sizeScale"), performance)
        self.assertIn(("$fonts", "textStyles", "elements", "performance.speed.value", "fontId"), performance)
        gauges = nodes_for("gauges")
        self.assertIn(("$fonts", "textStyles", "scopes", "gauges.kind.round", "fontId"), gauges)
        self.assertIn(("$fonts", "textStyles", "scopes", "gauges.instance.gauge_1", "sizeScale"), gauges)
        self.assertIn(("$fonts", "textStyles", "elements", "gauges.instance.gauge_1.value", "fontId"), gauges)

    def test_graph_id_migration_preserves_individual_styles_and_rejects_conflicts(self):
        original = {"textStyles": {"elements": {"graphs.slot.0.value": {"weight": 700},
                                                   "graphs.slot.1.value": {"sizeScale": 125}}}}
        migrated, changes = migrate(original)
        self.assertEqual(len(changes), 2)
        self.assertEqual(migrated["textStyles"]["elements"]["graphs.instance.graph_1.value"], {"weight": 700})
        self.assertIn("graphs.slot.0.value", original["textStyles"]["elements"])
        semantic, _ = migrate({"textStyles": {"elements": {"graphs.slot.0.axis.0": {"weight": 700},
            "graphs.instance.graph_1.time.2": {"sizeScale": 110}, "graphs.period.0": {"weight": 500}}}})
        ids = semantic["textStyles"]["elements"]
        self.assertEqual(ids["graphs.instance.graph_1.axis.max"], {"weight": 700})
        self.assertEqual(ids["graphs.instance.graph_1.time.now"], {"sizeScale": 110})
        self.assertEqual(ids["graphs.period.one_minute"], {"weight": 500})
        original["textStyles"]["elements"]["graphs.instance.graph_1.value"] = {"weight": 400}
        with self.assertRaises(ValueError):
            migrate(original)

    def test_graph_id_migration_cli_backups_and_refuses_conflict(self):
        path = self.work / "fonts.json"
        raw = b'{"textStyles":{"elements":{"graphs.slot.0.value":{"weight":700}}}}'
        path.write_bytes(raw)
        script = ROOT / "tools/migrate_graph_text_ids.py"
        check = subprocess.run([sys.executable, str(script), "--check", str(path)], capture_output=True, text=True)
        self.assertEqual(check.returncode, 0, check.stderr)
        self.assertEqual(path.read_bytes(), raw)
        applied = subprocess.run([sys.executable, str(script), "--apply", str(path)], capture_output=True, text=True)
        self.assertEqual(applied.returncode, 0, applied.stderr)
        self.assertEqual(path.with_name(path.name + ".before-graph-id-migration").read_bytes(), raw)
        self.assertEqual(json.loads(path.read_text())["textStyles"]["elements"]["graphs.instance.graph_1.value"]["weight"], 700)
        conflict = self.work / "conflict.json"
        original = b'{"textStyles":{"elements":{"graphs.slot.0.value":{"weight":700},"graphs.instance.graph_1.value":{"weight":400}}}}'
        conflict.write_bytes(original)
        failed = subprocess.run([sys.executable, str(script), "--apply", str(conflict)], capture_output=True, text=True)
        self.assertNotEqual(failed.returncode, 0)
        self.assertEqual(conflict.read_bytes(), original)
        self.assertFalse(conflict.with_name(conflict.name + ".before-graph-id-migration").exists())

    def test_graph_id_migration_cli_is_idempotent_and_preserves_original_backup(self):
        path = self.work / "fonts.json"
        raw = b'{"textStyles":{"elements":{"graphs.slot.0.value":{"weight":700}}}}'
        path.write_bytes(raw)
        script = ROOT / "tools/migrate_graph_text_ids.py"
        applied = subprocess.run([sys.executable, str(script), "--apply", str(path)], capture_output=True, text=True)
        self.assertEqual(applied.returncode, 0, applied.stderr)
        migrated = path.read_bytes()
        backup = path.with_name(path.name + ".before-graph-id-migration")
        self.assertEqual(backup.read_bytes(), raw)
        rerun = subprocess.run([sys.executable, str(script), "--apply", str(path)], capture_output=True, text=True)
        self.assertEqual(rerun.returncode, 0, rerun.stderr)
        self.assertEqual(path.read_bytes(), migrated)
        self.assertEqual(backup.read_bytes(), raw)

    def test_overview_id_migration_cli_keeps_all_inputs_unchanged_on_ambiguity(self):
        path = self.work / "fonts.json"
        raw = b'{"textStyles":{"elements":{"overview.card.tire_pressure.value.0":{"weight":700},"overview.instance.example.value.0":{"sizeScale":90}}}}'
        path.write_bytes(raw)
        script = ROOT / "tools/migrate_overview_text_ids.py"
        failed = subprocess.run([sys.executable, str(script), "--apply", str(path)], capture_output=True, text=True)
        self.assertNotEqual(failed.returncode, 0)
        self.assertEqual(path.read_bytes(), raw)
        self.assertFalse(path.with_name(path.name + ".before-overview-id-migration").exists())

    def test_overview_id_migration_cli_check_is_read_only_and_apply_rerun_is_safe(self):
        path = self.work / "fonts.json"
        raw = b'{"textStyles":{"elements":{"overview.card.tire_pressure.value.0":{"weight":700}}}}'
        path.write_bytes(raw)
        script = ROOT / "tools/migrate_overview_text_ids.py"
        check = subprocess.run([sys.executable, str(script), "--check", str(path)], capture_output=True, text=True)
        self.assertEqual(check.returncode, 0, check.stderr)
        self.assertEqual(path.read_bytes(), raw)
        self.assertFalse(path.with_name(path.name + ".before-overview-id-migration").exists())
        applied = subprocess.run([sys.executable, str(script), "--apply", str(path)], capture_output=True, text=True)
        self.assertEqual(applied.returncode, 0, applied.stderr)
        migrated = path.read_bytes()
        backup = path.with_name(path.name + ".before-overview-id-migration")
        self.assertEqual(backup.read_bytes(), raw)
        rerun = subprocess.run([sys.executable, str(script), "--apply", str(path)], capture_output=True, text=True)
        self.assertEqual(rerun.returncode, 0, rerun.stderr)
        self.assertEqual(path.read_bytes(), migrated)
        self.assertEqual(backup.read_bytes(), raw)

    def test_migration_cli_stages_all_inputs_before_writing_any(self):
        script = ROOT / "tools/migrate_graph_text_ids.py"
        first = self.work / "first.json"
        second = self.work / "second.json"
        first_raw = b'{"textStyles":{"elements":{"graphs.slot.0.value":{"weight":700}}}}'
        second_raw = b'{"textStyles":{"elements":[]}}'
        first.write_bytes(first_raw)
        second.write_bytes(second_raw)
        failed = subprocess.run([sys.executable, str(script), "--apply", str(first), str(second)],
                                capture_output=True, text=True)
        self.assertNotEqual(failed.returncode, 0)
        self.assertEqual(first.read_bytes(), first_raw)
        self.assertEqual(second.read_bytes(), second_raw)
        self.assertFalse(first.with_name(first.name + ".before-graph-id-migration").exists())

    def test_migration_cli_rejects_alias_paths_that_share_a_backup(self):
        path = self.work / "fonts.json"
        raw = b'{"textStyles":{"elements":{"graphs.slot.0.value":{"weight":700}}}}'
        path.write_bytes(raw)
        alias_dir = self.work / "nested"
        alias_dir.mkdir()
        alias = alias_dir / ".." / "fonts.json"
        failed = subprocess.run([sys.executable, str(ROOT / "tools/migrate_graph_text_ids.py"),
                                 "--apply", str(path), str(alias)], capture_output=True, text=True)
        self.assertNotEqual(failed.returncode, 0)
        self.assertEqual(path.read_bytes(), raw)
        self.assertFalse(path.with_name(path.name + ".before-graph-id-migration").exists())

    def test_migration_cli_refuses_existing_backup_without_changing_any_input(self):
        first = self.work / "first.json"
        second = self.work / "second.json"
        first_raw = b'{"textStyles":{"elements":{"graphs.slot.0.value":{"weight":700}}}}'
        second_raw = b'{"textStyles":{"elements":{"graphs.slot.1.value":{"weight":500}}}}'
        first.write_bytes(first_raw)
        second.write_bytes(second_raw)
        backup = second.with_name(second.name + ".before-graph-id-migration")
        backup_raw = b"pre-existing recovery data\n"
        backup.write_bytes(backup_raw)
        failed = subprocess.run([sys.executable, str(ROOT / "tools/migrate_graph_text_ids.py"),
                                 "--apply", str(first), str(second)], capture_output=True, text=True)
        self.assertNotEqual(failed.returncode, 0)
        self.assertEqual(first.read_bytes(), first_raw)
        self.assertEqual(second.read_bytes(), second_raw)
        self.assertEqual(backup.read_bytes(), backup_raw)
        self.assertFalse(first.with_name(first.name + ".before-graph-id-migration").exists())

    def test_font_schema_accepts_partial_child_overrides(self):
        validate_role({"fontCatalog": {"pretendard": {"weights": {"700": "fonts/Bold.otf"}}},
                       "textStyles": {"elements": {"f1.speed.value": {"weight": 700}}}},
                      "fonts", ROOT)
        with self.assertRaises(SchemaValidationError):
            validate_role({"textStyles": {"elements": {"f1.speed.value": {"fontRole": "numeric"}}}},
                          "fonts", ROOT)

    def test_typography_inspector_reports_effective_value_origin_and_loaded_fallback(self):
        self.use_font_inheritance_fixture()
        self.model.load("f1_2_optics", "fonts")
        inspections = []
        def inspect(theme):
            inspections.append(theme)
            return {"resolvedFonts": {"pretendard": {"700": {
                "path": "fonts/SourceHanSansK-Regular.otf", "fallback": True, "synthetic": False}}}}
        self.model.inspect = inspect
        self.model.load("f1_2_optics", "f1")
        root = json.loads(base64.b64decode(_document(self.model).split("\t")[4]))
        def collect(node):
            return [node] + [item for child in node["children"] for item in collect(child)]
        nodes = {tuple(node["path"]): node for node in collect(root)}
        base = ("$fonts", "textStyles", "elements", "f1.speed.value")
        font = nodes[(*base, "fontId")]
        self.assertEqual(font["appliedValue"], "pretendard")
        self.assertEqual(font["appliedOrigin"], "common · f1_2_optics")
        self.assertTrue(font["fontResolution"]["fallback"])
        self.assertEqual(font["fontResolution"]["path"], "fonts/SourceHanSansK-Regular.otf")
        self.assertEqual(nodes[(*base, "weight")]["appliedValue"], 700)
        self.assertEqual(nodes[(*base, "sizeScale")]["appliedValue"], 100)
        self.assertTrue(inspections and all(theme == "f1_2_optics" for theme in inspections))

    def test_typography_preview_inspector_and_isolated_edit_share_effective_font_id(self):
        source_fonts = (self.source / "themes/f1_2/fonts.json").read_bytes()
        self.model.load("f1_2", "fonts")
        original_fonts = (self.model.working_assets / "themes/f1_2/fonts.json").read_bytes()
        path = ("textStyles", "elements", "f1.speed.value", "fontId")
        self.model.set_property(path, "inter_mono")
        self.model.inspect = lambda theme: {"resolvedFonts": {"inter_mono": {"700": {
            "path": "themes/f1_2/fonts/InterMono-Bold.otf", "fallback": False, "synthetic": False}}}}
        self.model.load("f1_2", "f1")
        root = json.loads(base64.b64decode(_document(self.model).split("\t")[4]))
        def collect(node):
            return [node] + [item for child in node["children"] for item in collect(child)]
        nodes = {tuple(node["path"]): node for node in collect(root)}
        font = nodes[("$fonts", *path)]
        self.assertEqual(font["value"], "inter_mono")
        self.assertEqual(font["appliedValue"], "inter_mono")
        self.assertFalse(font["fontResolution"]["fallback"])
        self.assertEqual(font["fontResolution"]["path"], "themes/f1_2/fonts/InterMono-Bold.otf")
        self.assertEqual(nodes[("$fonts", "textStyles", "elements", "f1.speed.value", "weight")]["appliedValue"], 700)
        self.assertEqual((self.source / "themes/f1_2/fonts.json").read_bytes(), source_fonts)
        self.assertEqual((self.model.working_assets / "themes/f1_2/fonts.json").read_bytes(), original_fonts)

    def test_custom_cards_expose_separate_text_settings_by_id(self):
        self.model.load("f1_2", "overview")
        cards = [dict(id=name, source=7, column=index, row=0, columnSpan=1, rowSpan=1)
                 for index, name in enumerate(("speed_a", "speed_b"))]
        self.model.set_property(("overview", "cards"), cards)
        root = json.loads(base64.b64decode(_document(self.model).split("\t")[4]))
        def collect(node):
            return [node] + [item for child in node["children"] for item in collect(child)]
        nodes = {tuple(node["path"]): node for node in collect(root)}
        for name in ("speed_a", "speed_b"):
            base = "overview.instance." + name
            self.assertIn(("$fonts", "textStyles", "elements", base + ".value", "fontId"), nodes)
            self.assertIn(("$fonts", "textStyles", "scopes", base, "weight"), nodes)
            note = nodes[("$fonts", "textStyles", "scopes", base, "sizeScale")]["appliedNote"]
            self.assertIn("카드 신호", note)
        self.assertIn(("$fonts", "textStyles", "scopes", "overview.card.standard", "sizeScale"), nodes)

    def test_edits_are_isolated_until_save_and_saved_to_selected_theme(self):
        self.model.load("f1_2", "overview")
        path = ("overview", "grid", "itemGapX")
        self.model.set_value(path, self.model.get_value(path) + 1)
        self.model._write_working()
        self.assertNotEqual((self.model.working_assets / "themes/f1_2/layouts/overview.json").read_bytes(),
                            self.source_bytes)
        self.assertEqual((self.source / "themes/f1_2/layouts/overview.json").read_bytes(), self.source_bytes)
        self.model.save()
        self.assertEqual((self.source / "themes/f1_2/layouts/overview.json").read_bytes(),
                         (self.model.working_assets / "themes/f1_2/layouts/overview.json").read_bytes())

    def test_radius_schema_has_positive_minimum_and_no_maximum(self):
        schema = json.loads((ROOT / "theme/schema/components.schema.json").read_text())
        cases = (
            (("material", "radius"), schema["properties"]["material"]["properties"]["radius"],
             schema["properties"]["material"]["properties"]["radius"], None),
            (("surfaceMaterials", "navigationDock", "radius"),
             schema["properties"]["surfaceMaterials"]["properties"]["navigationDock"]["properties"]["radius"],
             schema["properties"]["material"]["properties"]["radius"], "#/properties/material/properties/radius"),
        )
        for path, rule, material_rule, expected_ref in cases:
            self.model.load("f1_2", "components")
            self.assertEqual(material_rule["minimum"], 1)
            self.assertNotIn("maximum", material_rule)
            if expected_ref:
                self.assertEqual(rule.get("$ref"), expected_ref)
            else:
                self.assertEqual(rule, material_rule)
            with self.assertRaises(SchemaValidationError):
                self.model.set_property(path, 0)
            self.model.set_property(path, 300)
            validate_role(self.model.data, "components", ROOT)

    def test_shell_and_f1_radii_keep_unbounded_integer_values(self):
        for role, path in (("shell", ("shell", "frame", "cornerRadius")),
                           ("f1", ("f1Grid", "radius"))):
            self.model.load("f1_2", role)
            with self.assertRaises(SchemaValidationError):
                self.model.set_property(path, 0)
            with self.assertRaises(SchemaValidationError):
                self.model.set_property(path, -1)
            self.model.set_property(path, 300)
            validate_role(self.model.data, role, ROOT)

    def test_inherited_layout_is_materialized_as_child_override(self):
        self.model.load("f1_2_optics", "overview")
        original = self.model.get_value(("overview", "grid", "itemGapX"))
        self.model.set_value(("overview", "grid", "itemGapX"), original + 1)
        self.model._write_working()
        manifest = json.loads((self.model.working_assets / "themes/f1_2_optics/manifest.json").read_text())
        self.assertEqual(manifest["files"]["overview"], "layouts/overview.json")
        override = self.model.working_assets / "themes/f1_2_optics/layouts/overview.json"
        self.assertEqual(json.loads(override.read_text()), {"overview": {"grid": {"itemGapX": original + 1}}})
        self.assertEqual(self.model.owner(("overview", "grid", "itemGapY")), "f1_2")

    def test_reset_sidebar_width_removes_only_child_override(self):
        path = ("shell", "sideMenuBar", "width")
        self.model.load("f1_2", "shell")
        inherited_width = self.model.get_value(path)
        child_rel = Path("themes/f1_2_optics/layouts/shell.json")
        child_source = self.source / child_rel
        fixture = json.loads(child_source.read_text())
        fixture["shell"]["sideMenuBar"] = {"width": 92, "padding": {"vertical": 16}}
        content = json.dumps(fixture).encode()
        child_source.write_bytes(content)
        (self.model.working_assets / child_rel).write_bytes(content)
        self.model.source_versions[child_rel] = content
        self.model.load("f1_2_optics", "shell")
        self.assertEqual(self.model.get_value(path), 92)
        self.model.reset_property(path)
        self.assertEqual(self.model.get_value(path), inherited_width)
        self.assertEqual(self.model.owner(path), "f1_2")
        self.model.save("f1_2_optics")
        child = json.loads((self.source / "themes/f1_2_optics/layouts/shell.json").read_text())
        self.assertNotIn("width", child["shell"]["sideMenuBar"])
        self.assertEqual(child["shell"]["sideMenuBar"]["padding"], {"vertical": 16})

    def test_absent_padding_can_be_set_without_materializing_other_defaults(self):
        self.model.load("f1_2", "shell")
        path = ("shell", "contentArea", "padding", "left")
        self.assertIsNone(self.model.owner(path))
        self.model.set_property(path, 14)
        self.assertEqual(self.model.local["shell"]["contentArea"], {"padding": {"left": 14}})
        self.model.reset_property(path)
        self.assertNotIn("contentArea", self.model.local["shell"])
        self.assertFalse(self.model.dirty)

    def test_top_menu_spacing_alignment_and_clock_controls_are_editable(self):
        self.model.load("f1_2", "shell")
        self.model.set_property(("shell", "topMenuBar", "buttonMargin", "top"), 3)
        self.model.set_property(("shell", "topMenuBar", "buttonMargin", "right"), 7)
        self.model.set_property(("shell", "topMenuBar", "contentAlignment"), "end")
        self.model.set_property(("shell", "topMenuBar", "clockPosition"), "start")
        top_menu = self.model.local["shell"]["topMenuBar"]
        self.assertEqual(top_menu["buttonMargin"], {"top": 3, "right": 7})
        self.assertEqual(top_menu["contentAlignment"], "end")
        self.assertEqual(top_menu["clockPosition"], "start")
        validate_role(self.model.data, "shell", ROOT)

    def test_save_does_not_write_other_theme_drafts(self):
        path = ("shell", "sideMenuBar", "width")
        self.model.load("f1_2", "shell")
        original_width = self.model.get_value(path)
        self.model.set_property(path, 90)
        self.model.load("f1_2_optics", "shell")
        self.model.set_property(path, 72)
        self.model.save("f1_2_optics")
        parent = json.loads((self.source / "themes/f1_2/layouts/shell.json").read_text())
        child = json.loads((self.source / "themes/f1_2_optics/layouts/shell.json").read_text())
        self.assertEqual(parent["shell"]["sideMenuBar"]["width"], original_width)
        self.assertEqual(child["shell"]["sideMenuBar"]["width"], 72)
        self.assertIn(("f1_2", "shell"), self.model.pending_roles)

    def test_reset_unsaved_inherited_role_does_not_leave_a_manifest_reference(self):
        path = ("overview", "grid", "itemGapX")
        self.model.load("f1_2_optics", "overview")
        self.model.set_property(path, self.model.get_value(path) + 1)
        self.model.reset_property(path)
        manifest = self.model._manifest("f1_2_optics")[1]
        self.assertNotIn("overview", manifest["files"])
        self.assertFalse((self.model.working_assets / "themes/f1_2_optics/layouts/overview.json").exists())
        self.assertFalse(self.model.dirty)

    def test_save_preserves_external_changes_and_draft(self):
        path = ("shell", "sideMenuBar", "width")
        self.model.load("f1_2", "shell")
        self.model.set_property(path, 90)
        target = self.source / "themes/f1_2/layouts/shell.json"
        external = target.read_bytes() + b"\n"
        target.write_bytes(external)
        with self.assertRaisesRegex(ValueError, "다른 곳에서"):
            self.model.save("f1_2")
        self.assertEqual(target.read_bytes(), external)
        self.assertEqual(self.model.get_value(path), 90)
        self.assertTrue(self.model.dirty)

    def test_runtime_rejection_restores_draft_and_manifest(self):
        self.model.load("f1_2_optics", "overview")
        manifest = self.model.working_assets / "themes/f1_2_optics/manifest.json"
        before = manifest.read_bytes()
        def reject(_):
            raise ValueError("renderer rejected")
        self.model.inspect = reject
        with self.assertRaisesRegex(ValueError, "renderer rejected"):
            self.model.set_property(("overview", "grid", "itemGapX"), 12)
        self.assertEqual(manifest.read_bytes(), before)
        self.assertFalse((manifest.parent / "layouts/overview.json").exists())
        self.assertFalse(self.model.dirty)

    def test_color_font_and_component_roles_can_be_edited(self):
        for role in ("colors", "fonts", "components"):
            with self.subTest(role=role):
                self.model.load("f1_2", role)
                self.assertTrue(self.model.data)
                self.assertIn(role, self.model._manifest("f1_2")[1]["files"])
                validate_role(self.model.data, role, ROOT)

    def test_role_resolution_merges_all_inherited_documents(self):
        parent = self.model.working_assets / "themes/f1_2/components.json"
        child = self.model.working_assets / "themes/f1_2_optics/components.json"
        parent.write_text('{"material":{"style":"glass","radius":24},"mediaControls":"container"}', encoding="utf-8")
        child.write_text('{"material":{"style":"flat"}}', encoding="utf-8")
        manifest_path = self.model.working_assets / "themes/f1_2_optics/manifest.json"
        manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
        manifest.setdefault("files", {})["components"] = "components.json"
        manifest_path.write_text(json.dumps(manifest), encoding="utf-8")
        self.model.load("f1_2_optics", "components")
        self.assertEqual(self.model.data["material"], {"style": "flat", "radius": 24})
        self.assertEqual(self.model.data["mediaControls"], "container")

    def test_structure_operations_and_typed_value_parsing(self):
        data = {"items": [1, {"enabled": True}]}
        self.model.data = data
        self.model.add_value(("items",), "", 3)
        self.model.move_value(("items", 2), -1)
        self.assertEqual(data["items"], [1, 3, {"enabled": True}])
        self.model.delete_value(("items", 1))
        self.assertEqual(data["items"], [1, {"enabled": True}])
        self.assertIs(_parse_value("false", True), False)
        self.assertEqual(_parse_value("17", 1), 17)
        with self.assertRaises(ValueError):
            _parse_value("perhaps", True)

    def test_rejects_parent_traversal_paths(self):
        with self.assertRaises(ValueError):
            _safe_json_path("../outside.json")

    def test_schema_rejects_invalid_layout_before_writing_working_copy(self):
        self.model.load("f1_2", "overview")
        original = self.model.get_value(("overview", "grid", "itemGapX"))
        target = self.model.working_assets / "themes/f1_2/layouts/overview.json"
        original_bytes = target.read_bytes()
        self.model.set_value(("overview", "grid", "itemGapX"), 999)
        with self.assertRaises(SchemaValidationError):
            self.model._write_working()
        self.assertEqual(target.read_bytes(), original_bytes)
        self.model.set_value(("overview", "grid", "itemGapX"), original)
        self.model._write_working()
        self.assertTrue(target.is_file())

    def test_current_theme_layouts_validate_against_role_schemas(self):
        catalog = json.loads((self.source / "themes/catalog.json").read_text(encoding="utf-8"))
        checked = 0
        for theme_id in catalog["themeIds"]:
            for role in ("shell", "f1", "overview", "gauges", "graphs", "performance", "settings", "diagnostics"):
                self.model.load(theme_id, role)
                if self.model.source_label != "새 레이아웃 파일":
                    validate_role(self.model.data, role, ROOT)
                    checked += 1
        self.assertGreater(checked, 0)

    def test_each_role_schema_uses_only_supported_validation_keywords(self):
        for schema_path in sorted((ROOT / "theme/schema").glob("*.schema.json")):
            schema = json.loads(schema_path.read_text(encoding="utf-8"))
            self.assertIsInstance(schema, dict)
            _assert_supported_keywords(schema, str(schema_path))

    def test_copied_preview_backend_stays_synchronized_with_preview_tool(self):
        preview = (ROOT / "tools/js_ui_preview.py").read_text(encoding="utf-8")
        editor = (ROOT / "tools/layout_editor_preview.py").read_text(encoding="utf-8")
        editor = editor.replace(
            '"""Renderer backend copied from the Dashboard previewer for the layout editor."""',
            '"""Live Java2D preview of the JS dashboard renderers on a desktop."""',
            1,
        )
        editor = editor.replace(
            "def render(self, folder, pages, states, languages, themes=THEMES, vehicle='js', asset_root=None):",
            "def render(self, folder, pages, states, languages, themes=THEMES, vehicle='js'):",
            1,
        )
        editor = editor.replace(
            "assets = Path(asset_root) if asset_root else ROOT / 'apps/dashboard/src/0x1101L/assets'",
            "assets = ROOT / 'apps/dashboard/src/0x1101L/assets'",
            1,
        )
        editor = editor.replace(
            "from layout_editor_runtime import run", "from dashboard_runtime import run", 1
        )
        self.assertEqual(editor, preview)


if __name__ == "__main__":
    unittest.main()
