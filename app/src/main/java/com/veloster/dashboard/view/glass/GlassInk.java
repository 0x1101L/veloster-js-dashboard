package com.veloster.dashboard.view.glass;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import com.veloster.dashboard.engine.canvas.renderer.MediaWidgetRenderer;
import com.veloster.dashboard.theme.ThemeResources;

/** Drawing helpers of the Glass Dock screens. Every colour passes through {@link #alpha}, so a page can fade without a layer. */
final class GlassInk {
    static final int LEFT=0,CENTER=1,RIGHT=2;
    static final int MEDIUM=500,SEMIBOLD=600,BOLD=700;
    static final int AMBER=0xff9f0a,BLUE=0x40a9ff,GREEN=0x30d158,RED=0xff453a,WHITE=0xffffff;

    /** Colours of the dark and the light design. */
    static final class Tone {
        final boolean dark;
        final int ink,sub,card,hero,well;
        final float cardAlpha,heroAlpha,edge,dockAlpha,wellAlpha,pillAlpha;
        Tone(boolean dark,int ink,int sub,int card,float cardAlpha,int hero,float heroAlpha,float edge,float dockAlpha,int well,float wellAlpha,float pillAlpha){
            this.dark=dark;this.ink=ink;this.sub=sub;this.card=card;this.cardAlpha=cardAlpha;this.hero=hero;this.heroAlpha=heroAlpha;
            this.edge=edge;this.dockAlpha=dockAlpha;this.well=well;this.wellAlpha=wellAlpha;this.pillAlpha=pillAlpha;
        }
    }
    static final Tone DARK=new Tone(true,0xffffff,0xb9c6e2,0x0a1430,.50f,0x070b16,.72f,.32f,.12f,0xffffff,.10f,.10f);
    static final Tone LIGHT=new Tone(false,0x0b0d12,0x46526a,0xffffff,.58f,0xf4f8ff,.66f,1f,.30f,0x0b1a3a,.08f,.72f);

    final Paint p=new Paint(7);
    final RectF r=new RectF(0,0,0,0);
    private final Path path=new Path();
    private final Typeface[] faces=new Typeface[3];
    private final Edge[] edges=new Edge[24];
    private int edgeCount;
    Canvas c;
    Tone t=DARK;
    float alpha=1;
    /** Added to the opacity of cards for the user's transparency choice; 1 removes the glass. */
    float solid;

    void fonts(ThemeResources resources){
        faces[0]=resources==null?Typeface.DEFAULT:resources.face("pretendard",500);
        faces[1]=resources==null?Typeface.DEFAULT_BOLD:resources.face("pretendard",600);
        faces[2]=resources==null?Typeface.DEFAULT_BOLD:resources.face("pretendard",700);
    }
    private Typeface face(int weight){return faces[weight>=BOLD?2:weight>=SEMIBOLD?1:0];}

    int color(int rgb,float opacity){
        int a=Math.round(255*Math.max(0,Math.min(1,opacity*alpha)));
        return a<<24|(rgb&0xffffff);
    }
    Paint fill(int rgb,float opacity){p.setShader(null);p.setStyle(Paint.Style.FILL);p.setColor(color(rgb,opacity));return p;}
    Paint stroke(int rgb,float opacity,float width){
        p.setShader(null);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(width);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(color(rgb,opacity));return p;
    }
    Paint shade(Shader shader,float opacity){
        p.setStyle(Paint.Style.FILL);p.setColor(0xff000000);p.setAlpha(Math.round(255*Math.max(0,Math.min(1,opacity*alpha))));p.setShader(shader);return p;
    }
    Paint shadeStroke(Shader shader,float opacity,float width){
        shade(shader,opacity);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(width);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);return p;
    }
    static Shader vertical(float top,float bottom,int from,int to){
        return new LinearGradient(0,top,0,bottom,new int[]{from,to},null,Shader.TileMode.CLAMP);
    }

    void round(float x,float y,float w,float h,float radius,Paint paint){r.set(x,y,x+w,y+h);c.drawRoundRect(r,radius,radius,paint);}
    void line(float x,float y,float w){c.drawRect(x,y-.5f,x+w,y+.5f,fill(t.ink,.13f));}
    void arc(float cx,float cy,float radius,float start,float sweep,Paint paint){r.set(cx-radius,cy-radius,cx+radius,cy+radius);c.drawArc(r,start,sweep,false,paint);}

    /** A glass pane: flat tint and one light edge that runs along the diagonal. */
    void pane(float x,float y,float w,float h,float radius,int rgb,float opacity,float edge){
        round(x,y,w,h,radius,fill(rgb,solid>=1?Math.max(opacity,.95f):Math.max(.06f,opacity+solid)));
        round(x+.5f,y+.5f,w-1,h-1,radius-.5f,shadeStroke(edge(x,y,w,h),edge,1));
    }
    void card(float x,float y,float w,float h){pane(x,y,w,h,27,t.card,t.cardAlpha,t.edge);}
    void hero(float x,float y,float w,float h){pane(x,y,w,h,27,t.hero,t.heroAlpha,t.edge);}

    private static final class Edge{float x,y,w,h;Shader shader;}
    private Shader edge(float x,float y,float w,float h){
        for(int i=0;i<edgeCount;i++){Edge e=edges[i];if(e.x==x&&e.y==y&&e.w==w&&e.h==h)return e.shader;}
        Edge e=new Edge();e.x=x;e.y=y;e.w=w;e.h=h;
        e.shader=new LinearGradient(x,y,x+w*.7f,y+h,new int[]{0xffffffff,0x40ffffff,0x99ffffff},new float[]{0,.45f,1},Shader.TileMode.CLAMP);
        if(edgeCount==edges.length)edgeCount=0;
        edges[edgeCount++]=e;
        return e.shader;
    }

    float width(String s,float size,int weight){p.setTypeface(face(weight));p.setTextSize(size);return p.measureText(s);}
    void text(String s,float x,float y,float size,int rgb,int weight,int align){text(s,x,y,size,rgb,1,weight,align);}
    void text(String s,float x,float y,float size,int rgb,float opacity,int weight,int align){
        fill(rgb,opacity);p.setTypeface(face(weight));p.setTextSize(size);
        p.setTextAlign(align==CENTER?Paint.Align.CENTER:align==RIGHT?Paint.Align.RIGHT:Paint.Align.LEFT);
        c.drawText(s,x,y,p);
    }
    /** Shrinks the text rather than letting a translation run out of its place. */
    void fit(String s,float x,float y,float size,int rgb,int weight,int align,float room){
        float w=width(s,size,weight);text(s,x,y,w>room?size*room/w:size,rgb,weight,align);
    }
    /** A number followed by its smaller unit, placed as one piece. */
    void unit(String value,String unit,float x,float y,float size,float unitSize,float gap,int align){unit(value,unit,x,y,size,unitSize,gap,align,t.ink,t.sub);}
    void unit(String value,String unit,float x,float y,float size,float unitSize,float gap,int align,int ink,int sub){
        float a=width(value,size,SEMIBOLD),b=unit.length()==0?0:gap+width(unit,unitSize,MEDIUM);
        float left=align==LEFT?x:align==RIGHT?x-a-b:x-(a+b)/2;
        text(value,left,y,size,ink,SEMIBOLD,LEFT);
        if(b>0)text(unit,left+a+gap,y,unitSize,sub,MEDIUM,LEFT);
    }
    /** A small label followed by its value. */
    void pair(String label,String value,float x,float y,int align){
        float a=width(label,15,MEDIUM),b=width(value,19,SEMIBOLD),room=112,k=Math.min(1,(room-7-b)/Math.max(1,a));
        a*=k;
        float left=align==RIGHT?x-a-7-b:x;
        text(label,left,y,15*k,t.sub,MEDIUM,LEFT);text(value,left+a+7,y,19,t.ink,SEMIBOLD,LEFT);
    }
    /** Media titles keep the scrolling line of the other themes. */
    void marquee(String s,float x,float baseline,float width,float size,int rgb,float opacity,int weight,long now,long phase,boolean center){
        float w=width(s,size,weight);
        if(w<=width){text(s,center?x+width/2:x,baseline,size,rgb,opacity,weight,center?CENTER:LEFT);return;}
        Paint.FontMetrics m=p.getFontMetrics();float h=size*1.5f,y=baseline-h/2+(m.ascent+m.descent)/2;
        p.setShader(null);
        MediaWidgetRenderer.drawLine(c,p,s,x,y,width,h,baseline,size,size,color(rgb,opacity),face(weight),true,now,phase);
    }

    void bitmap(Bitmap image,float x,float y,float opacity){
        if(image==null)return;
        c.drawBitmap(image,x,y,shade(null,opacity));
    }
    private Bitmap artImage;private BitmapShader artShader;private float artX,artY,artSize;
    /** The full cover inside a square, as the other media views show it. */
    void cover(Bitmap image,float x,float y,float size,float radius){
        float k=size/Math.max(image.getWidth(),image.getHeight()),w=image.getWidth()*k,h=image.getHeight()*k,left=x+(size-w)/2,top=y+(size-h)/2;
        if(image!=artImage||artX!=x||artY!=y||artSize!=size){
            artShader=new BitmapShader(image,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);
            Matrix m=new Matrix();m.setScale(k,k);m.postTranslate(left,top);artShader.setLocalMatrix(m);
            artImage=image;artX=x;artY=y;artSize=size;
        }
        boolean square=Math.abs(w-h)<1;
        if(!square)round(x,y,size,size,radius,fill(0,.35f));
        round(left,top,w,h,square?radius:0,shade(artShader,1));
    }

    /** Smooth line through points; NaN leaves a gap. The area variant closes each run at the base line. */
    void curve(float[] x,float[] y,int count,float base,Paint paint){
        path.reset();
        int i=0;
        while(i<count){
            while(i<count&&Float.isNaN(y[i]))i++;
            int a=i;while(i<count&&!Float.isNaN(y[i]))i++;
            int b=i-1;if(b<a)break;
            path.moveTo(x[a],y[a]);
            if(a==b)path.lineTo(x[a]+.1f,y[a]);
            for(int k=a;k<b;k++){
                int q=Math.max(a,k-1),s=Math.min(b,k+2);
                float low=Math.min(y[k],y[k+1]),high=Math.max(y[k],y[k+1]);
                float y1=Math.max(low,Math.min(high,y[k]+(y[k+1]-y[q])/6)),y2=Math.max(low,Math.min(high,y[k+1]-(y[s]-y[k])/6));
                path.cubicTo(x[k]+(x[k+1]-x[q])/6,y1,x[k+1]-(x[s]-x[k])/6,y2,x[k+1],y[k+1]);
            }
            if(!Float.isNaN(base)){path.lineTo(x[b],base);path.lineTo(x[a],base);path.close();}
        }
        c.drawPath(path,paint);
    }
    /** Closed or open polygon from x,y pairs. */
    void poly(boolean closed,Paint paint,float... points){
        path.reset();path.moveTo(points[0],points[1]);
        for(int i=2;i<points.length;i+=2)path.lineTo(points[i],points[i+1]);
        if(closed)path.close();
        c.drawPath(path,paint);
    }
    /** A bar that fills from the bottom inside a rounded well, without a clip path. */
    void bar(float x,float y,float w,float h,float radius,float fraction,int top,int bottom){
        float f=Math.max(0,Math.min(1,fraction));
        int well=(Math.round(255*(t.wellAlpha+.03f))<<24)|t.well;
        if(f<=0){round(x,y,w,h,radius,fill(t.well,t.wellAlpha+.03f));return;}
        float at=1-f;
        Shader shader=new LinearGradient(0,y,0,y+h,new int[]{well,well,0xff000000|top,0xff000000|bottom},new float[]{0,at,at,1},Shader.TileMode.CLAMP);
        round(x,y,w,h,radius,shade(shader,1));
    }
}
