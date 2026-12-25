package com.veloster.dashboard.engine.canvas.plugins;


import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.BitmapShader;
import android.graphics.Matrix;
import android.graphics.Shader;
import android.graphics.RectF;
import com.veloster.dashboard.engine.canvas.widget.BoxWidget;
import com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine;
import com.veloster.dashboard.engine.canvas.style.GaugeStyle;
import com.veloster.dashboard.engine.canvas.widget.GaugeWidget;
import com.veloster.dashboard.engine.canvas.style.GraphStyle;
import com.veloster.dashboard.engine.canvas.widget.GraphWidget;
import com.veloster.dashboard.engine.canvas.widget.TextWidget;
import com.veloster.dashboard.engine.canvas.style.WidgetStyle;
import com.veloster.dashboard.engine.canvas.style.ImageStyle;
import com.veloster.dashboard.engine.canvas.style.CornerShape;
import com.veloster.dashboard.engine.canvas.material.LiquidGlassOptics;
import com.veloster.dashboard.engine.canvas.widget.ImageWidget;
import com.veloster.dashboard.engine.canvas.style.ControlStyle;
import com.veloster.dashboard.engine.canvas.widget.ControlWidget;
import com.veloster.dashboard.engine.canvas.style.ShiftIndicatorStyle;
import com.veloster.dashboard.engine.canvas.widget.ShiftIndicatorWidget;

/** Draws a bitmap inside a styled image viewport. */
public final class ImageWidgetPlugin implements WidgetPlugin {
    private final Paint imagePaint = new Paint(3);
    private final Paint overlayPaint = new Paint(3);
    private final Paint placeholderPaint = new Paint(3);
    private final RectF bounds = new RectF(0, 0, 0, 0);
    private final RectF destination = new RectF(0, 0, 0, 0);
    private final Matrix matrix = new Matrix();
    /** The shader of the last rounded picture, so an unchanged one is not rebuilt for every frame. */
    private BitmapShader shader;
    private android.graphics.Bitmap shaderBitmap;
    private float shaderX, shaderY, shaderWidth, shaderHeight;
    public String getId() { return "image"; }
    public void drawBox(Canvas canvas, BoxWidget box, WidgetStyle style, Paint paint) { unsupported("box"); }
    public void drawText(Canvas canvas, TextWidget text, WidgetStyle style, Paint paint) { unsupported("text"); }
    public void drawGauge(Canvas canvas, GaugeWidget gauge, GaugeStyle style, Paint paint) { unsupported("gauge"); }
    public void drawGraph(Canvas canvas, GraphWidget graph, GraphStyle style, Paint paint) { unsupported("graph"); }
    public void drawControl(Canvas canvas, ControlWidget control, ControlStyle style, Paint paint) { unsupported("control"); }
    public void drawMedia(Canvas canvas, com.veloster.dashboard.engine.canvas.widget.MediaWidget media,
                          com.veloster.dashboard.engine.canvas.style.MediaStyle style, Paint paint) { unsupported("media"); }
    public void drawShiftIndicator(Canvas canvas, ShiftIndicatorWidget widget,
                                   ShiftIndicatorStyle style, Paint paint) { unsupported("shift indicator"); }
    private void unsupported(String role) { throw new IllegalArgumentException("image plugin does not render " + role + " widgets"); }
    private final android.graphics.Path outline = new android.graphics.Path();
    private void shaped(Canvas canvas, RectF rect, float radius, ImageStyle style, Paint paint) {
        if (radius > 0 && style.cornerShape == CornerShape.SQUIRCLE) {
            LiquidGlassOptics.buildSquirclePath(outline, rect, radius);
            canvas.drawPath(outline, paint);
        } else canvas.drawRoundRect(rect, radius, radius, paint);
    }
    public void drawImage(Canvas canvas, ImageWidget image, ImageStyle style, Paint paint) {
        if(canvas==null||image==null||style==null||paint==null)throw new IllegalArgumentException("canvas, image, style and paint are required");
        if (image.width <= 0 || image.height <= 0) return;
        float radius = Math.max(0, Math.min(style.cornerRadius, Math.min(image.width, image.height) / 2.0f));
        bounds.set(image.x,image.y,image.x+image.width,image.y+image.height);
        if (image.bitmap == null) {
            placeholderPaint.setColor(style.placeholderColor);
            shaped(canvas,bounds,radius,style,placeholderPaint);
            if ("stale".equals(image.status)) { overlayPaint.setColor(style.staleOverlayColor); shaped(canvas,bounds,radius,style,overlayPaint); }
            return;
        }
        float left=image.x, top=image.y, width=image.width, height=image.height;
        float bw=image.bitmap.getWidth(), bh=image.bitmap.getHeight();
        if (style.fit != ImageStyle.Fit.STRETCH) {
            float sx=image.width/bw, sy=image.height/bh;
            float fit=style.fit==ImageStyle.Fit.CONTAIN?Math.min(sx,sy):Math.max(sx,sy);
            width=bw*fit; height=bh*fit; left=image.x+(image.width-width)*0.5f; top=image.y+(image.height-height)*0.5f;
        }
        destination.set(left,top,left+width,top+height);
        imagePaint.setColor(0xffffffff);
        RectF target=style.fit==ImageStyle.Fit.CONTAIN?destination:bounds;
        float targetRadius=Math.min(radius,Math.min(target.right-target.left,target.bottom-target.top)/2f);
        if (radius <= 0) {
            int save=canvas.save();
            try {
                canvas.clipRect(bounds.left,bounds.top,bounds.right,bounds.bottom);
                canvas.drawBitmap(image.bitmap,null,destination,imagePaint);
                if ("stale".equals(image.status)) { overlayPaint.setColor(style.staleOverlayColor); canvas.drawRoundRect(target,0,0,overlayPaint); }
            } finally { canvas.restoreToCount(save); }
        } else {
            if (image.bitmap != shaderBitmap || left != shaderX || top != shaderY || width != shaderWidth || height != shaderHeight) {
                shader=new BitmapShader(image.bitmap,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);
                matrix.setScale(width/bw,height/bh); matrix.postTranslate(left,top); shader.setLocalMatrix(matrix);
                shaderBitmap=image.bitmap; shaderX=left; shaderY=top; shaderWidth=width; shaderHeight=height;
            }
            imagePaint.setShader(shader);
            try { shaped(canvas,target,targetRadius,style,imagePaint); }
            finally { imagePaint.setShader(null); }
            if ("stale".equals(image.status)) { overlayPaint.setColor(style.staleOverlayColor); shaped(canvas,target,targetRadius,style,overlayPaint); }
        }
    }
}
