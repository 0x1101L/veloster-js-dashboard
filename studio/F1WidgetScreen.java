package com.veloster.dashboard.engine.canvas.screen;
import com.veloster.dashboard.engine.canvas.core.WidgetRenderer;

/** Full-screen synthetic F1 dashboard tree for the independent shared renderer. */
public final class F1WidgetScreen {
    private F1WidgetScreen() {}

    public static WidgetRenderer.Node create() {
        return new WidgetRenderer.Node("container", 0, 0, 1, 1, 0xff10151c, null, null,
            new WidgetRenderer.Node("text", .04f, .07f, .20f, .08f, 0xffa9b5c4, "F1 DASHBOARD", null),
            new WidgetRenderer.Node("gauge", .04f, .20f, .27f, .45f, 0xff17212c, "SPEED", null,
                new WidgetRenderer.Node("text", .08f, .34f, .19f, .10f, 0xfff1f4f8, "120", null),
                new WidgetRenderer.Node("text", .08f, .46f, .19f, .07f, 0xffa9b5c4, "km/h", null)),
            new WidgetRenderer.Node("gauge", .365f, .20f, .27f, .45f, 0xff17212c, "BOOST", null,
                new WidgetRenderer.Node("text", .405f, .34f, .19f, .10f, 0xfff1f4f8, "1.2", null),
                new WidgetRenderer.Node("text", .405f, .46f, .19f, .07f, 0xffa9b5c4, "bar", null)),
            new WidgetRenderer.Node("gauge", .69f, .20f, .27f, .45f, 0xff17212c, "TEMP", null,
                new WidgetRenderer.Node("text", .73f, .34f, .19f, .10f, 0xfff1f4f8, "92", null),
                new WidgetRenderer.Node("text", .73f, .46f, .19f, .07f, 0xffa9b5c4, "°C", null)),
            new WidgetRenderer.Node("rpm", .04f, .70f, .43f, .23f, 0, null, null),
            new WidgetRenderer.Node("gauge", .51f, .70f, .20f, .23f, 0xff17212c, "THROTTLE", null,
                new WidgetRenderer.Node("text", .55f, .78f, .12f, .09f, 0xfff1f4f8, "68 %", null)),
            new WidgetRenderer.Node("gauge", .73f, .70f, .23f, .23f, 0xff17212c, "BRAKE", null,
                new WidgetRenderer.Node("text", .77f, .78f, .15f, .09f, 0xfff1f4f8, "12 %", null)),
            new WidgetRenderer.Node("box", .04f, .10f, .92f, .07f, 0xff17212c, "GEAR", null,
                new WidgetRenderer.Node("text",.82f,.10f,.10f,.07f,0xfff1f4f8,"3",null)),
            new WidgetRenderer.Node("box", .04f, .94f, .92f, .04f, 0xff17212c, "MEDIA", null,
                new WidgetRenderer.Node("text",.55f,.94f,.35f,.04f,0xfff1f4f8,"SAMPLE TRACK",null)));
    }
}
