package com.veloster.dashboard.engine.canvas.plugins;


import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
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
            if(style.smooth){drawSmooth(canvas,graph,style,paint,minX,maxX);return;}
            boolean[] connected = new boolean[count];
            for(int i=1;i<count;i++){
                if(!joined(graph,i))continue;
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
    private static boolean joined(GraphWidget graph,int i){
        return graph.isValid(i-1)&&graph.isValid(i)&&!graph.breaksBefore(i)
                &&!(graph.hasTimestampGapPolicy()&&graph.xAt(i)-graph.xAt(i-1)>2000);
    }
    private Path path;
    private Paint pen;
    private void drawSmooth(Canvas canvas,GraphWidget graph,GraphStyle style,Paint paint,float minX,float maxX){
        if(path==null){path=new Path();pen=new Paint(1);pen.setStrokeCap(Paint.Cap.ROUND);pen.setStrokeJoin(Paint.Join.ROUND);}
        int count=graph.sampleCount();
        float kx=graph.width/(maxX-minX),ky=graph.height/(style.maxY-style.minY),base=graph.y+graph.height,right=graph.x+graph.width;
        for(int pass=style.areaColor==0?1:0;pass<2;pass++){
            path.reset();
            for(int i=0;i<count;){
                if(!graph.isValid(i)){i++;continue;}
                int a=i++;while(i<count&&joined(graph,i))i++;
                int b=i-1;
                float ax=graph.x+(graph.xAt(a)-minX)*kx,bx=graph.x+(graph.xAt(b)-minX)*kx;
                path.moveTo(ax,smoothY(graph,style,a,base,ky));
                // A single point still shows as a dot.
                if(a==b){bx=ax+.1f;path.lineTo(bx,smoothY(graph,style,a,base,ky));}
                for(int k=a;k<b;k++){
                    int before=Math.max(a,k-1),after=Math.min(b,k+2);
                    float y0=smoothY(graph,style,k,base,ky),y3=smoothY(graph,style,k+1,base,ky),low=Math.min(y0,y3),high=Math.max(y0,y3);
                    float y1=Math.max(low,Math.min(high,y0+(y3-smoothY(graph,style,before,base,ky))/6));
                    float y2=Math.max(low,Math.min(high,y3-(smoothY(graph,style,after,base,ky)-y0)/6));
                    float x0=graph.xAt(k),x3=graph.xAt(k+1);
                    path.cubicTo(graph.x+(x0+(x3-graph.xAt(before))/6-minX)*kx,y1,graph.x+(x3-(graph.xAt(after)-x0)/6-minX)*kx,y2,graph.x+(x3-minX)*kx,y3);
                }
                if(pass==0){
                    float r=Math.min(style.areaRadius,graph.height),rr=Math.max(0,r-(right-bx)),lr=Math.max(0,r-(ax-graph.x));
                    path.lineTo(bx,base-rr);if(rr>0)path.cubicTo(bx,base-rr*.45f,bx-rr*.55f,base,bx-rr,base);
                    path.lineTo(ax+lr,base);if(lr>0)path.cubicTo(ax+lr*.45f,base,ax,base-lr*.45f,ax,base-lr);
                    path.close();
                }
            }
            if(pass==0){paint.setStyle(Paint.Style.FILL);paint.setColor(style.areaColor);canvas.drawPath(path,paint);}
            else{pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(style.strokeWidth);pen.setColor(style.lineColor);canvas.drawPath(path,pen);}
        }
    }
    private float smoothY(GraphWidget graph,GraphStyle style,int i,float base,float scale){
        return base-(clamp(graph.yAt(i),style.minY,style.maxY)-style.minY)*scale;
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
