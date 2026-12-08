package com.veloster.dashboard.engine.canvas.plugins;


import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import com.veloster.dashboard.engine.canvas.style.GraphStyle;
import com.veloster.dashboard.engine.canvas.widget.GraphWidget;
import com.veloster.dashboard.engine.canvas.style.ControlStyle;
import com.veloster.dashboard.engine.canvas.widget.ControlWidget;
import com.veloster.dashboard.engine.canvas.renderer.ControlWidgetRenderer;
import com.veloster.dashboard.engine.canvas.style.ShiftIndicatorStyle;
import com.veloster.dashboard.engine.canvas.widget.ShiftIndicatorWidget;


/** Semantic time-series graph renderer. Invalid samples split rather than bridge paths. */
public final class GraphWidgetPlugin implements WidgetPlugin {
    private final RectF bounds = new RectF(0,0,0,0);
    public String getId() { return "graph"; }
    public void drawBox(Canvas c, com.veloster.dashboard.engine.canvas.widget.BoxWidget w, com.veloster.dashboard.engine.canvas.style.WidgetStyle s, Paint p) { throw unsupported("boxes"); }
    public void drawText(Canvas c, com.veloster.dashboard.engine.canvas.widget.TextWidget w, com.veloster.dashboard.engine.canvas.style.WidgetStyle s, Paint p) { throw unsupported("text"); }
    public void drawGauge(Canvas c, com.veloster.dashboard.engine.canvas.widget.GaugeWidget w, com.veloster.dashboard.engine.canvas.style.GaugeStyle s, Paint p) { throw unsupported("gauges"); }
    public void drawImage(Canvas c, com.veloster.dashboard.engine.canvas.widget.ImageWidget w, com.veloster.dashboard.engine.canvas.style.ImageStyle s, Paint p) { throw unsupported("images"); }
    public void drawControl(Canvas c, ControlWidget w, ControlStyle s, Paint p) { throw unsupported("controls"); }
    public void drawMedia(Canvas c, com.veloster.dashboard.engine.canvas.widget.MediaWidget w,
                          com.veloster.dashboard.engine.canvas.style.MediaStyle s, Paint p) { throw unsupported("media"); }
    public void drawShiftIndicator(Canvas c, ShiftIndicatorWidget w, ShiftIndicatorStyle s, Paint p) { throw unsupported("shift indicators"); }

    public void drawGraph(Canvas canvas, GraphWidget graph, GraphStyle style, Paint paint) {
        if(canvas==null||graph==null||style==null||paint==null) throw new IllegalArgumentException("canvas, graph, style and paint are required");
        Paint.Style originalStyle = paint.getStyle();
        int originalColor = paint.getColor();
        float originalStrokeWidth = paint.getStrokeWidth();
        float savedTextSize = paint.getTextSize();
        try {
        paint.setStyle(Paint.Style.FILL); paint.setColor(style.backgroundColor);
        bounds.set(graph.x,graph.y,graph.x+graph.width,graph.y+graph.height);
        canvas.drawRoundRect(bounds,0,0,paint);
        paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(1); paint.setColor(style.gridColor);
        for(int row=1;row<4;row++){float y=graph.y+graph.height*row/4f;canvas.drawLine(graph.x,y,graph.x+graph.width,y,paint);}
        if(style.zeroLineColor != 0 && style.minY < 0 && style.maxY > 0) {
            paint.setColor(style.zeroLineColor);
            float zeroY=graph.y+graph.height*style.maxY/(style.maxY-style.minY);
            canvas.drawLine(graph.x,zeroY,graph.x+graph.width,zeroY,paint);
        }
        int count=graph.sampleCount(); if(count==0)return;
        float minX=Float.POSITIVE_INFINITY,maxX=Float.NEGATIVE_INFINITY;
        if(graph.hasTimestampGapPolicy()&&graph.timestampWindowDuration()>0){minX=0;maxX=graph.timestampWindowDuration();}
        else {
            for(int i=0;i<count;i++){float x=graph.xAt(i);if(!Float.isNaN(x)&&!Float.isInfinite(x)){if(x<minX)minX=x;if(x>maxX)maxX=x;}}
            if(!(minX<=maxX))return;
        }
        if(!(maxX>minX)){ minX-=0.5f; maxX+=0.5f; }
        paint.setStrokeWidth(style.strokeWidth);paint.setColor(style.lineColor);
        float range=style.maxY-style.minY;
        int save=canvas.save();
        try {
            canvas.clipRect(graph.x,graph.y,graph.x+graph.width,graph.y+graph.height);
            boolean[] connected = new boolean[count];
            for(int i=1;i<count;i++){
                if(!graph.isValid(i-1)||!graph.isValid(i))continue;
                if(graph.breaksBefore(i))continue;
                if(graph.hasTimestampGapPolicy()&&graph.xAt(i)-graph.xAt(i-1)>2000)continue;
                float x1=graph.x+(graph.xAt(i-1)-minX)/(maxX-minX)*graph.width;
                float x2=graph.x+(graph.xAt(i)-minX)/(maxX-minX)*graph.width;
                float value1=clamp(graph.yAt(i-1),style.minY,style.maxY);
                float value2=clamp(graph.yAt(i),style.minY,style.maxY);
                float y1=graph.y+graph.height-(value1-style.minY)/range*graph.height;
                float y2=graph.y+graph.height-(value2-style.minY)/range*graph.height;
                drawClippedLine(canvas, x1, y1, x2, y2, graph, paint);
                if (Math.max(x1,x2)>=graph.x && Math.min(x1,x2)<=graph.x+graph.width) { connected[i-1]=true; connected[i]=true; }
            }
            paint.setStyle(Paint.Style.FILL);
            for (int i=0;i<count;i++) {
                if (!graph.isValid(i) || connected[i] || graph.xAt(i)<minX || graph.xAt(i)>maxX) continue;
                float x=graph.x+(graph.xAt(i)-minX)/(maxX-minX)*graph.width;
                float y=graph.y+graph.height-(clamp(graph.yAt(i),style.minY,style.maxY)-style.minY)/range*graph.height;
                canvas.drawCircle(x,y,Math.max(1.5f,style.strokeWidth),paint);
            }
        } finally { canvas.restoreToCount(save); }
        } finally {
            paint.setColor(originalColor); paint.setStrokeWidth(originalStrokeWidth); paint.setTextSize(savedTextSize);
            if(originalStyle!=null) paint.setStyle(originalStyle);
        }
    }
    private void drawClippedLine(Canvas canvas, float x1, float y1, float x2, float y2,
                                 GraphWidget graph, Paint paint) {
        float left=0, right=1;
        float dx=x2-x1, dy=y2-y1;
        float p=-dx, q=x1-graph.x;
        if(p==0){if(q<0)return;}else{float ratio=q/p;if(p<0){if(ratio>right)return;if(ratio>left)left=ratio;}else{if(ratio<left)return;if(ratio<right)right=ratio;}}
        p=dx; q=graph.x+graph.width-x1;
        if(p==0){if(q<0)return;}else{float ratio=q/p;if(p<0){if(ratio>right)return;if(ratio>left)left=ratio;}else{if(ratio<left)return;if(ratio<right)right=ratio;}}
        p=-dy; q=y1-graph.y;
        if(p==0){if(q<0)return;}else{float ratio=q/p;if(p<0){if(ratio>right)return;if(ratio>left)left=ratio;}else{if(ratio<left)return;if(ratio<right)right=ratio;}}
        p=dy; q=graph.y+graph.height-y1;
        if(p==0){if(q<0)return;}else{float ratio=q/p;if(p<0){if(ratio>right)return;if(ratio>left)left=ratio;}else{if(ratio<left)return;if(ratio<right)right=ratio;}}
        canvas.drawLine(x1+left*dx,y1+left*dy,x1+right*dx,y1+right*dy,paint);
    }
    private float clamp(float value,float min,float max){return value<min?min:value>max?max:value;}
    private IllegalArgumentException unsupported(String role){return new IllegalArgumentException("graph plugin does not render "+role);}
}
