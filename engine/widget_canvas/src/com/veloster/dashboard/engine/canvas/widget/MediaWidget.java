package com.veloster.dashboard.engine.canvas.widget;


/** Immutable media metadata and explicit playback freshness state. */
public final class MediaWidget {
    public final float x, y, width, height;
    public final String title, artist, state;

    public MediaWidget(float x, float y, float width, float height,
                       String title, String artist, String state) {
        if (!finite(x) || !finite(y) || !finite(width) || !finite(height)
                || width <= 0 || height <= 0 || !finite(x + width) || !finite(y + height)) {
            throw new IllegalArgumentException("media bounds must be finite and positive");
        }
        if (!validState(state)) {
            throw new IllegalArgumentException("media state must be playing, paused, unknown or stale");
        }
        this.x=x; this.y=y; this.width=width; this.height=height;
        this.title=title == null ? "" : title;
        this.artist=artist == null ? "" : artist;
        this.state=state;
    }
    private static boolean validState(String state) {
        return "playing".equals(state) || "paused".equals(state)
                || "unknown".equals(state) || "stale".equals(state);
    }
    private static boolean finite(float value) { return !Float.isNaN(value) && !Float.isInfinite(value); }
}
