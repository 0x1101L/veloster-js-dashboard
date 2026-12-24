"""Host tests for the new-spec canvas theme engine (engine/canvas_theme)."""
import copy
import json
import re
import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "studio"))
from java_tools import java_tools  # noqa: E402

SOURCE = ROOT / "engine/canvas_theme/src"

HARNESS = r'''
import com.veloster.dashboard.engine.canvastheme.CanvasThemeAssetSource;
import com.veloster.dashboard.engine.canvastheme.CanvasThemeCatalog;
import com.veloster.dashboard.engine.canvastheme.CanvasThemeDefaults;
import com.veloster.dashboard.engine.canvastheme.CanvasThemeJson;
import com.veloster.dashboard.engine.canvastheme.CanvasThemeSpec;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

public class CanvasThemeHarness {
    interface Action { void run() throws Exception; }

    static final class Dir implements CanvasThemeAssetSource {
        final File root;
        Dir(File root) { this.root = root; }
        public boolean exists(String path) { return new File(root, path).isFile(); }
        public String readText(String path) throws IOException {
            InputStream in = new FileInputStream(new File(root, path));
            try {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                int n;
                while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
                return new String(out.toByteArray(), "UTF-8");
            } finally { in.close(); }
        }
    }

    static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
    static void eq(int actual, int expected, String message) {
        if (actual != expected) throw new AssertionError(message + ": expected 0x" + Integer.toHexString(expected) + " got 0x" + Integer.toHexString(actual));
    }
    static void eqf(float actual, float expected, String message) {
        if (actual != expected) throw new AssertionError(message + ": expected " + expected + " got " + actual);
    }
    static void eqs(Object actual, Object expected, String message) {
        if (expected == null ? actual != null : !expected.equals(actual)) throw new AssertionError(message + ": expected " + expected + " got " + actual);
    }
    static String rejects(Action a, String label) {
        try { a.run(); }
        catch (IllegalArgumentException expected) { return expected.getMessage(); }
        catch (Exception other) { throw new AssertionError(label + ": wrong exception " + other); }
        throw new AssertionError(label + ": accepted invalid input");
    }

    public static void main(String[] args) throws Exception {
        String mode = args[0];
        File base = new File(args[1]);
        if ("json".equals(mode)) json();
        else if ("inheritance".equals(mode)) inheritance(base);
        else if ("resolution".equals(mode)) resolution(base);
        else if ("fallback".equals(mode)) fallback(base);
        else if ("rejections".equals(mode)) {
            for (int i = 2; i < args.length; i++) {
                final Dir source = new Dir(base);
                final String root = "invalid/" + args[i] + "/canvas_themes";
                String message = rejects(new Action() { public void run() throws Exception { CanvasThemeCatalog.load(source, root); }}, args[i]);
                System.out.println(args[i] + " -> " + message);
            }
        } else throw new AssertionError("unknown mode " + mode);
        System.out.println("OK " + mode);
    }

    static void json() {
        check(CanvasThemeJson.parseColorArgb("#123456") == 0xff123456, "rgb");
        check(CanvasThemeJson.parseColorArgb("#80123456") == 0x80123456, "argb");
        check(CanvasThemeJson.parseColorArgb("transparent") == 0, "transparent");
        CanvasThemeJson.parse("{\"a\":[true,1,null,-0.5e2]}");
        rejects(new Action() { public void run() { CanvasThemeJson.parse("{\"a\":1,\"a\":2}"); }}, "duplicate key");
        rejects(new Action() { public void run() { CanvasThemeJson.parse("1e9999"); }}, "non-finite");
        rejects(new Action() { public void run() { CanvasThemeJson.parse("01"); }}, "leading zero");
        rejects(new Action() { public void run() { CanvasThemeJson.parse("{} trailing"); }}, "trailing");
        rejects(new Action() { public void run() { CanvasThemeJson.parse("[1,]"); }}, "trailing comma");
        rejects(new Action() { public void run() { CanvasThemeJson.parseColorArgb("#12345z"); }}, "bad hex");
        rejects(new Action() { public void run() { CanvasThemeJson.parseColorArgb("#12345"); }}, "short hex");
        rejects(new Action() { public void run() { CanvasThemeJson.requireList("x"); }}, "requireList");
        CanvasThemeAssetSource.Paths.requireRelative("layouts/f1.json");
        rejects(new Action() { public void run() { CanvasThemeAssetSource.Paths.requireRelative("a/../b"); }}, "dotdot");
        rejects(new Action() { public void run() { CanvasThemeAssetSource.Paths.requireRelative("../b"); }}, "leading dotdot");
        rejects(new Action() { public void run() { CanvasThemeAssetSource.Paths.requireRelative("/absolute"); }}, "absolute");
        rejects(new Action() { public void run() { CanvasThemeAssetSource.Paths.requireRelative("a//b"); }}, "empty segment");
        rejects(new Action() { public void run() { CanvasThemeAssetSource.Paths.requireRelative("a\\b"); }}, "backslash");
    }

    static void inheritance(File base) throws Exception {
        CanvasThemeCatalog catalog = CanvasThemeCatalog.load(new Dir(new File(base, "valid")));
        eqs(catalog.themeIds().toString(), "[original, child, grandchild]", "theme ids");
        CanvasThemeSpec original = catalog.get("original");
        CanvasThemeSpec child = catalog.get("child");
        CanvasThemeSpec g = catalog.get("grandchild");
        eqs(g.lineage.toString(), "[original, child, grandchild]", "lineage");
        eqs(g.extendsId, "child", "extends");
        eqs(g.displayName, "Grandchild", "displayName");
        // colors
        eq(original.token("accent"), 0xff00aaff, "original accent");
        eq(g.token("accent"), 0xff00ff00, "accent overridden by child");
        eq(g.token("panel"), 0xff101010, "panel inherited from original");
        eq(g.token("brand"), 0xff112233, "custom token inherited");
        eq(g.token("brand2"), 0xff123456, "custom token added by child");
        eq(g.resolveColor("transparent"), 0, "transparent");
        eq(g.resolveColor("#80010203"), 0x80010203, "argb literal");
        eqs(g.backdrop.style, "gradient", "backdrop style inherited");
        eq(g.backdrop.startColor, 0xff000000, "backdrop start token");
        eqf(g.backdrop.endXPercent, 40f, "backdrop endX overridden by child");
        eq(g.backdrop.scanlineColor, 0, "backdrop scanline transparent");
        // fonts
        CanvasThemeSpec.FontFamily sans = g.fontCatalog().get("sans");
        eqs(sans.name, "Sans", "sans name");
        eqs(sans.ownerThemeId, "original", "sans name owner");
        eqs(sans.weights.get(400).ownerThemeId, "original", "sans 400 owner");
        eqs(sans.weights.get(400).path, "", "sans 400 system");
        eqs(sans.weights.get(700).ownerThemeId, "child", "sans 700 owner overridden");
        eqs(sans.weights.get(700).path, "fonts/child-bold.ttf", "sans 700 path");
        eqs(original.fontCatalog().get("sans").weights.get(700).path, "fonts/sans-bold.ttf", "original untouched");
        eqs(g.fontCatalog().get("mono").ownerThemeId, "child", "mono owner");
        check(!original.fontCatalog().containsKey("mono"), "original has no mono");
        eqs(g.commonTextStyle.fontId, "sans", "common font");
        eqs(g.commonTextStyle.sizeScale, Integer.valueOf(100), "common scale");
        eqs(g.scopeTextStyles().get("f1").weight, Integer.valueOf(700), "scope weight");
        eqs(g.elementTextStyles().get("speed").fontId, "mono", "element font overridden");
        eqs(g.elementTextStyles().get("speed").sizeScale, Integer.valueOf(150), "element scale inherited");
        // widgets
        eq(original.resolveBox().fillColor, 0xff101010, "original box fill = panel");
        eq(g.resolveBox().fillColor, 0xff00ff00, "grandchild box fill = accent (child token)");
        eqf(g.resolveBox().cornerRadius, 4f, "grandchild box radius");
        eqs(g.resolveBox().material, "liquid_glass", "box material inherited");
        eqf(child.resolveBox().cornerRadius, 8f, "child box radius inherited");
        CanvasThemeSpec.ResolvedGaugeStyle gauge = g.resolveGauge("el.gauge");
        eqf(gauge.strokeWidth, 12f, "element strokeWidth overridden by grandchild");
        check(gauge.showNeedle, "element showNeedle inherited from original");
        eq(gauge.trackColor, 0xff303030, "kind trackColor inherited");
        eqs(g.resolveText("titleText").fontId, "mono", "grandchild text element");
        // layouts
        eqs(g.layoutChain("f1").toString(),
            "[original:canvas_themes/original/layouts/f1.json, child:canvas_themes/child/layouts/f1.json, grandchild:canvas_themes/grandchild/layouts/f1.json]",
            "f1 layout chain");
        eqs(g.layoutChain("shell").toString(), "[original:canvas_themes/original/layouts/shell.json]", "shell chain inherited");
        eqs(g.layoutChain("graphs").toString(), "[grandchild:canvas_themes/grandchild/layouts/graphs.json]", "graphs chain");
        check(g.layoutChain("pit").isEmpty(), "pit chain empty");
        eqs(child.layoutChain("f1").get(1).themeRelativePath, "layouts/f1.json", "theme relative path");
        boolean immutable = false;
        try { g.layoutChain("f1").clear(); } catch (UnsupportedOperationException e) { immutable = true; }
        check(immutable, "layout chain immutable");
        rejects(new Action() { public void run() throws Exception { CanvasThemeCatalog.load(new Dir(new File("/nonexistent")), "canvas_themes").get("x"); }}, "missing catalog");
    }

    static void resolution(File base) throws Exception {
        CanvasThemeSpec t = CanvasThemeCatalog.load(new Dir(base), "valid/canvas_themes").get("original");
        // box: default -> theme -> element
        eq(t.resolveBox().strokeColor, CanvasThemeDefaults.BOX.strokeColor, "box default strokeColor");
        eq(t.resolveBox().fillColor, 0xff101010, "box theme fill");
        eq(t.resolveBox("el.box").fillColor, 0xffee0000, "box element fill");
        eqf(t.resolveBox("el.box").cornerRadius, 2f, "box element radius");
        eqf(t.resolveBox("el.box").strokeWidth, 0f, "box default strokeWidth");
        eqs(t.resolveBox("el.box").material, "liquid_glass", "box theme material kept under element");
        eqs(t.resolveBox(null).cornerShape, "round", "box default shape");
        eq(t.resolveBox("unknown.element").fillColor, 0xff101010, "unknown element = kind level");
        // text
        eq(t.resolveText().mutedColor, 0xff91a5ae, "text default muted");
        eq(t.resolveText().weight, 400, "text default weight");
        eq(t.resolveText().sizeScale, 110, "text theme scale");
        eq(t.resolveText("el.text").sizeScale, 130, "text element scale");
        eq(t.resolveText("el.text").textColor, 0xffffffff, "text theme color under element");
        eqs(t.resolveText("el.text").fontId, "sans", "text theme font");
        eqs(CanvasThemeDefaults.TEXT.fontId, null, "engine default font is system");
        // control
        eq(t.resolveControl().pressedColor, 0xff2f4f5e, "control default pressed");
        eqf(t.resolveControl().cornerRadius, 6f, "control theme radius");
        eqf(t.resolveControl("el.control").cornerRadius, 10f, "control element radius");
        eq(t.resolveControl("el.control").fillColor, 0xff101010, "control theme fill");
        // media
        eq(t.resolveMedia().staleOverlayColor, 0x5510151c, "media default stale");
        eqf(t.resolveMedia().cornerRadius, 5f, "media theme radius");
        eqf(t.resolveMedia("el.media").cornerRadius, 1f, "media element radius");
        eq(t.resolveMedia("el.media").backgroundColor, 0xff101010, "media theme bg");
        // gauge
        eq(t.resolveGauge().valueColor, 0xffa4d9ef, "gauge default value");
        eqs(t.resolveGauge().variant, "arc", "gauge default variant");
        eqf(t.resolveGauge().strokeWidth, 6f, "gauge theme stroke");
        eqf(t.resolveGauge("el.gauge").strokeWidth, 9f, "gauge element stroke");
        check(t.resolveGauge("el.gauge").showNeedle && !t.resolveGauge().showNeedle, "gauge element needle");
        check(t.resolveGauge().showText, "gauge default showText");
        // graph
        eq(t.resolveGraph().zeroLineColor, 0xff49616c, "graph default zero line");
        eqf(t.resolveGraph().strokeWidth, 3f, "graph theme stroke");
        eqf(t.resolveGraph("el.graph").strokeWidth, 4f, "graph element stroke");
        eq(t.resolveGraph("el.graph").lineColor, 0xff00aaff, "graph theme line");
        // image
        eq(t.resolveImage().staleOverlayColor, 0x5510151c, "image default stale");
        eqf(t.resolveImage().cornerRadius, 0f, "image default radius");
        eqs(t.resolveImage().fit, "cover", "image theme fit");
        eqs(t.resolveImage("el.image").fit, "stretch", "image element fit");
        eq(t.resolveImage("el.image").placeholderColor, 0xff202020, "image theme placeholder");
        // shift indicator
        eq(t.resolveShiftIndicator().midColor, 0xffd0ebf8, "shift default mid");
        eq(t.resolveShiftIndicator().highColor, 0xffee0000, "shift theme high");
        eq(t.resolveShiftIndicator("el.shift").highColor, 0xffff0000, "shift element high");
        eq(t.resolveShiftIndicator("el.shift").lowColor, 0xff00aaff, "shift theme low");
        // element / widgetType mismatch
        final CanvasThemeSpec spec = t;
        rejects(new Action() { public void run() { spec.resolveGauge("el.box"); }}, "gauge on box element");
        rejects(new Action() { public void run() { spec.resolveText("el.shift"); }}, "text on shift element");
        rejects(new Action() { public void run() { spec.layoutChain("settings"); }}, "unknown screen id");
    }

    static void fallback(File base) throws Exception {
        CanvasThemeCatalog catalog = CanvasThemeCatalog.load(new Dir(base), "valid/canvas_themes");
        final List<String> calls = new ArrayList<String>();
        CanvasThemeCatalog.FallbackLogger logger = new CanvasThemeCatalog.FallbackLogger() {
            public void onFallback(String requested, String fallback, String reason) {
                calls.add(requested + "->" + fallback);
                check(reason != null && reason.length() > 0, "reason");
            }
        };
        eqs(catalog.resolveOrFallback("child", logger).id, "child", "valid id");
        check(calls.isEmpty(), "logger not called for valid id");
        eqs(catalog.resolveOrFallback("missing_theme", logger).id, "original", "missing falls back");
        eqs(calls.toString(), "[missing_theme->original]", "logger called");
        eqs(catalog.resolveOrFallback(null, logger).id, "original", "null falls back");
        eqs(calls.toString(), "[missing_theme->original, null->original]", "logger called for null");
        eqs(catalog.resolveOrFallback("missing_theme").id, "original", "default stderr logger");
        final CanvasThemeCatalog solo = CanvasThemeCatalog.load(new Dir(base), "noorig/canvas_themes");
        eqs(solo.resolveOrFallback("solo", logger).id, "solo", "solo lookup");
        boolean threw = false;
        try { solo.resolveOrFallback("missing_theme", logger); }
        catch (IllegalStateException expected) { threw = true; }
        check(threw, "missing original throws IllegalStateException");
    }
}
'''

TOKENS = {
    "background": "#FF000000", "panel": "#FF101010", "panelRaised": "#FF202020", "stroke": "#FF303030",
    "textPrimary": "#FFFFFFFF", "textSecondary": "#FFAAAAAA", "accent": "#FF00AAFF", "warning": "#FFFFAA00",
    "critical": "#FFEE0000", "unavailable": "#FF555555", "brand": "#112233",
}


def valid_tree():
    """Relative path -> JSON value (or raw str) for a valid original -> child -> grandchild catalog."""
    root_files = {"colors": "colors.json", "fonts": "fonts.json", "widgets": "widgets.json"}
    return {
        "catalog.json": {"schemaVersion": 1, "themeIds": ["original", "child", "grandchild"]},
        "original/manifest.json": {
            "schemaVersion": 1, "id": "original", "displayName": "Original", "files": dict(root_files),
            "layouts": {"f1": "layouts/f1.json", "shell": "layouts/shell.json"},
        },
        "original/colors.json": {
            "schemaVersion": 1, "tokens": dict(TOKENS),
            "backdrop": {"style": "gradient", "startColor": "background", "endColor": "#000000",
                         "endXPercent": 60, "scanlineColor": "transparent"},
        },
        "original/fonts.json": {
            "schemaVersion": 1,
            "fontCatalog": {"sans": {"name": "Sans", "weights": {"400": "", "700": "fonts/sans-bold.ttf"}}},
            "textStyles": {
                "common": {"fontId": "sans", "weight": 400, "sizeScale": 100},
                "scopes": {"f1": {"weight": 700}},
                "elements": {"speed": {"fontId": "sans", "sizeScale": 150}},
            },
        },
        "original/widgets.json": {
            "schemaVersion": 1,
            "box": {"fillColor": "panel", "cornerRadius": 8, "material": "liquid_glass"},
            "text": {"textColor": "textPrimary", "fontId": "sans", "sizeScale": 110},
            "control": {"fillColor": "panel", "cornerRadius": 6},
            "media": {"backgroundColor": "panel", "cornerRadius": 5},
            "gauge": {"trackColor": "stroke", "strokeWidth": 6},
            "graph": {"lineColor": "accent", "strokeWidth": 3},
            "image": {"placeholderColor": "panelRaised", "fit": "cover"},
            "shiftIndicator": {"lowColor": "accent", "highColor": "critical"},
            "elements": {
                "el.box": {"widgetType": "box", "fillColor": "critical", "cornerRadius": 2},
                "el.text": {"widgetType": "text", "sizeScale": 130},
                "el.control": {"widgetType": "control", "cornerRadius": 10},
                "el.media": {"widgetType": "media", "cornerRadius": 1},
                "el.gauge": {"widgetType": "gauge", "strokeWidth": 9, "showNeedle": True},
                "el.graph": {"widgetType": "graph", "strokeWidth": 4},
                "el.image": {"widgetType": "image", "fit": "stretch"},
                "el.shift": {"widgetType": "shiftIndicator", "highColor": "#FFFF0000"},
            },
        },
        "original/layouts/f1.json": "{}",
        "original/layouts/shell.json": "{}",
        "child/manifest.json": {
            "schemaVersion": 1, "id": "child", "displayName": "Child", "extends": "original",
            "files": {"colors": "colors.json", "fonts": "fonts.json"},
            "layouts": {"f1": "layouts/f1.json"},
        },
        "child/colors.json": {"schemaVersion": 1, "tokens": {"accent": "#FF00FF00", "brand2": "#123456"},
                              "backdrop": {"endXPercent": 40}},
        "child/fonts.json": {
            "schemaVersion": 1,
            "fontCatalog": {"sans": {"weights": {"700": "fonts/child-bold.ttf"}},
                            "mono": {"name": "Mono", "weights": {"400": "fonts/mono.ttf"}}},
            "textStyles": {"elements": {"speed": {"fontId": "mono"}}},
        },
        "child/layouts/f1.json": "{}",
        "grandchild/manifest.json": {
            "schemaVersion": 1, "id": "grandchild", "displayName": "Grandchild", "extends": "child",
            "files": {"widgets": "widgets.json"},
            "layouts": {"f1": "layouts/f1.json", "graphs": "layouts/graphs.json"},
        },
        "grandchild/widgets.json": {
            "schemaVersion": 1,
            "box": {"fillColor": "accent", "cornerRadius": 4},
            "elements": {
                "el.gauge": {"widgetType": "gauge", "strokeWidth": 12},
                "titleText": {"widgetType": "text", "fontId": "mono", "sizeScale": 120},
            },
        },
        "grandchild/layouts/f1.json": "{}",
        "grandchild/layouts/graphs.json": "{}",
    }


def no_original_tree():
    tree = valid_tree()
    out = {"catalog.json": {"schemaVersion": 1, "themeIds": ["solo"]}}
    for path, value in tree.items():
        if path.startswith("original/"):
            out["solo/" + path[len("original/"):]] = copy.deepcopy(value)
    out["solo/manifest.json"].update(id="solo", displayName="Solo")
    return out


def _mutate(fn):
    tree = valid_tree()
    fn(tree)
    return tree


def _set(path, keys, value):
    def apply(tree):
        node = tree[path]
        for key in keys[:-1]:
            node = node[key]
        node[keys[-1]] = value
    return apply


def _delete(path, keys=None):
    def apply(tree):
        if keys is None:
            del tree[path]
            return
        node = tree[path]
        for key in keys[:-1]:
            node = node[key]
        del node[keys[-1]]
    return apply


INVALID_CASES = {
    # catalog
    "catalog_version_2": _set("catalog.json", ["schemaVersion"], 2),
    "catalog_unknown_key": _set("catalog.json", ["themes"], []),
    "catalog_bad_slug": _set("catalog.json", ["themeIds"], ["Original", "child", "grandchild"]),
    "catalog_duplicate_id": _set("catalog.json", ["themeIds"], ["original", "original"]),
    "catalog_empty": _set("catalog.json", ["themeIds"], []),
    # manifest
    "manifest_schema_version_3": _set("original/manifest.json", ["schemaVersion"], 3),
    "manifest_id_mismatch": _set("child/manifest.json", ["id"], "other"),
    "manifest_empty_display_name": _set("child/manifest.json", ["displayName"], " "),
    "manifest_unknown_key": _set("original/manifest.json", ["overview"], {}),
    "legacy_files_components": _set("original/manifest.json", ["files", "components"], "widgets.json"),
    "legacy_files_shell": _set("original/manifest.json", ["files", "shell"], "widgets.json"),
    "legacy_files_overview": _set("child/manifest.json", ["files", "overview"], "colors.json"),
    "root_missing_fonts": _delete("original/manifest.json", ["files", "fonts"]),
    "declared_file_missing": _delete("child/fonts.json"),
    "unknown_layout_screen": _set("child/manifest.json", ["layouts", "settings"], "layouts/f1.json"),
    "layout_path_traversal": _set("child/manifest.json", ["layouts", "pit"], "../original/layouts/f1.json"),
    "layout_absolute_path": _set("child/manifest.json", ["layouts", "pit"], "/layouts/f1.json"),
    "missing_layout_file": _delete("grandchild/layouts/graphs.json"),
    "extends_missing_parent": _set("child/manifest.json", ["extends"], "nope"),
    "extends_self_cycle": _set("child/manifest.json", ["extends"], "child"),
    "extends_cycle": _set("original/manifest.json", ["extends"], "grandchild"),
    # colors
    "unknown_color_token": _set("original/widgets.json", ["box", "fillColor"], "panelz"),
    "invalid_hex_color": _set("original/widgets.json", ["gauge", "trackColor"], "#12345"),
    "invalid_token_value": _set("child/colors.json", ["tokens", "accent"], "accent"),
    "missing_semantic_token": _delete("original/colors.json", ["tokens", "unavailable"]),
    "backdrop_end_out_of_range": _set("child/colors.json", ["backdrop", "endXPercent"], 150),
    "backdrop_bad_style": _set("original/colors.json", ["backdrop", "style"], "image"),
    "colors_unknown_key": _set("child/colors.json", ["palette"], {}),
    # fonts
    "invalid_font_id_widget": _set("original/widgets.json", ["text", "fontId"], "serif"),
    "invalid_font_id_text_style": _set("original/fonts.json", ["textStyles", "scopes", "f1", "fontId"], "serif"),
    "invalid_font_weight_key": _set("original/fonts.json", ["fontCatalog", "sans", "weights", "450"], ""),
    "invalid_font_weight_value": _set("original/fonts.json", ["textStyles", "common", "weight"], 1000),
    "font_path_traversal": _set("child/fonts.json", ["fontCatalog", "mono", "weights", "400"], "../x.ttf"),
    "font_family_without_name": _set("child/fonts.json", ["fontCatalog", "serif"], {"weights": {"400": ""}}),
    # widgets: layout / geometry keys
    "widgets_padding": _set("original/widgets.json", ["box", "padding"], 4),
    "widgets_x": _set("original/widgets.json", ["elements", "el.box", "x"], 1),
    "widgets_width": _set("original/widgets.json", ["text", "width"], 10),
    "widgets_gap_top_level": _set("original/widgets.json", ["gap"], 2),
    "widgets_grid": _set("grandchild/widgets.json", ["box", "grid"], {}),
    "widgets_padding_left": _set("grandchild/widgets.json", ["elements", "titleText", "paddingLeft"], 2),
    # widgets: strict fields
    "widgets_unknown_key": _set("original/widgets.json", ["box", "glow"], 1),
    "widgets_unknown_kind": _set("original/widgets.json", ["components"], {}),
    "negative_corner_radius": _set("original/widgets.json", ["box", "cornerRadius"], -1),
    "gauge_stroke_zero": _set("original/widgets.json", ["gauge", "strokeWidth"], 0),
    "graph_stroke_negative": _set("original/widgets.json", ["graph", "strokeWidth"], -2),
    "blur_radius_out_of_range": _set("original/widgets.json", ["box", "blurRadius"], 37),
    "corner_mask_out_of_range": _set("original/widgets.json", ["box", "cornerMask"], 16),
    "bad_material": _set("original/widgets.json", ["control", "material"], "glass"),
    "size_scale_out_of_range": _set("original/widgets.json", ["text", "sizeScale"], 201),
    "element_field_of_other_kind": _set("original/widgets.json", ["elements", "el.box", "strokeWidthX"], 1),
    "element_gauge_field_on_box": _set("original/widgets.json", ["elements", "el.box", "showNeedle"], True),
    "element_missing_widget_type": _delete("original/widgets.json", ["elements", "el.box", "widgetType"]),
    "element_unknown_widget_type": _set("original/widgets.json", ["elements", "el.box", "widgetType"], "button"),
    "element_widget_type_changed_by_child": _set("grandchild/widgets.json", ["elements", "el.box"],
                                                 {"widgetType": "gauge", "strokeWidth": 3}),
    "widgets_schema_version_3": _set("grandchild/widgets.json", ["schemaVersion"], 3),
}


def write_tree(directory, tree):
    for rel, value in tree.items():
        path = directory / rel
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(value if isinstance(value, str) else json.dumps(value, indent=2), encoding="utf-8")


class CanvasThemeTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.java, javac = java_tools()
        cls.tmp = Path(tempfile.mkdtemp(prefix="canvas-theme-"))
        classes = cls.tmp / "classes"
        classes.mkdir()
        harness = cls.tmp / "CanvasThemeHarness.java"
        harness.write_text(HARNESS, encoding="utf-8")
        sources = sorted(str(p) for p in SOURCE.rglob("*.java"))
        subprocess.run([javac, "-encoding", "UTF-8", "-d", str(classes)] + sources + [str(harness)],
                       check=True, text=True)
        cls.classes = classes
        cls.fixtures = cls.tmp / "fixtures"
        write_tree(cls.fixtures / "valid/canvas_themes", valid_tree())
        write_tree(cls.fixtures / "noorig/canvas_themes", no_original_tree())
        for name, mutation in INVALID_CASES.items():
            write_tree(cls.fixtures / "invalid" / name / "canvas_themes", _mutate(mutation))

    @classmethod
    def tearDownClass(cls):
        shutil.rmtree(cls.tmp, ignore_errors=True)

    def run_harness(self, mode, *extra):
        result = subprocess.run([self.java, "-cp", str(self.classes), "CanvasThemeHarness", mode,
                                 str(self.fixtures)] + list(extra), text=True, capture_output=True)
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertIn("OK " + mode, result.stdout)
        return result

    def test_java7_source_constraints(self):
        banned = ("import android.", "import org.json", "com.veloster.dashboard.theme", "com.veloster.dashboard.vehicle",
                  "com.veloster.dashboard.view", "->", "::", "java.util.stream", "java.nio.file", "Objects.",
                  "StandardCharsets", "Optional", "String.join")
        for path in SOURCE.rglob("*.java"):
            text = path.read_text(encoding="utf-8")
            code = re.sub(r"/\*.*?\*/|//[^\n]*", "", text, flags=re.S)
            for token in ("->", "::"):
                self.assertNotIn(token, code, f"{path.name} uses {token}")
            for token in banned:
                if token in ("->", "::"):
                    continue
                self.assertNotIn(token, text, f"{path.name} uses {token}")

    def test_json_strictness_and_paths(self):
        self.run_harness("json")

    def test_extends_inheritance_and_layout_chain(self):
        self.run_harness("inheritance")

    def test_three_layer_resolution_for_all_widget_types(self):
        self.run_harness("resolution")

    def test_missing_theme_fallback(self):
        result = self.run_harness("fallback")
        self.assertIn("canvas theme fallback: requested=missing_theme fallback=original", result.stderr)

    def test_strict_rejections(self):
        result = self.run_harness("rejections", *INVALID_CASES)
        for name in INVALID_CASES:
            self.assertIn(name + " -> ", result.stdout)


if __name__ == "__main__":
    unittest.main()
