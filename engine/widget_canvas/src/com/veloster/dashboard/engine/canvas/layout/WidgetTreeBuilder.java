package com.veloster.dashboard.engine.canvas.layout;


import java.util.ArrayList;
import java.util.List;
import com.veloster.dashboard.engine.canvas.widget.BoxWidget;
import com.veloster.dashboard.engine.canvas.widget.GaugeWidget;
import com.veloster.dashboard.engine.canvas.style.GaugeStyle;
import com.veloster.dashboard.engine.canvas.widget.TextWidget;
import com.veloster.dashboard.engine.canvas.style.WidgetStyle;
import com.veloster.dashboard.engine.canvas.tree.WidgetNode;

/**
 * Builds immutable, absolutely positioned semantic trees from layout bounds.
 * Widget positions are local to their containing cell. Row allocates cell width,
 * column allocates cell height, and grid allocates both dimensions to box nodes;
 * text and gauge dimensions remain widget-defined. Overflow is not clipped.
 * Empty layouts are rejected, while primitive nodes may be childless. All input
 * positions, sizes, and generated coordinates must be finite.
 */
public final class WidgetTreeBuilder {
    private WidgetTreeBuilder() { }

    public static WidgetNode box(BoxWidget container, WidgetStyle style, WidgetNode... children) {
        requireContainer(container, style, children);
        WidgetLayout.Rect content = WidgetLayout.contentBounds(container, style);
        List<WidgetNode> nodes = new ArrayList<WidgetNode>();
        for (WidgetNode child : children)
            nodes.add(translate(child, content.x, content.y, content.width, content.height));
        return container(container, style, nodes);
    }

    public static WidgetNode row(BoxWidget container, WidgetStyle style, WidgetNode... children) {
        return row(container, style, 0f, children);
    }

    public static WidgetNode row(BoxWidget container, WidgetStyle style, float gap, WidgetNode... children) {
        requireContainer(container, style, children);
        WidgetLayout.Rect content = WidgetLayout.contentBounds(container, style);
        WidgetLayout.Rect[] cells = WidgetLayout.row(content.x, content.y, content.width,
                content.height, children.length, gap);
        return container(container, style, place(children, cells, true, false));
    }

    public static WidgetNode column(BoxWidget container, WidgetStyle style, WidgetNode... children) {
        return column(container, style, 0f, children);
    }

    public static WidgetNode column(BoxWidget container, WidgetStyle style, float gap, WidgetNode... children) {
        requireContainer(container, style, children);
        WidgetLayout.Rect content = WidgetLayout.contentBounds(container, style);
        WidgetLayout.Rect[] cells = WidgetLayout.column(content.x, content.y, content.width,
                content.height, children.length, gap);
        return container(container, style, place(children, cells, false, true));
    }

    public static WidgetNode grid(BoxWidget container, WidgetStyle style, int columns,
                                  float gap, WidgetNode... children) {
        return grid(container, style, columns, gap, gap, children);
    }

    public static WidgetNode grid(BoxWidget container, WidgetStyle style, int columns,
                                  float horizontalGap, float verticalGap, WidgetNode... children) {
        requireContainer(container, style, children);
        WidgetLayout.Rect content = WidgetLayout.contentBounds(container, style);
        WidgetLayout.Rect[] cells = WidgetLayout.grid(content.x, content.y, content.width,
                content.height, children.length, columns, horizontalGap, verticalGap);
        return container(container, style, place(children, cells, true, true));
    }

    private static List<WidgetNode> place(WidgetNode[] children, WidgetLayout.Rect[] cells,
                                          boolean allocateWidth, boolean allocateHeight) {
        List<WidgetNode> nodes = new ArrayList<WidgetNode>();
        for (int i = 0; i < children.length; i++) {
            WidgetLayout.Rect cell = cells[i];
            nodes.add(translate(children[i], cell.x, cell.y,
                    allocateWidth ? cell.width : Float.NaN,
                    allocateHeight ? cell.height : Float.NaN));
        }
        return nodes;
    }

    private static WidgetNode container(BoxWidget box, WidgetStyle style, List<WidgetNode> children) {
        return WidgetNode.of("box", box, style, children.toArray(new WidgetNode[children.size()]));
    }

    private static void requireContainer(BoxWidget container, WidgetStyle style, WidgetNode[] children) {
        if (container == null || style == null || children == null || children.length == 0)
            throw new IllegalArgumentException("container, style and at least one child are required");
        requireFinite(container.x, "container x");
        requireFinite(container.y, "container y");
        requireFinite(container.width, "container width");
        requireFinite(container.height, "container height");
        if (container.width < 0 || container.height < 0)
            throw new IllegalArgumentException("container dimensions must be non-negative");
        for (WidgetNode child : children) {
            if (child == null) throw new IllegalArgumentException("child is required");
            validateTree(child);
        }
    }

    private static void validateTree(WidgetNode node) {
        Object widget = node.widget;
        if (widget instanceof BoxWidget) {
            BoxWidget box = (BoxWidget) widget;
            requireFinite(box.x, "box x"); requireFinite(box.y, "box y");
            requireFinite(box.width, "box width"); requireFinite(box.height, "box height");
            if (box.width < 0 || box.height < 0)
                throw new IllegalArgumentException("box dimensions must be non-negative");
        } else if (widget instanceof TextWidget) {
            TextWidget text = (TextWidget) widget;
            requireFinite(text.x, "text x"); requireFinite(text.baseline, "text baseline");
            requireFinite(text.textSize, "text size");
            if (text.textSize < 0) throw new IllegalArgumentException("text size must be non-negative");
        } else if (widget instanceof GaugeWidget) {
            GaugeWidget gauge = (GaugeWidget) widget;
            requireFinite(gauge.x, "gauge x"); requireFinite(gauge.y, "gauge y");
            requireFinite(gauge.width, "gauge width"); requireFinite(gauge.height, "gauge height");
            requireFinite(gauge.value, "gauge value"); requireFinite(gauge.min, "gauge min");
            requireFinite(gauge.max, "gauge max");
            if (gauge.width < 0 || gauge.height < 0 || gauge.max < gauge.min)
                throw new IllegalArgumentException("gauge dimensions/range are invalid");
        } else {
            throw new IllegalArgumentException("unsupported widget type: " + widget.getClass().getName());
        }
        for (WidgetNode child : node.children) validateTree(child);
    }

    private static void requireFinite(float value, String name) {
        if (Float.isNaN(value) || Float.isInfinite(value))
            throw new IllegalArgumentException(name + " must be finite");
    }

    private static WidgetNode translate(WidgetNode node, float originX, float originY,
                                        float allocatedWidth, float allocatedHeight) {
        Object widget = node.widget;
        if (widget instanceof BoxWidget) {
            BoxWidget box = (BoxWidget) widget;
            float width = Float.isNaN(allocatedWidth) ? box.width : allocatedWidth;
            float height = Float.isNaN(allocatedHeight) ? box.height : allocatedHeight;
            widget = new BoxWidget(box.x + originX, box.y + originY, width, height);
        } else if (widget instanceof TextWidget) {
            TextWidget text = (TextWidget) widget;
            widget = new TextWidget(text.x + originX, text.baseline + originY,
                    text.role, text.value, text.textSize);
        } else if (widget instanceof GaugeWidget) {
            GaugeWidget gauge = (GaugeWidget) widget;
            widget = new GaugeWidget(gauge.x + originX, gauge.y + originY,
                    gauge.width, gauge.height, gauge.value, gauge.min, gauge.max, gauge.unit, gauge.status);
        } else {
            throw new IllegalArgumentException("unsupported widget type: " + widget.getClass().getName());
        }
        if (widget instanceof BoxWidget) {
            BoxWidget box = (BoxWidget) widget;
            requireFinite(box.x, "translated box x"); requireFinite(box.y, "translated box y");
            requireFinite(box.width, "translated box width"); requireFinite(box.height, "translated box height");
        } else if (widget instanceof TextWidget) {
            TextWidget text = (TextWidget) widget;
            requireFinite(text.x, "translated text x"); requireFinite(text.baseline, "translated text baseline");
        } else {
            GaugeWidget gauge = (GaugeWidget) widget;
            requireFinite(gauge.x, "translated gauge x"); requireFinite(gauge.y, "translated gauge y");
            requireFinite(gauge.width, "translated gauge width"); requireFinite(gauge.height, "translated gauge height");
        }
        List<WidgetNode> children = new ArrayList<WidgetNode>();
        for (WidgetNode child : node.children)
            children.add(translate(child, originX, originY, Float.NaN, Float.NaN));
        if ("gauge".equals(node.role)) return gauge(widget, node.gaugeStyle, children);
        return WidgetNode.of(node.role, widget, node.style,
                children.toArray(new WidgetNode[children.size()]));
    }

    private static WidgetNode gauge(Object widget, GaugeStyle style, List<WidgetNode> children) {
        return WidgetNode.gauge(widget, style, children.toArray(new WidgetNode[children.size()]));
    }
}
