"""Interactive editor host that shares DashboardView's live Swing runtime."""
import base64
import copy
import hashlib
import json
import tempfile
from pathlib import Path

from dashboard_runtime import ROOT, run as run_dashboard
from layout_editor_runtime import LayoutEditorModel, MISSING, _lookup
from layout_editor_inspector import describe
from layout_text_elements import SHELL_CLOCK, SHELL_MENU, SHELL_MEDIA, SHELL_NOTICE, F1, OVERVIEW, GRAPHS, GRAPH_SCOPES, GAUGES, GAUGE_SCOPES, PERFORMANCE, SETTINGS, DIAGNOSTICS, overview_instances


def _decode(value):
    return base64.b64decode(value.encode("ascii"), validate=True).decode("utf-8")


def _encode(value):
    return base64.b64encode(value.encode("utf-8")).decode("ascii")


def _status(ok, message):
    return "LAYOUT_EDITOR_STATUS\t{}\t{}".format(1 if ok else 0, _encode(message))


def _document(model):
    document = describe(model, ROOT)
    if model.role == "shell":
        theme_id = model.theme_id
        model.load(theme_id, "components")
        components = describe(model, ROOT)
        model.load(theme_id, "shell")

        def child(node, key):
            return next((item for item in node["children"] if item["path"] and item["path"][-1] == key), None)

        def alias(node):
            node["path"] = ["$components", *node["path"]]
            for item in node["children"]:
                alias(item)
            return node

        shell = child(document, "shell")
        footer = child(shell, "bottomMediaBar") if shell else None
        media = child(components, "mediaFooter")
        if footer and media:
            footer["children"].append(alias(media))
        side = child(shell, "sideMenuBar") if shell else None
        if side:
            dock_settings = {
                "path": ["$dockSettings"],
                "kind": "object",
                "uiLabel": "독 설정",
                "present": True,
                "local": False,
                "stored": False,
                "resettable": False,
                "children": [],
            }
            for key in ("surfaceStyles", "surfaceBlur"):
                group = child(components, key)
                dock = child(group, "navigationDock") if group else None
                if dock:
                    dock_settings["children"].append(alias(dock))
            materials = child(components, "surfaceMaterials")
            dock_material = child(materials, "navigationDock") if materials else None
            if dock_material:
                for setting in dock_material["children"]:
                    if setting["path"][-1] != "style":
                        dock_settings["children"].append(alias(setting))
            if dock_settings["children"]:
                side["children"].append(dock_settings)
    if model.role in ("shell", "f1", "overview", "gauges", "graphs", "performance", "settings", "diagnostics"):
        original_role, theme_id = model.role, model.theme_id
        cards = _lookup(model.data, ("overview", "cards"), []) if original_role == "overview" else []
        if original_role == "settings":
            model.load(theme_id, "overview")
            cards = _lookup(model.data, ("overview", "cards"), [])
            model.load(theme_id, original_role)
        instances = overview_instances(cards) if isinstance(cards, list) else []
        settings_cards = ["settings." + page + ".row.card_" + card["id"] + "." + field
                          for card in cards if isinstance(card, dict) and isinstance(card.get("id"), str)
                          for page in ("overview_signals", "overview_order", "overview_migrate") for field in ("title", "value")] if original_role == "settings" and isinstance(cards, list) else []
        settings_themes = ["settings.theme.row.theme_" + theme + "." + field for theme in model.themes() for field in ("title", "value")] if original_role == "settings" else []
        wallpaper_items = model.effective.get("wallpaperItems", []) if original_role == "settings" else []
        settings_wallpapers = ["settings.wallpaper.item.w_" + hashlib.sha256(item["id"].encode("utf-8")).hexdigest() + "." + field
                               for item in wallpaper_items if isinstance(item, dict) and isinstance(item.get("id"), str)
                               for field in ("title", "selected")]
        wallpaper_labels = {"settings.wallpaper.item.w_" + hashlib.sha256(item["id"].encode("utf-8")).hexdigest() + "." + field:
                            str(item.get("name", item["id"])) + " (" + item["id"] + ") · " + label
                            for item in wallpaper_items if isinstance(item, dict) and isinstance(item.get("id"), str)
                            for field, label in (("title", "이름"), ("selected", "선택 표시"))}
        model.inspector_text_elements = instances + settings_cards + settings_themes + settings_wallpapers
        model.inspector_text_scopes = ["overview.instance." + card["id"] for card in cards
                                       if isinstance(card, dict) and isinstance(card.get("id"), str)] if isinstance(cards, list) else []
        model.load(theme_id, "fonts")
        fonts = describe(model, ROOT)
        model.inspector_text_elements = ()
        model.inspector_text_scopes = ()
        model.load(theme_id, original_role)
        styles = next((node for node in fonts["children"] if node["path"] == ("textStyles",)), None)
        elements = next((node for node in styles["children"] if node["path"] == ("textStyles", "elements")), None) if styles else None
        scopes = next((node for node in styles["children"] if node["path"] == ("textStyles", "scopes")), None) if styles else None
        page_scope = next((node for node in scopes["children"] if node["path"][-1] == original_role), None) if scopes else None
        if page_scope:
            page_scope = copy.deepcopy(page_scope)
            def alias_scope(node):
                node["path"] = ["$fonts", *node["path"]]
                for child_node in node["children"]:
                    alias_scope(child_node)
            alias_scope(page_scope)
            page_scope["uiLabel"] = "이 화면의 공통 글꼴"
            document["children"].append(page_scope)
        if original_role == "settings" and scopes:
            wallpaper_scope = next((node for node in scopes["children"] if node["path"][-1] == "settings.wallpaper.item"), None)
            if wallpaper_scope:
                wallpaper_scope = copy.deepcopy(wallpaper_scope)
                alias_scope(wallpaper_scope)
                wallpaper_scope["uiLabel"] = "배경화면 항목 공통 글꼴"
                document["children"].append(wallpaper_scope)
        if original_role == "overview" and scopes:
            scope_ids = ["overview.card.standard", "overview.card.tire_pressure", "overview.card.stability",
                         "overview.card.fuel_economy", "overview.card.dct_temperature"]
            scope_ids += ["overview.instance." + card["id"] for card in cards
                          if isinstance(card, dict) and isinstance(card.get("id"), str)] if isinstance(cards, list) else []
            scope_nodes = []
            for node in scopes["children"]:
                if node["path"][-1] in scope_ids:
                    item = copy.deepcopy(node)
                    def alias_overview_scope(value):
                        value["path"] = ["$fonts", *value["path"]]
                        for child_node in value["children"]:
                            alias_overview_scope(child_node)
                    alias_overview_scope(item)
                    scope_nodes.append(item)
            document["children"].append({"path": ["$overviewFontScopes"], "kind": "object",
                    "uiLabel": "카드 공통 글꼴", "present": True, "local": False,
                    "stored": False, "resettable": False, "children": scope_nodes})
        if original_role == "graphs" and scopes:
            graph_scope_nodes = []
            for node in scopes["children"]:
                if node["path"][-1] in GRAPH_SCOPES:
                    item = copy.deepcopy(node)
                    alias_scope(item)
                    graph_scope_nodes.append(item)
            document["children"].append({"path": ["$graphFontScopes"], "kind": "object",
                    "uiLabel": "그래프 카드별 공통 글꼴", "present": True, "local": False,
                    "stored": False, "resettable": False, "children": graph_scope_nodes})
        if original_role == "gauges" and scopes:
            gauge_scope_nodes = []
            for node in scopes["children"]:
                if node["path"][-1] in GAUGE_SCOPES:
                    item = copy.deepcopy(node)
                    alias_scope(item)
                    gauge_scope_nodes.append(item)
            document["children"].append({"path": ["$gaugeFontScopes"], "kind": "object",
                    "uiLabel": "게이지 종류·카드별 공통 글꼴", "present": True, "local": False,
                    "stored": False, "resettable": False, "children": gauge_scope_nodes})
        if elements:
            by_id = {node["path"][-1]: node for node in elements["children"]}
            def typography_group(label, key, ids):
                children = []
                for element_id in ids:
                    if element_id in by_id:
                        item = copy.deepcopy(by_id[element_id])
                        def alias_font(node):
                            node["path"] = ["$fonts", *node["path"]]
                            for child_node in node["children"]:
                                alias_font(child_node)
                        alias_font(item)
                        if element_id in wallpaper_labels:
                            item["uiLabel"] = wallpaper_labels[element_id]
                        children.append(item)
                return {"path": [key], "kind": "object", "uiLabel": label,
                        "present": True, "local": False, "stored": False,
                        "resettable": False, "children": children}
            if original_role == "shell":
                shell_node = next((n for n in document["children"] if n["path"] == ("shell",)), None)
                if shell_node:
                    if scopes:
                        for scope_node in scopes["children"]:
                            if scope_node["path"][-1] in ("shell.menu", "shell.clock"):
                                item = copy.deepcopy(scope_node)
                                alias_scope(item)
                                item["uiLabel"] = "메뉴 공통 글꼴" if scope_node["path"][-1] == "shell.menu" else "시계 공통 글꼴"
                                shell_node["children"].append(item)
                    shell_node["children"].append(typography_group("시계·메뉴 글꼴", "$shellFonts", SHELL_CLOCK + SHELL_MENU))
                    footer = next((n for n in shell_node["children"] if n["path"][-1] == "bottomMediaBar"), None)
                    if footer:
                        footer["children"].append(typography_group("미디어 글꼴", "$mediaFonts", SHELL_MEDIA + SHELL_NOTICE))
            else:
                ids = F1 if original_role == "f1" else GRAPHS if original_role == "graphs" else GAUGES if original_role == "gauges" else PERFORMANCE if original_role == "performance" else SETTINGS + settings_cards + settings_themes + settings_wallpapers if original_role == "settings" else DIAGNOSTICS if original_role == "diagnostics" else OVERVIEW + instances
                document["children"].append(typography_group("텍스트 항목별 글꼴", "$pageFonts", ids))
    serialized = json.dumps(document, ensure_ascii=False, separators=(",", ":"))
    return "LAYOUT_EDITOR_DOC\t{}\t{}\t{}\t{}\t{}".format(
        _encode(model.theme_id), _encode(model.role), _encode(model.source_label), _encode(serialized),
        int(any(theme_id == model.theme_id for theme_id, _ in model.pending_roles))
    )


def _handle_editor_command(line, model, inspect):
    model.inspect = inspect
    fields = line.rstrip("\r\n").split("\t")
    if len(fields) < 2 or fields[0] != "LAYOUT_EDITOR":
        return None
    command = fields[1]
    try:
        if command == "load":
            theme_id, role = _decode(fields[2]), _decode(fields[3])
            model.load(theme_id, role)
            setattr(model, "_editor_active", {"theme": theme_id, "role": role})
            return _document(model)
        if command == "set":
            path, raw = json.loads(_decode(fields[2])), _decode(fields[3])
            original_role = model.role
            cross_role = ("components" if path and path[0] == "$components" and model.role == "shell"
                          else "fonts" if path and path[0] == "$fonts" and model.role in ("shell", "f1", "overview", "gauges", "graphs", "performance", "settings", "diagnostics") else None)
            if cross_role:
                model.load(model.theme_id, cross_role)
                path = path[1:]
            try:
                model.set_property(tuple(path), json.loads(raw))
            finally:
                if cross_role:
                    model.load(model.theme_id, original_role)
            return _document(model)
        if command == "inherit":
            path = json.loads(_decode(fields[2]))
            original_role = model.role
            cross_role = ("components" if path and path[0] == "$components" and model.role == "shell"
                          else "fonts" if path and path[0] == "$fonts" and model.role in ("shell", "f1", "overview", "gauges", "graphs", "performance", "settings", "diagnostics") else None)
            if cross_role:
                model.load(model.theme_id, cross_role)
                path = path[1:]
            try:
                model.reset_property(tuple(path))
            finally:
                if cross_role:
                    model.load(model.theme_id, original_role)
            return _document(model)
        if command == "add":
            path, key, raw = json.loads(_decode(fields[2])), _decode(fields[3]), _decode(fields[4])
            before = copy.deepcopy(model.data)
            value = json.loads(raw)
            if _lookup(model.data, path) is MISSING:
                if key:
                    model.set_property((*path, key), value)
                else:
                    model.set_property(tuple(path), [value])
            else:
                model.add_value(path, key, value)
                model._write_working()
            return _document(model)
        if command == "delete":
            path = json.loads(_decode(fields[2]))
            before = copy.deepcopy(model.data)
            model.delete_value(path)
            model._write_working()
            return _document(model)
        if command == "move":
            path, offset = json.loads(_decode(fields[2])), int(_decode(fields[3]))
            before = copy.deepcopy(model.data)
            model.move_value(path, offset)
            model._write_working()
            return _document(model)
        if command == "save":
            model.save(model.theme_id)
            return _status(True, "테마 파일에 저장했습니다")
        if command == "reset":
            theme_id = _decode(fields[2])
            model.discard_theme_changes(theme_id)
            if model._editor_active["theme"] == theme_id:
                model.load(model._editor_active["theme"], model._editor_active["role"])
                return _document(model)
            return _status(True, theme_id + " 초안을 원본으로 되돌렸습니다")
        return _status(False, "지원하지 않는 편집 명령: " + command)
    except Exception as error:
        if "before" in locals():
            model.data = before
        return _status(False, str(error))


def run(engine=None):
    assets = ROOT / "apps/dashboard/src/0x1101L/assets"
    with tempfile.TemporaryDirectory(prefix="dashboard-layout-editor-") as folder:
        model = LayoutEditorModel(assets, Path(folder) / "assets")
        themes = model.themes()
        active = {"theme": "f1_2", "role": "overview"}

        model._editor_active = active

        def handle(line, inspect):
            return _handle_editor_command(line, model, inspect)

        run_dashboard(
            asset_root=model.working_assets,
            editor=True,
            editor_theme=active["theme"],
            editor_themes=themes,
            editor_handler=handle,
            render_engine=engine,
        )
