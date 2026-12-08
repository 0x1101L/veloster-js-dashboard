package com.veloster.dashboard.engine.canvas.plugins;


import android.graphics.Canvas;
import android.graphics.Paint;
import com.veloster.dashboard.engine.canvas.widget.BoxWidget;
import com.veloster.dashboard.engine.canvas.style.ControlStyle;
import com.veloster.dashboard.engine.canvas.widget.ControlWidget;
import com.veloster.dashboard.engine.canvas.style.GaugeStyle;
import com.veloster.dashboard.engine.canvas.widget.GaugeWidget;
import com.veloster.dashboard.engine.canvas.style.GraphStyle;
import com.veloster.dashboard.engine.canvas.widget.GraphWidget;
import com.veloster.dashboard.engine.canvas.style.ImageStyle;
import com.veloster.dashboard.engine.canvas.widget.ImageWidget;
import com.veloster.dashboard.engine.canvas.style.MediaStyle;
import com.veloster.dashboard.engine.canvas.widget.MediaWidget;
import com.veloster.dashboard.engine.canvas.renderer.MediaWidgetRenderer;
import com.veloster.dashboard.engine.canvas.style.ShiftIndicatorStyle;
import com.veloster.dashboard.engine.canvas.widget.ShiftIndicatorWidget;
import com.veloster.dashboard.engine.canvas.widget.TextWidget;
import com.veloster.dashboard.engine.canvas.style.WidgetStyle;

/** Built-in semantic media-state role. */
public final class MediaWidgetPlugin implements WidgetPlugin {
    public String getId() { return "media"; }
    public void drawMedia(Canvas canvas, MediaWidget media, MediaStyle style, Paint paint) {
        MediaWidgetRenderer.draw(canvas,media,style,paint);
    }
    public void drawBox(Canvas canvas, BoxWidget box, WidgetStyle style, Paint paint) { unsupported(); }
    public void drawText(Canvas canvas, TextWidget text, WidgetStyle style, Paint paint) { unsupported(); }
    public void drawGauge(Canvas canvas, GaugeWidget gauge, GaugeStyle style, Paint paint) { unsupported(); }
    public void drawGraph(Canvas canvas, GraphWidget graph, GraphStyle style, Paint paint) { unsupported(); }
    public void drawImage(Canvas canvas, ImageWidget image, ImageStyle style, Paint paint) { unsupported(); }
    public void drawControl(Canvas canvas, ControlWidget control, ControlStyle style, Paint paint) { unsupported(); }
    public void drawShiftIndicator(Canvas canvas, ShiftIndicatorWidget widget,
                                   ShiftIndicatorStyle style, Paint paint) { unsupported(); }
    private static void unsupported() { throw new IllegalArgumentException("media plugin only renders media state"); }
}
