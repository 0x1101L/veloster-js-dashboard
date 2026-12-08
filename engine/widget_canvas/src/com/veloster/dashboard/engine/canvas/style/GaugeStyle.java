package com.veloster.dashboard.engine.canvas.style;


/** Appearance variants for one range-valued gauge role. */
public final class GaugeStyle {
    public static final int ARC = 0;
    public static final int LINEAR = 1;
    public final int trackColor;
    public final int valueColor;
    public final int textColor;
    public final int mutedColor;
    public final float strokeWidth;
    public final int variant;
    public final float zeroFraction;
    public final boolean showTicks, showNeedle, showText;

    private GaugeStyle(int trackColor, int valueColor, int textColor,
                       int mutedColor, float strokeWidth, int variant) {
        this(trackColor, valueColor, textColor, mutedColor, strokeWidth, variant, Float.NaN, false, false, true);
    }

    private GaugeStyle(int trackColor, int valueColor, int textColor, int mutedColor, float strokeWidth, int variant, float zeroFraction, boolean showTicks, boolean showNeedle, boolean showText) {
        this.zeroFraction = zeroFraction; this.showTicks = showTicks; this.showNeedle = showNeedle; this.showText = showText;
        this.trackColor = trackColor;
        this.valueColor = valueColor;
        this.textColor = textColor;
        this.mutedColor = mutedColor;
        this.strokeWidth = Math.max(1, strokeWidth);
        this.variant = variant;
    }

    public GaugeStyle withZeroFraction(float fraction) {
        return new GaugeStyle(trackColor,valueColor,textColor,mutedColor,strokeWidth,variant,fraction,showTicks,showNeedle,showText);
    }
    public GaugeStyle withDialDecorations(boolean ticks, boolean needle) {
        return new GaugeStyle(trackColor,valueColor,textColor,mutedColor,strokeWidth,variant,zeroFraction,ticks,needle,showText);
    }
    public GaugeStyle withShowText(boolean showText) {
        return new GaugeStyle(trackColor,valueColor,textColor,mutedColor,strokeWidth,variant,zeroFraction,showTicks,showNeedle,showText);
    }
    public static GaugeStyle dashboard() {
        return new GaugeStyle(0xff293943, 0xffa4d9ef, 0xffe1edf2, 0xff8299a4, 5, ARC);
    }

    public static GaugeStyle linear() {
        return new GaugeStyle(0xff293943, 0xffa4d9ef, 0xffe1edf2, 0xff8299a4, 5, LINEAR);
    }

    public static GaugeStyle of(int trackColor, int valueColor, int textColor,
                                int mutedColor, float strokeWidth) {
        return new GaugeStyle(trackColor, valueColor, textColor, mutedColor, strokeWidth, ARC);
    }
    public static GaugeStyle of(int trackColor, int valueColor, int textColor,
                                int mutedColor, float strokeWidth, int variant) {
        if (variant != ARC && variant != LINEAR) throw new IllegalArgumentException("unknown gauge variant");
        return new GaugeStyle(trackColor, valueColor, textColor, mutedColor, strokeWidth, variant);
    }
}
