package com.veloster.dashboard.engine.canvas.plugins;


import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine;
import com.veloster.dashboard.engine.canvas.style.GaugeStyle;
import com.veloster.dashboard.engine.canvas.style.ControlStyle;
import com.veloster.dashboard.engine.canvas.widget.ControlWidget;
import com.veloster.dashboard.engine.canvas.widget.GaugeWidget;

import com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine;
import com.veloster.dashboard.engine.canvas.style.WidgetStyle;
import com.veloster.dashboard.engine.canvas.style.ShiftIndicatorStyle;
import com.veloster.dashboard.engine.canvas.widget.ShiftIndicatorWidget;
import java.util.Locale;

/** Independent gauge role with arc and linear style variants. */
public final class GaugeWidgetPlugin implements WidgetPlugin {
    private final CanvasWidgetEngine engine;
    private final RectF bounds = new RectF(0,0,0,0);
    public GaugeWidgetPlugin(CanvasWidgetEngine engine) {
        if (engine == null) throw new IllegalArgumentException("engine is required");
        this.engine = engine;
    }
    public String getId() { return "gauge"; }
    public void drawBox(Canvas canvas, com.veloster.dashboard.engine.canvas.widget.BoxWidget box,
                        WidgetStyle style, Paint paint) {
        throw new IllegalArgumentException("gauge plugin does not render box widgets");
    }
    public void drawText(Canvas canvas, com.veloster.dashboard.engine.canvas.widget.TextWidget text,
                         WidgetStyle style, Paint paint) {
        throw new IllegalArgumentException("gauge plugin does not render text widgets");
    }
    public void drawGauge(Canvas canvas, GaugeWidget gauge, GaugeStyle style, Paint paint) {
        if (canvas == null || gauge == null || style == null || paint == null) {
            throw new IllegalArgumentException("canvas, gauge, style and paint are required");
        }
        Paint.Style originalStyle = paint.getStyle();
        int originalColor = paint.getColor();
        float originalStrokeWidth = paint.getStrokeWidth();
        float savedTextSize = paint.getTextSize();
        Paint.Align originalAlign = paint.getTextAlign();
        float cx = gauge.x + gauge.width / 2;
        float cy = gauge.y + gauge.height * 0.48f;
        float fraction = Float.isNaN(gauge.value) || Float.isInfinite(gauge.value)
                ? 0 : Math.max(0, Math.min(1, (gauge.value - gauge.min) / (gauge.max - gauge.min)));
        boolean normalValue = "normal".equals(gauge.status)
                && !Float.isNaN(gauge.value) && !Float.isInfinite(gauge.value);
        boolean hasZero = !Float.isNaN(style.zeroFraction) && style.zeroFraction > 0 && style.zeroFraction < 1;
        if (style.variant == GaugeStyle.LINEAR) {
            float left = gauge.x + gauge.width * 0.12f;
            float right = gauge.x + gauge.width * 0.88f;
            float barHeight = Math.max(2, Math.min(style.strokeWidth, gauge.height * 0.12f));
            float barTop = gauge.y + gauge.height * 0.78f;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(style.trackColor);
            bounds.set(left, barTop, right, barTop + barHeight);
            canvas.drawRoundRect(bounds,
                    barHeight / 2, barHeight / 2, paint);
            if (normalValue) {
                if (hasZero) {
                    float zeroX = left + (right - left) * style.zeroFraction;
                    float valueX = left + (right - left) * fraction;
                    if (valueX != zeroX) {
                        paint.setColor(style.valueColor);
                        bounds.set(Math.min(zeroX, valueX), barTop, Math.max(zeroX, valueX), barTop + barHeight);
                        canvas.drawRoundRect(bounds, barHeight / 2, barHeight / 2, paint);
                    }
                } else if (fraction > 0) {
                    paint.setColor(style.valueColor);
                    bounds.set(left, barTop, left + (right - left) * fraction, barTop + barHeight);
                    canvas.drawRoundRect(bounds, barHeight / 2, barHeight / 2, paint);
                }
            }
            if (hasZero) {
                float zeroX = left + (right-left)*style.zeroFraction;
                paint.setColor(style.mutedColor); paint.setStrokeWidth(1);
                canvas.drawLine(zeroX, barTop-2, zeroX, barTop+barHeight+2, paint);
            }
        } else {
            float radius = Math.min(gauge.width * 0.39f, gauge.height * 0.39f);
            bounds.set(cx - radius, cy - radius, cx + radius, cy + radius);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(style.strokeWidth);
            paint.setColor(style.trackColor);
            canvas.drawArc(bounds, 150, 240, false, paint);
            if (normalValue) {
                paint.setColor(style.valueColor);
                float zero = hasZero ? style.zeroFraction : 0;
                float from = Math.min(zero, fraction);
                canvas.drawArc(bounds, 150 + 240 * from, 240 * (Math.max(zero, fraction) - from), false, paint);
            }
            if (style.showTicks) {
                paint.setColor(style.mutedColor); paint.setStrokeWidth(1);
                for (int tick=0; tick<=8; tick++) {
                    double angle=Math.toRadians(150+30*tick);
                    float dx=(float)Math.cos(angle), dy=(float)Math.sin(angle);
                    canvas.drawLine(cx+dx*radius*0.9f,cy+dy*radius*0.9f,cx+dx*radius,cy+dy*radius,paint);
                }
            }
            if (style.showNeedle && normalValue) {
                double angle=Math.toRadians(150+240*fraction);
                paint.setColor(style.textColor); paint.setStrokeWidth(2);
                canvas.drawLine(cx,cy,cx+(float)Math.cos(angle)*radius*0.8f,cy+(float)Math.sin(angle)*radius*0.8f,paint);
                paint.setStyle(Paint.Style.FILL); paint.setColor(style.valueColor); canvas.drawCircle(cx,cy,Math.max(1,radius/15),paint);
            }
        }
        if (style.showText) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(normalValue ? style.textColor : style.mutedColor);
            float textSize = Math.max(10, Math.min(24, gauge.height * 0.19f));
            paint.setTextSize(textSize);
            String display = gauge.displayValue();
            if ("normal".equals(gauge.status) && gauge.formattedValue != null) {
                display = gauge.formattedValue;
            } else if ("normal".equals(gauge.status) && !Float.isNaN(gauge.value)
                    && !Float.isInfinite(gauge.value) && gauge.value != (int) gauge.value) {
                display = String.format(Locale.US, "%.1f", gauge.value);
            }
            float valueY = cy + textSize * 0.34f;
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(display, cx, valueY, paint);
            paint.setTextSize(Math.max(8, textSize * 0.52f));
            paint.setColor(style.mutedColor);
            canvas.drawText(gauge.unit, cx, valueY + textSize * 0.72f, paint);
        }
        if (originalAlign != null) paint.setTextAlign(originalAlign);
        paint.setColor(originalColor);
        paint.setStrokeWidth(originalStrokeWidth);
        paint.setTextSize(savedTextSize);
        paint.setStyle(originalStyle != null ? originalStyle : Paint.Style.FILL);
    }
    public void drawGraph(Canvas canvas, com.veloster.dashboard.engine.canvas.widget.GraphWidget graph,
                          com.veloster.dashboard.engine.canvas.style.GraphStyle style, Paint paint) {
        throw new IllegalArgumentException("gauge plugin does not render graphs");
    }
    public void drawImage(Canvas canvas, com.veloster.dashboard.engine.canvas.widget.ImageWidget image,
                          com.veloster.dashboard.engine.canvas.style.ImageStyle style, Paint paint) {
        throw new IllegalArgumentException("gauge plugin does not render images");
    }
    public void drawControl(Canvas canvas, ControlWidget control, ControlStyle style, Paint paint) {
        throw new IllegalArgumentException("gauge plugin does not render controls");
    }
    public void drawMedia(Canvas canvas, com.veloster.dashboard.engine.canvas.widget.MediaWidget media,
                          com.veloster.dashboard.engine.canvas.style.MediaStyle style, Paint paint) {
        throw new IllegalArgumentException("gauge plugin does not render media");
    }
    public void drawShiftIndicator(Canvas canvas, ShiftIndicatorWidget widget,
                                   ShiftIndicatorStyle style, Paint paint) {
        throw new IllegalArgumentException("gauge plugin does not render shift indicators");
    }
}
