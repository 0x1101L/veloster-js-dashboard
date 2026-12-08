package com.veloster.dashboard.engine.canvas.widget;


import android.graphics.Bitmap;

/** Immutable image bounds/status; bitmap storage remains caller-owned. */
public final class ImageWidget {
    public final Bitmap bitmap;
    public final float x, y, width, height;
    public final String status;

    public ImageWidget(Bitmap bitmap, float x, float y, float width, float height, String status) {
        if (!finite(x) || !finite(y) || !finite(width) || !finite(height)
                || width <= 0 || height <= 0 || !finite(x + width) || !finite(y + height)) {
            throw new IllegalArgumentException("image bounds must be finite and positive");
        }
        if (!"normal".equals(status) && !"missing".equals(status) && !"stale".equals(status)) {
            throw new IllegalArgumentException("image status must be normal, missing or stale");
        }
        if ("normal".equals(status) && bitmap == null) {
            throw new IllegalArgumentException("normal image requires a bitmap");
        }
        this.bitmap = bitmap;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.status = status;
    }

    private static boolean finite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value);
    }
}
