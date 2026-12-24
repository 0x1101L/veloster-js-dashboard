package com.veloster.dashboard.engine.screen;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ScreenLayoutSpec {
    public final String screenId, rootId;
    public final Map<String,NodeSpec> nodes;
    public static final class ComputedRect {
        public final float x,y,width,height;
        public ComputedRect(float x,float y,float width,float height) { this.x=x; this.y=y; this.width=width; this.height=height; }
    }
    public static final class RectSpec {
        public final float x,y,width,height;
        RectSpec(Map<String,Object> m) { keys(m,"x","y","width","height"); x=num(m,"x"); y=num(m,"y"); width=nonnegative(num(m,"width")); height=nonnegative(num(m,"height")); }
    }
    public static final class PaddingSpec {
        public final float left,top,right,bottom;
        PaddingSpec(Map<String,Object> m) { keys(m,"left","top","right","bottom"); left=optNum(m,"left",0); top=optNum(m,"top",0); right=optNum(m,"right",0); bottom=optNum(m,"bottom",0); nonnegative(left); nonnegative(top); nonnegative(right); nonnegative(bottom); }
    }
    public static final class GapSpec {
        public final float horizontal,vertical;
        GapSpec(Map<String,Object> m) { keys(m,"horizontal","vertical"); horizontal=nonnegative(optNum(m,"horizontal",0)); vertical=nonnegative(optNum(m,"vertical",0)); }
    }
    public static final class GridSpec {
        public final int columns,rows,column,row,columnSpan,rowSpan;
        public final boolean hasColumn,hasRow;
        public final List<Float> rowWeights,columnWeights;
        GridSpec(Map<String,Object> m) {
            keys(m,"columns","rows","rowWeights","columnWeights","column","row","columnSpan","rowSpan");
            columns=integer(m,"columns",1,1); rows=integer(m,"rows",0,1); column=integer(m,"column",0,0); row=integer(m,"row",0,0); columnSpan=integer(m,"columnSpan",1,1); rowSpan=integer(m,"rowSpan",1,1);
            hasColumn=m.containsKey("column"); hasRow=m.containsKey("row"); rowWeights=weights(m,"rowWeights"); columnWeights=weights(m,"columnWeights");
        }
    }
    public static final class NodeSpec {
        public final String widgetType,layoutMode,signal,action,elementId;
        public final RectSpec rect; public final PaddingSpec padding; public final GapSpec gap; public final GridSpec grid; public final List<String> children;
        NodeSpec(Map<String,Object> m) {
            keys(m,"widgetType","layoutMode","rect","padding","gap","grid","signal","action","elementId","children");
            widgetType=requiredString(m,"widgetType"); if (!oneOf(widgetType,"box","text","control","media","gauge","graph","image","shiftIndicator")) throw bad("widgetType");
            layoutMode=m.containsKey("layoutMode")?requiredString(m,"layoutMode"):"none"; if (!oneOf(layoutMode,"none","box","row","column","grid","absolute")) throw bad("layoutMode");
            rect=m.containsKey("rect")?new RectSpec(obj(m.get("rect"))):null; padding=m.containsKey("padding")?new PaddingSpec(obj(m.get("padding"))):null;
            gap=m.containsKey("gap")?new GapSpec(obj(m.get("gap"))):new GapSpec(Collections.<String,Object>emptyMap()); grid=m.containsKey("grid")?new GridSpec(obj(m.get("grid"))):null;
            signal=optionalString(m,"signal"); action=optionalString(m,"action"); elementId=optionalString(m,"elementId");
            if (elementId != null && !elementId.matches("[A-Za-z0-9][A-Za-z0-9_.:-]*")) throw bad("elementId");
            ArrayList<String> cs=new ArrayList<String>(); if (m.containsKey("children")) for(Object o:ScreenJson.requireList(m.get("children"))) { String s=string(o); if(cs.contains(s)) throw bad("duplicate child"); cs.add(s); }
            children=Collections.unmodifiableList(cs);
            if (!widgetType.equals("box") && (m.containsKey("padding") || m.containsKey("children") || !layoutMode.equals("none"))) throw bad("non-box layout");
        }
    }
    public ScreenLayoutSpec(Map<String,Object> data) {
        validateShape(data); if (ScreenJson.requireInt(data.get("schemaVersion"))!=1) throw bad("schemaVersion");
        screenId=requiredString(data,"screenId"); if(!allowedScreen(screenId)) throw bad("screenId"); rootId=requiredString(data,"rootId");
        LinkedHashMap<String,NodeSpec> parsed=new LinkedHashMap<String,NodeSpec>();
        for(Map.Entry<String,Object> e:obj(data.get("nodes")).entrySet()) { string(e.getKey()); parsed.put(e.getKey(),new NodeSpec(obj(e.getValue()))); }
        nodes=Collections.unmodifiableMap(parsed); if(!nodes.containsKey(rootId)) throw bad("missing root");
        Set<String> parents=new HashSet<String>(); for(NodeSpec n:nodes.values()) for(String child:n.children) { if(!nodes.containsKey(child)) throw bad("missing child"); if(!parents.add(child)) throw bad("multiple parents"); }
        Set<String> visiting=new HashSet<String>(), done=new HashSet<String>(); for(String id:nodes.keySet()) visit(id,visiting,done);
        if(parents.contains(rootId)) throw bad("root has parent");
    }
    private void visit(String id,Set<String> visiting,Set<String> done) { if(done.contains(id)) return; if(!visiting.add(id)) throw bad("cycle"); for(String c:nodes.get(id).children) visit(c,visiting,done); visiting.remove(id); done.add(id); }
    static boolean allowedScreen(String s) { return oneOf(s,"shell","overview","f1","graphs","gauges","performance","pit","media_bar"); }
    static void validateShape(Map<String,Object> m) {
        keys(m,"schemaVersion","screenId","rootId","nodes"); rejectNull(m);
        if(m.containsKey("nodes")) for(Object v:obj(m.get("nodes")).values()) {
            Map<String,Object> n=obj(v); keys(n,"widgetType","layoutMode","rect","padding","gap","grid","signal","action","elementId","children");
            if(n.containsKey("rect")) keys(obj(n.get("rect")),"x","y","width","height");
            if(n.containsKey("padding")) keys(obj(n.get("padding")),"left","top","right","bottom");
            if(n.containsKey("gap")) keys(obj(n.get("gap")),"horizontal","vertical");
            if(n.containsKey("grid")) keys(obj(n.get("grid")),"columns","rows","rowWeights","columnWeights","column","row","columnSpan","rowSpan");
        }
    }
    private static void rejectNull(Object o) { if(o==null) throw bad("null"); if(o instanceof Map) for(Object v:((Map<?,?>)o).values()) rejectNull(v); else if(o instanceof List) for(Object v:(List<?>)o) rejectNull(v); }
    private static void keys(Map<String,Object> m,String... k) { ScreenJson.requireOnlyKeys(m,k); }
    private static Map<String,Object> obj(Object o) { return ScreenJson.requireObject(o); }
    private static String string(Object o) { String s=ScreenJson.requireString(o); if(s.length()==0) throw bad("empty string"); return s; }
    private static String requiredString(Map<String,Object> m,String k) { return string(m.get(k)); }
    private static String optionalString(Map<String,Object> m,String k) { return m.containsKey(k)?requiredString(m,k):null; }
    private static float num(Map<String,Object> m,String k) { return ScreenJson.requireFloat(m.get(k)); }
    private static float optNum(Map<String,Object> m,String k,float d) { return m.containsKey(k)?num(m,k):d; }
    private static float nonnegative(float n) { if(n<0) throw bad("negative number"); return n; }
    private static int integer(Map<String,Object> m,String k,int d,int min) { if(!m.containsKey(k)) return d; int v=ScreenJson.requireInt(m.get(k)); if(v<min) throw bad(k); return v; }
    private static List<Float> weights(Map<String,Object> m,String k) { ArrayList<Float> a=new ArrayList<Float>(); if(m.containsKey(k)) for(Object o:ScreenJson.requireList(m.get(k))) { float f=ScreenJson.requireFloat(o); if(f<=0) throw bad(k); a.add(Float.valueOf(f)); } return Collections.unmodifiableList(a); }
    private static boolean oneOf(String s,String... options) { for(String o:options) if(o.equals(s)) return true; return false; }
    private static IllegalArgumentException bad(String s) { return new IllegalArgumentException(s); }
    public Map<String,ComputedRect> computeBounds(float width,float height) {
        if(Float.isNaN(width)||Float.isInfinite(width)||width<0||Float.isNaN(height)||Float.isInfinite(height)||height<0) throw bad("viewport");
        LinkedHashMap<String,ComputedRect> out=new LinkedHashMap<String,ComputedRect>(); NodeSpec root=nodes.get(rootId); RectSpec r=root.rect;
        place(rootId,r==null?new ComputedRect(0,0,width,height):new ComputedRect(r.x,r.y,r.width,r.height),out); return Collections.unmodifiableMap(out);
    }
    private void place(String id,ComputedRect r,Map<String,ComputedRect> out) {
        out.put(id,r); NodeSpec n=nodes.get(id); int count=n.children.size(); if(count==0) return;
        PaddingSpec p=n.padding; float l=p==null?0:p.left, t=p==null?0:p.top, rr=p==null?0:p.right, b=p==null?0:p.bottom;
        float sx=l+rr>r.width && l+rr>0?r.width/(l+rr):1, sy=t+b>r.height && t+b>0?r.height/(t+b):1;
        float x=r.x+l*sx,y=r.y+t*sy,w=Math.max(0,r.width-(l+rr)*sx),h=Math.max(0,r.height-(t+b)*sy);
        if(n.layoutMode.equals("grid")) { grid(n,x,y,w,h,out); return; }
        boolean row=n.layoutMode.equals("row"), col=n.layoutMode.equals("column"); float gap=row?n.gap.horizontal:n.gap.vertical, axis=row?w:h, total=0;
        if(row||col) { if((double)gap*(count-1)>axis) throw bad("gap exceeds bounds"); for(String c:n.children) { GridSpec g=nodes.get(c).grid; total+=g==null?1:row?g.columnSpan:g.rowSpan; } }
        float cursor=0; for(String c:n.children) { NodeSpec child=nodes.get(c); ComputedRect cr;
            if(row||col) { float weight=child.grid==null?1:row?child.grid.columnSpan:child.grid.rowSpan; float size=(axis-gap*(count-1))*weight/total; cr=row?new ComputedRect(x+cursor,y,size,h):new ComputedRect(x,y+cursor,w,size); cursor+=size+gap; }
            else if(n.layoutMode.equals("absolute")) { if(child.rect==null) throw bad("absolute child requires rect"); RectSpec q=child.rect; cr=new ComputedRect(x+q.x,y+q.y,q.width,q.height); }
            else if(child.rect!=null) { RectSpec q=child.rect; cr=new ComputedRect(x+q.x,y+q.y,q.width,q.height); }
            else cr=new ComputedRect(x,y,w,h);
            place(c,cr,out);
        }
    }
    private void grid(NodeSpec n,float x,float y,float w,float h,Map<String,ComputedRect> out) {
        GridSpec g=n.grid; if(g==null) throw bad("grid required"); int cols=g.columns; int rows=g.rows;
        if(rows==0) { rows=(n.children.size()+cols-1)/cols; for(String id:n.children) { GridSpec c=nodes.get(id).grid; if(c!=null && c.hasRow) rows=Math.max(rows,c.row+c.rowSpan); } }
        float[] cw=tracks(cols,w,n.gap.horizontal,g.columnWeights), rh=tracks(rows,h,n.gap.vertical,g.rowWeights);
        for(int i=0;i<n.children.size();i++) { String id=n.children.get(i); GridSpec c=nodes.get(id).grid; int column=c!=null&&c.hasColumn?c.column:i%cols, row=c!=null&&c.hasRow?c.row:i/cols, cs=c==null?1:c.columnSpan, rs=c==null?1:c.rowSpan;
            if(column>=cols||row>=rows||cs>cols-column||rs>rows-row) throw bad("grid span outside tracks");
            float px=x,py=y,ww=0,hh=0; for(int j=0;j<column;j++) px+=cw[j]+n.gap.horizontal; for(int j=0;j<row;j++) py+=rh[j]+n.gap.vertical;
            for(int j=column;j<column+cs;j++) ww+=cw[j]; for(int j=row;j<row+rs;j++) hh+=rh[j]; ww+=n.gap.horizontal*(cs-1); hh+=n.gap.vertical*(rs-1); place(id,new ComputedRect(px,py,ww,hh),out);
        }
    }
    private static float[] tracks(int count,float size,float gap,List<Float> weights) {
        if(count<1 || (double)gap*(count-1)>size || (!weights.isEmpty() && weights.size()!=count)) throw bad("grid tracks");
        double total=0; for(int i=0;i<count;i++) total+=weights.isEmpty()?1:weights.get(i).floatValue(); float[] a=new float[count]; for(int i=0;i<count;i++) a[i]=(float)((size-(double)gap*(count-1))*(weights.isEmpty()?1:weights.get(i).floatValue())/total); return a;
    }
}
