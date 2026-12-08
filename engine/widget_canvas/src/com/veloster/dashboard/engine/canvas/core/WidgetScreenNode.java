package com.veloster.dashboard.engine.canvas.core;


/** Normalized declarative screen node consumed by WidgetScreenAdapter. */
public final class WidgetScreenNode {
    public final String type, text;
    public final float x, y, width, height;
    public final int color;
    public final WidgetScreenNode[] children;

    public WidgetScreenNode(String type, float x, float y, float width, float height,
                            int color, String text, WidgetScreenNode... children) {
        if (type == null) throw new IllegalArgumentException("node type is required");
        this.type=type; this.x=x; this.y=y; this.width=width; this.height=height;
        this.color=color; this.text=text;
        this.children=children == null ? new WidgetScreenNode[0] : children.clone();
    }
}
