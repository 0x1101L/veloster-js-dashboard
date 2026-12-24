package com.veloster.dashboard.engine.screen;

public final class ScreenRenderPipeline {
    public enum Step { INIT_ENGINE, READ_SETTINGS, RESOLVE_THEME_MANIFEST, RESOLVE_LAYOUT, COMPUTE_BOUNDS, BIND_WIDGETS, APPLY_THEME_STYLES, DRAW }
    private Step current;
    public Step getCurrentStep() { return current; }
    public void advanceTo(Step next) {
        if (next == null || (current == null ? next != Step.INIT_ENGINE :
                !(next.ordinal() == current.ordinal() + 1 || next == Step.READ_SETTINGS || (current == Step.DRAW && next == Step.BIND_WIDGETS))))
            throw new IllegalStateException("invalid pipeline transition: " + current + " to " + next);
        current = next;
    }
    public void initEngine() { advanceTo(Step.INIT_ENGINE); }
    public void readSettings() { advanceTo(Step.READ_SETTINGS); }
    public void resolveThemeManifest() { advanceTo(Step.RESOLVE_THEME_MANIFEST); }
    public void resolveLayout() { advanceTo(Step.RESOLVE_LAYOUT); }
    public void computeBounds() { advanceTo(Step.COMPUTE_BOUNDS); }
    public void bindWidgets() { advanceTo(Step.BIND_WIDGETS); }
    public void applyThemeStyles() { advanceTo(Step.APPLY_THEME_STYLES); }
    public void draw() { advanceTo(Step.DRAW); }
}
