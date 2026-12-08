package com.veloster.dashboard.engine.canvas.style;


/** Immutable graph appearance and finite data range. */
public final class GraphStyle {
    public final int backgroundColor;
    public final int lineColor;
    public final int gridColor;
    public final float minY;
    public final float maxY;
    public final float strokeWidth;
    public final int zeroLineColor;

    public GraphStyle(int backgroundColor, int lineColor, int gridColor,
                      float minY, float maxY, float strokeWidth) {
        this(backgroundColor,lineColor,gridColor,minY,maxY,strokeWidth,0);
    }
    private GraphStyle(int backgroundColor, int lineColor, int gridColor, float minY, float maxY, float strokeWidth, int zeroLineColor) {
        this.zeroLineColor = zeroLineColor;
        float range = maxY - minY;
        if (!finite(minY) || !finite(maxY) || maxY <= minY || !finite(range)
                || !finite(strokeWidth) || strokeWidth <= 0) {
            throw new IllegalArgumentException("graph range and stroke must be finite and positive");
        }
        this.backgroundColor = backgroundColor;
        this.lineColor = lineColor;
        this.gridColor = gridColor;
        this.minY = minY;
        this.maxY = maxY;
        this.strokeWidth = strokeWidth;
    }

    public static GraphStyle of(int backgroundColor, int lineColor, int gridColor,
                                float minY, float maxY, float strokeWidth) {
        return new GraphStyle(backgroundColor, lineColor, gridColor, minY, maxY, strokeWidth);
    }

    public GraphStyle withZeroLineColor(int color) {
        return new GraphStyle(backgroundColor,lineColor,gridColor,minY,maxY,strokeWidth,color);
    }

    private static boolean finite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value);
    }
}
