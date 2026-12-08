package com.veloster.dashboard.engine.canvas.screen;


import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import com.veloster.dashboard.engine.canvas.widget.BoxWidget;
import com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine;
import com.veloster.dashboard.engine.canvas.material.LiquidGlassMaterial;
import com.veloster.dashboard.engine.canvas.material.MaterialAutoMaterial;
import com.veloster.dashboard.engine.canvas.style.WidgetStyle;

/** Opt-in Studio sample for the engine's semantic box role and material delegates. */
public final class WidgetCanvasStudioPreview {
    private WidgetCanvasStudioPreview() { }
    public static void main(String[] args) throws Exception {
        int width = 800, height = 480;
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        CanvasWidgetEngine material = new CanvasWidgetEngine(new MaterialAutoMaterial());
        CanvasWidgetEngine glass = new CanvasWidgetEngine(new LiquidGlassMaterial());
        BoxWidget card = new BoxWidget(32, 32, width - 64, height - 64);
        WidgetStyle style = WidgetStyle.of(0xdd17212b, 0xaaffffff, 0xffffffff, 20, 1);
        material.draw(canvas, card, style, new Paint(3));
        if (args.length != 0 && "liquid-glass".equals(args[0])) {
            glass.draw(canvas, card, style, new Paint(3));
        }
        WidgetStudioPreview.writeCanvasPng(canvas, bitmap, args.length > 1 ? args[1] : "widget-canvas-studio.png");
    }
}
