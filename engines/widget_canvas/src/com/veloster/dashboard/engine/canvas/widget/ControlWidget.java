package com.veloster.dashboard.engine.canvas.widget;


/** Immutable visual and action state for one semantic control. */
public final class ControlWidget {
    public final float x, y, width, height;
    public final String label, actionId;
    public final boolean enabled, pressed, focused;

    public ControlWidget(float x, float y, float width, float height, String label,
                         String actionId, boolean enabled, boolean pressed) {
        this(x,y,width,height,label,actionId,enabled,pressed,false);
    }
    public ControlWidget(float x, float y, float width, float height, String label,
                         String actionId, boolean enabled, boolean pressed, boolean focused) {
        if (!finite(x) || !finite(y) || !finite(width) || !finite(height)
                || width <= 0 || height <= 0 || !finite(x + width) || !finite(y + height)) {
            throw new IllegalArgumentException("control bounds must be finite and positive");
        }
        if (label == null || actionId == null || actionId.length() == 0) {
            throw new IllegalArgumentException("control label and action id are required");
        }
        this.x=x; this.y=y; this.width=width; this.height=height;
        this.label=label; this.actionId=actionId; this.enabled=enabled; this.pressed=pressed; this.focused=focused;
    }
    private static boolean finite(float value) { return !Float.isNaN(value) && !Float.isInfinite(value); }
}
