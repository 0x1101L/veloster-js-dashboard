package com.veloster.dashboard.engine.screen;

import java.io.IOException;

public interface ScreenAssetSource {
    boolean exists(String relativePath);
    String readText(String relativePath) throws IOException;

    public static final class Paths {
        private Paths() { }
        public static String validate(String path) {
            if (path == null || path.length() == 0 || path.charAt(0) == '/' || path.indexOf('\\') >= 0)
                throw new IllegalArgumentException("invalid relative path");
            String[] parts = path.split("/", -1);
            for (String part : parts) {
                if (part.length() == 0 || part.equals("..") || part.equals(".")) throw new IllegalArgumentException("invalid path segment");
                for (int i = 0; i < part.length(); i++) if (part.charAt(i) < 32 || part.charAt(i) == 127) throw new IllegalArgumentException("invalid path character");
            }
            return path;
        }
    }
}
