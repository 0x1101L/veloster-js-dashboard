package com.veloster.dashboard.engine.canvas.plugins;


import android.graphics.Canvas;
import com.veloster.dashboard.engine.canvas.core.WidgetMotion;
import android.graphics.Paint;
import com.veloster.dashboard.engine.canvas.style.ShiftIndicatorStyle;
import com.veloster.dashboard.engine.canvas.widget.ShiftIndicatorWidget;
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
import com.veloster.dashboard.engine.canvas.widget.TextWidget;
import com.veloster.dashboard.engine.canvas.style.WidgetStyle;

/** Draws a caller-computed F1 shift cue without reading telemetry or a clock. */
public final class ShiftIndicatorWidgetPlugin implements WidgetPlugin {
    public String getId() { return "shift_indicator"; }
    public void drawBox(Canvas c, BoxWidget w, WidgetStyle s, Paint p) { throw unsupported(); }
    public void drawText(Canvas c, TextWidget w, WidgetStyle s, Paint p) { throw unsupported(); }
    public void drawGauge(Canvas c, GaugeWidget w, GaugeStyle s, Paint p) { throw unsupported(); }
    public void drawGraph(Canvas c, GraphWidget w, GraphStyle s, Paint p) { throw unsupported(); }
    public void drawImage(Canvas c, ImageWidget w, ImageStyle s, Paint p) { throw unsupported(); }
    public void drawControl(Canvas c, ControlWidget w, ControlStyle s, Paint p) { throw unsupported(); }
    public void drawMedia(Canvas c, MediaWidget w, MediaStyle s, Paint p) { throw unsupported(); }
    private static IllegalArgumentException unsupported() {
        return new IllegalArgumentException("shift indicator plugin only renders shift indicators");
    }
    public void drawShiftIndicator(Canvas canvas, ShiftIndicatorWidget widget,
                                   ShiftIndicatorStyle style, Paint paint) {
        draw(canvas, widget, style, paint);
    }
    public void draw(Canvas canvas, ShiftIndicatorWidget widget,
                     ShiftIndicatorStyle style, Paint paint) {
        if (canvas == null || widget == null || style == null || paint == null)
            throw new IllegalArgumentException("canvas, widget, style and paint are required");
        Paint.Style originalStyle = paint.getStyle();
        int originalColor = paint.getColor();
        float originalStrokeWidth = paint.getStrokeWidth();
        float savedTextSize = paint.getTextSize();
        Paint.Align originalAlign = paint.getTextAlign();
        float originalTextSize = paint.getTextSize();
        float labelSize = Math.max(8, Math.min(18, widget.height * 0.23f));
        float circleRadius = Math.max(1, Math.min(widget.height * 0.19f,
                widget.width / 40.0f));
        float centerY = widget.y + widget.height * 0.40f;
        float labelY = widget.y + widget.height * 0.42f;
        float ledsLeft = widget.x + widget.width * 0.18f;
        float ledsRight = widget.x + widget.width * 0.82f;
        if (style.ledsOnly) {
            circleRadius = Math.max(1, Math.min(7, widget.width / 42.0f));
            centerY = widget.y + widget.height * 0.60f;
            ledsLeft = widget.x + circleRadius;
            ledsRight = widget.x + widget.width - circleRadius;
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setTextSize(labelSize);
        paint.setColor(widget.shift && widget.cueFresh ? style.shiftColor : style.mutedColor);
        if (!style.ledsOnly) canvas.drawText(!widget.cueFresh ? "SHIFT / LED —" : widget.shift ? "SHIFT ↑" : "SHIFT / LED",
                widget.x + widget.width * 0.015f, labelY, paint);
        for (int i = 0; i < 15; i++) {
            float x = ledsLeft + (ledsRight - ledsLeft) * i / 14.0f;
            boolean lit = widget.cueFresh && (widget.shift ? widget.blinkOn : i < widget.ledCount);
            int color = !widget.cueFresh ? style.inactiveColor : widget.shift ? style.highColor
                    : i < 5 ? style.lowColor : i < 10 ? style.midColor : style.highColor;
            float alpha = widget.ledAlphas != null && widget.cueFresh ? WidgetMotion.clamp01(widget.ledAlphas[i]) : (lit ? 1f : 0f);
            paint.setColor(widget.ledAlphas != null && widget.cueFresh ? WidgetMotion.lerpColor(style.inactiveColor, color, alpha) : (lit ? color : style.inactiveColor));
            canvas.drawCircle(x, centerY, circleRadius, paint);
            if (alpha > 0) {
                paint.setColor(widget.ledAlphas != null && widget.cueFresh ? (Math.round(0x70 * alpha) << 24) | 0xffffff : 0x70ffffff);
                canvas.drawCircle(x - circleRadius * 0.2f, centerY - circleRadius * 0.3f,
                        Math.max(1, circleRadius * 0.3f), paint);
            }
        }
        paint.setTextAlign(Paint.Align.RIGHT);
        paint.setTextSize(labelSize);
        paint.setColor(style.mutedColor);
        if (!style.ledsOnly) canvas.drawText(Integer.toString(widget.targetRpm) + " rpm",
                widget.x + widget.width * 0.985f, labelY, paint);
        paint.setTextAlign(originalAlign);
        paint.setTextSize(originalTextSize);
        paint.setColor(originalColor);
        paint.setStrokeWidth(originalStrokeWidth);
        paint.setTextSize(savedTextSize);
        if (originalStyle != null) paint.setStyle(originalStyle);
    }
}