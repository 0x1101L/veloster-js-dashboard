package com.veloster.dashboard.engine.canvas.core;


import android.graphics.Canvas;
import android.graphics.Paint;
import com.veloster.dashboard.engine.canvas.widget.BoxWidget;
import com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine;
import com.veloster.dashboard.engine.canvas.material.FlatMaterial;
import com.veloster.dashboard.engine.canvas.style.GaugeStyle;
import com.veloster.dashboard.engine.canvas.widget.GaugeWidget;
import com.veloster.dashboard.engine.canvas.widget.TextWidget;
import com.veloster.dashboard.engine.canvas.style.WidgetStyle;
import com.veloster.dashboard.engine.canvas.tree.WidgetNode;

/** Shared declarative renderer routed through the role-based Canvas engine. */
public final class WidgetRenderer {
    private final CanvasWidgetEngine engine;

    public WidgetRenderer() { this(new FlatMaterial()); }
    public WidgetRenderer(com.veloster.dashboard.engine.canvas.material.WidgetMaterial material) {
        if(material==null) throw new IllegalArgumentException("material is required");
        engine=new CanvasWidgetEngine(material);
    }

    public static final class Node {
        public final String type, text, asset;
        public final float x, y, width, height;
        public final int color;
        public final Node[] children;
        public Node(String type, float x, float y, float width, float height,
                    int color, String text, String asset, Node... children) {
            this.type=type; this.x=x; this.y=y; this.width=width; this.height=height;
            this.color=color; this.text=text; this.asset=asset;
            this.children=children == null ? new Node[0] : children.clone();
        }
    }

    public void draw(Canvas canvas, WidgetFrame frame, Node root, Paint paint) {
        if (canvas == null || frame == null || root == null || paint == null)
            throw new IllegalArgumentException("frame, tree, canvas and paint are required");
        engine.drawTree(canvas, convert(root, frame), paint);
    }

    private WidgetNode convert(Node node, WidgetFrame frame) {
        float x=node.x*frame.width, y=node.y*frame.height;
        float width=node.width*frame.width, height=node.height*frame.height;
        String role=node.type;
        int fill=node.color, textColor=node.color;
        WidgetNode[] children;
        if ("rpm".equals(role)) {
            boolean fresh=frame.isRpmFresh(2000);
            String status=fresh?"normal":("missing".equals(frame.rpmStatus)?"missing":"stale");
            return WidgetNode.gauge(new GaugeWidget(x,y,width,height,frame.rpm,0,9000,"RPM",status),
                    GaugeStyle.dashboard());
        } else if ("gauge".equals(role) || "box".equals(role)) {
            role="box";
            int offset=node.text==null?0:1;
            children=new WidgetNode[node.children.length+offset];
            if(offset==1) children[0]=text(x+8,y+Math.max(14,height*.30f),
                    Math.max(10,Math.min(15,height*.18f)),node.text,
                    node.color==0?0xffa9b5c4:node.color);
            for(int i=0;i<node.children.length;i++) children[i+offset]=convert(node.children[i],frame);
        } else if ("image".equals(role)) {
            role="box";
            children=node.asset == null ? new WidgetNode[0] : new WidgetNode[]{
                text(x+4,y+height-4,Math.max(1,Math.min(height*.22f,16)),"ART",node.color)};
        } else {
            children=new WidgetNode[node.children.length];
            for(int i=0;i<children.length;i++) children[i]=convert(node.children[i],frame);
        }
        WidgetStyle style=WidgetStyle.of(fill,0,textColor,6,0);
        if ("text".equals(role)) {
            return WidgetNode.of(role,new TextWidget(x,y+height,role,node.text==null?"":node.text,
                    Math.max(1,height)),style);
        }
        if ("container".equals(role)) role="box";
        if (!"box".equals(role)) throw new IllegalArgumentException("unsupported screen role: "+role);
        return WidgetNode.of(role,new BoxWidget(x,y,width,height),style,children);
    }

    private WidgetNode text(float x,float baseline,float size,String value,int color) {
        return WidgetNode.of("text",new TextWidget(x,baseline,"text",value,size),
                WidgetStyle.of(0,0,color,0,0));
    }
}
