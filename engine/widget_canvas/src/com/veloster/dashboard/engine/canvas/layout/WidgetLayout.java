package com.veloster.dashboard.engine.canvas.layout;


import com.veloster.dashboard.engine.canvas.style.WidgetStyle;
import com.veloster.dashboard.engine.canvas.tree.WidgetNode;
import com.veloster.dashboard.engine.canvas.widget.BoxWidget;

/** Deterministic bounds for horizontal, vertical, and grid widget composition. */
public final class WidgetLayout {
    private WidgetLayout() { }

    public static final class Rect {
        public final float x, y, width, height;
        private Rect(float x, float y, float width, float height) {
            this.x = x; this.y = y; this.width = width; this.height = height;
        }
    }

    public static Rect inset(float x, float y, float width, float height,
                             float left, float top, float right, float bottom) {
        validatePosition(x, "x"); validatePosition(y, "y");
        validateExtent(width, "width"); validateExtent(height, "height");
        validateExtent(left, "padding left"); validateExtent(top, "padding top");
        validateExtent(right, "padding right"); validateExtent(bottom, "padding bottom");
        float sumH = left + right, sumV = top + bottom;
        validatePosition(sumH, "horizontal padding sum");
        validatePosition(sumV, "vertical padding sum");
        float innerX = x + (sumH <= width ? left : (width == 0f ? 0f : width * (left / sumH)));
        float innerY = y + (sumV <= height ? top : (height == 0f ? 0f : height * (top / sumV)));
        float innerWidth = sumH <= width ? width - left - right : 0f;
        float innerHeight = sumV <= height ? height - top - bottom : 0f;
        Rect result = new Rect(innerX, innerY, innerWidth, innerHeight);
        validateRect(result);
        return result;
    }

    public static Rect inset(Rect outer, float left, float top, float right, float bottom) {
        if (outer == null) throw new IllegalArgumentException("outer bounds required");
        return inset(outer.x, outer.y, outer.width, outer.height, left, top, right, bottom);
    }

    public static Rect contentBounds(BoxWidget box, WidgetStyle style) {
        if (box == null || style == null) throw new IllegalArgumentException("box and style required");
        return inset(box.x, box.y, box.width, box.height, style.paddingLeft, style.paddingTop,
                style.paddingRight, style.paddingBottom);
    }

    public static Rect contentBounds(WidgetNode boxNode) {
        if (boxNode == null || !boxNode.isBox()) throw new IllegalArgumentException("box node required");
        return contentBounds(boxNode.boxWidget(), boxNode.style);
    }

    public static Rect[] row(float x, float y, float width, float height,
                             int count, float gap) {
        validatePosition(x, "x");
        validatePosition(y, "y");
        validateExtent(height, "row height");
        validateAxis(width, count, gap);
        float childWidth = (width - gap * (count - 1)) / count;
        float totalGap = gap * (count - 1);
        if (Float.isNaN(totalGap) || Float.isInfinite(totalGap)
                || Float.isNaN(childWidth) || Float.isInfinite(childWidth))
            throw new IllegalArgumentException("row allocation must be finite");
        Rect[] result = new Rect[count];
        for (int i = 0; i < count; i++) {
            result[i] = new Rect(x + i * (childWidth + gap), y, childWidth, height);
            validateRect(result[i]);
        }
        return result;
    }

    public static Rect[] column(float x, float y, float width, float height,
                                int count, float gap) {
        validatePosition(x, "x");
        validatePosition(y, "y");
        validateExtent(width, "column width");
        validateAxis(height, count, gap);
        float childHeight = (height - gap * (count - 1)) / count;
        float totalGap = gap * (count - 1);
        if (Float.isNaN(totalGap) || Float.isInfinite(totalGap)
                || Float.isNaN(childHeight) || Float.isInfinite(childHeight))
            throw new IllegalArgumentException("column allocation must be finite");
        Rect[] result = new Rect[count];
        for (int i = 0; i < count; i++) {
            result[i] = new Rect(x, y + i * (childHeight + gap), width, childHeight);
            validateRect(result[i]);
        }
        return result;
    }

    public static Rect[] grid(float x, float y, float width, float height,
                              int count, int columns, float horizontalGap, float verticalGap) {
        validatePosition(x, "x");
        validatePosition(y, "y");
        validateExtent(width, "grid width");
        validateExtent(height, "grid height");
        if (columns <= 0 || count <= 0 || count > Integer.MAX_VALUE - columns + 1
                || width < 0 || height < 0 || Float.isNaN(width) || Float.isNaN(height)
                || Float.isInfinite(width) || Float.isInfinite(height)
                || horizontalGap < 0 || verticalGap < 0)
            throw new IllegalArgumentException("invalid grid bounds, count, or gap");
        if (Float.isNaN(horizontalGap) || Float.isInfinite(horizontalGap)
                || Float.isNaN(verticalGap) || Float.isInfinite(verticalGap))
            throw new IllegalArgumentException("invalid grid bounds, count, or gap");
        int rows = (count + columns - 1) / columns;
        if (horizontalGap * (columns - 1) > width || verticalGap * (rows - 1) > height)
            throw new IllegalArgumentException("gaps exceed grid bounds");
        float cellWidth = (width - horizontalGap * (columns - 1)) / columns;
        float cellHeight = (height - verticalGap * (rows - 1)) / rows;
        if (Float.isNaN(cellWidth) || Float.isInfinite(cellWidth)
                || Float.isNaN(cellHeight) || Float.isInfinite(cellHeight))
            throw new IllegalArgumentException("grid allocation must be finite");
        Rect[] result = new Rect[count];
        for (int i = 0; i < count; i++) {
            result[i] = new Rect(x + (i % columns) * (cellWidth + horizontalGap),
                    y + (i / columns) * (cellHeight + verticalGap), cellWidth, cellHeight);
            validateRect(result[i]);
        }
        return result;
    }

    private static void validateAxis(float extent, int count, float gap) {
        float totalGap = gap * (count - 1);
        if (count <= 0 || extent < 0 || gap < 0 || Float.isNaN(extent)
                || Float.isInfinite(extent) || Float.isNaN(gap) || Float.isInfinite(gap)
                || Float.isNaN(totalGap) || Float.isInfinite(totalGap)
                || (count > 1 && gap > extent / (count - 1)))
            throw new IllegalArgumentException("invalid layout bounds, count, or gap");
    }

    private static void validatePosition(float value, String name) {
        if (Float.isNaN(value) || Float.isInfinite(value))
            throw new IllegalArgumentException("layout " + name + " must be finite");
    }

    private static void validateExtent(float value, String name) {
        if (Float.isNaN(value) || Float.isInfinite(value) || value < 0)
            throw new IllegalArgumentException(name + " must be finite and non-negative");
    }

    private static void validateRect(Rect rect) {
        validatePosition(rect.x, "child x");
        validatePosition(rect.y, "child y");
        validatePosition(rect.width, "child width");
        validatePosition(rect.height, "child height");
    }
}
