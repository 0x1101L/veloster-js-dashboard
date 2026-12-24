package com.veloster.dashboard.engine.canvas.style;


/** Appearance for the display-only shift indicator role. */
public final class ShiftIndicatorStyle {
    public final int lowColor;
    public final int midColor;
    public final int highColor;
    public final int inactiveColor;
    public final int shiftColor;
    public final int textColor;
    public final int mutedColor;
    /** True when the host draws its own labels; the LEDs then span the full widget width. */
    public final boolean ledsOnly;

    private ShiftIndicatorStyle(int lowColor, int midColor, int highColor,
                                int inactiveColor, int shiftColor,
                                int textColor, int mutedColor, boolean ledsOnly) {
        this.ledsOnly = ledsOnly;
        this.lowColor = lowColor;
        this.midColor = midColor;
        this.highColor = highColor;
        this.inactiveColor = inactiveColor;
        this.shiftColor = shiftColor;
        this.textColor = textColor;
        this.mutedColor = mutedColor;
    }

    public static ShiftIndicatorStyle dashboard() {
        return new ShiftIndicatorStyle(0xffa4d9ef, 0xffd0ebf8, 0xffff4059,
                0xff252a2c, 0xffff4059, 0xffe1edf2, 0xff91a5ae, false);
    }

    public static ShiftIndicatorStyle of(int lowColor, int midColor, int highColor,
                                         int inactiveColor, int shiftColor,
                                         int textColor, int mutedColor) {
        return new ShiftIndicatorStyle(lowColor, midColor, highColor,
                inactiveColor, shiftColor, textColor, mutedColor, false);
    }

    public ShiftIndicatorStyle withLedsOnly(boolean value) {
        return new ShiftIndicatorStyle(lowColor, midColor, highColor,
                inactiveColor, shiftColor, textColor, mutedColor, value);
    }
}