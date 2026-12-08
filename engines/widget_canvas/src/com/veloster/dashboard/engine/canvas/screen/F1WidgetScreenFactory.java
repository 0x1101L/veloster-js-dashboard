package com.veloster.dashboard.engine.canvas.screen;
import com.veloster.dashboard.engine.canvas.style.WidgetStyle;
import com.veloster.dashboard.engine.canvas.style.GaugeStyle;
import com.veloster.dashboard.engine.canvas.style.ShiftIndicatorStyle;
import com.veloster.dashboard.engine.canvas.widget.BoxWidget;
import com.veloster.dashboard.engine.canvas.widget.TextWidget;
import com.veloster.dashboard.engine.canvas.widget.GaugeWidget;
import com.veloster.dashboard.engine.canvas.widget.ShiftIndicatorWidget;

import java.util.ArrayList;
import java.util.List;
import com.veloster.dashboard.engine.canvas.tree.WidgetNode;

/** Builds the first responsive F1 screen slice from current display values. */
public final class F1WidgetScreenFactory {
    private static final int BACKGROUND = 0xff101820;
    private static final int PANEL = 0xff1b2833;
    private static final int PRIMARY = 0xffffffff;
    private static final int ACCENT = 0xff42a5f5;

    private F1WidgetScreenFactory() { }

    /**
     * Creates a fresh screen tree for the supplied viewport and display values.
     * Coordinates and text sizes are proportional to the viewport; callers rebuild
     * after a size change rather than mutating a previously positioned tree.
     */
    public static WidgetNode create(float width, float height, String speed, String gear) {
        return create(width, height, speed, gear, Float.NaN, "missing");
    }

    /** Creates the same screen with an explicit RPM gauge value and freshness state. */
    public static WidgetNode create(float width, float height, String speed, String gear,
                                    float rpm, String rpmStatus) {
        return create(width, height, speed, gear, rpm, rpmStatus, 0, false, false, 6000);
    }

    /** Creates the screen with explicit shift-cue state supplied by the caller. */
    public static WidgetNode create(float width, float height, String speed, String gear,
                                    float rpm, String rpmStatus, int shiftLedCount,
                                    boolean shift, boolean blinkOn, int shiftTargetRpm) {
        return create(width, height, speed, gear, rpm, rpmStatus, shiftLedCount,
                shift, blinkOn, shiftTargetRpm, true);
    }

    /** Creates the screen while distinguishing absent or stale shift telemetry. */
    public static WidgetNode create(float width, float height, String speed, String gear,
                                    float rpm, String rpmStatus, int shiftLedCount,
                                    boolean shift, boolean blinkOn, int shiftTargetRpm,
                                    boolean shiftCueFresh) {
        requireViewport(width, height);
        if (speed == null || gear == null)
            throw new IllegalArgumentException("speed and gear values are required");
        if (rpmStatus == null || !("normal".equals(rpmStatus) || "missing".equals(rpmStatus)
                || "stale".equals(rpmStatus)))
            throw new IllegalArgumentException("rpm status must be normal, missing or stale");

        float scale = Math.min(width / 320.0f, height / 180.0f);
        float speedSize = 24.0f * scale;
        float gearSize = 24.0f * scale;
        float gaugeSize = 112.0f * scale;
        WidgetStyle rootStyle = WidgetStyle.of(BACKGROUND, 0, PRIMARY, 0, 0);
        WidgetStyle panelStyle = WidgetStyle.of(PANEL, 0, PRIMARY, 8.0f * scale, 0);
        WidgetStyle speedStyle = WidgetStyle.of(0, 0, PRIMARY, 0, 0);
        WidgetStyle gearStyle = WidgetStyle.of(0, 0, ACCENT, 0, 0);

        float panelX = 8.0f * scale;
        float panelY = 8.0f * scale;
        float panelWidth = width - 16.0f * scale;
        float panelHeight = height - 16.0f * scale;
        if (!finite(panelWidth) || !finite(panelHeight) || !finite(speedSize)
                || !finite(gearSize) || !finite(gaugeSize) || !finite(width * 0.5f) || !finite(height * 0.5f))
            throw new IllegalArgumentException("viewport is outside supported finite layout bounds");
        List<WidgetNode> children = new ArrayList<WidgetNode>();
        children.add(text("speed", speed, 16.0f * scale, 27.0f * scale, speedSize, speedStyle));
        children.add(text("gear", gear, width * 0.5f, height * 0.5f, gearSize, gearStyle));
        children.add(WidgetNode.gauge(new GaugeWidget(width - gaugeSize - 12.0f * scale,
                        20.0f * scale, gaugeSize, gaugeSize, rpm, 0, 8000, "RPM", rpmStatus),
                GaugeStyle.dashboard()));
        children.add(WidgetNode.shiftIndicator(new ShiftIndicatorWidget(
                        width * 0.5f - 48.0f * scale, height - 24.0f * scale,
                        96.0f * scale, 12.0f * scale, shiftLedCount, shift, blinkOn,
                        shiftTargetRpm, shiftCueFresh),
                ShiftIndicatorStyle.dashboard()));
        WidgetNode panel = WidgetNode.of("box", new BoxWidget(panelX, panelY, panelWidth, panelHeight),
                panelStyle, children.toArray(new WidgetNode[children.size()]));
        return WidgetNode.of("box", new BoxWidget(0, 0, width, height), rootStyle, panel);
    }


    private static WidgetNode text(String role, String value, float x, float baseline,
                                   float size, WidgetStyle style) {
        return WidgetNode.of("text", new TextWidget(x, baseline, role, value, size), style);
    }

    private static void requireViewport(float width, float height) {
        if (Float.isNaN(width) || Float.isInfinite(width) || width <= 0
                || Float.isNaN(height) || Float.isInfinite(height) || height <= 0)
            throw new IllegalArgumentException("positive finite viewport dimensions are required");
    }

    private static boolean finite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value);
    }
}
