package com.veloster.dashboard.engine.canvas.renderer;
import com.veloster.dashboard.engine.canvas.style.ControlStyle;
import com.veloster.dashboard.engine.canvas.widget.ControlWidget;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

/** Flat control-role drawing; action behavior remains in the host adapter. */
public final class ControlWidgetRenderer {
    public ControlWidgetRenderer() { }
    private static final ThreadLocal<RectF> BOUNDS = new ThreadLocal<RectF>() {
        protected RectF initialValue() { return new RectF(0,0,0,0); }
    };
    public static void draw(Canvas canvas, ControlWidget widget, ControlStyle style, Paint paint) {
        if (canvas == null || widget == null || style == null || paint == null) {
            throw new IllegalArgumentException("canvas, control, style and paint are required");
        }
        Paint.Style originalStyle = paint.getStyle();
        int originalColor = paint.getColor();
        float originalStrokeWidth = paint.getStrokeWidth();
        float savedTextSize = paint.getTextSize();
        Paint.Align originalAlign = paint.getTextAlign();
        RectF bounds = BOUNDS.get();
        bounds.set(widget.x,widget.y,widget.x+widget.width,widget.y+widget.height);
        boolean enabled=widget.enabled;
        int fill=!enabled?style.disabledFillColor:widget.pressed?style.pressedFillColor:
                widget.focused?style.focusedFillColor:style.fillColor;
        paint.setColor(fill);
        paint.setStyle(Paint.Style.FILL);
        if((fill>>>24)!=0) canvas.drawRoundRect(bounds,
                style.cornerRadius,style.cornerRadius,paint);
        paint.setColor(enabled?style.textColor:style.disabledTextColor);
        paint.setTextSize(style.textSize);
        paint.setTextAlign(Paint.Align.CENTER);
        if (widget.label.length()>0) {
            float available=Math.max(1f,widget.width-8f), measured=paint.measureText(widget.label);
            if (measured>available) paint.setTextSize(style.textSize*available/measured);
            Paint.FontMetrics metrics=paint.getFontMetrics();
            canvas.drawText(widget.label,widget.x+widget.width/2,
                    widget.y+widget.height/2-(metrics.ascent+metrics.descent)/2,paint);
        }
        if (originalAlign != null) paint.setTextAlign(originalAlign);
        paint.setColor(originalColor);
        paint.setStrokeWidth(originalStrokeWidth);
        paint.setTextSize(savedTextSize);
        if (originalStyle != null) paint.setStyle(originalStyle);
    }
}
