package com.veloster.dashboard.engine.canvas.widget;


/** Range-valued gauge role; it contains no signal lookup or vehicle binding. */
public final class GaugeWidget {
    public final float x;
    public final float y;
    public final float width;
    public final float height;
    public final float value;
    public final float min;
    public final float max;
    public final String unit;
    public final String status;
    public final String formattedValue;

    public GaugeWidget(float x, float y, float width, float height, float value,
                       float min, float max, String unit, String status) {
        this(x, y, width, height, value, min, max, unit, status, null);
    }

    public GaugeWidget(float x, float y, float width, float height, float value,
                       float min, float max, String unit, String status, String formattedValue) {
        if (width < 0 || height < 0 || Float.isNaN(min) || Float.isInfinite(min)
                || Float.isNaN(max) || Float.isInfinite(max) || max <= min) {
            throw new IllegalArgumentException("gauge geometry and finite increasing range required");
        }
        if (status == null || !("normal".equals(status) || "missing".equals(status)
                || "stale".equals(status))) {
            throw new IllegalArgumentException("status must be normal, missing or stale");
        }
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.value = value;
        this.min = min;
        this.max = max;
        this.unit = unit == null ? "" : unit;
        this.status = status;
        this.formattedValue = formattedValue;
    }

    public GaugeWidget withFormattedValue(String formattedValue) {
        return new GaugeWidget(x, y, width, height, value, min, max, unit, status, formattedValue);
    }

    public String displayValue() {
        if ("missing".equals(status)) return "—";
        if ("stale".equals(status) || Float.isNaN(value) || Float.isInfinite(value)) return "STALE";
        return value == (int) value ? Integer.toString((int) value) : Float.toString(value);
    }
}