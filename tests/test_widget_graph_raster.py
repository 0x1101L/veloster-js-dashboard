"""Raster-level host checks for graph clipping on the Java2D Canvas double."""
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ENGINE = ROOT / "engines/widget_canvas/src/com/veloster/dashboard/engine/canvas"


class WidgetGraphRasterTests(unittest.TestCase):
    def test_fixed_window_crossing_is_raster_clipped_and_canvas_clip_is_restored(self):
        import sys
        sys.path.insert(0, str(ROOT / "tests"))
        import graphics_test_support
        from test_quick_entry_runtime import java_tools

        java, javac = java_tools()
        with tempfile.TemporaryDirectory(prefix="widget-graph-raster-") as folder:
            out = Path(folder)
            sources = []
            graphics = out / "android/graphics"
            graphics.mkdir(parents=True)
            for name, body in graphics_test_support.GRAPHICS.items():
                path = graphics / (name + ".java")
                path.write_text("package android.graphics;\n" + body, encoding="utf-8")
                sources.append(path)
            assets = out / "android/content/res/AssetManager.java"
            assets.parent.mkdir(parents=True)
            assets.write_text("package android.content.res; public class AssetManager { public java.io.InputStream open(String p) throws java.io.IOException { return null; } }", encoding="utf-8")
            sources.append(assets)
            metrics = out / "com/veloster/dashboard/theme/ThemeTextMetrics.java"
            metrics.parent.mkdir(parents=True)
            metrics.write_text("package com.veloster.dashboard.theme; public final class ThemeTextMetrics { public static String consumeDrawnElementId(){return null;} }", encoding="utf-8")
            sources.append(metrics)
            sources.extend(next(ENGINE.rglob(name + ".java")) for name in (
                "GraphSample", "GraphSeries", "GraphWidget", "GraphStyle",
                "ImageStyle", "ImageWidget", "ControlStyle", "ControlWidget",
                "ControlWidgetRenderer", "ControlActionRouter", "MediaWidget",
                "MediaStyle", "MediaWidgetRenderer", "ShiftIndicatorWidget",
                "ShiftIndicatorStyle", "MaterialSurfaceTokens", "LiquidGlassOptics", "WidgetMaterial", "CornerShape", "ShapePathBuilder", "InteractiveMaterial", "WidgetMotion", "InteractionFeedback", "WidgetInteractionController", "WidgetTransitionState", "FlatMaterial",
                "WidgetStyle", "GaugeStyle", "GaugeWidget", "BoxWidget",
                "TextWidget", "CanvasWidgetEngine"))
            plugins = ENGINE / "plugins"
            sources.extend(plugins / (name + ".java") for name in (
                "WidgetPlugin", "GraphWidgetPlugin", "BoxWidgetPlugin",
                "TextWidgetPlugin", "GaugeWidgetPlugin", "ImageWidgetPlugin",
                "ControlWidgetPlugin", "MediaWidgetPlugin",
                "ShiftIndicatorWidgetPlugin", "WidgetPluginRegistry",
                "WidgetPluginLoader"))
            sources.append(ENGINE / "tree/WidgetNode.java")
            harness = out / "GraphRasterClipTest.java"
            harness.write_text('''import android.graphics.*;import com.veloster.dashboard.engine.canvas.tree.WidgetNode; import com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine; import com.veloster.dashboard.engine.canvas.widget.GraphSample; import com.veloster.dashboard.engine.canvas.widget.GraphSeries; import com.veloster.dashboard.engine.canvas.widget.BoxWidget; import com.veloster.dashboard.engine.canvas.widget.GraphWidget; import com.veloster.dashboard.engine.canvas.style.GraphStyle; import com.veloster.dashboard.engine.canvas.style.WidgetStyle;import com.veloster.dashboard.engine.canvas.tree.WidgetNode;
public final class GraphRasterClipTest {
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 public static void main(String[] args){
  Bitmap bitmap=Bitmap.createBitmap(120,80,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(bitmap);
  Paint paint=new Paint(3);canvas.drawColor(0xff000000);
  GraphWidget graph=GraphWidget.fromWindowSeries(10,10,100,50,100000,60000,
    new GraphSeries(new GraphSample[]{new GraphSample(39000,0,"normal"),new GraphSample(41000,10,"normal")}));
  new CanvasWidgetEngine().drawTree(canvas,WidgetNode.graph(graph,
    GraphStyle.of(0xff111111,0xff00ff00,0xff555555,0,10,2)),paint);
  int[] pixels=new int[120*80];bitmap.getPixels(pixels,0,120,0,0,120,80);
  check(pixels[35*120+10]==0xff00ff00,"independently expected boundary crossing value 5 must rasterize in the distinct green line color");
  check(pixels[35*120+8]==0xff000000,"segment must not leak left of plot boundary");
  new CanvasWidgetEngine().drawTree(canvas,WidgetNode.of("box",new BoxWidget(2,2,4,4),
    WidgetStyle.of(0xffff0000,0xffff0000,0,0)),paint);
  bitmap.getPixels(pixels,0,120,0,0,120,80);
  check(pixels[3*120+3]==0xffff0000,"canvas clip must be restored for later surrounding content");
  System.out.println("PASS graph raster boundary crossing, outside exclusion, and clip restoration");
 }
}''', encoding="utf-8")
            sources.append(harness)
            compiled = subprocess.run([javac, "-encoding", "UTF-8", "-d", folder,
                                       *map(str, sources)], capture_output=True,
                                      text=True, timeout=60)
            self.assertEqual(compiled.returncode, 0, compiled.stdout + compiled.stderr)
            result = subprocess.run([java, "-Djava.awt.headless=true", "-cp", folder,
                                     "GraphRasterClipTest"], capture_output=True,
                                    text=True, timeout=30)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn("PASS graph raster boundary crossing", result.stdout)


if __name__ == "__main__":
    unittest.main()
