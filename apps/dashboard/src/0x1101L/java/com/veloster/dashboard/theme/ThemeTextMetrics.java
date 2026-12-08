package com.veloster.dashboard.theme;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Most recent logical text sizes drawn in the visible Dashboard frame. */
public final class ThemeTextMetrics {
    private static final Map<String,Float> LAST_DRAWN = new LinkedHashMap<String,Float>();
    private static String lastDrawnElementId;
    private static volatile boolean enabled;

    private ThemeTextMetrics() {}

    public static synchronized void setEnabled(boolean value) {
        enabled=value;
        LAST_DRAWN.clear();
        lastDrawnElementId=null;
    }

    public static void beginFrame() {
        if(!enabled)return;
        synchronized (ThemeTextMetrics.class) { LAST_DRAWN.clear();lastDrawnElementId=null; }
    }

    public static void record(String elementId,float logicalSize) {
        if(!enabled)return;
        if(elementId!=null&&elementId.length()>0&&logicalSize>0
                &&!Float.isNaN(logicalSize)&&!Float.isInfinite(logicalSize)) {
            synchronized (ThemeTextMetrics.class) { LAST_DRAWN.put(elementId,logicalSize);lastDrawnElementId=elementId; }
        }
    }

    public static synchronized String lastDrawnElementId() { return lastDrawnElementId; }

    public static synchronized String consumeDrawnElementId() {
        String elementId=lastDrawnElementId;
        lastDrawnElementId=null;
        return elementId;
    }

    public static synchronized Float lastDrawn(String elementId) {
        return LAST_DRAWN.get(elementId);
    }

    public static synchronized Map<String,Float> snapshot() {
        return Collections.unmodifiableMap(new LinkedHashMap<String,Float>(LAST_DRAWN));
    }
}
