package com.veloster.dashboard.engine.canvas.widget;


/** One observed graph value with source timestamp and freshness status. */
public final class GraphSample {
    public final long timestampMillis;
    public final float value;
    public final String status;
    public final boolean breakBefore;

    public GraphSample(long timestampMillis, float value, String status) {
        this(timestampMillis, value, status, false);
    }

    public GraphSample(long timestampMillis, float value, String status, boolean breakBefore) {
        if (timestampMillis < 0) throw new IllegalArgumentException("timestamp must be non-negative");
        if (status == null || !("normal".equals(status) || "missing".equals(status)
                || "stale".equals(status))) {
            throw new IllegalArgumentException("status must be normal, missing or stale");
        }
        this.timestampMillis = timestampMillis;
        this.value = value;
        this.status = status;
        this.breakBefore = breakBefore;
    }

    public boolean isValid() {
        return "normal".equals(status) && !Float.isNaN(value) && !Float.isInfinite(value);
    }
}
