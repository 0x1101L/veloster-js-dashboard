"""Describe the editable properties of a role without writing defaults into its JSON."""
import json

from layout_editor_runtime import MISSING, _lookup
from layout_schema_validation import SCHEMA_BY_ROLE, _resolve_pointer
from layout_text_elements import CONNECTED


def describe(model, root):
    directory = root / "theme/schema"
    schema_path = directory / SCHEMA_BY_ROLE[model.role]
    cache = {}

    def read(path):
        if path not in cache:
            cache[path] = json.loads(path.read_text(encoding="utf-8"))
        return cache[path]

    def resolve(schema, file):
        while "$ref" in schema:
            name, _, pointer = schema["$ref"].partition("#")
            file = directory / name if name else file
            schema = _resolve_pointer(read(file), pointer)
        return schema, file

    def node(schema, file, path, stored=MISSING):
        schema, file = resolve(schema, file)
        actual = _lookup(model.effective, path)
        if "oneOf" in schema:
            choices = [resolve(option, file) for option in schema["oneOf"]]
            # A scalar frame padding is exposed as the two axes actually used by the renderer.
            sample = actual if actual is not MISSING else stored
            for option, target in choices:
                if ((isinstance(sample, dict) and option.get("type") == "object")
                        or (isinstance(sample, list) and option.get("type") == "array")
                        or (type(sample) is int and option.get("type") in ("integer", "number"))
                        or (isinstance(sample, str) and option.get("type") == "string")):
                    schema, file = option, target
                    break
        props = schema.get("properties", {})
        owner = model.owner(path) if path else None
        if not owner and path[:3] == ("shell", "frame", "padding") and len(path) == 4:
            if isinstance(_lookup(model.data, path[:3]), int):
                owner = model.owner(path[:3])
        if not owner and path[:1] == ("shell",) and len(path) == 4 and path[2] == "padding":
            alias = "vertical" if path[-1] in ("top", "bottom") else "horizontal"
            if path[-1] in ("top", "bottom", "left", "right") and path[1] != "sideMenuBar":
                owner = model.owner((*path[:-1], alias))
        local = _lookup(model.local, path) is not MISSING
        value = stored if stored is not MISSING else actual
        kind = schema.get("type", "")
        if not kind and isinstance(value, dict):
            kind = "object"
        if not kind and isinstance(value, list):
            kind = "array"
        result = {"path": path, "kind": kind, "present": value is not MISSING,
                  "local": local, "stored": stored is not MISSING,
                  "owner": owner, "children": []}
        if value is not MISSING and kind not in ("object", "array"):
            result["value"] = value
        result["resettable"] = local and not any(isinstance(part, int) for part in path)
        if path[:2] == ("shell", "frame") and path[2:3] in (("padding",), ("gap",)) and len(path) == 4:
            result["resettable"] &= _lookup(model._merged({}), path) is not MISSING
        if "const" in schema:
            result["fixed"] = True
        for key in ("enum", "minimum", "maximum", "description"):
            if key in schema:
                result[key] = schema[key]
        if model.role == "fonts" and path[:1] == ("textStyles",) and path[-1:] == ("fontId",):
            catalog = _lookup(model.data, ("fontCatalog",))
            if isinstance(catalog, dict):
                result["enum"] = list(catalog)
        if model.role == "fonts" and len(path) >= 3 and path[0] == "textStyles" and path[-1] in ("fontId", "weight", "sizeScale"):
            group = path[1]
            scopes = []
            element = None
            if group == "elements" and len(path) == 4:
                element = path[2]
                if element.startswith("settings.wallpaper.item.w_"):
                    scopes = ["settings", "settings.wallpaper.item"]
                elif element.startswith("settings."):
                    scopes = ["settings"]
                elif element.startswith("diagnostics."):
                    scopes = ["diagnostics"]
                elif element.startswith("performance."):
                    scopes = ["performance"]
                elif element.startswith("f1."):
                    scopes = ["f1"]
                elif element in ("gauges.hint", "gauges.toggle"):
                    scopes = ["gauges"]
                elif element.startswith("graphs.instance."):
                    scopes = ["graphs", ".".join(element.split(".")[:3])]
                elif element.startswith("graphs."):
                    scopes = ["graphs"]
                elif element.startswith("shell.menu."):
                    scopes = ["shell", "shell.menu"]
                elif element.startswith("shell.clock."):
                    scopes = ["shell", "shell.clock"]
                elif element.startswith(("shell.media.", "shell.notice.")):
                    scopes = ["shell"]
                elif element.startswith("overview.signal."):
                    scopes = ["overview", "overview.card.standard"]
                elif element.startswith("overview.card."):
                    kind = element.split(".")[2]
                    if kind in ("tire_pressure", "stability", "fuel_economy", "dct_temperature"):
                        scopes = ["overview", "overview.card." + kind]
                    else:
                        element = None
                else:
                    element = None
            elif group == "scopes" and len(path) == 4:
                scope = path[2]
                if scope == "settings.wallpaper.item":
                    scopes = ["settings", scope]
                elif scope in ("shell.menu", "shell.clock"):
                    scopes = ["shell", scope]
                elif scope in ("overview.card.standard", "overview.card.tire_pressure", "overview.card.stability", "overview.card.fuel_economy", "overview.card.dct_temperature"):
                    scopes = ["overview", scope]
                elif scope.startswith("graphs.instance."):
                    scopes = ["graphs", scope]
                elif scope.startswith("gauges.kind."):
                    scopes = ["gauges", scope]
                elif scope in ("shell", "f1", "overview", "gauges", "graphs", "performance", "settings", "diagnostics"):
                    scopes = [scope]
            if group in ("elements", "scopes") and len(path) == 4:
                if path[2].startswith("overview.instance."):
                    result["appliedNote"] = "실제 적용값은 기기에서 선택한 카드 신호에 따라 달라집니다."
                elif path[2].startswith("gauges.instance."):
                    result["appliedNote"] = "실제 적용값은 기기에서 선택한 게이지 모양에 따라 달라집니다."
            valid = group == "common" and len(path) == 3 or bool(scopes)
            if valid:
                defaults = {"fontId": "source_han_sans", "weight": 400, "sizeScale": 100}
                paths = [("textStyles", "common"), *(("textStyles", "scopes", scope) for scope in scopes)]
                if element is not None:
                    paths.append(("textStyles", "elements", element))
                values, origins = dict(defaults), {key: "렌더러 기본" for key in defaults}
                for base in paths:
                    for key in defaults:
                        candidate = _lookup(model.data, (*base, key))
                        if candidate is not MISSING:
                            values[key] = candidate
                            origins[key] = " / ".join(base[1:]) + " · " + str(model.owner((*base, key)))
                result["appliedValue"] = values[path[-1]]
                result["appliedOrigin"] = origins[path[-1]]
                if path[-1] == "fontId":
                    resolved = _lookup(model.effective, ("resolvedFonts", values["fontId"], str(values["weight"])))
                    if isinstance(resolved, dict):
                        result["fontResolution"] = resolved
        if model.theme_id == "original" and (
                (model.role == "overview" and path[:1] in (("cardDefaults",), ("cardTypes",)))
                or (model.role == "shell" and path[:2] in (("shell", "sideMenuBar"), ("shell", "navigationPosition")))):
            result["fixed"] = True
        if kind == "object":
            entries = stored if isinstance(stored, dict) else {}
            extra = CONNECTED if model.role == "fonts" and path == ("textStyles", "elements") else ()
            if model.role == "fonts" and path == ("textStyles", "elements"):
                extra = (*extra, *getattr(model, "inspector_text_elements", ()))
            if model.role == "fonts" and path == ("textStyles", "scopes"):
                from layout_text_elements import GAUGE_SCOPES, GRAPH_SCOPES
                extra = ("shell", "shell.menu", "shell.clock", "overview", "f1", "gauges", "graphs", "performance", "settings", "settings.wallpaper.item", "diagnostics", *GAUGE_SCOPES, *GRAPH_SCOPES, "overview.card.standard", "overview.card.tire_pressure",
                         "overview.card.stability", "overview.card.fuel_economy", "overview.card.dct_temperature",
                         *getattr(model, "inspector_text_scopes", ()))
            keys = tuple(dict.fromkeys((*props, *entries, *extra)))
            for key in keys:
                child_path = (*path, key)
                # These keys are accepted by the parser but do not control the production view.
                if child_path in (("shell", "topMenuBar", "buttonHeight"),
                                  ("shell", "sideMenuBar", "presentation"),
                                  ("shell", "bottomMediaBar", "itemGap")):
                    continue
                child_schema = props.get(key, schema.get("additionalProperties", {}))
                result["children"].append(node(child_schema if isinstance(child_schema, dict) else {},
                                                file, child_path, entries.get(key, MISSING)))
        elif kind == "array" and isinstance(stored, list):
            for index, item in enumerate(stored):
                result["children"].append(node(schema.get("items", {}), file, (*path, index), item))
        if model.role == "overview" and len(path) == 4 and path[0] == "cardTypes" and path[2] == "padding" and not owner:
            if _lookup(model.data, ("cardDefaults",)) is not MISSING or _lookup(model.data, ("cardTypes",)) is not MISSING:
                result["defaultLabel"] = "공통 카드 패딩"
        return result

    return node(read(schema_path), schema_path, (), model.data)
