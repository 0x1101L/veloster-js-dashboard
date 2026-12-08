package com.veloster.dashboard.engine.canvas.widget;


/** One reusable box role. Layout and appearance remain caller supplied. */
public final class BoxWidget {
    public final float x, y, width, height;

    public BoxWidget(float x, float y, float width, float height) {
        if (width < 0 || height < 0) throw new IllegalArgumentException("box dimensions must be non-negative");
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }
}
