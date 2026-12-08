package com.veloster.dashboard.engine.canvas.widget;


import android.graphics.Paint;
import android.graphics.Typeface;

/** Immutable text semantic role; style carries its presentation. */
public final class TextWidget {
    public final float x, baseline, textSize, maxWidth;
    public final String role, value;
    public final Paint.Align align;
    public final boolean bold;
    public final Typeface typeface;

    public TextWidget(float x, float baseline, String role, String value, float textSize) {
        this(x, baseline, role, value, textSize, null, false, 0f, null);
    }

    public TextWidget(float x, float baseline, String role, String value, float textSize,
                      Paint.Align align, boolean bold, float maxWidth, Typeface typeface) {
        if (role == null || role.length() == 0 || value == null || textSize < 0
                || Float.isNaN(maxWidth) || Float.isInfinite(maxWidth) || maxWidth < 0) {
            throw new IllegalArgumentException("text role, value and non-negative size/maxWidth are required");
        }
        this.x = x;
        this.baseline = baseline;
        this.role = role;
        this.value = value;
        this.textSize = textSize;
        this.align = align;
        this.bold = bold;
        this.maxWidth = maxWidth;
        this.typeface = typeface;
    }

    public TextWidget withLayout(Paint.Align align, boolean bold, float maxWidth) {
        return new TextWidget(x, baseline, role, value, textSize, align, bold, maxWidth, typeface);
    }

    public TextWidget withLayout(Paint.Align align, boolean bold, float maxWidth, Typeface typeface) {
        return new TextWidget(x, baseline, role, value, textSize, align, bold, maxWidth, typeface);
    }
}
