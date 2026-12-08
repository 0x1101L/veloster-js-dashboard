package com.veloster.dashboard.engine.canvas.screen;
import com.veloster.dashboard.engine.canvas.core.WidgetFrame;
import com.veloster.dashboard.engine.canvas.core.WidgetRenderer;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import java.io.FileOutputStream;
import java.lang.reflect.Method;

/** Host Layout Studio preview entry point using the shared app renderer and fixed sample input. */
public final class WidgetStudioPreview {
    private WidgetStudioPreview() {}

    public static void main(String[] args) throws Exception {
        int width = 800, height = 480;
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        WidgetFrame frame = new WidgetFrame(width, height, 1000, 1100, 6420, "normal",
                "Synthetic track", "sample-album-art");
        new WidgetRenderer().draw(canvas, frame, F1WidgetScreen.create(), new Paint(3));
        String output = args.length == 0 ? "widget-f1.png" : args[0];
        writeCanvasPng(canvas, bitmap, output);
    }

    public static void writeCanvasPng(Canvas canvas, Bitmap bitmap, String output) throws Exception {
        try {
            Method hostWrite = canvas.getClass().getMethod("write", String.class);
            hostWrite.invoke(canvas, output);
            return;
        } catch (NoSuchMethodException ignored) {
        }
        Class<?> formatClass = Class.forName("android.graphics.Bitmap$CompressFormat");
        Object pngFormat = formatClass.getField("PNG").get(null);
        Method compress = bitmap.getClass().getMethod("compress",
                formatClass, int.class, java.io.OutputStream.class);
        FileOutputStream stream = new FileOutputStream(output);
        try {
            compress.invoke(bitmap, pngFormat, Integer.valueOf(100), stream);
        } finally {
            stream.close();
        }
    }
}
