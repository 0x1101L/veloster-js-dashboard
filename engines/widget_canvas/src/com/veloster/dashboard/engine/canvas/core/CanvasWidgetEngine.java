package com.veloster.dashboard.engine.canvas.core;
import com.veloster.dashboard.engine.canvas.material.WidgetMaterial;
import com.veloster.dashboard.engine.canvas.material.InteractiveMaterial;
import com.veloster.dashboard.engine.canvas.material.FlatMaterial;
import com.veloster.dashboard.engine.canvas.style.WidgetStyle;
import com.veloster.dashboard.engine.canvas.style.GaugeStyle;
import com.veloster.dashboard.engine.canvas.style.GraphStyle;
import com.veloster.dashboard.engine.canvas.style.ImageStyle;
import com.veloster.dashboard.engine.canvas.style.MediaStyle;
import com.veloster.dashboard.engine.canvas.style.ShiftIndicatorStyle;
import com.veloster.dashboard.engine.canvas.widget.BoxWidget;
import com.veloster.dashboard.engine.canvas.widget.TextWidget;
import com.veloster.dashboard.engine.canvas.widget.GaugeWidget;
import com.veloster.dashboard.engine.canvas.widget.GraphWidget;
import com.veloster.dashboard.engine.canvas.widget.ImageWidget;
import com.veloster.dashboard.engine.canvas.widget.MediaWidget;
import com.veloster.dashboard.engine.canvas.widget.ShiftIndicatorWidget;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import com.veloster.dashboard.engine.canvas.plugins.WidgetPluginLoader;
import com.veloster.dashboard.engine.canvas.plugins.WidgetPluginRegistry;

import com.veloster.dashboard.engine.canvas.style.ControlStyle;
import com.veloster.dashboard.engine.canvas.widget.ControlWidget;
import com.veloster.dashboard.engine.canvas.tree.WidgetNode;

/** Material-neutral dispatcher for semantic widget roles. */
public final class CanvasWidgetEngine {
    private final WidgetMaterial material;
    private final WidgetPluginRegistry registry;
    public CanvasWidgetEngine() { this(new FlatMaterial()); }
    public CanvasWidgetEngine(WidgetMaterial material) {
        if (material == null) throw new IllegalArgumentException("material is required");
        this.material = material;
        this.registry = WidgetPluginLoader.loadBuiltIns(this);
    }
    public WidgetMaterial getMaterial() { return material; }
    public WidgetPluginRegistry plugins() { return registry; }
    public void draw(Canvas canvas, BoxWidget box, WidgetStyle style, Paint paint) { drawBox(canvas, box, style, paint); }
    public void drawBoxPrimitive(Canvas canvas, BoxWidget box, WidgetStyle style, Paint paint) { material.drawBox(canvas, box, style, paint); }
    public void drawTextPrimitive(Canvas canvas, TextWidget text, WidgetStyle style, Paint paint) {
        Paint.Style originalStyle = paint.getStyle();
        int originalColor = paint.getColor();
        float originalStrokeWidth = paint.getStrokeWidth();
        float savedTextSize = paint.getTextSize();
        Paint.Align originalAlign = paint.getTextAlign();
        float originalSize = paint.getTextSize();
        boolean changeFace = text.typeface != null || text.bold;
        Typeface originalFace = changeFace ? paint.getTypeface() : null;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(style.textColor);
        if (text.typeface != null) paint.setTypeface(text.typeface);
        else if (text.bold) paint.setTypeface(Typeface.DEFAULT_BOLD);
        float size = text.textSize;
        paint.setTextSize(size);
        if (text.maxWidth > 0 && size > 0) {
            float measured = paint.measureText(text.value);
            if (measured > text.maxWidth) {
                size *= text.maxWidth / measured;
                paint.setTextSize(size);
            }
        }
        if (text.align != null) paint.setTextAlign(text.align);
        canvas.drawText(text.value, text.x, text.baseline, paint);
        if (text.align != null && originalAlign != null) paint.setTextAlign(originalAlign);
        if (changeFace) paint.setTypeface(originalFace);
        paint.setTextSize(originalSize);
        paint.setColor(originalColor);
        paint.setStrokeWidth(originalStrokeWidth);
        paint.setTextSize(savedTextSize);
        if (originalStyle != null) paint.setStyle(originalStyle);
    }
    public void drawBoxWithFeedback(Canvas canvas, BoxWidget box, WidgetStyle style, Paint paint, InteractionFeedback feedback) {
        InteractiveMaterial interactive = material instanceof InteractiveMaterial ? (InteractiveMaterial) material : null;
        if (interactive != null) interactive.setInteractionFeedback(feedback);
        int save = beginInteraction(canvas, box.x, box.y, box.width, box.height, feedback);
        try { drawBox(canvas, box, style, paint); } finally { endInteraction(canvas, save); if (interactive != null) interactive.setInteractionFeedback(null); }
    }
    public int beginInteraction(Canvas canvas, float x, float y, float w, float h, InteractionFeedback feedback) {
        int save=canvas.save();
        if(feedback!=null && feedback.active) { float cx=x+w*.5f,cy=y+h*.5f; canvas.translate(cx,cy);canvas.scale(feedback.scale,feedback.scale);canvas.translate(-cx,-cy); }
        return save;
    }
    public void endInteraction(Canvas canvas,int saveCount) { canvas.restoreToCount(saveCount); }
    public void drawBox(Canvas c, BoxWidget w, WidgetStyle s, Paint p) { registry.find("box").drawBox(c,w,s,p); }
    public void drawText(Canvas c, TextWidget w, WidgetStyle s, Paint p) { registry.find("text").drawText(c,w,s,p); }
    public void drawGauge(Canvas c, GaugeWidget w, GaugeStyle s, Paint p) { registry.find("gauge").drawGauge(c,w,s,p); }
    public void drawGraph(Canvas c, GraphWidget w, GraphStyle s, Paint p) { registry.find("graph").drawGraph(c,w,s,p); }
    public void drawImage(Canvas c, ImageWidget w, ImageStyle s, Paint p) { registry.find("image").drawImage(c,w,s,p); }
    public void drawControl(Canvas c, ControlWidget w, ControlStyle s, Paint p) { registry.find("control").drawControl(c,w,s,p); }
    public void drawMedia(Canvas c, MediaWidget w, MediaStyle s, Paint p) { registry.find("media").drawMedia(c,w,s,p); }
    public void drawShiftIndicator(Canvas canvas, ShiftIndicatorWidget widget,
                                   ShiftIndicatorStyle style, Paint paint) {
        registry.find("shift_indicator").drawShiftIndicator(canvas, widget, style, paint);
    }


    public void drawTree(Canvas canvas, WidgetNode node, Paint paint) {
        if (canvas == null || node == null || paint == null) throw new IllegalArgumentException("canvas, node and paint are required");
        if ("box".equals(node.role)) {
            if (!(node.widget instanceof BoxWidget)) throw new IllegalArgumentException("box role requires BoxWidget");
            drawBox(canvas, (BoxWidget) node.widget, node.style, paint);
        } else if ("text".equals(node.role)) {
            if (!(node.widget instanceof TextWidget)) throw new IllegalArgumentException("text role requires TextWidget");
            drawText(canvas, (TextWidget) node.widget, node.style, paint);
        } else if ("gauge".equals(node.role)) {
            if (!(node.widget instanceof GaugeWidget) || node.gaugeStyle == null) throw new IllegalArgumentException("gauge role requires GaugeWidget and GaugeStyle");
            drawGauge(canvas, (GaugeWidget) node.widget, node.gaugeStyle, paint);
        } else if ("graph".equals(node.role)) {
            if (!(node.widget instanceof GraphWidget) || node.graphStyle == null) throw new IllegalArgumentException("graph role requires GraphWidget and GraphStyle");
            drawGraph(canvas, (GraphWidget) node.widget, node.graphStyle, paint);
        } else if ("image".equals(node.role)) {
            if (!(node.widget instanceof ImageWidget) || node.imageStyle == null) throw new IllegalArgumentException("image role requires ImageWidget and ImageStyle");
            drawImage(canvas, (ImageWidget) node.widget, node.imageStyle, paint);
        } else if ("control".equals(node.role)) {
            if (!(node.widget instanceof ControlWidget) || node.controlStyle == null) throw new IllegalArgumentException("control role requires ControlWidget and ControlStyle");
            drawControl(canvas, (ControlWidget) node.widget, node.controlStyle, paint);
        } else if ("media".equals(node.role)) {
            if (!(node.widget instanceof MediaWidget) || node.mediaStyle == null) throw new IllegalArgumentException("media role requires MediaWidget and MediaStyle");
            drawMedia(canvas, (MediaWidget) node.widget, node.mediaStyle, paint);
        } else if ("shift_indicator".equals(node.role)) {
            if (!(node.widget instanceof ShiftIndicatorWidget) || node.shiftIndicatorStyle == null) throw new IllegalArgumentException("shift_indicator role requires ShiftIndicatorWidget and ShiftIndicatorStyle");
            drawShiftIndicator(canvas, (ShiftIndicatorWidget) node.widget, node.shiftIndicatorStyle, paint);
        } else throw new IllegalArgumentException("unknown widget role: " + node.role);
        for (WidgetNode child : node.children) drawTree(canvas, child, paint);
    }
}
