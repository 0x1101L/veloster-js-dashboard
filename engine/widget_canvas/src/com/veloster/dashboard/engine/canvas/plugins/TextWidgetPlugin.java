package com.veloster.dashboard.engine.canvas.plugins;


import android.graphics.Canvas;
import android.graphics.Paint;
import com.veloster.dashboard.engine.canvas.widget.BoxWidget;
import com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine;
import com.veloster.dashboard.engine.canvas.widget.TextWidget;
import com.veloster.dashboard.engine.canvas.style.WidgetStyle;
import com.veloster.dashboard.engine.canvas.widget.GaugeWidget;
import com.veloster.dashboard.engine.canvas.style.GaugeStyle;
import com.veloster.dashboard.engine.canvas.style.ControlStyle;
import com.veloster.dashboard.engine.canvas.widget.ControlWidget;
import com.veloster.dashboard.engine.canvas.style.ShiftIndicatorStyle;
import com.veloster.dashboard.engine.canvas.widget.ShiftIndicatorWidget;


/** Built-in text role, intentionally independent of its surrounding box role. */
public final class TextWidgetPlugin implements WidgetPlugin {
    private final CanvasWidgetEngine engine;
    public TextWidgetPlugin(CanvasWidgetEngine engine) {
        if (engine == null) throw new IllegalArgumentException("engine is required");
        this.engine = engine;
    }
    public String getId() { return "text"; }
    public void drawBox(Canvas canvas, BoxWidget box, WidgetStyle style, Paint paint) {
        throw new IllegalArgumentException("text plugin does not render box widgets");
    }
    public void drawText(Canvas canvas, TextWidget text, WidgetStyle style, Paint paint) {
        engine.drawTextPrimitive(canvas, text, style, paint);
    }
    public void drawGauge(Canvas canvas, GaugeWidget gauge, GaugeStyle style, Paint paint) {
        throw new IllegalArgumentException("text plugin does not render gauge widgets");
    }
    public void drawGraph(Canvas canvas, com.veloster.dashboard.engine.canvas.widget.GraphWidget graph,
                          com.veloster.dashboard.engine.canvas.style.GraphStyle style, Paint paint) {
        throw new IllegalArgumentException("text plugin does not render graphs");
    }
    public void drawImage(Canvas canvas, com.veloster.dashboard.engine.canvas.widget.ImageWidget image,
                          com.veloster.dashboard.engine.canvas.style.ImageStyle style, Paint paint) {
        throw new IllegalArgumentException("text plugin does not render images");
    }
    public void drawControl(Canvas canvas, ControlWidget control, ControlStyle style, Paint paint) {
        throw new IllegalArgumentException("text plugin does not render controls");
    }
    public void drawMedia(Canvas canvas, com.veloster.dashboard.engine.canvas.widget.MediaWidget media,
                          com.veloster.dashboard.engine.canvas.style.MediaStyle style, Paint paint) {
        throw new IllegalArgumentException("text plugin does not render media");
    }
    public void drawShiftIndicator(Canvas canvas, ShiftIndicatorWidget widget,
                                   ShiftIndicatorStyle style, Paint paint) {
        throw new IllegalArgumentException("text plugin does not render shift indicators");
    }
}
