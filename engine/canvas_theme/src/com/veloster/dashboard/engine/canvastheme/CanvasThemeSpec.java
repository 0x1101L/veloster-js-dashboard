package com.veloster.dashboard.engine.canvastheme;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Immutable, fully merged canvas theme (colors + fonts + widget visuals + layout override chain).
 * Built only by {@link CanvasThemeCatalog}. Pure Java 7 / API 17, no android.* dependencies.
 *
 * Widget style resolution is strictly three layers:
 * {@link CanvasThemeDefaults} -> merged widgets.&lt;kind&gt; -> merged widgets.elements.&lt;elementId&gt;.
 */
public final class CanvasThemeSpec {
    public static final String[] SEMANTIC_TOKENS = {
            "background", "panel", "panelRaised", "stroke", "textPrimary", "textSecondary",
            "accent", "warning", "critical", "unavailable"
    };
    public static final String[] WIDGET_KINDS = {
            "box", "text", "control", "media", "gauge", "graph", "image", "shiftIndicator"
    };
    public static final String[] SCREEN_IDS = {
            "shell", "overview", "f1", "graphs", "gauges", "performance", "pit", "media_bar"
    };
    /** Layout / geometry keys that may never appear anywhere inside widgets.json. */
    public static final String[] FORBIDDEN_LAYOUT_KEYS = {
            "x", "y", "width", "height", "left", "top", "right", "bottom",
            "padding", "paddingLeft", "paddingTop", "paddingRight", "paddingBottom",
            "margin", "gap", "horizontalGap", "verticalGap", "columns", "rows", "grid",
            "span", "bounds", "position", "layout"
    };

    static final Pattern SLUG = Pattern.compile("^[a-z0-9][a-z0-9_-]*$");
    static final Pattern TOKEN_NAME = Pattern.compile("^[a-z][A-Za-z0-9]*$");
    static final Pattern ELEMENT_ID = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9_.:-]*$");

    static final String[] MATERIALS = {"flat", "material_auto", "liquid_glass"};
    static final String[] CORNER_SHAPES = {"round", "squircle", "chamfer_4", "chamfer_diag"};
    static final String[] GAUGE_VARIANTS = {"arc", "linear"};
    static final String[] IMAGE_FITS = {"stretch", "contain", "cover"};
    static final String[] BACKDROP_STYLES = {"none", "solid", "gradient"};

    // ---------------------------------------------------------------- field schema
    static final int COLOR = 0, FLOAT_NONNEG = 1, FLOAT_POS = 2, INT_RANGE = 3, ENUM = 4, BOOL = 5,
            FONT_ID = 6, WEIGHT = 7;

    static final class Field {
        final String name; final int type; final String[] options; final int min, max;
        Field(String name, int type, String[] options, int min, int max) {
            this.name = name; this.type = type; this.options = options; this.min = min; this.max = max;
        }
    }
    private static Field color(String n) { return new Field(n, COLOR, null, 0, 0); }
    private static Field nonNeg(String n) { return new Field(n, FLOAT_NONNEG, null, 0, 0); }
    private static Field positive(String n) { return new Field(n, FLOAT_POS, null, 0, 0); }
    private static Field range(String n, int min, int max) { return new Field(n, INT_RANGE, null, min, max); }
    private static Field oneOf(String n, String[] options) { return new Field(n, ENUM, options, 0, 0); }
    private static Field bool(String n) { return new Field(n, BOOL, null, 0, 0); }

    private static final Map<String, Field[]> SCHEMA = new LinkedHashMap<String, Field[]>();
    static {
        SCHEMA.put("box", new Field[]{color("fillColor"), color("strokeColor"), color("textColor"),
                nonNeg("cornerRadius"), oneOf("cornerShape", CORNER_SHAPES), range("cornerMask", -1, 15),
                nonNeg("strokeWidth"), oneOf("material", MATERIALS), range("blurRadius", 0, 36),
                range("topAlpha", 0, 255), range("bottomAlpha", 0, 255), color("highlightColor"), color("shadowColor")});
        SCHEMA.put("text", new Field[]{color("textColor"), color("mutedColor"), new Field("fontId", FONT_ID, null, 0, 0),
                new Field("weight", WEIGHT, null, 0, 0), range("sizeScale", 50, 200)});
        SCHEMA.put("control", new Field[]{color("fillColor"), color("pressedColor"), color("focusedColor"), color("textColor"),
                color("disabledFillColor"), color("disabledTextColor"), nonNeg("cornerRadius"), oneOf("material", MATERIALS)});
        SCHEMA.put("media", new Field[]{color("backgroundColor"), color("textColor"), color("mutedColor"),
                color("staleOverlayColor"), nonNeg("cornerRadius"), oneOf("material", MATERIALS)});
        SCHEMA.put("gauge", new Field[]{color("trackColor"), color("valueColor"), color("textColor"), color("mutedColor"),
                positive("strokeWidth"), oneOf("variant", GAUGE_VARIANTS), bool("showTicks"), bool("showNeedle"), bool("showText")});
        SCHEMA.put("graph", new Field[]{color("backgroundColor"), color("lineColor"), color("gridColor"),
                color("zeroLineColor"), positive("strokeWidth")});
        SCHEMA.put("image", new Field[]{color("placeholderColor"), color("staleOverlayColor"), nonNeg("cornerRadius"),
                oneOf("fit", IMAGE_FITS)});
        SCHEMA.put("shiftIndicator", new Field[]{color("lowColor"), color("midColor"), color("highColor"),
                color("inactiveColor"), color("shiftColor"), color("textColor"), color("mutedColor")});
    }

    static boolean contains(String[] values, String value) {
        for (String v : values) if (v.equals(value)) return true;
        return false;
    }
    static String requireSlug(Object value, String what) {
        String s = CanvasThemeJson.requireString(value);
        if (!SLUG.matcher(s).matches()) throw new IllegalArgumentException("invalid " + what + ": " + s);
        return s;
    }
    static String requireElementId(String id) {
        if (!ELEMENT_ID.matcher(id).matches()) throw new IllegalArgumentException("invalid element id: " + id);
        return id;
    }
    static int requireWeight(Object value) {
        int w = CanvasThemeJson.requireInt(value);
        if (w < 100 || w > 900 || w % 100 != 0) throw new IllegalArgumentException("invalid font weight: " + w);
        return w;
    }
    static int requireRange(Object value, int min, int max, String what) {
        int v = CanvasThemeJson.requireInt(value);
        if (v < min || v > max) throw new IllegalArgumentException(what + " out of range " + min + ".." + max + ": " + v);
        return v;
    }
    /** Shape check for a color reference: #RRGGBB / #AARRGGBB, "transparent", or a token-shaped name. */
    static String requireColorRef(Object value) {
        String s = CanvasThemeJson.requireString(value);
        if (s.length() > 0 && s.charAt(0) == '#') { CanvasThemeJson.parseColorArgb(s); return s; }
        if ("transparent".equals(s) || TOKEN_NAME.matcher(s).matches()) return s;
        throw new IllegalArgumentException("invalid color: " + s);
    }

    /** Validates one widgets.json block (kind level or element level) and returns normalized values. */
    static Map<String, Object> validateWidgetFields(String kind, Map<String, Object> raw, boolean element) {
        Field[] fields = SCHEMA.get(kind);
        if (fields == null) throw new IllegalArgumentException("unknown widget type: " + kind);
        LinkedHashMap<String, Object> out = new LinkedHashMap<String, Object>();
        for (Map.Entry<String, Object> e : raw.entrySet()) {
            String key = e.getKey();
            if (element && "widgetType".equals(key)) { out.put(key, kind); continue; }
            Field field = null;
            for (Field f : fields) if (f.name.equals(key)) { field = f; break; }
            if (field == null) throw new IllegalArgumentException("unknown key in widgets." + kind + ": " + key);
            try {
                out.put(key, normalize(field, e.getValue()));
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException(kind + "." + key + ": " + ex.getMessage(), ex);
            }
        }
        return out;
    }
    private static Object normalize(Field f, Object value) {
        switch (f.type) {
            case COLOR: return requireColorRef(value);
            case FLOAT_NONNEG: {
                float v = CanvasThemeJson.requireFloat(value);
                if (v < 0f) throw new IllegalArgumentException("must be >= 0: " + v);
                return Float.valueOf(v);
            }
            case FLOAT_POS: {
                float v = CanvasThemeJson.requireFloat(value);
                if (!(v > 0f)) throw new IllegalArgumentException("must be > 0: " + v);
                return Float.valueOf(v);
            }
            case INT_RANGE: return Integer.valueOf(requireRange(value, f.min, f.max, f.name));
            case ENUM: {
                String s = CanvasThemeJson.requireString(value);
                if (!contains(f.options, s)) throw new IllegalArgumentException("invalid value: " + s);
                return s;
            }
            case BOOL: return Boolean.valueOf(CanvasThemeJson.requireBoolean(value));
            case FONT_ID: return requireSlug(value, "fontId");
            case WEIGHT: return Integer.valueOf(requireWeight(value));
            default: throw new IllegalStateException();
        }
    }

    // ---------------------------------------------------------------- value classes
    public static final class LayoutOverrideRef {
        public final String themeId;
        /** Path relative to the theme directory, as written in manifest.json. */
        public final String themeRelativePath;
        /** Path relative to the asset source root (e.g. canvas_themes/original/layouts/f1.json). */
        public final String relativeAssetPath;
        LayoutOverrideRef(String themeId, String themeRelativePath, String relativeAssetPath) {
            this.themeId = themeId; this.themeRelativePath = themeRelativePath; this.relativeAssetPath = relativeAssetPath;
        }
        @Override public String toString() { return themeId + ":" + relativeAssetPath; }
    }

    public static final class FontWeight {
        public final int weight;
        /** "" means the platform default typeface for this weight; otherwise a theme-relative font path. */
        public final String path;
        public final String ownerThemeId;
        FontWeight(int weight, String path, String ownerThemeId) {
            this.weight = weight; this.path = path; this.ownerThemeId = ownerThemeId;
        }
    }

    public static final class FontFamily {
        public final String familyId, name, ownerThemeId;
        public final Map<Integer, FontWeight> weights;
        FontFamily(String familyId, String name, String ownerThemeId, Map<Integer, FontWeight> weights) {
            this.familyId = familyId; this.name = name; this.ownerThemeId = ownerThemeId;
            this.weights = Collections.unmodifiableMap(new LinkedHashMap<Integer, FontWeight>(weights));
        }
    }

    public static final class TextStyle {
        /** Each field may be null (= not set at this level). */
        public final String fontId;
        public final Integer weight, sizeScale;
        TextStyle(String fontId, Integer weight, Integer sizeScale) {
            this.fontId = fontId; this.weight = weight; this.sizeScale = sizeScale;
        }
    }

    public static final class Backdrop {
        public final String style;
        public final int startColor, endColor, scanlineColor;
        public final float endXPercent;
        Backdrop(String style, int startColor, int endColor, float endXPercent, int scanlineColor) {
            this.style = style; this.startColor = startColor; this.endColor = endColor;
            this.endXPercent = endXPercent; this.scanlineColor = scanlineColor;
        }
    }

    /** Override layer used while resolving: reads normalized values out of one merged widgets block. */
    static final class Layer {
        private final Map<String, Object> m; private final CanvasThemeSpec spec;
        Layer(Map<String, Object> m, CanvasThemeSpec spec) { this.m = m; this.spec = spec; }
        int color(String k, int d) { Object v = m.get(k); return v == null ? d : spec.resolveColor((String) v); }
        float num(String k, float d) { Object v = m.get(k); return v == null ? d : ((Float) v).floatValue(); }
        int integer(String k, int d) { Object v = m.get(k); return v == null ? d : ((Integer) v).intValue(); }
        String str(String k, String d) { Object v = m.get(k); return v == null ? d : (String) v; }
        boolean bool(String k, boolean d) { Object v = m.get(k); return v == null ? d : ((Boolean) v).booleanValue(); }
    }

    public static final class ResolvedBoxStyle {
        public final int fillColor, strokeColor, textColor, cornerMask, blurRadius, topAlpha, bottomAlpha, highlightColor, shadowColor;
        public final float cornerRadius, strokeWidth;
        public final String cornerShape, material;
        ResolvedBoxStyle(int fillColor, int strokeColor, int textColor, float cornerRadius, String cornerShape, int cornerMask,
                         float strokeWidth, String material, int blurRadius, int topAlpha, int bottomAlpha,
                         int highlightColor, int shadowColor) {
            this.fillColor = fillColor; this.strokeColor = strokeColor; this.textColor = textColor;
            this.cornerRadius = cornerRadius; this.cornerShape = cornerShape; this.cornerMask = cornerMask;
            this.strokeWidth = strokeWidth; this.material = material; this.blurRadius = blurRadius;
            this.topAlpha = topAlpha; this.bottomAlpha = bottomAlpha; this.highlightColor = highlightColor; this.shadowColor = shadowColor;
        }
        ResolvedBoxStyle(ResolvedBoxStyle b, Layer o) {
            this(o.color("fillColor", b.fillColor), o.color("strokeColor", b.strokeColor), o.color("textColor", b.textColor),
                    o.num("cornerRadius", b.cornerRadius), o.str("cornerShape", b.cornerShape), o.integer("cornerMask", b.cornerMask),
                    o.num("strokeWidth", b.strokeWidth), o.str("material", b.material), o.integer("blurRadius", b.blurRadius),
                    o.integer("topAlpha", b.topAlpha), o.integer("bottomAlpha", b.bottomAlpha),
                    o.color("highlightColor", b.highlightColor), o.color("shadowColor", b.shadowColor));
        }
    }

    public static final class ResolvedTextStyle {
        public final int textColor, mutedColor, weight, sizeScale;
        /** null = platform default typeface. */
        public final String fontId;
        ResolvedTextStyle(int textColor, int mutedColor, String fontId, int weight, int sizeScale) {
            this.textColor = textColor; this.mutedColor = mutedColor; this.fontId = fontId; this.weight = weight; this.sizeScale = sizeScale;
        }
        ResolvedTextStyle(ResolvedTextStyle b, Layer o) {
            this(o.color("textColor", b.textColor), o.color("mutedColor", b.mutedColor), o.str("fontId", b.fontId),
                    o.integer("weight", b.weight), o.integer("sizeScale", b.sizeScale));
        }
    }

    public static final class ResolvedControlStyle {
        public final int fillColor, pressedColor, focusedColor, textColor, disabledFillColor, disabledTextColor;
        public final float cornerRadius;
        public final String material;
        ResolvedControlStyle(int fillColor, int pressedColor, int focusedColor, int textColor, int disabledFillColor,
                             int disabledTextColor, float cornerRadius, String material) {
            this.fillColor = fillColor; this.pressedColor = pressedColor; this.focusedColor = focusedColor; this.textColor = textColor;
            this.disabledFillColor = disabledFillColor; this.disabledTextColor = disabledTextColor;
            this.cornerRadius = cornerRadius; this.material = material;
        }
        ResolvedControlStyle(ResolvedControlStyle b, Layer o) {
            this(o.color("fillColor", b.fillColor), o.color("pressedColor", b.pressedColor), o.color("focusedColor", b.focusedColor),
                    o.color("textColor", b.textColor), o.color("disabledFillColor", b.disabledFillColor),
                    o.color("disabledTextColor", b.disabledTextColor), o.num("cornerRadius", b.cornerRadius), o.str("material", b.material));
        }
    }

    public static final class ResolvedMediaStyle {
        public final int backgroundColor, textColor, mutedColor, staleOverlayColor;
        public final float cornerRadius;
        public final String material;
        ResolvedMediaStyle(int backgroundColor, int textColor, int mutedColor, int staleOverlayColor, float cornerRadius, String material) {
            this.backgroundColor = backgroundColor; this.textColor = textColor; this.mutedColor = mutedColor;
            this.staleOverlayColor = staleOverlayColor; this.cornerRadius = cornerRadius; this.material = material;
        }
        ResolvedMediaStyle(ResolvedMediaStyle b, Layer o) {
            this(o.color("backgroundColor", b.backgroundColor), o.color("textColor", b.textColor), o.color("mutedColor", b.mutedColor),
                    o.color("staleOverlayColor", b.staleOverlayColor), o.num("cornerRadius", b.cornerRadius), o.str("material", b.material));
        }
    }

    public static final class ResolvedGaugeStyle {
        public final int trackColor, valueColor, textColor, mutedColor;
        public final float strokeWidth;
        public final String variant;
        public final boolean showTicks, showNeedle, showText;
        ResolvedGaugeStyle(int trackColor, int valueColor, int textColor, int mutedColor, float strokeWidth, String variant,
                           boolean showTicks, boolean showNeedle, boolean showText) {
            this.trackColor = trackColor; this.valueColor = valueColor; this.textColor = textColor; this.mutedColor = mutedColor;
            this.strokeWidth = strokeWidth; this.variant = variant; this.showTicks = showTicks; this.showNeedle = showNeedle; this.showText = showText;
        }
        ResolvedGaugeStyle(ResolvedGaugeStyle b, Layer o) {
            this(o.color("trackColor", b.trackColor), o.color("valueColor", b.valueColor), o.color("textColor", b.textColor),
                    o.color("mutedColor", b.mutedColor), o.num("strokeWidth", b.strokeWidth), o.str("variant", b.variant),
                    o.bool("showTicks", b.showTicks), o.bool("showNeedle", b.showNeedle), o.bool("showText", b.showText));
        }
    }

    public static final class ResolvedGraphStyle {
        public final int backgroundColor, lineColor, gridColor, zeroLineColor;
        public final float strokeWidth;
        ResolvedGraphStyle(int backgroundColor, int lineColor, int gridColor, int zeroLineColor, float strokeWidth) {
            this.backgroundColor = backgroundColor; this.lineColor = lineColor; this.gridColor = gridColor;
            this.zeroLineColor = zeroLineColor; this.strokeWidth = strokeWidth;
        }
        ResolvedGraphStyle(ResolvedGraphStyle b, Layer o) {
            this(o.color("backgroundColor", b.backgroundColor), o.color("lineColor", b.lineColor), o.color("gridColor", b.gridColor),
                    o.color("zeroLineColor", b.zeroLineColor), o.num("strokeWidth", b.strokeWidth));
        }
    }

    public static final class ResolvedImageStyle {
        public final int placeholderColor, staleOverlayColor;
        public final float cornerRadius;
        public final String fit;
        ResolvedImageStyle(int placeholderColor, int staleOverlayColor, float cornerRadius, String fit) {
            this.placeholderColor = placeholderColor; this.staleOverlayColor = staleOverlayColor; this.cornerRadius = cornerRadius; this.fit = fit;
        }
        ResolvedImageStyle(ResolvedImageStyle b, Layer o) {
            this(o.color("placeholderColor", b.placeholderColor), o.color("staleOverlayColor", b.staleOverlayColor),
                    o.num("cornerRadius", b.cornerRadius), o.str("fit", b.fit));
        }
    }

    public static final class ResolvedShiftIndicatorStyle {
        public final int lowColor, midColor, highColor, inactiveColor, shiftColor, textColor, mutedColor;
        ResolvedShiftIndicatorStyle(int lowColor, int midColor, int highColor, int inactiveColor, int shiftColor, int textColor, int mutedColor) {
            this.lowColor = lowColor; this.midColor = midColor; this.highColor = highColor; this.inactiveColor = inactiveColor;
            this.shiftColor = shiftColor; this.textColor = textColor; this.mutedColor = mutedColor;
        }
        ResolvedShiftIndicatorStyle(ResolvedShiftIndicatorStyle b, Layer o) {
            this(o.color("lowColor", b.lowColor), o.color("midColor", b.midColor), o.color("highColor", b.highColor),
                    o.color("inactiveColor", b.inactiveColor), o.color("shiftColor", b.shiftColor),
                    o.color("textColor", b.textColor), o.color("mutedColor", b.mutedColor));
        }
    }

    // ---------------------------------------------------------------- state
    public final String id, displayName, extendsId;
    /** Theme ids from the root ancestor to this theme. */
    public final List<String> lineage;
    public final Backdrop backdrop;
    public final TextStyle commonTextStyle;
    private final Map<String, Integer> tokens;
    private final Map<String, FontFamily> fontCatalog;
    private final Map<String, TextStyle> scopeTextStyles, elementTextStyles;
    private final Map<String, Map<String, Object>> widgetKinds;
    private final Map<String, Map<String, Object>> widgetElements;
    private final Map<String, List<LayoutOverrideRef>> layouts;

    CanvasThemeSpec(String id, String displayName, String extendsId, List<String> lineage,
                    Map<String, Integer> tokens, Map<String, Object> backdropRaw,
                    Map<String, FontFamily> fontCatalog, TextStyle commonTextStyle,
                    Map<String, TextStyle> scopeTextStyles, Map<String, TextStyle> elementTextStyles,
                    Map<String, Map<String, Object>> widgetKinds, Map<String, Map<String, Object>> widgetElements,
                    Map<String, List<LayoutOverrideRef>> layouts) {
        this.id = id; this.displayName = displayName; this.extendsId = extendsId;
        this.lineage = Collections.unmodifiableList(new ArrayList<String>(lineage));
        this.tokens = Collections.unmodifiableMap(new LinkedHashMap<String, Integer>(tokens));
        for (String token : SEMANTIC_TOKENS)
            if (!tokens.containsKey(token)) throw new IllegalArgumentException("missing semantic color token: " + token);

        Layer b = new Layer(backdropRaw, this);
        int background = tokens.get("background").intValue();
        this.backdrop = new Backdrop(b.str("style", "none"), b.color("startColor", background), b.color("endColor", background),
                b.num("endXPercent", 100f), b.color("scanlineColor", 0));

        for (FontFamily family : fontCatalog.values()) {
            if (family.name == null || family.name.trim().length() == 0)
                throw new IllegalArgumentException("font family without name: " + family.familyId);
            if (family.weights.isEmpty()) throw new IllegalArgumentException("font family without weights: " + family.familyId);
        }
        this.fontCatalog = Collections.unmodifiableMap(new LinkedHashMap<String, FontFamily>(fontCatalog));
        if (commonTextStyle == null || commonTextStyle.fontId == null || commonTextStyle.weight == null || commonTextStyle.sizeScale == null)
            throw new IllegalArgumentException("fonts.textStyles.common requires fontId, weight and sizeScale");
        this.commonTextStyle = commonTextStyle;
        requireFont(commonTextStyle.fontId, "textStyles.common");
        for (Map.Entry<String, TextStyle> e : scopeTextStyles.entrySet()) requireFont(e.getValue().fontId, "textStyles.scopes." + e.getKey());
        for (Map.Entry<String, TextStyle> e : elementTextStyles.entrySet()) requireFont(e.getValue().fontId, "textStyles.elements." + e.getKey());
        this.scopeTextStyles = Collections.unmodifiableMap(new LinkedHashMap<String, TextStyle>(scopeTextStyles));
        this.elementTextStyles = Collections.unmodifiableMap(new LinkedHashMap<String, TextStyle>(elementTextStyles));

        this.widgetKinds = freeze(widgetKinds);
        this.widgetElements = freeze(widgetElements);
        LinkedHashMap<String, List<LayoutOverrideRef>> frozenLayouts = new LinkedHashMap<String, List<LayoutOverrideRef>>();
        for (Map.Entry<String, List<LayoutOverrideRef>> e : layouts.entrySet())
            frozenLayouts.put(e.getKey(), Collections.unmodifiableList(new ArrayList<LayoutOverrideRef>(e.getValue())));
        this.layouts = Collections.unmodifiableMap(frozenLayouts);

        // Eagerly resolve everything once so bad token references / font ids fail at load time.
        for (String kind : WIDGET_KINDS) resolveKind(kind, null);
        for (Map.Entry<String, Map<String, Object>> e : this.widgetElements.entrySet())
            resolveKind((String) e.getValue().get("widgetType"), e.getKey());
    }

    private static Map<String, Map<String, Object>> freeze(Map<String, Map<String, Object>> source) {
        LinkedHashMap<String, Map<String, Object>> out = new LinkedHashMap<String, Map<String, Object>>();
        for (Map.Entry<String, Map<String, Object>> e : source.entrySet())
            out.put(e.getKey(), Collections.unmodifiableMap(new LinkedHashMap<String, Object>(e.getValue())));
        return Collections.unmodifiableMap(out);
    }

    private void requireFont(String fontId, String where) {
        if (fontId != null && !fontCatalog.containsKey(fontId))
            throw new IllegalArgumentException(where + ": unknown fontId: " + fontId);
    }

    private void resolveKind(String kind, String elementId) {
        try {
            if ("box".equals(kind)) resolveBox(elementId);
            else if ("text".equals(kind)) {
                ResolvedTextStyle t = resolveText(elementId);
                requireFont(t.fontId, "widgets.text");
            }
            else if ("control".equals(kind)) resolveControl(elementId);
            else if ("media".equals(kind)) resolveMedia(elementId);
            else if ("gauge".equals(kind)) resolveGauge(elementId);
            else if ("graph".equals(kind)) resolveGraph(elementId);
            else if ("image".equals(kind)) resolveImage(elementId);
            else if ("shiftIndicator".equals(kind)) resolveShiftIndicator(elementId);
            else throw new IllegalArgumentException("unknown widget type: " + kind);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("widgets." + (elementId == null ? kind : "elements." + elementId) + ": " + e.getMessage(), e);
        }
    }

    // ---------------------------------------------------------------- public API
    /** Resolves a color reference: semantic/custom token name, "transparent", #RRGGBB or #AARRGGBB. */
    public int resolveColor(String ref) {
        if (ref == null) throw new IllegalArgumentException("color reference is null");
        Integer token = tokens.get(ref);
        if (token != null) return token.intValue();
        if ("transparent".equals(ref)) return 0;
        if (ref.length() > 0 && ref.charAt(0) == '#') return CanvasThemeJson.parseColorArgb(ref);
        throw new IllegalArgumentException("unknown color token: " + ref);
    }
    public int token(String name) {
        Integer v = tokens.get(name);
        if (v == null) throw new IllegalArgumentException("unknown color token: " + name);
        return v.intValue();
    }
    public Map<String, Integer> tokens() { return tokens; }
    public Map<String, FontFamily> fontCatalog() { return fontCatalog; }
    public Map<String, TextStyle> scopeTextStyles() { return scopeTextStyles; }
    public Map<String, TextStyle> elementTextStyles() { return elementTextStyles; }
    public Map<String, Map<String, Object>> widgetElements() { return widgetElements; }
    public Map<String, List<LayoutOverrideRef>> layouts() { return layouts; }
    /** Ordered root-ancestor -> leaf override chain for a screen; empty when no theme overrides it. */
    public List<LayoutOverrideRef> layoutChain(String screenId) {
        if (!contains(SCREEN_IDS, screenId)) throw new IllegalArgumentException("unknown screen id: " + screenId);
        List<LayoutOverrideRef> chain = layouts.get(screenId);
        return chain == null ? Collections.<LayoutOverrideRef>emptyList() : chain;
    }

    private Layer kindLayer(String kind) {
        Map<String, Object> m = widgetKinds.get(kind);
        return new Layer(m == null ? Collections.<String, Object>emptyMap() : m, this);
    }
    private Layer elementLayer(String kind, String elementId) {
        if (elementId == null) return null;
        Map<String, Object> m = widgetElements.get(elementId);
        if (m == null) return null;
        Object type = m.get("widgetType");
        if (!kind.equals(type))
            throw new IllegalArgumentException("element " + elementId + " is widgetType " + type + ", not " + kind);
        return new Layer(m, this);
    }

    public ResolvedBoxStyle resolveBox() { return resolveBox(null); }
    public ResolvedBoxStyle resolveBox(String elementId) {
        ResolvedBoxStyle s = new ResolvedBoxStyle(CanvasThemeDefaults.BOX, kindLayer("box"));
        Layer e = elementLayer("box", elementId);
        return e == null ? s : new ResolvedBoxStyle(s, e);
    }
    public ResolvedTextStyle resolveText() { return resolveText(null); }
    public ResolvedTextStyle resolveText(String elementId) {
        ResolvedTextStyle s = new ResolvedTextStyle(CanvasThemeDefaults.TEXT, kindLayer("text"));
        Layer e = elementLayer("text", elementId);
        return e == null ? s : new ResolvedTextStyle(s, e);
    }
    public ResolvedControlStyle resolveControl() { return resolveControl(null); }
    public ResolvedControlStyle resolveControl(String elementId) {
        ResolvedControlStyle s = new ResolvedControlStyle(CanvasThemeDefaults.CONTROL, kindLayer("control"));
        Layer e = elementLayer("control", elementId);
        return e == null ? s : new ResolvedControlStyle(s, e);
    }
    public ResolvedMediaStyle resolveMedia() { return resolveMedia(null); }
    public ResolvedMediaStyle resolveMedia(String elementId) {
        ResolvedMediaStyle s = new ResolvedMediaStyle(CanvasThemeDefaults.MEDIA, kindLayer("media"));
        Layer e = elementLayer("media", elementId);
        return e == null ? s : new ResolvedMediaStyle(s, e);
    }
    public ResolvedGaugeStyle resolveGauge() { return resolveGauge(null); }
    public ResolvedGaugeStyle resolveGauge(String elementId) {
        ResolvedGaugeStyle s = new ResolvedGaugeStyle(CanvasThemeDefaults.GAUGE, kindLayer("gauge"));
        Layer e = elementLayer("gauge", elementId);
        return e == null ? s : new ResolvedGaugeStyle(s, e);
    }
    public ResolvedGraphStyle resolveGraph() { return resolveGraph(null); }
    public ResolvedGraphStyle resolveGraph(String elementId) {
        ResolvedGraphStyle s = new ResolvedGraphStyle(CanvasThemeDefaults.GRAPH, kindLayer("graph"));
        Layer e = elementLayer("graph", elementId);
        return e == null ? s : new ResolvedGraphStyle(s, e);
    }
    public ResolvedImageStyle resolveImage() { return resolveImage(null); }
    public ResolvedImageStyle resolveImage(String elementId) {
        ResolvedImageStyle s = new ResolvedImageStyle(CanvasThemeDefaults.IMAGE, kindLayer("image"));
        Layer e = elementLayer("image", elementId);
        return e == null ? s : new ResolvedImageStyle(s, e);
    }
    public ResolvedShiftIndicatorStyle resolveShiftIndicator() { return resolveShiftIndicator(null); }
    public ResolvedShiftIndicatorStyle resolveShiftIndicator(String elementId) {
        ResolvedShiftIndicatorStyle s = new ResolvedShiftIndicatorStyle(CanvasThemeDefaults.SHIFT_INDICATOR, kindLayer("shiftIndicator"));
        Layer e = elementLayer("shiftIndicator", elementId);
        return e == null ? s : new ResolvedShiftIndicatorStyle(s, e);
    }
}
