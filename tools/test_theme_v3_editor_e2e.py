"""Drive the production Layout Studio command protocol through its temporary assets."""
import base64
import json
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path[:0] = [str(ROOT / "studio"), str(ROOT / "tools")]

from layout_editor_host import run
from layout_editor_runtime import LayoutEditorModel


def main():
    source = ROOT / "themes/assets"
    with tempfile.TemporaryDirectory(prefix="dashboard-layout-studio-e2e-") as temp:
        root = Path(temp)
        model = LayoutEditorModel(source, root / "working-assets")
        import layout_editor_host
        model.load("glass_dock", "overview")
        model._editor_active = {"theme": "glass_dock", "role": "overview"}
        response = __import__("layout_editor_host")._document(model)
        import layout_editor_host
        inspected = []
        def inspect(theme):
            inspected.append(theme)
            return {"resolvedFonts": {"inter_mono": {"700": {
                "path": "themes/glass_dock/fonts/InterMono-Bold.otf", "fallback": False, "synthetic": False}}}}
        encode = lambda value: base64.b64encode(value.encode()).decode()
        from layout_editor_host import _handle_editor_command
        def command(name, *args):
            return _handle_editor_command("\t".join(("LAYOUT_EDITOR", name, *args)), model, inspect)

        assert response.startswith("LAYOUT_EDITOR_DOC\t")
        untouched = json.loads((model.working_assets / "themes/glass_dock/layouts/overview.json").read_text())
        assert command("set", encode(json.dumps(["$fonts", "textStyles", "elements", "f1.speed.value", "fontId"])), encode('"inter_mono"')).startswith("LAYOUT_EDITOR_DOC\t")
        assert command("set", encode(json.dumps(["$fonts", "textStyles", "elements", "f1.speed.value", "weight"])), encode("700")).startswith("LAYOUT_EDITOR_DOC\t")
        assert command("load", encode("glass_dock"), encode("f1")).startswith("LAYOUT_EDITOR_DOC\t")
        preview = json.loads(base64.b64decode(command("load", encode("glass_dock"), encode("f1")).split("\t")[4]))
        def collect(node):
            return [node] + [item for child in node["children"] for item in collect(child)]
        preview_nodes = {tuple(node["path"]): node for node in collect(preview)}
        font = preview_nodes[("$fonts", "textStyles", "elements", "f1.speed.value", "fontId")]
        assert font["value"] == font["appliedValue"] == "inter_mono"
        assert font["fontResolution"] == {"path": "themes/glass_dock/fonts/InterMono-Bold.otf", "fallback": False, "synthetic": False}
        assert preview_nodes[("$fonts", "textStyles", "elements", "f1.speed.value", "weight")]["appliedValue"] == 700
        assert command("set", encode(json.dumps(["f1Grid", "itemGap"])), encode("9")).startswith("LAYOUT_EDITOR_DOC\t")
        assert len(inspected) >= 3 and all(theme == "glass_dock" for theme in inspected), f"changed drafts are checked by renderer: {inspected}"
        assert command("save", encode("glass_dock")).startswith("LAYOUT_EDITOR_STATUS\t1\t")
        saved_overview = json.loads((model.source_assets / "themes/glass_dock/layouts/overview.json").read_text())
        assert saved_overview == untouched, "saving one role must preserve unedited roles"
        fonts = json.loads((model.source_assets / "themes/glass_dock/fonts.json").read_text())
        assert fonts["textStyles"]["elements"]["f1.speed.value"]["weight"] == 700
        print("PASS production Layout Studio load → font edit → role edit → renderer inspection → save; isolated role writes")


if __name__ == "__main__":
    main()
