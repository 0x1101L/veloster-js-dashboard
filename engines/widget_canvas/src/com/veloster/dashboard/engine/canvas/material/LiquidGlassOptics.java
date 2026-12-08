package com.veloster.dashboard.engine.canvas.material;
import android.graphics.Path;
import android.graphics.RectF;

/** Small API 17 compatible optical and continuous-corner helpers. */
public final class LiquidGlassOptics {
    private LiquidGlassOptics() {}
    public static void buildSquirclePath(Path p,RectF r,float radius) {
        p.reset(); float v=Math.max(0,Math.min(radius,Math.min(r.right-r.left,r.bottom-r.top)*.5f));
        if(v<=0) { p.addRect(r.left,r.top,r.right,r.bottom,Path.Direction.CW); return; }
        float a=.159103585f*v,k=.5624f*v,l=r.left,t=r.top,rr=r.right,b=r.bottom;
        p.moveTo(l+v,t); p.lineTo(rr-v,t);
        p.cubicTo(rr-k,t,rr-2*a,t,rr-a,t+a);
        p.cubicTo(rr,t+2*a,rr,t+k,rr,t+v);
        p.lineTo(rr,b-v);
        p.cubicTo(rr,b-k,rr,b-2*a,rr-a,b-a);
        p.cubicTo(rr-2*a,b,rr-k,b,rr-v,b);
        p.lineTo(l+v,b);
        p.cubicTo(l+k,b,l+2*a,b,l+a,b-a);
        p.cubicTo(l,b-2*a,l,b-k,l,b-v);
        p.lineTo(l,t+v);
        p.cubicTo(l,t+k,l,t+2*a,l+a,t+a);
        p.cubicTo(l+2*a,t,l+k,t,l+v,t);
        p.close();
    }
    public static float concentricRadius(float outerRadius,float inset,float width,float height) {
        return Math.max(0f,Math.min(outerRadius-inset,Math.min(width,height)*.5f));
    }
    private static int clamp(int n) { return Math.max(0,Math.min(255,n)); }
    public static int boostVibrancy(int c,float boost) {
        int r=(c>>>16)&255,g=(c>>>8)&255,b=c&255; float lum=(299*r+587*g+114*b)/1000f;
        return (c&0xff000000)|(clamp(Math.round(lum+(r-lum)*boost))<<16)|(clamp(Math.round(lum+(g-lum)*boost))<<8)|clamp(Math.round(lum+(b-lum)*boost));
    }
    public static int averageLuminance(int[] pixels) {
        if(pixels==null||pixels.length==0)return 0; long sum=0;
        for(int c:pixels)sum+=(299*((c>>>16)&255)+587*((c>>>8)&255)+114*(c&255))/1000;
        return (int)(sum/pixels.length);
    }
    public static int scaleAlpha(int c,float scale) { return (clamp(Math.round((c>>>24)*scale))<<24)|(c&0xffffff); }
}
