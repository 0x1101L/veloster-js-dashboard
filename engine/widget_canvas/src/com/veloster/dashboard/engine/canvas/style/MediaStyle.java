package com.veloster.dashboard.engine.canvas.style;


/** Presentation values for the semantic media state role. */
public final class MediaStyle {
    public final int backgroundColor, textColor, mutedColor, staleOverlayColor;
    public final float cornerRadius, padding;
    public final boolean showBadge;
    private MediaStyle(int backgroundColor, int textColor, int mutedColor,
                       int staleOverlayColor, float cornerRadius, float padding, boolean showBadge) {
        if (!finite(cornerRadius) || !finite(padding) || cornerRadius < 0 || padding < 0) {
            throw new IllegalArgumentException("media style dimensions must be finite and non-negative");
        }
        this.backgroundColor=backgroundColor; this.textColor=textColor; this.mutedColor=mutedColor;
        this.staleOverlayColor=staleOverlayColor; this.cornerRadius=cornerRadius; this.padding=padding; this.showBadge=showBadge;
    }
    public static MediaStyle of(int backgroundColor, int textColor, int mutedColor,
                                int staleOverlayColor, float cornerRadius, float padding) {
        return new MediaStyle(backgroundColor,textColor,mutedColor,staleOverlayColor,cornerRadius,padding,true);
    }
    public MediaStyle withoutBadge() {
        return new MediaStyle(backgroundColor,textColor,mutedColor,staleOverlayColor,cornerRadius,padding,false);
    }
    private static boolean finite(float value) { return !Float.isNaN(value) && !Float.isInfinite(value); }
}
