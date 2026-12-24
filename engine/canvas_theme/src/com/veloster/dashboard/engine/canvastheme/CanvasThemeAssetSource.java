package com.veloster.dashboard.engine.canvastheme;

import java.io.IOException;

public interface CanvasThemeAssetSource {
    boolean exists(String relativePath);
    String readText(String relativePath) throws IOException;

    public static final class Paths {
        private Paths() {}
        public static String requireRelative(String path) {
            if (path == null || path.length() == 0 || path.charAt(0) == '/' || path.indexOf('\\') >= 0)
                throw new IllegalArgumentException("invalid relative path: " + path);
            for (int i = 0; i < path.length(); i++) {
                char c = path.charAt(i);
                if (c < 0x20 || c == 0x7f) throw new IllegalArgumentException("control character in path");
            }
            String[] segments = path.split("/", -1);
            for (String segment : segments) {
                if (segment.length() == 0 || "..".equals(segment))
                    throw new IllegalArgumentException("invalid path segment: " + path);
            }
            return path;
        }
    }
}
