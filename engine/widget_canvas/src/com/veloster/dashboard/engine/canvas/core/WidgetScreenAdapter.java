package com.veloster.dashboard.engine.canvas.core;
import com.veloster.dashboard.engine.canvas.style.WidgetStyle;
import com.veloster.dashboard.engine.canvas.widget.BoxWidget;
import com.veloster.dashboard.engine.canvas.widget.TextWidget;

import com.veloster.dashboard.engine.canvas.tree.WidgetNode;

/** Converts the lightweight shared screen tree into role-plugin input. */
public final class WidgetScreenAdapter {
    private WidgetScreenAdapter() { }

    public static WidgetNode from(WidgetScreenNode node, WidgetStyle style) {
        if (node == null || style == null) throw new IllegalArgumentException("screen node and style are required");
        String role = "container".equals(node.type) || "image".equals(node.type) || "rpm".equals(node.type)
                ? "box" : node.type;
        Object widget;
        if ("text".equals(role)) {
        float size = Math.max(1, node.height);
            widget = new TextWidget(node.x, node.y, role, node.text == null ? "" : node.text, size);
        } else if ("box".equals(role)) {
            widget = new BoxWidget(node.x, node.y, node.width, node.height);
        } else {
            throw new IllegalArgumentException("unsupported screen role: " + role);
        }
        WidgetNode[] children = new WidgetNode[node.children == null ? 0 : node.children.length];
        for (int i = 0; i < children.length; i++) children[i] = from(node.children[i], style);
        return WidgetNode.of(role, widget, style, children);
    }
}
