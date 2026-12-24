package com.veloster.dashboard.engine.canvas.tree;


import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import com.veloster.dashboard.engine.canvas.style.GaugeStyle;
import com.veloster.dashboard.engine.canvas.style.ControlStyle;
import com.veloster.dashboard.engine.canvas.style.GraphStyle;
import com.veloster.dashboard.engine.canvas.style.ImageStyle;
import com.veloster.dashboard.engine.canvas.style.MediaStyle;
import com.veloster.dashboard.engine.canvas.style.ShiftIndicatorStyle;
import com.veloster.dashboard.engine.canvas.widget.ShiftIndicatorWidget;
import com.veloster.dashboard.engine.canvas.widget.BoxWidget;

import com.veloster.dashboard.engine.canvas.style.WidgetStyle;

/** Immutable role-tagged node used by the canvas renderer. */
public final class WidgetNode {
    public final String role;
    public final Object widget;
    public final WidgetStyle style;
    public final GaugeStyle gaugeStyle;
    public final GraphStyle graphStyle;
    public final ImageStyle imageStyle;
    public final ControlStyle controlStyle;
    public final MediaStyle mediaStyle;
    public final ShiftIndicatorStyle shiftIndicatorStyle;

    public final List<WidgetNode> children;
    private WidgetNode(String role, Object widget, WidgetStyle style, GaugeStyle gaugeStyle, GraphStyle graphStyle, ImageStyle imageStyle, ControlStyle controlStyle, MediaStyle mediaStyle, ShiftIndicatorStyle shiftIndicatorStyle, List<WidgetNode> children) {
        this.role=role; this.widget=widget; this.style=style; this.gaugeStyle=gaugeStyle; this.graphStyle=graphStyle; this.imageStyle=imageStyle; this.controlStyle=controlStyle; this.mediaStyle=mediaStyle; this.shiftIndicatorStyle=shiftIndicatorStyle;
        this.children=Collections.unmodifiableList(new ArrayList<WidgetNode>(children));
    }
    public static WidgetNode of(String role, Object widget, WidgetStyle style, WidgetNode... children) {
        if (!"box".equals(role) && !"text".equals(role)) throw new IllegalArgumentException("role requires semantic style");
        if(widget==null||style==null) throw new IllegalArgumentException("widget and style required");
        if ("text".equals(role) && style.hasPadding()) throw new IllegalArgumentException("padding is only supported on box nodes");
        return new WidgetNode(role,widget,style,null,null,null,null,null,null,childList(children));
    }
    public boolean isBox() { return "box".equals(role) && widget instanceof BoxWidget && style != null; }
    public BoxWidget boxWidget() { return isBox() ? (BoxWidget) widget : null; }
    public float paddingLeft() { return style == null ? 0f : style.paddingLeft; }
    public float paddingTop() { return style == null ? 0f : style.paddingTop; }
    public float paddingRight() { return style == null ? 0f : style.paddingRight; }
    public float paddingBottom() { return style == null ? 0f : style.paddingBottom; }
    public static WidgetNode gauge(Object widget, GaugeStyle style, WidgetNode... children) {
        if(widget==null||style==null) throw new IllegalArgumentException("gauge and style required");
        return new WidgetNode("gauge",widget,null,style,null,null,null,null,null,childList(children));
    }
    public static WidgetNode graph(Object widget, GraphStyle style, WidgetNode... children) {
        if(widget==null||style==null) throw new IllegalArgumentException("graph and style required");
        return new WidgetNode("graph",widget,null,null,style,null,null,null,null,childList(children));
    }
    public static WidgetNode image(Object widget, ImageStyle style, WidgetNode... children) {
        if(widget==null||style==null) throw new IllegalArgumentException("image and style required");
        return new WidgetNode("image",widget,null,null,null,style,null,null,null,childList(children));
    }
    public static WidgetNode control(Object widget, ControlStyle style, WidgetNode... children) {
        if(widget==null||style==null) throw new IllegalArgumentException("control and style required");
        return new WidgetNode("control",widget,null,null,null,null,style,null,null,childList(children));
    }
    public static WidgetNode media(Object widget, MediaStyle style, WidgetNode... children) {
        if(widget==null||style==null) throw new IllegalArgumentException("media and style required");
        return new WidgetNode("media",widget,null,null,null,null,null,style,null,childList(children));
    }
    public static WidgetNode shiftIndicator(ShiftIndicatorWidget widget, ShiftIndicatorStyle style, WidgetNode... children) {
        if(widget==null||style==null) throw new IllegalArgumentException("shift indicator and style required");
        return new WidgetNode("shift_indicator",widget,null,null,null,null,null,null,style,childList(children));
    }
    private static List<WidgetNode> childList(WidgetNode[] children) {
        List<WidgetNode> result=new ArrayList<WidgetNode>();
        if(children!=null) for(WidgetNode child:children) { if(child==null) throw new IllegalArgumentException("tree child required"); result.add(child); }
        return result;
    }
}
