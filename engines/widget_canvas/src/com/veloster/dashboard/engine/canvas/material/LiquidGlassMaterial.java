package com.veloster.dashboard.engine.canvas.material;
import com.veloster.dashboard.engine.canvas.style.WidgetStyle;
import com.veloster.dashboard.engine.canvas.style.CornerShape;
import com.veloster.dashboard.engine.canvas.core.InteractionFeedback;
import com.veloster.dashboard.engine.canvas.widget.BoxWidget;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Matrix;
import java.util.LinkedHashMap;
import java.util.Map;
import android.graphics.Shader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Path;
import android.graphics.LinearGradient;

/** Independent translucent, layered surface material with optional cached backdrop box blur. */
public final class LiquidGlassMaterial implements WidgetMaterial, InteractiveMaterial {
    private InteractionFeedback feedback;
    private CornerShape currentShape=CornerShape.ROUND;
    private int currentMask=-1;
    public void setInteractionFeedback(InteractionFeedback f) { feedback=f; }
    private final RectF bounds = new RectF(0, 0, 0, 0);
    private final RectF inner = new RectF(0, 0, 0, 0);
    private final Matrix matrix = new Matrix();
    private final Path shapePath = new Path();
    private int topFillColor, bottomFillColor, shadowColor=0x1f0a1828, specularColor=0xb8ffffff;
    private boolean useSquircle=true, reduceTransparency=false;
    private final Paint blurPaint = new Paint(3);
    private final boolean drawInnerHighlight;
    private boolean coverFit = true;
    private Bitmap backdrop;
    private int blurRadius;
    private float viewportWidth, viewportHeight;
    private static final class BlurEntry {
        final Bitmap blurred; final BitmapShader shader; final int averageLuminance;
        BlurEntry(Bitmap b,int luminance) { blurred=b; averageLuminance=luminance; shader=new BitmapShader(b,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP); }
    }
    private final LinkedHashMap<Integer, BlurEntry> cache = new LinkedHashMap<Integer, BlurEntry>(4, 0.75f, true) {
        protected boolean removeEldestEntry(Map.Entry<Integer, BlurEntry> e) { return size() > 4; }
    };
    private float originX, originY, scale = 1;

    public LiquidGlassMaterial() { this(true); }
    public LiquidGlassMaterial(boolean drawInnerHighlight) { this.drawInnerHighlight = drawInnerHighlight; }

    public void setOpticalProfile(int top,int bottom,int shadow,int specular,boolean squircle,boolean reduced) {
        topFillColor=top; bottomFillColor=bottom; shadowColor=shadow; specularColor=specular; useSquircle=squircle; reduceTransparency=reduced;
    }
    public void setBackdrop(Bitmap backdrop, int blurRadius) {
        if (this.backdrop != backdrop) cache.clear();
        this.backdrop = backdrop; this.blurRadius = blurRadius;
    }
    public void setViewportTransform(float originX, float originY, float scale) {
        if (Float.isNaN(scale) || Float.isInfinite(scale) || scale <= 0) throw new IllegalArgumentException("positive finite scale required");
        this.originX = originX; this.originY = originY; this.scale = scale;
    }
    public void setBackdropViewport(float viewportWidth, float viewportHeight) {
        setBackdropViewport(viewportWidth, viewportHeight, true);
    }
    public void setBackdropViewport(float viewportWidth, float viewportHeight, boolean coverFit) {
        this.viewportWidth=viewportWidth; this.viewportHeight=viewportHeight; this.coverFit=coverFit;
    }
    private BlurEntry prepareBlur() {
        if (backdrop == null || blurRadius <= 0) return null;
        BlurEntry entry=cache.get(blurRadius);
        if (entry != null) return entry;
        int w = backdrop.getWidth(), h = backdrop.getHeight();
        if (w <= 0 || h <= 0) return null;
        int factor = Math.max(Math.max(1, Math.min(8, blurRadius / 2)), (Math.max(w, h) + 383) / 384);
        int sw = Math.max(1, (w + factor - 1) / factor), sh = Math.max(1, (h + factor - 1) / factor);
        int[] row = new int[w], small = new int[sw*sh], temp = new int[sw*sh];
        for (int y=0; y<sh; y++) {
            int sy = Math.min(h-1, y*factor);
            backdrop.getPixels(row, 0, w, 0, sy, w, 1);
            int base = y*sw;
            for (int x=0; x<sw; x++) small[base+x] = row[Math.min(w-1, x*factor)];
        }
        int r = Math.max(1, blurRadius / factor);
        blurPass(small,temp,sw,sh,r,true);
        blurPass(temp,small,sw,sh,r,false);
        blurPass(small,temp,sw,sh,r,true);
        blurPass(temp,small,sw,sh,r,false);
        for(int i=0;i<small.length;i++) small[i]=LiquidGlassOptics.boostVibrancy(small[i],1.12f);
        int luminance=LiquidGlassOptics.averageLuminance(small);
        Bitmap blurred = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888);
        blurred.setPixels(small,0,sw,0,0,sw,sh);
        entry = new BlurEntry(blurred,luminance); cache.put(blurRadius, entry); return entry;
    }
    private static void blurPass(int[] input, int[] output, int w, int h, int radius, boolean horizontal) {
        int length = horizontal ? w : h, lines = horizontal ? h : w;
        radius = Math.min(radius, length);
        for (int line=0; line<lines; line++) {
            long a=0,r=0,g=0,b=0; int count=0;
            for (int i=0; i<length; i++) {
                int add=i+radius;
                if (i==0) for (int j=0; j<=Math.min(radius,length-1); j++) {
                    int c=input[horizontal ? line*w+j : j*w+line]; a+=c>>>24; r+=(c>>>16)&255; g+=(c>>>8)&255; b+=c&255; count++;
                } else if (add<length) {
                    int c=input[horizontal ? line*w+add : add*w+line]; a+=c>>>24; r+=(c>>>16)&255; g+=(c>>>8)&255; b+=c&255; count++;
                }
                int remove=i-radius-1;
                if (remove>=0) { int c=input[horizontal ? line*w+remove : remove*w+line]; a-=c>>>24; r-=(c>>>16)&255; g-=(c>>>8)&255; b-=c&255; count--; }
                output[horizontal ? line*w+i : i*w+line] = ((int)(a/count)<<24)|((int)(r/count)<<16)|((int)(g/count)<<8)|(int)(b/count);
            }
        }
    }
    private void drawShape(Canvas canvas,RectF rect,float radius,Paint paint) {
        ShapePathBuilder.drawShape(canvas,shapePath,rect,radius,currentShape,currentMask,paint);
    }
    private static int alphaAtLeast(int color,int minimum) { return (Math.max(color>>>24,minimum)<<24)|(color&0xffffff); }
    public void drawBox(Canvas canvas, BoxWidget box, WidgetStyle style, Paint paint) {
        if(box.width<=0||box.height<=0)return;
        Paint.Style savedStyle=paint.getStyle(); int savedColor=paint.getColor();
        float savedStroke=paint.getStrokeWidth(),savedText=paint.getTextSize(); Shader savedShader=paint.getShader();
        currentMask=style.cornerMask;
        currentShape=style.cornerShape==CornerShape.ROUND && style.cornerMask<0 && useSquircle ? CornerShape.SQUIRCLE : style.cornerShape;
        float radius=Math.max(0,Math.min(style.cornerRadius,Math.min(box.width,box.height)/2f));
        try {
            paint.setShader(null); paint.setStyle(Paint.Style.FILL);
            if(drawInnerHighlight&&!reduceTransparency&&(shadowColor>>>24)>0) {
                bounds.set(box.x,box.y+2f,box.x+box.width,box.y+box.height+2f);
                paint.setColor(LiquidGlassOptics.scaleAlpha(shadowColor,.55f)); drawShape(canvas,bounds,radius,paint);
                bounds.set(box.x,box.y+4f,box.x+box.width,box.y+box.height+4f);
                paint.setColor(LiquidGlassOptics.scaleAlpha(shadowColor,.45f)); drawShape(canvas,bounds,radius,paint);
            }
            bounds.set(box.x,box.y,box.x+box.width,box.y+box.height);
            BlurEntry entry=reduceTransparency?null:prepareBlur();
            if(entry!=null) {
                float bw=backdrop.getWidth(),bh=backdrop.getHeight(),sw=entry.blurred.getWidth(),sh=entry.blurred.getHeight();
                if(viewportWidth>0&&viewportHeight>0) {
                    if(coverFit) {
                        float cover=Math.max(viewportWidth/bw,viewportHeight/bh);
                        float imgX=(viewportWidth-bw*cover)*.5f,imgY=(viewportHeight-bh*cover)*.5f;
                        matrix.setScale(bw*cover/sw/scale,bh*cover/sh/scale); matrix.postTranslate((imgX-originX)/scale,(imgY-originY)/scale);
                    } else { matrix.setScale(viewportWidth/sw/scale,viewportHeight/sh/scale); matrix.postTranslate(-originX/scale,-originY/scale); }
                } else { matrix.setScale(scale*bw/sw,scale*bh/sh); matrix.postTranslate(originX,originY); }
                entry.shader.setLocalMatrix(matrix); blurPaint.setStyle(Paint.Style.FILL); blurPaint.setColor(0xffffffff); blurPaint.setShader(entry.shader);
                try { drawShape(canvas,bounds,radius,blurPaint); } finally { blurPaint.setShader(null); }
            }
            int top=topFillColor==0?LiquidGlassOptics.scaleAlpha(style.fillColor,1.18f):topFillColor;
            int bottom=bottomFillColor==0?LiquidGlassOptics.scaleAlpha(style.fillColor,.78f):bottomFillColor;
            if(reduceTransparency) { top=alphaAtLeast(top,244); bottom=alphaAtLeast(bottom,236); }
            if(entry!=null && entry.averageLuminance>200 && LiquidGlassOptics.averageLuminance(new int[]{style.fillColor})<100) {
                top=alphaAtLeast(top,210); bottom=alphaAtLeast(bottom,210);
            }
            paint.setColor(style.fillColor);
            if(drawInnerHighlight)paint.setShader(new LinearGradient(box.x,box.y,box.x+box.width*.65f,box.y+box.height,top,bottom,Shader.TileMode.CLAMP));
            else if(reduceTransparency)paint.setColor(alphaAtLeast(style.fillColor,244));
            drawShape(canvas,bounds,radius,paint); paint.setShader(null);
            if(style.outlineWidth>0&&(style.outlineColor>>>24)>0) {
                paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(style.outlineWidth); paint.setColor(style.outlineColor); drawShape(canvas,bounds,radius,paint);
            }
            if(feedback!=null && feedback.active && feedback.press>0) {
                int save=canvas.save();try {canvas.clipRect(bounds.left,bounds.top,bounds.right,bounds.bottom);paint.setShader(null);paint.setStyle(Paint.Style.FILL);paint.setColor(LiquidGlassOptics.scaleAlpha(0x26ffffff,feedback.press));canvas.drawCircle(feedback.touchX,feedback.touchY,Math.min(box.width,box.height)*.25f,paint);}finally{canvas.restoreToCount(save);}
            }
            if(drawInnerHighlight && box.width>2 && box.height>2) {
                inner.set(box.x+1,box.y+1,box.x+box.width-1,box.y+box.height-1);
                float ir=ShapePathBuilder.insetRadius(radius,1,currentShape);
                int spec=reduceTransparency?LiquidGlassOptics.scaleAlpha(specularColor,.72f):specularColor;
                if(feedback!=null && feedback.active) spec=(Math.min(255,Math.round((spec>>>24)*(1f+.45f*feedback.press)))<<24)|(spec&0xffffff);
                paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(Math.max(1,style.outlineWidth)); paint.setColor(0xffffffff);
                paint.setShader(new LinearGradient(box.x,box.y,box.x+box.width,box.y+box.height,spec,LiquidGlassOptics.scaleAlpha(specularColor,.3f),Shader.TileMode.CLAMP));
                drawShape(canvas,inner,ir,paint);
            }
        } finally { paint.setShader(savedShader); paint.setColor(savedColor); paint.setStrokeWidth(savedStroke); paint.setTextSize(savedText); if(savedStyle!=null)paint.setStyle(savedStyle); }
    }
}
