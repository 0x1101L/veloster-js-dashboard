package com.veloster.dashboard.engine.canvas.screen;
import com.veloster.dashboard.engine.canvas.core.WidgetFrame;
import com.veloster.dashboard.engine.canvas.core.WidgetRenderer;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import com.veloster.dashboard.engine.canvas.widget.BoxWidget;
import com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine;
import com.veloster.dashboard.engine.canvas.material.FlatMaterial;
import com.veloster.dashboard.engine.canvas.style.GaugeStyle;
import com.veloster.dashboard.engine.canvas.widget.GaugeWidget;
import com.veloster.dashboard.engine.canvas.style.ImageStyle;
import com.veloster.dashboard.engine.canvas.widget.ImageWidget;
import com.veloster.dashboard.engine.canvas.widget.TextWidget;
import com.veloster.dashboard.engine.canvas.material.WidgetMaterial;
import com.veloster.dashboard.engine.canvas.style.WidgetStyle;
import com.veloster.dashboard.engine.canvas.tree.WidgetNode;

/** App/Studio adapter from declarative screens and explicit telemetry frames to the new engine. */
public final class WidgetCanvasAdapter {
    private final CanvasWidgetEngine engine;
    public WidgetCanvasAdapter(WidgetMaterial material) { engine=new CanvasWidgetEngine(material); }
    public void draw(Canvas canvas, WidgetFrame frame, WidgetRenderer.Node screen, Paint paint) {
        draw(canvas, frame, screen, paint, null);
    }
    public void draw(Canvas canvas, WidgetFrame frame, WidgetRenderer.Node screen, Paint paint, Bitmap artwork) {
        if(canvas==null||frame==null||screen==null||paint==null)
            throw new IllegalArgumentException("canvas, frame, screen and paint are required");
        engine.drawTree(canvas,convert(screen,frame,artwork),paint);
    }
    public void drawGauge(Canvas canvas, GaugeWidget gauge, GaugeStyle style, Paint paint) {
        if(canvas==null||gauge==null||style==null||paint==null)
            throw new IllegalArgumentException("canvas, gauge, style and paint are required");
        engine.drawGauge(canvas,gauge,style,paint);
    }
    private WidgetNode convert(WidgetRenderer.Node n,WidgetFrame f,Bitmap artwork) {
        float x=n.x*f.width,y=n.y*f.height,w=n.width*f.width,h=n.height*f.height;
        WidgetNode[] children;
        String role=n.type;
        int fill=n.color,textColor=n.color;
        if("rpm".equals(role)) {
            boolean fresh=f.isRpmFresh(2000);
            String status=fresh?"normal":("missing".equals(f.rpmStatus)?"missing":"stale");
            return WidgetNode.gauge(new GaugeWidget(x,y,w,h,f.rpm,0,9000,"RPM",status),
                    GaugeStyle.dashboard());
        } else if("gauge".equals(role)||"box".equals(role)) {
            role="box"; int offset=n.text==null?0:1;
            children=new WidgetNode[n.children.length+offset];
            if(offset==1) children[0]=text(x+8,y+Math.max(14,h*.30f),
                    Math.max(10,Math.min(15,h*.18f)),n.text,n.color==0?0xffa9b5c4:n.color);
            for(int i=0;i<n.children.length;i++) children[i+offset]=convert(n.children[i],f,artwork);
        } else if("image".equals(role)) {
            if(artwork!=null && n.asset!=null && w>0 && h>0) {
                return WidgetNode.image(new ImageWidget(artwork,x,y,w,h,"normal"),
                        ImageStyle.of(0xff141923,0x80202630,6f,ImageStyle.Fit.COVER));
            }
            role="box"; children=n.asset==null?new WidgetNode[0]:new WidgetNode[]{
                    text(x+4,y+h-4,Math.max(1,Math.min(h*.22f,16)),"ART",n.color)};
        } else {
            children=new WidgetNode[n.children.length];
            for(int i=0;i<children.length;i++) children[i]=convert(n.children[i],f,artwork);
        }
        WidgetStyle style=WidgetStyle.of(fill,0,textColor,6,0);
        if("text".equals(role)) return WidgetNode.of(role,
                new TextWidget(x,y+h,role,n.text==null?"":n.text,Math.max(1,h)),style);
        if("container".equals(role)) role="box";
        if(!"box".equals(role)) throw new IllegalArgumentException("unsupported screen role: "+role);
        return WidgetNode.of(role,new BoxWidget(x,y,w,h),style,children);
    }
    private WidgetNode text(float x,float baseline,float size,String value,int color) {
        return WidgetNode.of("text",new TextWidget(x,baseline,"text",value,size),
                WidgetStyle.of(0,0,color,0,0));
    }
    public static WidgetCanvasAdapter createDefault() { return new WidgetCanvasAdapter(new FlatMaterial()); }
}
