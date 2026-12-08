package com.veloster.dashboard.view.widget;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Bounded app/host asset decoder and LRU bitmap cache for shared ImageWidget consumers.
 * Decodes byte arrays, local files, or AssetManager paths without coupling the core engine to Android assets.
 */
public final class WidgetAssetLoader {
    public static final String STATUS_NORMAL = "normal";
    public static final String STATUS_MISSING = "missing";
    public static final String STATUS_STALE = "stale";
    private static final int DEFAULT_MAX_ENTRIES = 24;
    private static final int DEFAULT_MAX_BYTES = 2 * 1024 * 1024;
    private static final int DEFAULT_MAX_DIM = 512;

    public static final class LoadedImage {
        public final Bitmap bitmap;
        public final String status;
        public final long revision;

        public LoadedImage(Bitmap bitmap, String status, long revision) {
            this.bitmap = bitmap;
            this.status = status;
            this.revision = revision;
        }
    }

    private final Map<String, Bitmap> cache;
    private final int maxEntries;

    public WidgetAssetLoader() {
        this(DEFAULT_MAX_ENTRIES);
    }

    public WidgetAssetLoader(final int maxEntries) {
        if (maxEntries <= 0) throw new IllegalArgumentException("maxEntries must be positive");
        this.maxEntries = maxEntries;
        this.cache = new LinkedHashMap<String, Bitmap>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, Bitmap> eldest) {
                return size() > WidgetAssetLoader.this.maxEntries;
            }
        };
    }

    public synchronized Bitmap getCached(String key) {
        return key == null ? null : cache.get(key);
    }

    public synchronized void putCached(String key, Bitmap bitmap) {
        if (key != null && bitmap != null) cache.put(key, bitmap);
    }

    public synchronized void clear() {
        cache.clear();
    }

    public synchronized int cacheSize() {
        return cache.size();
    }

    /** Wraps an already-decoded caller bitmap with explicit freshness status. */
    public static LoadedImage fromBitmap(Bitmap bitmap, boolean stale, long revision) {
        if (bitmap == null) {
            return new LoadedImage(null, stale ? STATUS_STALE : STATUS_MISSING, revision);
        }
        return new LoadedImage(bitmap, stale ? STATUS_STALE : STATUS_NORMAL, revision);
    }

    /** Decodes raw encoded image bytes (PNG/JPEG) with bounded dimension downsampling. */
    private static String sha256Hex(byte[] bytes) {
        try {
            byte[] digest=MessageDigest.getInstance("SHA-256").digest(bytes);
            char[] hex="0123456789abcdef".toCharArray();
            StringBuilder out=new StringBuilder(digest.length*2);
            for(byte b:digest){int v=b&255;out.append(hex[v>>>4]).append(hex[v&15]);}
            return out.toString();
        } catch (NoSuchAlgorithmException e) { return Integer.toString(java.util.Arrays.hashCode(bytes)); }
    }

    public Bitmap decodeBytes(String cacheKey, byte[] bytes, int maxDim) {
        if (bytes == null || bytes.length == 0 || bytes.length > DEFAULT_MAX_BYTES) return null;
        String effectiveKey = cacheKey == null ? null : cacheKey + "@" + maxDim + ":" + bytes.length + ":" + sha256Hex(bytes);
        if (effectiveKey != null) {
            Bitmap cached = getCached(effectiveKey);
            if (cached != null) return cached;
        }
        Bitmap decoded = decodeStreamWithSampling(new ByteArrayInputStream(bytes), null, maxDim);
        if (decoded != null && effectiveKey != null) putCached(effectiveKey, decoded);
        return decoded;
    }

    /** Decodes a local file image into a sampled Bitmap with LRU caching. */
    public Bitmap decodeFile(File file, int maxDim) {
        if (file == null || !file.isFile()) return null;
        String key = "file:" + file.getAbsolutePath() + "@" + maxDim + ":" + file.lastModified();
        Bitmap cached = getCached(key);
        if (cached != null) return cached;
        InputStream probe = null;
        InputStream decode = null;
        try {
            probe = new FileInputStream(file);
            int sample = computeSampleSize(probe, maxDim > 0 ? maxDim : DEFAULT_MAX_DIM);
            probe.close();
            probe = null;
            if (sample <= 0) return null;
            decode = new FileInputStream(file);
            Bitmap decoded = decodeStreamWithSample(decode, sample);
            if (decoded != null) putCached(key, decoded);
            return decoded;
        } catch (Exception ignored) {
            return null;
        } finally {
            closeQuietly(probe);
            closeQuietly(decode);
        }
    }

    /** Decodes an asset from Android Context / AssetManager with bounded downsampling and LRU caching. */
    public Bitmap decodeAsset(Context context, String assetPath, int maxDim) {
        if (context == null || assetPath == null || assetPath.length() == 0) return null;
        AssetManager assets = context.getAssets();
        if (assets == null) return null;
        String key = "asset:" + assetPath + "@" + maxDim;
        Bitmap cached = getCached(key);
        if (cached != null) return cached;
        InputStream probe = null;
        InputStream decode = null;
        try {
            probe = assets.open(assetPath);
            if (probe == null) return null;
            int sample = computeSampleSize(probe, maxDim > 0 ? maxDim : DEFAULT_MAX_DIM);
            probe.close();
            probe = null;
            if (sample <= 0) return null;
            decode = assets.open(assetPath);
            if (decode == null) return null;
            Bitmap decoded = decodeStreamWithSample(decode, sample);
            if (decoded != null) putCached(key, decoded);
            return decoded;
        } catch (Exception ignored) {
            return null;
        } finally {
            closeQuietly(probe);
            closeQuietly(decode);
        }
    }

    private static Bitmap decodeStreamWithSampling(ByteArrayInputStream stream, String unused, int maxDim) {
        try {
            int limit = maxDim > 0 ? maxDim : DEFAULT_MAX_DIM;
            int sample = computeSampleSize(stream, limit);
            if (sample <= 0) return null;
            stream.reset();
            return decodeStreamWithSample(stream, sample);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static int computeSampleSize(InputStream stream, int maxDim) {
        try {
            Class<?> factory = Class.forName("android.graphics.BitmapFactory");
            Class<?> optionsType = Class.forName("android.graphics.BitmapFactory$Options");
            Class<?> rectType = findRectClass();
            Method decodeStream = findDecodeStream(factory, optionsType, rectType);
            if (decodeStream == null) return 0;
            Object options = optionsType.getConstructor().newInstance();
            Field justBounds = optionsType.getField("inJustDecodeBounds");
            justBounds.setBoolean(options, true);
            decodeStream.invoke(null, stream, null, options);
            int width = optionsType.getField("outWidth").getInt(options);
            int height = optionsType.getField("outHeight").getInt(options);
            if (width <= 0 || height <= 0 || width > 8192 || height > 8192) return 0;
            int longest = Math.max(width, height);
            int sample = 1;
            while (longest / sample > maxDim) sample *= 2;
            return sample;
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private static Bitmap decodeStreamWithSample(InputStream stream, int sampleSize) {
        try {
            Class<?> factory = Class.forName("android.graphics.BitmapFactory");
            Class<?> optionsType = Class.forName("android.graphics.BitmapFactory$Options");
            Class<?> rectType = findRectClass();
            Method decodeStream = findDecodeStream(factory, optionsType, rectType);
            if (decodeStream == null) return null;
            Object options = optionsType.getConstructor().newInstance();
            optionsType.getField("inJustDecodeBounds").setBoolean(options, false);
            optionsType.getField("inSampleSize").setInt(options, sampleSize);
            return (Bitmap) decodeStream.invoke(null, stream, null, options);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Class<?> findRectClass() {
        try {
            return Class.forName("android.graphics.Rect");
        } catch (Throwable ignored) {
            return Object.class;
        }
    }

    private static Method findDecodeStream(Class<?> factory, Class<?> optionsType, Class<?> rectType) {
        try {
            return factory.getMethod("decodeStream", InputStream.class, rectType, optionsType);
        } catch (NoSuchMethodException ignored) {
            try {
                return factory.getMethod("decodeStream", InputStream.class, Object.class, optionsType);
            } catch (NoSuchMethodException stillIgnored) {
                return null;
            }
        }
    }

    private static void closeQuietly(InputStream stream) {
        if (stream != null) {
            try {
                stream.close();
            } catch (Exception ignored) {
            }
        }
    }
}
