package com.veloster.dashboard.engine.canvas.style;


/** Image fit and unavailable-state presentation owned by the selected theme. */
public final class ImageStyle {
    public enum Fit { STRETCH, CONTAIN, COVER }
    public final int placeholderColor;
    public final int staleOverlayColor;
    public final float cornerRadius;
    public final Fit fit;

    public ImageStyle(int placeholderColor, int staleOverlayColor, float cornerRadius, Fit fit) {
        if (Float.isNaN(cornerRadius) || Float.isInfinite(cornerRadius) || cornerRadius < 0 || fit == null) {
            throw new IllegalArgumentException("image style requires a valid radius and fit");
        }
        this.placeholderColor = placeholderColor;
        this.staleOverlayColor = staleOverlayColor;
        this.cornerRadius = cornerRadius;
        this.fit = fit;
    }

    public static ImageStyle of(int placeholderColor, int staleOverlayColor, float cornerRadius, Fit fit) {
        return new ImageStyle(placeholderColor, staleOverlayColor, cornerRadius, fit);
    }
}
