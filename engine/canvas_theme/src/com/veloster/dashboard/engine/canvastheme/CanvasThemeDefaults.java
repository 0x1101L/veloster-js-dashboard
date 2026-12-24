package com.veloster.dashboard.engine.canvastheme;

/**
 * Engine fallback widget styles (layer 1 of 3). Independent of any loaded theme; values mirror the
 * Stage 1 "theme == null" branches of WidgetThemeBridge and GaugeStyle.dashboard() /
 * ShiftIndicatorStyle.dashboard().
 */
public final class CanvasThemeDefaults {
    private CanvasThemeDefaults() {}

    public static final CanvasThemeSpec.ResolvedBoxStyle BOX = new CanvasThemeSpec.ResolvedBoxStyle(
            0xff111415, 0xff222a2e, 0xffeef4f6, 0f, "round", -1, 0f, "flat", 0, 255, 255, 0x00000000, 0x00000000);

    /** fontId null = platform default typeface. */
    public static final CanvasThemeSpec.ResolvedTextStyle TEXT = new CanvasThemeSpec.ResolvedTextStyle(
            0xffeef4f6, 0xff91a5ae, null, 400, 100);

    public static final CanvasThemeSpec.ResolvedControlStyle CONTROL = new CanvasThemeSpec.ResolvedControlStyle(
            0xff111415, 0xff2f4f5e, 0xff3f6c80, 0xffeef4f6, 0xff14181a, 0xff5a6870, 0f, "flat");

    public static final CanvasThemeSpec.ResolvedMediaStyle MEDIA = new CanvasThemeSpec.ResolvedMediaStyle(
            0xff111415, 0xffeef4f6, 0xff91a5ae, 0x5510151c, 0f, "flat");

    public static final CanvasThemeSpec.ResolvedGaugeStyle GAUGE = new CanvasThemeSpec.ResolvedGaugeStyle(
            0xff293943, 0xffa4d9ef, 0xffe1edf2, 0xff8299a4, 5f, "arc", false, false, true);

    public static final CanvasThemeSpec.ResolvedGraphStyle GRAPH = new CanvasThemeSpec.ResolvedGraphStyle(
            0x00000000, 0xffa4d9ef, 0x00000000, 0xff49616c, 2f);

    public static final CanvasThemeSpec.ResolvedImageStyle IMAGE = new CanvasThemeSpec.ResolvedImageStyle(
            0xff162129, 0x5510151c, 0f, "contain");

    public static final CanvasThemeSpec.ResolvedShiftIndicatorStyle SHIFT_INDICATOR = new CanvasThemeSpec.ResolvedShiftIndicatorStyle(
            0xffa4d9ef, 0xffd0ebf8, 0xffff4059, 0xff252a2c, 0xffff4059, 0xffe1edf2, 0xff91a5ae);
}
