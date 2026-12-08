package com.veloster.dashboard.engine.canvas.plugins;


import android.graphics.Canvas;
import android.graphics.Paint;
import com.veloster.dashboard.engine.canvas.style.ControlStyle;
import com.veloster.dashboard.engine.canvas.widget.ControlWidget;
import com.veloster.dashboard.engine.canvas.renderer.ControlWidgetRenderer;
import com.veloster.dashboard.engine.canvas.style.ShiftIndicatorStyle;
import com.veloster.dashboard.engine.canvas.widget.ShiftIndicatorWidget;

/** Built-in control role. Host adapters own hit testing and action dispatch. */
public final class ControlWidgetPlugin implements WidgetPlugin {
    public String getId() { return "control"; }
    public void drawControl(Canvas canvas, ControlWidget control, ControlStyle style, Paint paint) {
        ControlWidgetRenderer.draw(canvas,control,style,paint);
    }
    public void drawMedia(Canvas c, com.veloster.dashboard.engine.canvas.widget.MediaWidget w,
                          com.veloster.dashboard.engine.canvas.style.MediaStyle s, Paint p) { throw unsupported(); }
    public void drawShiftIndicator(Canvas c, ShiftIndicatorWidget w, ShiftIndicatorStyle s, Paint p) { throw unsupported(); }
    public void drawBox(Canvas c, com.veloster.dashboard.engine.canvas.widget.BoxWidget w, com.veloster.dashboard.engine.canvas.style.WidgetStyle s, Paint p) { throw unsupported(); }
    public void drawText(Canvas c, com.veloster.dashboard.engine.canvas.widget.TextWidget w, com.veloster.dashboard.engine.canvas.style.WidgetStyle s, Paint p) { throw unsupported(); }
    public void drawGauge(Canvas c, com.veloster.dashboard.engine.canvas.widget.GaugeWidget w, com.veloster.dashboard.engine.canvas.style.GaugeStyle s, Paint p) { throw unsupported(); }
    public void drawGraph(Canvas c, com.veloster.dashboard.engine.canvas.widget.GraphWidget w, com.veloster.dashboard.engine.canvas.style.GraphStyle s, Paint p) { throw unsupported(); }
    public void drawImage(Canvas c, com.veloster.dashboard.engine.canvas.widget.ImageWidget w, com.veloster.dashboard.engine.canvas.style.ImageStyle s, Paint p) { throw unsupported(); }
    private static IllegalArgumentException unsupported() { return new IllegalArgumentException("control plugin only renders controls"); }
}
