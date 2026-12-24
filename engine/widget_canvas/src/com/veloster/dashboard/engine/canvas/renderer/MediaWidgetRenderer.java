package com.veloster.dashboard.engine.canvas.renderer;
import com.veloster.dashboard.engine.canvas.style.MediaStyle;
import com.veloster.dashboard.engine.canvas.widget.MediaWidget;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

/** Minimal flat rendering for media metadata and playback freshness. */
public final class MediaWidgetRenderer {
    public MediaWidgetRenderer() { }
    private static final ThreadLocal<RectF> BOUNDS = new ThreadLocal<RectF>() {
        protected RectF initialValue() { return new RectF(0,0,0,0); }
    };
    public static void draw(Canvas canvas, MediaWidget widget, MediaStyle style, Paint paint) {
        if (canvas == null || widget == null || style == null || paint == null) {
            throw new IllegalArgumentException("canvas, media, style and paint are required");
        }
        Paint.Style originalStyle = paint.getStyle();
        int originalColor = paint.getColor();
        float originalStrokeWidth = paint.getStrokeWidth();
        float savedTextSize = paint.getTextSize();
        Paint.Align originalAlign = paint.getTextAlign();
        RectF bounds = BOUNDS.get();
        float left=widget.x, top=widget.y, right=widget.x+widget.width, bottom=widget.y+widget.height;
        paint.setStyle(Paint.Style.FILL);
        if ((style.backgroundColor >>> 24) != 0) {
            paint.setColor(style.backgroundColor);
            bounds.set(left,top,right,bottom);
            canvas.drawRoundRect(bounds,style.cornerRadius,style.cornerRadius,paint);
        }
        float contentX=left+style.padding;
        float centerY=top+widget.height*.5f;
        String indicator="playing".equals(widget.state)?"Ⅱ":"paused".equals(widget.state)?"▶":"unknown".equals(widget.state)?"—":"STALE";
        float indicatorSize=Math.max(12,Math.min(22,widget.height*.22f));
        paint.setTextSize(indicatorSize);
        float badgeWidth=paint.measureText(indicator);
        float minCenter=left+style.padding+badgeWidth*.5f;
        float maxCenter=right-style.padding-badgeWidth*.5f;
        float badgeCenterX=maxCenter >= minCenter ? Math.max(minCenter, Math.min(maxCenter, right-style.padding-indicatorSize)) : (left+right)*.5f;
        float badgeLeft=badgeCenterX-badgeWidth*.5f;
        float maxTextWidth=(style.showBadge ? badgeLeft-style.padding*.5f : right-style.padding)-contentX;
        if(maxTextWidth>1f){
            paint.setTextAlign(Paint.Align.LEFT);
            float titleSize=Math.max(12,Math.min(24,widget.height*.24f));
            paint.setTextSize(titleSize);
            float titleWidth=paint.measureText(widget.title);
            if(titleWidth>maxTextWidth) paint.setTextSize(titleSize*maxTextWidth/titleWidth);
            paint.setColor(style.textColor);
            canvas.drawText(widget.title,contentX,centerY,paint);
            float artistSize=Math.max(9,Math.min(16,widget.height*.15f));
            paint.setTextSize(artistSize);
            float artistWidth=paint.measureText(widget.artist);
            if(artistWidth>maxTextWidth) paint.setTextSize(artistSize*maxTextWidth/artistWidth);
            paint.setColor(style.mutedColor);
            canvas.drawText(widget.artist,contentX,centerY+artistSize*1.2f,paint);
        }
        if (style.showBadge) {
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(indicatorSize);
        paint.setColor("stale".equals(widget.state) ? style.staleOverlayColor : style.textColor);
        canvas.drawText(indicator,badgeCenterX,centerY,paint);
        }
        paint.setColor(originalColor);
        paint.setStrokeWidth(originalStrokeWidth);
        paint.setTextSize(savedTextSize);
        paint.setStyle(originalStyle != null ? originalStyle : Paint.Style.FILL);
        if (originalAlign != null) paint.setTextAlign(originalAlign);
    }
    /** Draw one app-resolved line using the legacy footer or marquee overflow behavior. */
    public static void drawLine(Canvas canvas, Paint paint, String value, float x, float y,
                                float width, float height, float baseline, float size, float gapSize,
                                int color, Typeface typeface, boolean marquee, long nowMs, long phaseMs) {
        int oldColor=paint.getColor();
        float oldSize=paint.getTextSize();
        Paint.Align oldAlign=paint.getTextAlign();
        Paint.Style oldStyle=paint.getStyle();
        Typeface oldTypeface=paint.getTypeface();
        try {
            paint.setColor(color); paint.setTextSize(size); paint.setTypeface(typeface);
            paint.setTextAlign(Paint.Align.LEFT); paint.setStyle(Paint.Style.FILL);
            if (!marquee) {
                if (paint.measureText(value)>width) {
                    if (paint.measureText("…")>width) value="";
                    else {
                        int end=value.length();
                        while(end>0 && paint.measureText(value.substring(0,end)+"…")>width) end--;
                        if(end>0 && Character.isHighSurrogate(value.charAt(end-1))) end--;
                        value=value.substring(0,end)+"…";
                    }
                }
                canvas.drawText(value,x,baseline,paint);
                return;
            }
            Paint.FontMetrics metrics=paint.getFontMetrics();
            float textWidth=paint.measureText(value), textY=y+height*.5f-(metrics.ascent+metrics.descent)/2;
            if(textWidth<=width){canvas.drawText(value,x,textY,paint);return;}
            float gap=Math.max(gapSize*1.5f,24f),travel=textWidth-width+gap;
            long pause=900,moveMs=(long)(travel/36f*1000f),period=pause+moveMs+pause;
            long elapsed=(nowMs+phaseMs)%Math.max(1,period);
            float offset=elapsed<pause?0:elapsed<pause+moveMs?-travel*(elapsed-pause)/(float)moveMs:-travel;
            int save=canvas.save();
            try {
                canvas.clipRect(x,y,x+width,y+height);
                canvas.drawText(value,x+offset,textY,paint);
                if(offset<0)canvas.drawText(value,x+offset+textWidth+gap,textY,paint);
            } finally { canvas.restoreToCount(save); }
        } finally {
            paint.setTypeface(oldTypeface); paint.setTextAlign(oldAlign); paint.setStyle(oldStyle);
            paint.setTextSize(oldSize); paint.setColor(oldColor);
        }
    }

}
