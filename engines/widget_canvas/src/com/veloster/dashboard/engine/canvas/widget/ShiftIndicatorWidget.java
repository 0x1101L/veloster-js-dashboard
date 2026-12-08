package com.veloster.dashboard.engine.canvas.widget;


/** Display-only shift cue state; the application computes freshness and blink phase. */
public final class ShiftIndicatorWidget {
    public final float x;
    public final float y;
    public final float width;
    public final float height;
    public final int ledCount;
    public final boolean shift;
    public final boolean blinkOn;
    public final boolean cueFresh;
    public final int targetRpm;
    public final float[] ledAlphas;

    public ShiftIndicatorWidget(float x, float y, float width, float height,
                                int ledCount, boolean shift, boolean blinkOn, int targetRpm) {
        this(x, y, width, height, ledCount, shift, blinkOn, targetRpm, true);
    }

    public ShiftIndicatorWidget(float x, float y, float width, float height,
                                int ledCount, boolean shift, boolean blinkOn, int targetRpm,
                                boolean cueFresh) {
        this(x,y,width,height,ledCount,shift,blinkOn,targetRpm,cueFresh,null);
    }

    private ShiftIndicatorWidget(float x,float y,float width,float height,int ledCount,boolean shift,boolean blinkOn,int targetRpm,boolean cueFresh,float[] alphas) {
        if (!finite(x) || !finite(y) || !finite(width) || !finite(height)
                || width < 0 || height < 0 || ledCount < 0 || ledCount > 15 || targetRpm < 0) {
            throw new IllegalArgumentException("finite bounds, 0..15 LEDs and non-negative target required");
        }
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.ledCount = ledCount;
        this.shift = shift;
        this.blinkOn = blinkOn;
        this.cueFresh = cueFresh;
        this.targetRpm = targetRpm;
        if (alphas != null && alphas.length != 15) throw new IllegalArgumentException("15 LED alphas required");
        this.ledAlphas = alphas == null ? null : alphas.clone();
    }

    public ShiftIndicatorWidget withLedAlphas(float[] alphas) {
        return new ShiftIndicatorWidget(x,y,width,height,ledCount,shift,blinkOn,targetRpm,cueFresh,alphas);
    }

    private static boolean finite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value);
    }
}
