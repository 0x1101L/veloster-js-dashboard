package com.veloster.dashboard.engine.canvas.material;

/** Material 3 dark surface color and shape calculations. */
public final class MaterialSurfaceTokens {
    private static final float[] ELEVATION = {0f, .05f, .08f, .11f, .12f, .14f};
    private MaterialSurfaceTokens() {}
    public static int tonalSurfaceColor(int baseSurface, int tintColor, int elevationLevel) {
        float t = ELEVATION[Math.max(0, Math.min(5, elevationLevel))];
        int r = Math.round(((baseSurface >>> 16) & 255) * (1-t) + ((tintColor >>> 16) & 255) * t);
        int g = Math.round(((baseSurface >>> 8) & 255) * (1-t) + ((tintColor >>> 8) & 255) * t);
        int b = Math.round((baseSurface & 255) * (1-t) + (tintColor & 255) * t);
        return (baseSurface & 0xff000000) | (r << 16) | (g << 8) | b;
    }
    public static int outlineVariantColor(int baseSurface, int explicitOutline) {
        if (explicitOutline == 0 || (explicitOutline >>> 24) == 0) return mixNeutral(baseSurface);
        float keep = .55f, damp = .45f;
        int r = Math.round(((explicitOutline >>> 16) & 255) * keep + ((baseSurface >>> 16) & 255) * damp);
        int g = Math.round(((explicitOutline >>> 8) & 255) * keep + ((baseSurface >>> 8) & 255) * damp);
        int b = Math.round((explicitOutline & 255) * keep + (baseSurface & 255) * damp);
        return (explicitOutline & 0xff000000) | (r << 16) | (g << 8) | b;
    }
    private static int mixNeutral(int c) {
        int r=Math.round(((c>>>16)&255)*.78f+255*.22f);
        int g=Math.round(((c>>>8)&255)*.78f+255*.22f);
        int b=Math.round((c&255)*.78f+255*.22f);
        return 0xff000000|(r<<16)|(g<<8)|b;
    }
    public static float clampShapeRadius(float radius,float width,float height) {
        return Math.max(0f, Math.min(radius, Math.min(width,height)*.5f));
    }
    public static int scaleAlpha(int color,float scale) {
        return (Math.max(0,Math.min(255,Math.round((color>>>24)*scale)))<<24)|(color&0xffffff);
    }
}
