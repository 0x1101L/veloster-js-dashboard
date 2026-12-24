package com.veloster.dashboard.engine.canvas.material;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import com.veloster.dashboard.engine.canvas.core.InteractionFeedback;
import android.graphics.RectF;
import android.graphics.Shader;
import com.veloster.dashboard.engine.canvas.style.WidgetStyle;
import com.veloster.dashboard.engine.canvas.widget.BoxWidget;

/** Dark Material 3 tonal surfaces. */
public final class MaterialAutoMaterial implements WidgetMaterial, InteractiveMaterial {
    private final Path shapePath=new Path();
    private InteractionFeedback feedback;
    public void setInteractionFeedback(InteractionFeedback f) { feedback=f; }
    private final RectF bounds=new RectF(0,0,0,0), inner=new RectF(0,0,0,0);
    private int tintColor=0xff9ccbff, elevationLevel=1, shadowColor=0x40101b2a, stateOverlay=0;
    private boolean outlineEmphasized=false, tonalOutline=true;
    public MaterialAutoMaterial() {}
    public void setTonalProfile(int tintColor,int elevationLevel,int shadowColor) {
        setTonalProfile(tintColor,elevationLevel,shadowColor,false);
    }
    public void setTonalProfile(int tintColor,int elevationLevel,int shadowColor,boolean outlineEmphasized) {
        this.tintColor=tintColor; this.elevationLevel=Math.max(0,Math.min(5,elevationLevel)); this.shadowColor=shadowColor; this.outlineEmphasized=outlineEmphasized;
    }
    public void setOutlineEmphasized(boolean emphasized) { this.outlineEmphasized=emphasized; }
    /** Off: raised surfaces are told apart by tone alone unless the style asks for an outline. */
    public void setTonalOutline(boolean visible) { tonalOutline=visible; }
    public void setStateOverlay(int overlayColor) { stateOverlay=overlayColor; }
    public void drawBox(Canvas canvas,BoxWidget box,WidgetStyle style,Paint paint) {
        if(box.width<=0||box.height<=0)return;
        Paint.Style savedStyle=paint.getStyle(); int savedColor=paint.getColor();
        float savedStroke=paint.getStrokeWidth(), savedText=paint.getTextSize(); Shader savedShader=paint.getShader();
        float radius=MaterialSurfaceTokens.clampShapeRadius(style.cornerRadius,box.width,box.height);
        int fill=MaterialSurfaceTokens.tonalSurfaceColor(style.fillColor,tintColor,elevationLevel);
        try {
            paint.setShader(null); paint.setStyle(Paint.Style.FILL);
            if(elevationLevel>0 && (shadowColor>>>24)>0) {
                bounds.set(box.x,box.y+1.5f,box.x+box.width,box.y+box.height+1.5f);
                paint.setColor(MaterialSurfaceTokens.scaleAlpha(shadowColor,.35f)); ShapePathBuilder.drawShape(canvas,shapePath,bounds,radius,style.cornerShape,style.cornerMask,paint);
                bounds.set(box.x,box.y+2.5f,box.x+box.width,box.y+box.height+2.5f);
                paint.setColor(MaterialSurfaceTokens.scaleAlpha(shadowColor,.22f)); ShapePathBuilder.drawShape(canvas,shapePath,bounds,radius,style.cornerShape,style.cornerMask,paint);
            }
            bounds.set(box.x,box.y,box.x+box.width,box.y+box.height);
            paint.setColor(fill); ShapePathBuilder.drawShape(canvas,shapePath,bounds,radius,style.cornerShape,style.cornerMask,paint);
            if((stateOverlay>>>24)>0) { paint.setColor(stateOverlay); ShapePathBuilder.drawShape(canvas,shapePath,bounds,radius,style.cornerShape,style.cornerMask,paint); }
            if(feedback!=null && feedback.active) {
                paint.setStyle(Paint.Style.FILL);paint.setColor(MaterialSurfaceTokens.scaleAlpha(tintColor,.14f*feedback.press));
                ShapePathBuilder.drawShape(canvas,shapePath,bounds,radius,style.cornerShape,style.cornerMask,paint);
                if(feedback.ripple>0) { int save=canvas.save();try { canvas.clipRect(bounds.left,bounds.top,bounds.right,bounds.bottom);paint.setColor(MaterialSurfaceTokens.scaleAlpha(tintColor,.16f*(1f-feedback.ripple)));canvas.drawCircle(feedback.touchX,feedback.touchY,(float)Math.sqrt(box.width*box.width+box.height*box.height)*feedback.ripple,paint); } finally {canvas.restoreToCount(save);} }
            }
            if((style.outlineWidth>0&&(style.outlineColor>>>24)>0)||(elevationLevel>0&&tonalOutline)) {
                boolean explicit=outlineEmphasized&&style.outlineWidth>0&&(style.outlineColor>>>24)>0;
                paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(style.outlineWidth>0?style.outlineWidth:1f);
                paint.setColor(explicit?style.outlineColor:MaterialSurfaceTokens.outlineVariantColor(fill,style.outlineColor));
                inner.set(box.x+.5f,box.y+.5f,box.x+box.width-.5f,box.y+box.height-.5f);
                float r=ShapePathBuilder.insetRadius(radius,.5f,style.cornerShape); ShapePathBuilder.drawShape(canvas,shapePath,inner,r,style.cornerShape,style.cornerMask,paint);
            }
        } finally { paint.setShader(savedShader); paint.setColor(savedColor); paint.setStrokeWidth(savedStroke); paint.setTextSize(savedText); if(savedStyle!=null)paint.setStyle(savedStyle); }
    }
}
