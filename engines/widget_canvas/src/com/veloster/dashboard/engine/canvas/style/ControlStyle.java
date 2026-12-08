package com.veloster.dashboard.engine.canvas.style;


/** Appearance values for normal, pressed, focused and disabled control states. */
public final class ControlStyle {
    public final int fillColor, pressedFillColor, focusedFillColor, textColor, disabledFillColor, disabledTextColor;
    public final float cornerRadius, textSize;
    private ControlStyle(int fill, int pressed, int focused, int text, int disabledFill, int disabledText,
                         float radius, float size) {
        if (!finite(radius) || !finite(size) || radius < 0 || size <= 0) {
            throw new IllegalArgumentException("control style dimensions must be finite and valid");
        }
        fillColor=fill; pressedFillColor=pressed; focusedFillColor=focused; textColor=text;
        disabledFillColor=disabledFill; disabledTextColor=disabledText;
        cornerRadius=radius; textSize=size;
    }
    public static ControlStyle of(int fill, int pressed, int text, int disabledFill,
                                  int disabledText, float radius, float size) {
        return new ControlStyle(fill,pressed,fill,text,disabledFill,disabledText,radius,size);
    }
    public static ControlStyle of(int fill, int pressed, int focused, int text, int disabledFill,
                                  int disabledText, float radius, float size) {
        return new ControlStyle(fill,pressed,focused,text,disabledFill,disabledText,radius,size);
    }
    private static boolean finite(float value) { return !Float.isNaN(value) && !Float.isInfinite(value); }
}
