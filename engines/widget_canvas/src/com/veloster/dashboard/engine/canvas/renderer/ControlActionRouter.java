package com.veloster.dashboard.engine.canvas.renderer;
import com.veloster.dashboard.engine.canvas.widget.ControlWidget;

/** Explicit host-owned action router for hit-tested semantic controls. */
public final class ControlActionRouter {
    public interface Listener { void onAction(String actionId); }
    private ControlActionRouter() { }
    public static boolean activate(ControlWidget control, float x, float y, Listener listener) {
        if (control == null || !finite(x) || !finite(y) || listener == null || !control.enabled) return false;
        if (x < control.x || y < control.y || x >= control.x+control.width || y >= control.y+control.height) return false;
        listener.onAction(control.actionId);
        return true;
    }
    private static boolean finite(float value) { return !Float.isNaN(value) && !Float.isInfinite(value); }
}
