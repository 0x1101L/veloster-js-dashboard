package com.veloster.dashboard.engine.canvas.style;


/** Appearance-only values shared by role widgets and material delegates. */
public final class WidgetStyle {
    public final CornerShape cornerShape;
    public final int cornerMask;
    public final int fillColor;
    public final int outlineColor;
    public final int textColor;
    public final int mutedColor;
    public final float cornerRadius;
    public final float outlineWidth;
    public final float rangeMin;
    public final float rangeMax;
    public final float value;
    public final float fraction;
    public final String unit;
    public final String status;
    public final float paddingLeft, paddingTop, paddingRight, paddingBottom;

    private WidgetStyle(int fillColor, int outlineColor, int textColor,
                        float cornerRadius, float outlineWidth) {
        this(fillColor, outlineColor, textColor, 0, cornerRadius, outlineWidth,
                0, 1, 0, 0, "", "normal");
    }

    private WidgetStyle(int fillColor, int outlineColor, int textColor,
                        int mutedColor, float cornerRadius, float outlineWidth, float rangeMin,
                        float rangeMax, float value, float fraction, String unit,
                        String status) {
        this(fillColor, outlineColor, textColor, mutedColor, cornerRadius, outlineWidth, rangeMin, rangeMax, value, fraction, unit, status, CornerShape.ROUND, -1, 0f, 0f, 0f, 0f);
    }

    private WidgetStyle(int fillColor, int outlineColor, int textColor, int mutedColor, float cornerRadius, float outlineWidth, float rangeMin, float rangeMax, float value, float fraction, String unit, String status, CornerShape shape, int cornerMask, float paddingLeft, float paddingTop, float paddingRight, float paddingBottom) {
        validatePadding(paddingLeft); validatePadding(paddingTop);
        validatePadding(paddingRight); validatePadding(paddingBottom);
        this.paddingLeft = paddingLeft; this.paddingTop = paddingTop;
        this.paddingRight = paddingRight; this.paddingBottom = paddingBottom;
        this.cornerShape = shape == null ? CornerShape.ROUND : shape;
        this.cornerMask = cornerMask < 0 ? -1 : (cornerMask & 15);
        this.fillColor = fillColor;
        this.outlineColor = outlineColor;
        this.textColor = textColor;
        this.mutedColor = mutedColor;
        this.cornerRadius = Math.max(0, cornerRadius);
        this.outlineWidth = Math.max(0, outlineWidth);
        this.rangeMin = rangeMin;
        this.rangeMax = rangeMax;
        this.value = value;
        this.fraction = Math.max(0, Math.min(1, fraction));
        this.unit = unit == null ? "" : unit;
        this.status = status == null ? "missing" : status;
    }

    public WidgetStyle withCornerShape(CornerShape shape) {
        return new WidgetStyle(fillColor, outlineColor, textColor, mutedColor, cornerRadius, outlineWidth, rangeMin, rangeMax, value, fraction, unit, status, shape, cornerMask, paddingLeft, paddingTop, paddingRight, paddingBottom);
    }

    public WidgetStyle withCornerMask(int mask) {
        return new WidgetStyle(fillColor, outlineColor, textColor, mutedColor, cornerRadius, outlineWidth, rangeMin, rangeMax, value, fraction, unit, status, cornerShape, mask < 0 ? -1 : (mask & 15), paddingLeft, paddingTop, paddingRight, paddingBottom);
    }

    private static void validatePadding(float value) {
        if (Float.isNaN(value) || Float.isInfinite(value) || value < 0f)
            throw new IllegalArgumentException("padding must be finite and non-negative");
    }

    public WidgetStyle withPadding(float all) { return withPadding(all, all, all, all); }
    public WidgetStyle withPadding(float horizontal, float vertical) {
        return withPadding(horizontal, vertical, horizontal, vertical);
    }
    public WidgetStyle withPadding(float left, float top, float right, float bottom) {
        return new WidgetStyle(fillColor, outlineColor, textColor, mutedColor, cornerRadius,
                outlineWidth, rangeMin, rangeMax, value, fraction, unit, status,
                cornerShape, cornerMask, left, top, right, bottom);
    }
    public boolean hasPadding() {
        return paddingLeft > 0f || paddingTop > 0f || paddingRight > 0f || paddingBottom > 0f;
    }

    public int effectiveCornerMask() {
        return cornerMask >= 0 ? cornerMask : CornerShape.defaultMask(cornerShape);
    }

    public static WidgetStyle of(int fillColor, int outlineColor, float cornerRadius, float outlineWidth) {
        return new WidgetStyle(fillColor, outlineColor, 0xffffffff, cornerRadius, outlineWidth);
    }

    public static WidgetStyle of(int fillColor, int outlineColor, int textColor,
                                 float cornerRadius, float outlineWidth) {
        return new WidgetStyle(fillColor, outlineColor, textColor, cornerRadius, outlineWidth);
    }

    public static WidgetStyle gauge(int trackColor, int valueColor, int textColor,
                                    int mutedColor, float min, float max, float value,
                                    String unit, String status) {
        if (Float.isNaN(min) || Float.isInfinite(min) || Float.isNaN(max)
                || Float.isInfinite(max) || max <= min) {
            throw new IllegalArgumentException("gauge range must be finite and increasing");
        }
        if (status == null || !("normal".equals(status) || "missing".equals(status)
                || "stale".equals(status))) {
            throw new IllegalArgumentException("gauge status must be normal, missing or stale");
        }
        float fraction = Float.isNaN(value) || Float.isInfinite(value)
                ? 0 : Math.max(0, Math.min(1, (value - min) / (max - min)));
        return new WidgetStyle(trackColor, valueColor, textColor, mutedColor, 0, 0,
                min, max, value, fraction, unit, status);
    }
}
