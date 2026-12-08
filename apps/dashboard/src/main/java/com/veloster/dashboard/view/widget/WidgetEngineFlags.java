package com.veloster.dashboard.view.widget;

/**
 * Central opt-in switches for routing legacy renderer families through the shared widget_canvas engine.
 * All families remain opt-in (default off) so legacy renderers stay untouched unless explicitly enabled.
 */
public final class WidgetEngineFlags {
    public static final String ENGINE_LEGACY = "legacy";
    public static final String ENGINE_WIDGET_CANVAS = "widget_canvas";
    public static final String MASTER = "dashboard.widget.engine";
    public static final String OVERVIEW_GAUGE = "dashboard.widget.overview.gauge";
    public static final String OVERVIEW = "dashboard.widget.overview";
    public static final String GAUGE = "dashboard.widget.gauge";
    public static final String GRAPH = "dashboard.widget.graph";
    public static final String CLUSTER = "dashboard.widget.cluster";
    public static final String PERFORMANCE = "dashboard.widget.performance";
    public static final String MEDIA = "dashboard.widget.media";
    public static final String SETTINGS = "dashboard.widget.settings";
    public static final String PIT = "dashboard.widget.pit";
    public static final String DIAGNOSTICS = "dashboard.widget.diagnostics";

    private WidgetEngineFlags() { }

    public static String activeEngine() {
        return "true".equals(System.getProperty(MASTER)) ? ENGINE_WIDGET_CANVAS : ENGINE_LEGACY;
    }

    public static void setEngineMode(String mode) {
        if (ENGINE_WIDGET_CANVAS.equals(mode)) System.setProperty(MASTER, "true");
        else if (ENGINE_LEGACY.equals(mode)) System.setProperty(MASTER, "false");
        else throw new IllegalArgumentException("unsupported engine mode: " + mode);
    }

    /**
     * Returns true if {@code specificFlag} is {@code "true"}, or if {@link #MASTER} is {@code "true"}
     * and {@code specificFlag} has not been explicitly set to {@code "false"}.
     */
    public static boolean isEnabled(String specificFlag) {
        String specific = specificFlag == null ? null : System.getProperty(specificFlag);
        if ("false".equals(specific)) return false;
        if ("true".equals(specific)) return true;
        return "true".equals(System.getProperty(MASTER));
    }

    /** Preserves the narrow Overview standard-card Gauge ARC opt-in contract. */
    public static boolean isOverviewGaugeEnabled() {
        return "true".equals(System.getProperty(OVERVIEW_GAUGE)) || isEnabled(OVERVIEW);
    }

    /** Returns true only when full Overview shared-engine rendering is opted in. */
    public static boolean isOverviewFullEnabled() {
        return isEnabled(OVERVIEW);
    }
}
