package com.veloster.dashboard.engine.canvas.core;


/** Immutable-by-convention input frame for the shared widget renderer. */
public final class WidgetFrame {
    public final int width, height;
    public final long capturedAtMillis, nowMillis;
    public final float rpm;
    public final String rpmStatus, title, artworkPath;

    public WidgetFrame(int width, int height, long capturedAtMillis, long nowMillis,
                       float rpm, String rpmStatus, String title, String artworkPath) {
        this.width = width; this.height = height; this.capturedAtMillis = capturedAtMillis;
        this.nowMillis = nowMillis; this.rpm = rpm; this.rpmStatus = rpmStatus;
        this.title = title == null ? "" : title; this.artworkPath = artworkPath;
    }

    public boolean isRpmFresh(long maxAgeMillis) {
        return "normal".equals(rpmStatus) && capturedAtMillis <= nowMillis
                && nowMillis - capturedAtMillis <= maxAgeMillis;
    }
}
