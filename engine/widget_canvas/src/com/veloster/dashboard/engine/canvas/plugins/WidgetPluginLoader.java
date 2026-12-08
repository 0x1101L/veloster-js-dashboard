package com.veloster.dashboard.engine.canvas.plugins;


import java.util.ArrayList;
import java.util.List;
import com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine;
import com.veloster.dashboard.engine.canvas.material.FlatMaterial;

/** Deterministic registration for the engine's semantic role plugins. */
public final class WidgetPluginLoader {
    private WidgetPluginLoader() { }
    public static WidgetPluginRegistry loadBuiltIns() {
        CanvasWidgetEngine engine = new CanvasWidgetEngine(new FlatMaterial());
        return engine.plugins();
    }
    public static WidgetPluginRegistry loadBuiltIns(CanvasWidgetEngine engine) {
        if (engine == null) throw new IllegalArgumentException("engine is required");
        List<WidgetPlugin> plugins = new ArrayList<WidgetPlugin>();
        plugins.add(new BoxWidgetPlugin(engine));
        plugins.add(new TextWidgetPlugin(engine));
        plugins.add(new GaugeWidgetPlugin(engine));
        plugins.add(new GraphWidgetPlugin());
        plugins.add(new ImageWidgetPlugin());
        plugins.add(new ControlWidgetPlugin());
        plugins.add(new MediaWidgetPlugin());
        plugins.add(new ShiftIndicatorWidgetPlugin());
        return new WidgetPluginRegistry(plugins);
    }
}
