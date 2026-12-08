package com.veloster.dashboard.engine.canvas.material;
import com.veloster.dashboard.engine.canvas.style.WidgetStyle;
import com.veloster.dashboard.engine.canvas.widget.BoxWidget;

import android.graphics.Canvas;
import android.graphics.Paint;

/** Injectable material behavior; widget role code remains material-independent. */
public interface WidgetMaterial {
    void drawBox(Canvas canvas, BoxWidget box, WidgetStyle style, Paint paint);
}
