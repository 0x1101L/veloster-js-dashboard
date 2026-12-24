package com.veloster.dashboard.engine.canvastheme;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Loads canvas_themes/catalog.json and every &lt;id&gt;/manifest.json, resolves {@code extends}
 * inheritance and exposes merged {@link CanvasThemeSpec}s. Strict: any unknown key, legacy key,
 * bad reference or missing file rejects the whole catalog with IllegalArgumentException.
 */
public final class CanvasThemeCatalog {
    public static final String DEFAULT_ROOT = "canvas_themes";
    public static final String ORIGINAL_THEME_ID = "original";
    public static final int SCHEMA_VERSION = 1;

    public interface FallbackLogger {
        void onFallback(String requestedThemeId, String fallbackThemeId, String reason);
    }

    public static final FallbackLogger STDERR_LOGGER = new FallbackLogger() {
        @Override public void onFallback(String requestedThemeId, String fallbackThemeId, String reason) {
            System.err.println("canvas theme fallback: requested=" + requestedThemeId
                    + " fallback=" + fallbackThemeId + " reason=" + reason);
        }
    };

    private final String rootDir;
    private final List<String> themeIds;
    private final Map<String, CanvasThemeSpec> themes;

    private CanvasThemeCatalog(String rootDir, List<String> themeIds, Map<String, CanvasThemeSpec> themes) {
        this.rootDir = rootDir;
        this.themeIds = Collections.unmodifiableList(new ArrayList<String>(themeIds));
        this.themes = Collections.unmodifiableMap(new LinkedHashMap<String, CanvasThemeSpec>(themes));
    }

    public String rootDir() { return rootDir; }
    public List<String> themeIds() { return themeIds; }
    public boolean contains(String themeId) { return themeId != null && themes.containsKey(themeId); }
    public CanvasThemeSpec get(String themeId) {
        CanvasThemeSpec spec = themeId == null ? null : themes.get(themeId);
        if (spec == null) throw new IllegalArgumentException("unknown canvas theme: " + themeId);
        return spec;
    }

    public CanvasThemeSpec resolveOrFallback(String requestedThemeId) {
        return resolveOrFallback(requestedThemeId, STDERR_LOGGER);
    }

    public CanvasThemeSpec resolveOrFallback(String requestedThemeId, FallbackLogger logger) {
        if (requestedThemeId != null) {
            CanvasThemeSpec spec = themes.get(requestedThemeId);
            if (spec != null) return spec;
        }
        CanvasThemeSpec original = themes.get(ORIGINAL_THEME_ID);
        if (original == null)
            throw new IllegalStateException("canvas theme '" + requestedThemeId + "' missing and fallback '"
                    + ORIGINAL_THEME_ID + "' is not in the catalog");
        String reason = requestedThemeId == null ? "no theme id requested"
                : "theme '" + requestedThemeId + "' not found in catalog";
        if (logger != null) logger.onFallback(requestedThemeId, ORIGINAL_THEME_ID, reason);
        return original;
    }

    // ---------------------------------------------------------------- loading
    public static CanvasThemeCatalog load(CanvasThemeAssetSource source) throws IOException {
        return load(source, DEFAULT_ROOT);
    }

    public static CanvasThemeCatalog load(CanvasThemeAssetSource source, String rootDir) throws IOException {
        if (source == null) throw new IllegalArgumentException("asset source is null");
        CanvasThemeAssetSource.Paths.requireRelative(rootDir);
        Map<String, Object> catalog;
        try {
            catalog = readObject(source, rootDir + "/catalog.json");
            CanvasThemeJson.requireOnlyKeys(catalog, "schemaVersion", "themeIds");
            requireVersion(catalog);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("catalog.json: " + e.getMessage(), e);
        }
        List<Object> rawIds = CanvasThemeJson.requireList(catalog.get("themeIds"));
        if (rawIds.isEmpty()) throw new IllegalArgumentException("catalog.json: themeIds is empty");
        ArrayList<String> ids = new ArrayList<String>();
        for (Object raw : rawIds) {
            String id = CanvasThemeSpec.requireSlug(raw, "theme id");
            if (ids.contains(id)) throw new IllegalArgumentException("catalog.json: duplicate theme id: " + id);
            ids.add(id);
        }

        LinkedHashMap<String, RawTheme> raws = new LinkedHashMap<String, RawTheme>();
        for (String id : ids) {
            try {
                raws.put(id, readTheme(source, rootDir, id));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("canvas theme '" + id + "': " + e.getMessage(), e);
            }
        }
        for (RawTheme raw : raws.values())
            if (raw.extendsId != null && !raws.containsKey(raw.extendsId))
                throw new IllegalArgumentException("canvas theme '" + raw.id + "' extends missing theme '" + raw.extendsId + "'");

        LinkedHashMap<String, CanvasThemeSpec> specs = new LinkedHashMap<String, CanvasThemeSpec>();
        for (String id : ids) {
            ArrayList<RawTheme> chain = new ArrayList<RawTheme>();
            Set<String> seen = new HashSet<String>();
            RawTheme cursor = raws.get(id);
            while (cursor != null) {
                if (!seen.add(cursor.id))
                    throw new IllegalArgumentException("canvas theme extends cycle involving '" + cursor.id + "' (from '" + id + "')");
                chain.add(0, cursor);
                cursor = cursor.extendsId == null ? null : raws.get(cursor.extendsId);
            }
            try {
                specs.put(id, merge(chain, rootDir));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("canvas theme '" + id + "': " + e.getMessage(), e);
            }
        }
        return new CanvasThemeCatalog(rootDir, ids, specs);
    }

    private static final class RawTheme {
        String id, displayName, extendsId;
        Map<String, Object> colors, fonts, widgets;
        final LinkedHashMap<String, String> layouts = new LinkedHashMap<String, String>();
    }

    private static Map<String, Object> readObject(CanvasThemeAssetSource source, String path) throws IOException {
        if (!source.exists(path)) throw new IllegalArgumentException("missing file: " + path);
        return CanvasThemeJson.requireObject(CanvasThemeJson.parse(source.readText(path)));
    }

    private static void requireVersion(Map<String, Object> object) {
        if (!object.containsKey("schemaVersion")) throw new IllegalArgumentException("missing schemaVersion");
        int version = CanvasThemeJson.requireInt(object.get("schemaVersion"));
        if (version != SCHEMA_VERSION) throw new IllegalArgumentException("unsupported schemaVersion: " + version);
    }

    private static RawTheme readTheme(CanvasThemeAssetSource source, String rootDir, String id) throws IOException {
        String dir = rootDir + "/" + id;
        Map<String, Object> m = readObject(source, dir + "/manifest.json");
        CanvasThemeJson.requireOnlyKeys(m, "schemaVersion", "id", "displayName", "extends", "files", "layouts");
        requireVersion(m);
        RawTheme raw = new RawTheme();
        raw.id = CanvasThemeJson.requireString(m.get("id"));
        if (!id.equals(raw.id)) throw new IllegalArgumentException("manifest id '" + raw.id + "' does not match directory '" + id + "'");
        raw.displayName = CanvasThemeJson.requireString(m.get("displayName"));
        if (raw.displayName.trim().length() == 0) throw new IllegalArgumentException("empty displayName");
        if (m.containsKey("extends")) raw.extendsId = CanvasThemeSpec.requireSlug(m.get("extends"), "extends");

        if (!m.containsKey("files")) throw new IllegalArgumentException("missing files");
        Map<String, Object> files = CanvasThemeJson.requireObject(m.get("files"));
        CanvasThemeJson.requireOnlyKeys(files, "colors", "fonts", "widgets");
        if (raw.extendsId == null)
            for (String required : new String[]{"colors", "fonts", "widgets"})
                if (!files.containsKey(required)) throw new IllegalArgumentException("root theme must declare files." + required);
        for (Map.Entry<String, Object> e : files.entrySet()) {
            String path = dir + "/" + CanvasThemeAssetSource.Paths.requireRelative(CanvasThemeJson.requireString(e.getValue()));
            Map<String, Object> content;
            try {
                content = readObject(source, path);
                if ("colors".equals(e.getKey())) raw.colors = validateColors(content);
                else if ("fonts".equals(e.getKey())) raw.fonts = validateFonts(content);
                else raw.widgets = validateWidgets(content);
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException(path + ": " + ex.getMessage(), ex);
            }
        }

        if (m.containsKey("layouts")) {
            Map<String, Object> layouts = CanvasThemeJson.requireObject(m.get("layouts"));
            for (Map.Entry<String, Object> e : layouts.entrySet()) {
                if (!CanvasThemeSpec.contains(CanvasThemeSpec.SCREEN_IDS, e.getKey()))
                    throw new IllegalArgumentException("unknown layout screen id: " + e.getKey());
                String rel = CanvasThemeAssetSource.Paths.requireRelative(CanvasThemeJson.requireString(e.getValue()));
                if (!source.exists(dir + "/" + rel)) throw new IllegalArgumentException("missing layout file: " + dir + "/" + rel);
                raw.layouts.put(e.getKey(), rel);
            }
        }
        return raw;
    }

    // ---------------------------------------------------------------- file validation (shape + value domains)
    private static Map<String, Object> validateColors(Map<String, Object> c) {
        CanvasThemeJson.requireOnlyKeys(c, "schemaVersion", "tokens", "backdrop");
        requireVersion(c);
        LinkedHashMap<String, Object> out = new LinkedHashMap<String, Object>();
        LinkedHashMap<String, Integer> tokens = new LinkedHashMap<String, Integer>();
        if (c.containsKey("tokens")) {
            for (Map.Entry<String, Object> e : CanvasThemeJson.requireObject(c.get("tokens")).entrySet()) {
                String name = e.getKey();
                if (!CanvasThemeSpec.TOKEN_NAME.matcher(name).matches() || "transparent".equals(name))
                    throw new IllegalArgumentException("invalid color token name: " + name);
                tokens.put(name, Integer.valueOf(CanvasThemeJson.parseColorArgb(CanvasThemeJson.requireString(e.getValue()))));
            }
        }
        out.put("tokens", tokens);
        LinkedHashMap<String, Object> backdrop = new LinkedHashMap<String, Object>();
        if (c.containsKey("backdrop")) {
            Map<String, Object> b = CanvasThemeJson.requireObject(c.get("backdrop"));
            CanvasThemeJson.requireOnlyKeys(b, "style", "startColor", "endColor", "endXPercent", "scanlineColor");
            for (Map.Entry<String, Object> e : b.entrySet()) {
                String key = e.getKey();
                if ("style".equals(key)) {
                    String style = CanvasThemeJson.requireString(e.getValue());
                    if (!CanvasThemeSpec.contains(CanvasThemeSpec.BACKDROP_STYLES, style))
                        throw new IllegalArgumentException("invalid backdrop style: " + style);
                    backdrop.put(key, style);
                } else if ("endXPercent".equals(key)) {
                    float v = CanvasThemeJson.requireFloat(e.getValue());
                    if (v < 0f || v > 100f) throw new IllegalArgumentException("backdrop.endXPercent out of range 0..100: " + v);
                    backdrop.put(key, Float.valueOf(v));
                } else {
                    backdrop.put(key, CanvasThemeSpec.requireColorRef(e.getValue()));
                }
            }
        }
        out.put("backdrop", backdrop);
        return out;
    }

    private static Map<String, Object> validateFonts(Map<String, Object> f) {
        CanvasThemeJson.requireOnlyKeys(f, "schemaVersion", "fontCatalog", "textStyles");
        requireVersion(f);
        LinkedHashMap<String, Object> out = new LinkedHashMap<String, Object>();
        LinkedHashMap<String, Object> catalog = new LinkedHashMap<String, Object>();
        if (f.containsKey("fontCatalog")) {
            for (Map.Entry<String, Object> e : CanvasThemeJson.requireObject(f.get("fontCatalog")).entrySet()) {
                String familyId = CanvasThemeSpec.requireSlug(e.getKey(), "font family id");
                Map<String, Object> family = CanvasThemeJson.requireObject(e.getValue());
                CanvasThemeJson.requireOnlyKeys(family, "name", "weights");
                LinkedHashMap<String, Object> norm = new LinkedHashMap<String, Object>();
                if (family.containsKey("name")) {
                    String name = CanvasThemeJson.requireString(family.get("name"));
                    if (name.trim().length() == 0) throw new IllegalArgumentException("empty font name: " + familyId);
                    norm.put("name", name);
                }
                LinkedHashMap<Integer, String> weights = new LinkedHashMap<Integer, String>();
                if (family.containsKey("weights")) {
                    for (Map.Entry<String, Object> w : CanvasThemeJson.requireObject(family.get("weights")).entrySet()) {
                        int weight = parseWeightKey(w.getKey());
                        String path = CanvasThemeJson.requireString(w.getValue());
                        if (path.length() > 0) CanvasThemeAssetSource.Paths.requireRelative(path);
                        weights.put(Integer.valueOf(weight), path);
                    }
                }
                norm.put("weights", weights);
                catalog.put(familyId, norm);
            }
        }
        out.put("fontCatalog", catalog);
        LinkedHashMap<String, Object> styles = new LinkedHashMap<String, Object>();
        if (f.containsKey("textStyles")) {
            Map<String, Object> t = CanvasThemeJson.requireObject(f.get("textStyles"));
            CanvasThemeJson.requireOnlyKeys(t, "common", "scopes", "elements");
            if (t.containsKey("common")) styles.put("common", validateTextStyle(CanvasThemeJson.requireObject(t.get("common"))));
            for (String group : new String[]{"scopes", "elements"}) {
                LinkedHashMap<String, Object> entries = new LinkedHashMap<String, Object>();
                if (t.containsKey(group))
                    for (Map.Entry<String, Object> e : CanvasThemeJson.requireObject(t.get(group)).entrySet())
                        entries.put(CanvasThemeSpec.requireElementId(e.getKey()), validateTextStyle(CanvasThemeJson.requireObject(e.getValue())));
                styles.put(group, entries);
            }
        }
        out.put("textStyles", styles);
        return out;
    }

    private static int parseWeightKey(String key) {
        if (key.length() != 3 || key.charAt(0) < '1' || key.charAt(0) > '9' || !key.endsWith("00"))
            throw new IllegalArgumentException("invalid font weight key: " + key);
        return Integer.parseInt(key);
    }

    private static Map<String, Object> validateTextStyle(Map<String, Object> s) {
        CanvasThemeJson.requireOnlyKeys(s, "fontId", "weight", "sizeScale");
        LinkedHashMap<String, Object> out = new LinkedHashMap<String, Object>();
        if (s.containsKey("fontId")) out.put("fontId", CanvasThemeSpec.requireSlug(s.get("fontId"), "fontId"));
        if (s.containsKey("weight")) out.put("weight", Integer.valueOf(CanvasThemeSpec.requireWeight(s.get("weight"))));
        if (s.containsKey("sizeScale")) out.put("sizeScale", Integer.valueOf(CanvasThemeSpec.requireRange(s.get("sizeScale"), 50, 200, "sizeScale")));
        return out;
    }

    private static void rejectLayoutKeys(Object value, String path) {
        if (value instanceof Map) {
            for (Map.Entry<String, Object> e : CanvasThemeJson.requireObject(value).entrySet()) {
                if (CanvasThemeSpec.contains(CanvasThemeSpec.FORBIDDEN_LAYOUT_KEYS, e.getKey()))
                    throw new IllegalArgumentException("layout/geometry key not allowed in widgets.json: " + path + e.getKey());
                rejectLayoutKeys(e.getValue(), path + e.getKey() + ".");
            }
        } else if (value instanceof List) {
            for (Object item : CanvasThemeJson.requireList(value)) rejectLayoutKeys(item, path);
        }
    }

    private static Map<String, Object> validateWidgets(Map<String, Object> w) {
        rejectLayoutKeys(w, "");
        String[] allowed = new String[CanvasThemeSpec.WIDGET_KINDS.length + 2];
        allowed[0] = "schemaVersion"; allowed[1] = "elements";
        System.arraycopy(CanvasThemeSpec.WIDGET_KINDS, 0, allowed, 2, CanvasThemeSpec.WIDGET_KINDS.length);
        CanvasThemeJson.requireOnlyKeys(w, allowed);
        requireVersion(w);
        LinkedHashMap<String, Object> out = new LinkedHashMap<String, Object>();
        for (String kind : CanvasThemeSpec.WIDGET_KINDS)
            if (w.containsKey(kind))
                out.put(kind, CanvasThemeSpec.validateWidgetFields(kind, CanvasThemeJson.requireObject(w.get(kind)), false));
        LinkedHashMap<String, Object> elements = new LinkedHashMap<String, Object>();
        if (w.containsKey("elements")) {
            for (Map.Entry<String, Object> e : CanvasThemeJson.requireObject(w.get("elements")).entrySet()) {
                String elementId = CanvasThemeSpec.requireElementId(e.getKey());
                Map<String, Object> block = CanvasThemeJson.requireObject(e.getValue());
                if (!block.containsKey("widgetType")) throw new IllegalArgumentException("elements." + elementId + " missing widgetType");
                String kind = CanvasThemeJson.requireString(block.get("widgetType"));
                if (!CanvasThemeSpec.contains(CanvasThemeSpec.WIDGET_KINDS, kind))
                    throw new IllegalArgumentException("elements." + elementId + " unknown widgetType: " + kind);
                try {
                    elements.put(elementId, CanvasThemeSpec.validateWidgetFields(kind, block, true));
                } catch (IllegalArgumentException ex) {
                    throw new IllegalArgumentException("elements." + elementId + ": " + ex.getMessage(), ex);
                }
            }
        }
        out.put("elements", elements);
        return out;
    }

    // ---------------------------------------------------------------- merge (root ancestor -> leaf)
    @SuppressWarnings("unchecked")
    private static CanvasThemeSpec merge(List<RawTheme> chain, String rootDir) {
        LinkedHashMap<String, Integer> tokens = new LinkedHashMap<String, Integer>();
        LinkedHashMap<String, Object> backdrop = new LinkedHashMap<String, Object>();
        LinkedHashMap<String, String[]> familyNames = new LinkedHashMap<String, String[]>(); // {name, owner}
        LinkedHashMap<String, LinkedHashMap<Integer, CanvasThemeSpec.FontWeight>> familyWeights =
                new LinkedHashMap<String, LinkedHashMap<Integer, CanvasThemeSpec.FontWeight>>();
        LinkedHashMap<String, Object> common = new LinkedHashMap<String, Object>();
        LinkedHashMap<String, LinkedHashMap<String, Object>> scopes = new LinkedHashMap<String, LinkedHashMap<String, Object>>();
        LinkedHashMap<String, LinkedHashMap<String, Object>> textElements = new LinkedHashMap<String, LinkedHashMap<String, Object>>();
        LinkedHashMap<String, Map<String, Object>> kinds = new LinkedHashMap<String, Map<String, Object>>();
        LinkedHashMap<String, Map<String, Object>> elements = new LinkedHashMap<String, Map<String, Object>>();
        LinkedHashMap<String, List<CanvasThemeSpec.LayoutOverrideRef>> layouts = new LinkedHashMap<String, List<CanvasThemeSpec.LayoutOverrideRef>>();
        ArrayList<String> lineage = new ArrayList<String>();

        for (RawTheme t : chain) {
            lineage.add(t.id);
            if (t.colors != null) {
                tokens.putAll((Map<String, Integer>) t.colors.get("tokens"));
                backdrop.putAll((Map<String, Object>) t.colors.get("backdrop"));
            }
            if (t.fonts != null) {
                Map<String, Object> catalog = (Map<String, Object>) t.fonts.get("fontCatalog");
                for (Map.Entry<String, Object> e : catalog.entrySet()) {
                    Map<String, Object> family = (Map<String, Object>) e.getValue();
                    if (family.containsKey("name")) familyNames.put(e.getKey(), new String[]{(String) family.get("name"), t.id});
                    else if (!familyNames.containsKey(e.getKey())) familyNames.put(e.getKey(), new String[]{null, t.id});
                    LinkedHashMap<Integer, CanvasThemeSpec.FontWeight> weights = familyWeights.get(e.getKey());
                    if (weights == null) { weights = new LinkedHashMap<Integer, CanvasThemeSpec.FontWeight>(); familyWeights.put(e.getKey(), weights); }
                    for (Map.Entry<Integer, String> w : ((Map<Integer, String>) family.get("weights")).entrySet())
                        weights.put(w.getKey(), new CanvasThemeSpec.FontWeight(w.getKey().intValue(), w.getValue(), t.id));
                }
                Map<String, Object> styles = (Map<String, Object>) t.fonts.get("textStyles");
                if (styles.containsKey("common")) common.putAll((Map<String, Object>) styles.get("common"));
                mergeNested(scopes, (Map<String, Object>) styles.get("scopes"));
                mergeNested(textElements, (Map<String, Object>) styles.get("elements"));
            }
            if (t.widgets != null) {
                for (String kind : CanvasThemeSpec.WIDGET_KINDS) {
                    Map<String, Object> block = (Map<String, Object>) t.widgets.get(kind);
                    if (block == null) continue;
                    Map<String, Object> merged = kinds.get(kind);
                    if (merged == null) { merged = new LinkedHashMap<String, Object>(); kinds.put(kind, merged); }
                    merged.putAll(block);
                }
                for (Map.Entry<String, Object> e : ((Map<String, Object>) t.widgets.get("elements")).entrySet()) {
                    Map<String, Object> block = (Map<String, Object>) e.getValue();
                    Map<String, Object> merged = elements.get(e.getKey());
                    if (merged == null) { merged = new LinkedHashMap<String, Object>(); elements.put(e.getKey(), merged); }
                    else if (!merged.get("widgetType").equals(block.get("widgetType")))
                        throw new IllegalArgumentException("widgets.elements." + e.getKey() + " changes widgetType from "
                                + merged.get("widgetType") + " to " + block.get("widgetType") + " in theme '" + t.id + "'");
                    merged.putAll(block);
                }
            }
            for (Map.Entry<String, String> e : t.layouts.entrySet()) {
                List<CanvasThemeSpec.LayoutOverrideRef> refs = layouts.get(e.getKey());
                if (refs == null) { refs = new ArrayList<CanvasThemeSpec.LayoutOverrideRef>(); layouts.put(e.getKey(), refs); }
                refs.add(new CanvasThemeSpec.LayoutOverrideRef(t.id, e.getValue(), rootDir + "/" + t.id + "/" + e.getValue()));
            }
        }

        LinkedHashMap<String, CanvasThemeSpec.FontFamily> families = new LinkedHashMap<String, CanvasThemeSpec.FontFamily>();
        for (Map.Entry<String, String[]> e : familyNames.entrySet())
            families.put(e.getKey(), new CanvasThemeSpec.FontFamily(e.getKey(), e.getValue()[0], e.getValue()[1], familyWeights.get(e.getKey())));

        RawTheme leaf = chain.get(chain.size() - 1);
        return new CanvasThemeSpec(leaf.id, leaf.displayName, leaf.extendsId, lineage, tokens, backdrop, families,
                textStyle(common), textStyles(scopes), textStyles(textElements), kinds, elements, layouts);
    }

    @SuppressWarnings("unchecked")
    private static void mergeNested(Map<String, LinkedHashMap<String, Object>> target, Map<String, Object> source) {
        if (source == null) return;
        for (Map.Entry<String, Object> e : source.entrySet()) {
            LinkedHashMap<String, Object> merged = target.get(e.getKey());
            if (merged == null) { merged = new LinkedHashMap<String, Object>(); target.put(e.getKey(), merged); }
            merged.putAll((Map<String, Object>) e.getValue());
        }
    }

    private static CanvasThemeSpec.TextStyle textStyle(Map<String, Object> m) {
        return new CanvasThemeSpec.TextStyle((String) m.get("fontId"), (Integer) m.get("weight"), (Integer) m.get("sizeScale"));
    }

    private static Map<String, CanvasThemeSpec.TextStyle> textStyles(Map<String, LinkedHashMap<String, Object>> m) {
        LinkedHashMap<String, CanvasThemeSpec.TextStyle> out = new LinkedHashMap<String, CanvasThemeSpec.TextStyle>();
        for (Map.Entry<String, LinkedHashMap<String, Object>> e : m.entrySet()) out.put(e.getKey(), textStyle(e.getValue()));
        return out;
    }
}
