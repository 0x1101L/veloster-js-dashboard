package com.veloster.dashboard.engine.canvas.screen;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.Typeface;
import com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine;
import com.veloster.dashboard.engine.canvas.renderer.MediaWidgetRenderer;
import com.veloster.dashboard.engine.canvas.style.GraphStyle;
import com.veloster.dashboard.engine.canvas.style.ImageStyle;
import com.veloster.dashboard.engine.canvas.style.WidgetStyle;
import com.veloster.dashboard.engine.canvas.widget.BoxWidget;
import com.veloster.dashboard.engine.canvas.widget.GraphWidget;
import com.veloster.dashboard.engine.canvas.widget.ImageWidget;
import com.veloster.dashboard.engine.canvas.widget.TextWidget;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The pages of one screen whose parts, places, sizes and colours all come from a theme file. The file is read once; drawing only
 * replaces a widget when the value it shows has changed. The format is described in docs/theme_engine_v3.md.
 */
public final class ScreenLayout {
    public static final String MISSING="--";
    public final int width,height;
    private final int background;
    private final Map<String,Part[]> pages=new HashMap<String,Part[]>();
    private final Map<String,Object> colors,templates;
    /** Choices made on the screen itself, such as the selected line of a list: name to value. */
    private final Map<String,String> state=new HashMap<String,String>();
    private final Map<String,Icon> icons=new HashMap<String,Icon>();
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|2),pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    private Part[] parts=new Part[0];
    private Part pressed;
    private long frame,movingUntil;
    private boolean motion=true;
    /** How long a box with "enter" takes to reach its place. */
    static final int ENTER_MS=220;

    /** Reads a parsed JSON object. Unknown names, wrong types and values out of range are rejected. */
    public static ScreenLayout parse(Map<String,Object> json){return new ScreenLayout(json);}

    private ScreenLayout(Map<String,Object> json){
        keys(json,"screen","size","background","colors","images","icons","templates","state","pages");
        List<Object> size=list(json.get("size"),"size",2);
        width=(int)number(size.get(0),"width",1,4096);height=(int)number(size.get(1),"height",1,4096);
        colors=map(json.get("colors"),"colors");templates=json.containsKey("templates")?map(json.get("templates"),"templates"):new HashMap<String,Object>();
        background=color(json,"background",0);
        if(json.containsKey("icons"))for(Map.Entry<String,Object> e:map(json.get("icons"),"icons").entrySet())icons.put(e.getKey(),new Icon(list(e.getValue(),e.getKey(),0)));
        pen.setStrokeCap(Paint.Cap.ROUND);pen.setStrokeJoin(Paint.Join.ROUND);
        if(json.containsKey("state"))for(String name:map(json.get("state"),"state").keySet())state.put(name,string(map(json.get("state"),"state"),name,null));
        for(Map.Entry<String,Object> e:map(json.get("pages"),"pages").entrySet())pages.put(e.getKey(),parts(e.getValue(),0,0,0));
    }

    // ---- drawing and touch
    public void draw(Canvas canvas,CanvasWidgetEngine engine,ScreenSource source,String page){
        Part[] next=pages.get(page);
        if(next==null)throw new IllegalArgumentException("unknown page: "+page);
        if(next!=parts){parts=next;pressed=null;}
        frame++;
        if(background!=0)canvas.drawColor(background);
        for(int i=0;i<parts.length;i++)parts[i].draw(canvas,engine,source);
    }
    /** The part under a point that has an action; the topmost visible one wins. */
    private Part find(Part[] all,float x,float y,ScreenSource source){
        for(int i=all.length-1;i>=0;i--){
            Part hit=all[i].visible(source)?find(all[i],x,y,source):null;
            if(hit!=null)return hit;
        }
        return null;
    }
    private Part find(Part p,float x,float y,ScreenSource source){
        Part inner=null;
        if(p.children!=null&&p.row<0)inner=find(p.children,x,y,source);
        else if(p.children!=null){
            float at=p.rowStart(source);
            for(int i=0;i<p.children.length;i++){
                Part child=p.children[i];
                if(!child.visible(source))continue;
                Part hit=find(child,x-at+child.x,y,source);
                if(hit!=null)inner=hit;
                at+=child.w+p.row;
            }
        }
        if(inner!=null)return inner;
        return p.action!=null&&x>=p.x-p.reach&&y>=p.y-p.reach&&x<p.x+p.w+p.reach&&y<p.y+p.h+p.reach?p:null;
    }
    public void setMotion(boolean value){motion=value;}
    /** True while something is on its way and frames should follow each other closely. */
    public boolean moving(long now){return motion&&now<movingUntil;}
    /** Follows one finger (0 down, 1 up, 2 move, 3 cancel) and returns the action of a completed tap, otherwise null.
        A choice ("name=value") is kept here and not returned. */
    public String touch(int action,float x,float y,ScreenSource source){
        Part over=action==3?null:find(parts,x,y,source);
        if(action==0){pressed=over;return null;}
        if(action==1&&pressed!=null&&pressed==over){
            pressed=null;movingUntil=source.now()+ENTER_MS;
            if(over.choice==null)return over.action;
            state.put(over.choice,over.action.substring(over.choice.length()+1));
            return null;
        }
        if(action!=2||over!=pressed)pressed=null;
        return null;
    }

    // ---- parts
    private abstract class Part {
        final float x,y,w,h,reach;
        final String action,choice;
        private final String when,whenChoice;
        private final boolean unless;
        Part[] children;
        /** The gap between children that stand side by side, or -1 when each keeps its own place. */
        float row=-1;
        Part(Map<String,Object> json,float ox,float oy,int need){
            List<Object> at=list(json.get("at"),"at",need);
            x=ox+number(at.get(0),"x",-4096,4096);y=oy+number(at.get(1),"y",-4096,4096);
            w=at.size()>2?number(at.get(2),"width",0,4096):0;h=at.size()>3?number(at.get(3),"height",0,4096):w;
            String condition=string(json,"when",null);
            unless=condition!=null&&condition.startsWith("!");if(unless)condition=condition.substring(1);
            whenChoice=choice(condition);when=whenChoice==null?condition:condition.substring(whenChoice.length()+1);
            action=string(json,"action",null);choice=choice(action);reach=number(json,"reach",0,0,64);
        }
        final boolean visible(ScreenSource s){return when==null||(whenChoice==null?s.flag(when):when.equals(state.get(whenChoice)))!=unless;}
        /** The name in "name=value", or null for anything else. */
        private String choice(String text){
            int at=text==null?-1:text.indexOf('=');
            if(at<0)return null;
            String name=text.substring(0,at);
            if(!state.containsKey(name))throw new IllegalArgumentException("unknown state: "+name);
            return name;
        }
        final void draw(Canvas c,CanvasWidgetEngine e,ScreenSource s){
            if(!visible(s))return;
            paint(c,e,s);
            if(children!=null)inside(c,e,s);
            if(pressed==this){if(veil==null){veilBox=new BoxWidget(x,y,w,h);veil=WidgetStyle.of(0x30808080,0,radius(),0);}e.drawBox(c,veilBox,veil,paint);}
        }
        void inside(Canvas c,CanvasWidgetEngine e,ScreenSource s){
            if(row<0){for(int i=0;i<children.length;i++)children[i].draw(c,e,s);return;}
            float at=rowStart(s);
            for(int i=0;i<children.length;i++){
                Part child=children[i];
                if(!child.visible(s))continue;
                c.save();c.translate(at-child.x,0);child.draw(c,e,s);c.restore();
                at+=child.w+row;
            }
        }
        /** Where the first visible child of a row starts, so that the visible ones are centred. */
        final float rowStart(ScreenSource s){
            float all=-row;
            for(int i=0;i<children.length;i++)if(children[i].visible(s))all+=children[i].w+row;
            return x+(w-all)/2;
        }
        private WidgetStyle veil;
        private BoxWidget veilBox;
        float radius(){return 8;}
        abstract void paint(Canvas c,CanvasWidgetEngine e,ScreenSource s);
    }

    private final class Box extends Part {
        private final BoxWidget widget;
        private final WidgetStyle style;
        private Shader shader;
        private final String tint,turnKey;
        private final float enter,turnScale,turnLimit;
        private int tinted;
        private long drawn=-1,since;
        Box(Map<String,Object> json,float ox,float oy,int depth){
            super(json,ox,oy,4);
            keys(json,"box","type","at","when","action","reach","color","to","edge","outline","outlineWidth","radius","tint","turn","enter","row","parts");
            int fill=color(json,"color",0),to=color(json,"to",0),line=color(json,"outline",0);
            style=WidgetStyle.of(fill,line,number(json,"radius",0,0,400),line==0?0:number(json,"outlineWidth",1,0,40));
            widget=new BoxWidget(x,y,w,h);
            // "to" fades down the box; with "edge" the colour changes at once, that far from the top.
            float edge=number(json,"edge",0,0,h);
            if(edge>0&&to==0)throw new IllegalArgumentException("edge needs a second colour");
            shader=to==0?null:edge==0?new LinearGradient(0,y,0,y+h,fill,to,Shader.TileMode.CLAMP)
                :new LinearGradient(0,y,0,y+h,new int[]{fill,fill,to,to},new float[]{0,edge/h,edge/h,1},Shader.TileMode.CLAMP);
            tint=string(json,"tint",null);enter=number(json,"enter",0,-400,400);
            if(tint!=null&&(shader!=null||fill==0))throw new IllegalArgumentException("tint replaces one plain colour");
            Map<String,Object> turn=json.containsKey("turn")?map(json.get("turn"),"turn"):null;
            if(turn!=null)keys(turn,"turn","key","scale","limit");
            turnKey=turn==null?null:string(turn,"key",null);turnScale=turn==null?0:number(turn,"scale",1,-10,10);turnLimit=turn==null?0:number(turn,"limit",360,0,360);
            if(json.containsKey("parts"))children=parts(json.get("parts"),x,y,depth+1);
            if(json.containsKey("row")){
                row=number(json,"row",0,0,400);
                if(children==null)throw new IllegalArgumentException("a row needs parts");
                for(Part child:children)if(child.w<=0)throw new IllegalArgumentException("parts in a row need a width");
            }
        }
        float radius(){return style.cornerRadius;}
        /** With "enter" the content comes in from that far to the side whenever the box appears. */
        void inside(Canvas c,CanvasWidgetEngine e,ScreenSource s){
            if(enter==0){super.inside(c,e,s);return;}
            long now=s.now();
            if(drawn!=frame-1)since=frame==1?now-ENTER_MS:now;
            drawn=frame;
            float left=1-(now-since)/(float)ENTER_MS;
            if(!motion||left<=0||left>1){super.inside(c,e,s);return;}
            movingUntil=Math.max(movingUntil,since+ENTER_MS);
            c.save();c.clipRect(x,y,x+w,y+h);c.translate(enter*left*left*left,0);
            super.inside(c,e,s);
            c.restore();
        }
        void paint(Canvas c,CanvasWidgetEngine e,ScreenSource s){
            if(style.fillColor==0&&style.outlineWidth==0)return;
            if(tint!=null){
                int next=s.tint(tint);
                // Dark enough for white text on any cover.
                if(next!=tinted){tinted=next;shader=next==0?null:new LinearGradient(0,y,0,y+h,shade(next,.5f),shade(next,.2f),Shader.TileMode.CLAMP);}
            }
            float angle=turnKey==null?0:s.number(turnKey)*turnScale;
            boolean turned=angle!=0&&!Float.isNaN(angle);
            if(turned){c.save();c.translate(x+w/2,y+h/2);c.rotate(Math.max(-turnLimit,Math.min(turnLimit,angle)));c.translate(-x-w/2,-y-h/2);}
            paint.setShader(shader);
            e.drawBox(c,widget,style,paint);
            paint.setShader(null);
            if(turned)c.restore();
        }
    }

    /** One line: a value or label, and optionally a smaller unit after it. */
    private final class Text extends Part {
        private final Template value;
        private final String unit;
        private final int weight,color,unitColor;
        private final float size,unitSize,gap,room;
        private final Paint.Align align;
        private final boolean scroll;
        private final WidgetStyle style,unitStyle;
        private String shown,shownUnit;
        private Typeface face;
        private TextWidget main,small;
        Text(Map<String,Object> json,float ox,float oy){
            super(json,ox,oy,2);
            keys(json,"text","type","at","when","action","reach","text","size","weight","color","align","maxWidth","overflow","unit");
            value=new Template(string(json,"text",null));
            size=number(json,"size",16,8,200);weight=weight(json,500);color=color(json,"color",0xffffffff);room=number(json,"maxWidth",0,0,4096);
            String side=string(json,"align","left"),overflow=string(json,"overflow","fit");
            align="left".equals(side)?Paint.Align.LEFT:"center".equals(side)?Paint.Align.CENTER:"right".equals(side)?Paint.Align.RIGHT:null;
            scroll="scroll".equals(overflow);
            if(align==null||!scroll&&!"fit".equals(overflow))throw new IllegalArgumentException("unknown text align or overflow");
            Map<String,Object> after=json.containsKey("unit")?map(json.get("unit"),"unit"):null;
            if(after!=null)keys(after,"unit","text","size","color","gap");
            if(scroll&&(room<=0||align!=Paint.Align.LEFT||after!=null))throw new IllegalArgumentException("scrolling text is left aligned, has maxWidth and no unit");
            unit=after==null?null:string(after,"text",null);
            unitSize=after==null?0:number(after,"size",size*.6f,8,200);gap=after==null?0:number(after,"gap",4,0,64);
            unitColor=after==null?0:color(after,"color",color);
            style=WidgetStyle.of(0,0,color,0,0);unitStyle=WidgetStyle.of(0,0,unitColor,0,0);
        }
        void paint(Canvas c,CanvasWidgetEngine e,ScreenSource s){
            String next=value.resolve(s),nextUnit=unit==null?null:s.label(unit);
            if(next!=shown||nextUnit!=shownUnit)place(next,nextUnit,s);
            if(scroll){
                MediaWidgetRenderer.drawLine(c,paint,shown,x,y-size*1.1f,room,size*1.5f,y,size,size,color,face,paint.measureText(shown)>room,s.now(),0);
                return;
            }
            e.drawText(c,main,style,paint);
            if(small!=null)e.drawText(c,small,unitStyle,paint);
        }
        private void place(String next,String nextUnit,ScreenSource s){
            shown=next;shownUnit=nextUnit;face=s.face(weight);small=null;
            if(unit==null){main=new TextWidget(x,y,"screen",next,size,align,false,room,face);return;}
            paint.setTypeface(face);paint.setTextSize(size);
            float first=paint.measureText(next);
            Typeface light=s.face(500);
            paint.setTypeface(light);paint.setTextSize(unitSize);
            float all=first+gap+paint.measureText(nextUnit),left=align==Paint.Align.LEFT?x:align==Paint.Align.RIGHT?x-all:x-all/2;
            main=new TextWidget(left,y,"screen",next,size,Paint.Align.LEFT,false,0,face);
            small=new TextWidget(left+first+gap,y,"screen",nextUnit,unitSize,Paint.Align.LEFT,false,0,light);
        }
    }

    private final class Picture extends Part {
        private final Template name;
        private final ImageStyle style;
        private Bitmap shown;
        private ImageWidget widget;
        Picture(Map<String,Object> json,float ox,float oy){
            super(json,ox,oy,4);
            keys(json,"image","type","at","when","action","reach","image","color","radius","fit");
            name=new Template(string(json,"image",null));
            String fit=string(json,"fit","contain");
            style=ImageStyle.of(color(json,"color",0),0,number(json,"radius",0,0,400),ImageStyle.Fit.valueOf(fit.toUpperCase(java.util.Locale.US)));
        }
        void paint(Canvas c,CanvasWidgetEngine e,ScreenSource s){
            Bitmap next=s.image(name.key==null?name.before:name.key);
            if(widget==null||next!=shown){shown=next;widget=new ImageWidget(next,x,y,w,h,next==null?"missing":"normal");}
            e.drawImage(c,widget,style,paint);
        }
    }

    /** Icons are drawn on a 24 by 24 grid and scaled to the size of the part. */
    private static final class Icon {
        final Path[] paths;
        final boolean[] fill;
        Icon(List<Object> layers){
            paths=new Path[layers.size()];fill=new boolean[paths.length];
            for(int i=0;i<paths.length;i++){
                Map<String,Object> layer=map(layers.get(i),"icon layer");
                keys(layer,"icon layer","line","fill");
                if(layer.size()!=1)throw new IllegalArgumentException("an icon layer is one line or one fill");
                fill[i]=layer.containsKey("fill");
                paths[i]=VectorPath.parse(string(layer,fill[i]?"fill":"line",null));
                if(fill[i])paths[i].setFillType(Path.FillType.EVEN_ODD);
            }
        }
    }
    private final class Symbol extends Part {
        private final Template name;
        private final int color;
        private final float line;
        Symbol(Map<String,Object> json,float ox,float oy){
            super(json,ox,oy,3);
            keys(json,"icon","type","at","when","action","reach","icon","color","line");
            name=new Template(string(json,"icon",null));color=color(json,"color",0xffffffff);line=number(json,"line",1.8f,.1f,8);
            if(name.key==null&&!icons.containsKey(name.before))throw new IllegalArgumentException("unknown icon: "+name.before);
        }
        void paint(Canvas c,CanvasWidgetEngine e,ScreenSource s){
            Icon icon=icons.get(name.key==null?name.before:s.text(name.key));
            if(icon==null)return;
            c.save();c.translate(x,y);c.scale(w/24f,w/24f);
            pen.setColor(color);pen.setStrokeWidth(line);
            for(int i=0;i<icon.paths.length;i++){pen.setStyle(icon.fill[i]?Paint.Style.FILL:Paint.Style.STROKE);c.drawPath(icon.paths[i],pen);}
            c.restore();
        }
    }

    /** A bar that grows from its zero point, to either side when the range has both; with "grow":"up" it stands. */
    private final class Bar extends Part {
        private final boolean up;
        private final String key;
        private final float low,high;
        private final WidgetStyle style;
        private BoxWidget widget;
        private int from=-1,to=-1;
        Bar(Map<String,Object> json,float ox,float oy){
            super(json,ox,oy,4);
            keys(json,"bar","type","at","when","action","reach","key","range","color","radius","grow");
            String grow=string(json,"grow","right");up="up".equals(grow);
            if(!up&&!"right".equals(grow))throw new IllegalArgumentException("unknown grow: "+grow);
            key=string(json,"key",null);
            List<Object> range=list(json.get("range"),"range",2);
            low=number(range.get(0),"range",-1e6f,1e6f);high=number(range.get(1),"range",-1e6f,1e6f);
            if(high<=low)throw new IllegalArgumentException("bar range must rise");
            style=WidgetStyle.of(color(json,"color",0xffffffff),0,number(json,"radius",0,0,400),0);
        }
        private int place(float value){return Math.round((up?h:w)*Math.max(0,Math.min(1,(value-low)/(high-low))));}
        void paint(Canvas c,CanvasWidgetEngine e,ScreenSource s){
            float value=s.number(key);
            if(Float.isNaN(value))return;
            int zero=place(0),end=place(value),a=Math.min(zero,end),b=Math.max(zero,end);
            if(a!=from||b!=to){from=a;to=b;widget=up?new BoxWidget(x,y+h-b,w,b-a):new BoxWidget(x+a,y,b-a,h);}
            e.drawBox(c,widget,style,paint);
        }
    }

    /** A point at two values: the first to the right, the second up. It stays inside a circle and may leave a trail. */
    private final class Dot extends Part {
        private final String across,along;
        private final float range,radius;
        private final int color,trail;
        Dot(Map<String,Object> json,float ox,float oy){
            super(json,ox,oy,4);
            keys(json,"dot","type","at","when","action","reach","across","along","range","size","color","trail");
            across=string(json,"across",null);along=string(json,"along",null);
            if(across==null||along==null)throw new IllegalArgumentException("a dot needs across and along");
            range=number(json,"range",1,1e-3f,1e6f);radius=number(json,"size",24,2,400)/2;color=color(json,"color",0xffffffff);trail=(int)number(json,"trail",0,0,60);
        }
        private float inside(float a,float b){float far=(float)Math.sqrt(a*a+b*b);return far>range?range/far:1;}
        void paint(Canvas c,CanvasWidgetEngine e,ScreenSource s){
            float a=s.number(across),b=s.number(along);
            if(Float.isNaN(a)||Float.isNaN(b))return;
            float cx=x+w/2,cy=y+h/2,kx=w/2/range,ky=h/2/range,near=inside(a,b),px=Float.NaN,py=0;
            float[] left=trail==0?null:s.recent(across),up=trail==0?null:s.recent(along);
            pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(radius*.4f);
            if(left!=null&&up!=null)for(int i=Math.max(0,left.length-trail),from=i;i<left.length;i++){
                boolean last=i==left.length-1;
                float va=last?a:left[i],vb=last?b:up[i];
                if(Float.isNaN(va)||Float.isNaN(vb)){px=Float.NaN;continue;}
                float k=inside(va,vb),qx=cx+va*k*kx,qy=cy-vb*k*ky;
                pen.setColor(color&0xffffff|(int)((color>>>24)*.6f*(i-from+1)/(left.length-from))<<24);
                if(!Float.isNaN(px))c.drawLine(px,py,qx,qy,pen);
                px=qx;py=qy;
            }
            pen.setStyle(Paint.Style.FILL);pen.setColor(color);
            c.drawCircle(cx+a*near*kx,cy-b*near*ky,radius,pen);
        }
    }

    private final class Graph extends Part {
        private final String key;
        private final int line,area;
        private final float stroke,radius,top,bottom,span;
        private long revision=Long.MIN_VALUE;
        private GraphWidget widget;
        private GraphStyle style;
        private float[] at;
        Graph(Map<String,Object> json,float ox,float oy){
            super(json,ox,oy,4);
            keys(json,"graph","type","at","when","action","reach","key","color","area","line","radius","top","bottom","minSpan");
            key=string(json,"key",null);line=color(json,"color",0xffffffff);area=color(json,"area",0);
            stroke=number(json,"line",3,.5f,20);radius=number(json,"radius",0,0,400);
            top=number(json,"top",stroke,0,4096);bottom=number(json,"bottom",stroke,0,4096);span=number(json,"minSpan",1,1e-3f,1e6f);
            if(top+bottom>=h)throw new IllegalArgumentException("graph has no room for its line");
        }
        void paint(Canvas c,CanvasWidgetEngine e,ScreenSource s){
            float[] track=s.track(key);
            if(track==null)return;
            long next=s.trackRevision(key);
            if(next!=revision){revision=next;place(track);}
            if(widget!=null)e.drawGraph(c,widget,style,paint);
        }
        /** The received values fill the height between top and bottom, but a steady signal must look steady: hence minSpan. */
        private void place(float[] track){
            float low=Float.POSITIVE_INFINITY,high=Float.NEGATIVE_INFINITY;
            for(int i=0;i<track.length;i++)if(!Float.isNaN(track[i])){low=Math.min(low,track[i]);high=Math.max(high,track[i]);}
            widget=null;
            if(low>high)return;
            if(high-low<span){float middle=(high+low)/2;low=middle-span/2;high=middle+span/2;}
            float unit=(high-low)/(h-top-bottom);
            if(at==null||at.length!=track.length){at=new float[track.length];for(int i=0;i<at.length;i++)at[i]=i;}
            widget=new GraphWidget(x,y,w,h,at,track,null);
            style=GraphStyle.of(0,line,0,low-bottom*unit,high+top*unit,stroke).withSmoothArea(area,radius);
        }
    }

    /** Fixed text, or text around one {key}. The joined string is kept until the value changes. */
    private static final class Template {
        final String before,key,after;
        private String value,joined;
        Template(String text){
            if(text==null)throw new IllegalArgumentException("text is required");
            int open=text.indexOf('{'),close=text.indexOf('}');
            if(open<0){before=text;key=null;after="";}
            else{
                if(close<open+2||text.indexOf('{',open+1)>=0)throw new IllegalArgumentException("one {key} is allowed: "+text);
                before=text.substring(0,open);key=text.substring(open+1,close);after=text.substring(close+1);
            }
        }
        String resolve(ScreenSource s){
            if(key==null)return s.label(before);
            String next=s.text(key);
            if(next==null)return MISSING;
            if(next!=value){value=next;joined=before.length()+after.length()==0?next:before+next+after;}
            return joined;
        }
    }

    // ---- reading
    private Part[] parts(Object value,float ox,float oy,int depth){
        if(depth>8)throw new IllegalArgumentException("parts are nested too deeply");
        List<Object> all=list(value,"parts",0);
        Part[] result=new Part[all.size()];
        for(int i=0;i<result.length;i++){
            Map<String,Object> json=map(all.get(i),"part");
            if(json.containsKey("use"))json=fill(json);
            String type=string(json,"type","");
            if("box".equals(type))result[i]=new Box(json,ox,oy,depth);
            else if("text".equals(type))result[i]=new Text(json,ox,oy);
            else if("image".equals(type))result[i]=new Picture(json,ox,oy);
            else if("icon".equals(type))result[i]=new Symbol(json,ox,oy);
            else if("bar".equals(type))result[i]=new Bar(json,ox,oy);
            else if("graph".equals(type))result[i]=new Graph(json,ox,oy);
            else if("dot".equals(type))result[i]=new Dot(json,ox,oy);
            else throw new IllegalArgumentException("unknown part type: "+type);
        }
        return result;
    }
    /** {"use":"name","at":..,"with":{..}}: a copy of a template whose $names are replaced. */
    private Map<String,Object> fill(Map<String,Object> json){
        keys(json,"use","use","at","with","when");
        String name=string(json,"use",null);
        Map<String,Object> with=json.containsKey("with")?map(json.get("with"),"with"):new HashMap<String,Object>();
        Map<String,Object> result=map(replace(map(templates.get(name),"template "+name),with),"template");
        if(json.containsKey("at"))result.put("at",json.get("at"));
        if(json.containsKey("when"))result.put("when",json.get("when"));
        return result;
    }
    private static Object replace(Object value,Map<String,Object> with){
        if(value instanceof Map){
            Map<String,Object> result=new LinkedHashMap<String,Object>();
            for(Map.Entry<String,Object> e:map(value,"template").entrySet())result.put(e.getKey(),replace(e.getValue(),with));
            return result;
        }
        if(value instanceof List){
            List<Object> result=new ArrayList<Object>();
            for(Object item:list(value,"template",0))result.add(replace(item,with));
            return result;
        }
        if(!(value instanceof String)||((String)value).indexOf('$')<0)return value;
        String text=(String)value,whole=text.substring(1);
        if(text.charAt(0)=='$'&&with.containsKey(whole))return with.get(whole);
        for(Map.Entry<String,Object> e:with.entrySet())text=text.replace("$"+e.getKey(),String.valueOf(e.getValue()));
        if(text.indexOf('$')>=0)throw new IllegalArgumentException("no value for "+text);
        return text;
    }
    private static int shade(int color,float k){
        return 0xff000000|(int)((color>>16&255)*k)<<16|(int)((color>>8&255)*k)<<8|(int)((color&255)*k);
    }
    private int color(Map<String,Object> json,String key,int fallback){
        if(!json.containsKey(key))return fallback;
        String name=string(json,key,null),value=name.startsWith("#")?name:string(colors,name,null);
        if(value==null||!value.matches("#[0-9A-Fa-f]{8}"))throw new IllegalArgumentException("unknown colour: "+name);
        return(int)Long.parseLong(value.substring(1),16);
    }
    private static int weight(Map<String,Object> json,int fallback){
        int value=(int)number(json,"weight",fallback,400,700);
        if(value%100!=0)throw new IllegalArgumentException("invalid weight: "+value);
        return value;
    }
    private static float number(Map<String,Object> json,String key,float fallback,float min,float max){return json.containsKey(key)?number(json.get(key),key,min,max):fallback;}
    private static float number(Object value,String name,float min,float max){
        if(!(value instanceof Number))throw new IllegalArgumentException(name+" must be a number");
        float result=((Number)value).floatValue();
        if(!(result>=min&&result<=max))throw new IllegalArgumentException(name+" out of range: "+result);
        return result;
    }
    private static String string(Map<String,Object> json,String key,String fallback){
        Object value=json.get(key);
        if(value==null)return fallback;
        if(!(value instanceof String))throw new IllegalArgumentException(key+" must be a string");
        return(String)value;
    }
    @SuppressWarnings("unchecked") private static Map<String,Object> map(Object value,String name){
        if(!(value instanceof Map))throw new IllegalArgumentException(name+" must be an object");
        return(Map<String,Object>)value;
    }
    @SuppressWarnings("unchecked") private static List<Object> list(Object value,String name,int size){
        if(!(value instanceof List)||size>0&&((List<Object>)value).size()!=size)throw new IllegalArgumentException(name+" must be an array"+(size>0?" of "+size:""));
        return(List<Object>)value;
    }
    private static void keys(Map<String,Object> json,String name,String... allowed){
        for(String key:json.keySet()){
            boolean known=false;
            for(String one:allowed)known|=one.equals(key);
            if(!known)throw new IllegalArgumentException("unknown property of "+name+": "+key);
        }
    }
}
