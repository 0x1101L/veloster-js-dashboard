package com.veloster.dashboard.engine.canvas.plugins;


import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Immutable registry of semantic role plugins. */
public final class WidgetPluginRegistry {
    private final Map<String, WidgetPlugin> plugins;
    public WidgetPluginRegistry(Iterable<WidgetPlugin> entries) {
        if (entries == null) throw new IllegalArgumentException("plugin entries are required");
        Map<String, WidgetPlugin> collected = new LinkedHashMap<String, WidgetPlugin>();
        for (WidgetPlugin plugin : entries) {
            if (plugin == null || plugin.getId() == null || plugin.getId().length() == 0) throw new IllegalArgumentException("plugin and id are required");
            if (collected.containsKey(plugin.getId())) throw new IllegalArgumentException("duplicate widget plugin: " + plugin.getId());
            collected.put(plugin.getId(), plugin);
        }
        plugins = Collections.unmodifiableMap(collected);
    }
    public WidgetPlugin find(String id) { return plugins.get(id); }
    public Map<String, WidgetPlugin> all() { return plugins; }
}
