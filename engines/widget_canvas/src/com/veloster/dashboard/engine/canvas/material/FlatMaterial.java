package com.veloster.dashboard.engine.canvas.material;
import com.veloster.dashboard.engine.canvas.style.WidgetStyle;
import com.veloster.dashboard.engine.canvas.widget.BoxWidget;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import com.veloster.dashboard.engine.canvas.core.InteractionFeedback;
import android.graphics.RectF;

/** Flat, material-neutral drawing primitives for shared widget roles. */
public final class FlatMaterial implements WidgetMaterial, InteractiveMaterial {
    private final Path shapePath = new Path();
    private InteractionFeedback feedback;
    public void setInteractionFeedback(InteractionFeedback feedback) { this.feedback=feedback; }
    private final RectF bounds = new RectF(0, 0, 0, 0);
    private final RectF inner = new RectF(0, 0, 0, 0);
    public void drawBox(Canvas canvas, BoxWidget box, WidgetStyle style, Paint paint) {
        if (box.width <= 0 || box.height <= 0) return;
        Paint.Style originalStyle = paint.getStyle();
        int originalColor = paint.getColor();
        float originalStrokeWidth = paint.getStrokeWidth();
        float savedTextSize = paint.getTextSize();
        float radius = Math.min(style.cornerRadius, Math.min(box.width, box.height) / 2.0f);
        bounds.set(box.x, box.y, box.x + box.width, box.y + box.height);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(style.fillColor);
        ShapePathBuilder.drawShape(canvas, shapePath, bounds, radius, style.cornerShape, style.cornerMask, paint);
        if (style.outlineWidth > 0) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(style.outlineWidth);
            paint.setColor(style.outlineColor);
            ShapePathBuilder.drawShape(canvas, shapePath, bounds, radius, style.cornerShape, style.cornerMask, paint);
        }
        if (feedback != null && feedback.active && feedback.press > 0) {
            paint.setStyle(Paint.Style.FILL); paint.setColor(MaterialSurfaceTokens.scaleAlpha(0x1effffff,feedback.press));
            ShapePathBuilder.drawShape(canvas,shapePath,bounds,radius,style.cornerShape,style.cornerMask,paint);
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(1f,style.outlineWidth));
            paint.setColor(MaterialSurfaceTokens.scaleAlpha(0xffffffff,.24f*feedback.press));
            ShapePathBuilder.drawShape(canvas,shapePath,bounds,radius,style.cornerShape,style.cornerMask,paint);
        }
        paint.setColor(originalColor);
        paint.setStrokeWidth(originalStrokeWidth);
        paint.setTextSize(savedTextSize);
        if (originalStyle != null) paint.setStyle(originalStyle);
    }
}
