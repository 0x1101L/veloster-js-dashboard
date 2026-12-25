package com.veloster.dashboard.engine.canvas.screen;

import android.graphics.Bitmap;
import android.graphics.Typeface;

/** Values, pictures and fonts the app supplies to a {@link ScreenLayout}. A signal that was not received is null or NaN, never a guess. */
public interface ScreenSource {
    /** Current text of a key, or null when it was not received. Must return the same object while the value is unchanged. */
    String text(String key);
    /** Fixed text of the layout in the user's language. */
    String label(String text);
    float number(String key);
    boolean flag(String key);
    /** Evenly spaced history, NaN where nothing was received; null when there is none. The array may be reused. */
    float[] track(String key);
    /** Changes whenever the contents of {@link #track} change. */
    long trackRevision(String key);
    /** The last seconds as evenly spaced points, newest last, with the same rules as {@link #track}. */
    float[] recent(String key);
    /** The typical opaque colour of a picture, or 0 when there is none. */
    int tint(String key);
    Bitmap image(String key);
    Typeface face(int weight);
    long now();
}
