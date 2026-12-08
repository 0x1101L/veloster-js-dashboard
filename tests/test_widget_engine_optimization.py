"""Focused host-side checks for widget material, style extensions, and Paint isolation."""
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tests"))


class WidgetEngineOptimizationTests(unittest.TestCase):
    def test_engine_does_not_use_clip_path(self):
        for source in (ROOT / "engines/widget_canvas/src").rglob("*.java"):
            self.assertNotIn("clipPath", source.read_text(encoding="utf-8"), str(source))

    def test_blur_style_extensions_and_all_role_state_isolation(self):
        import graphics_test_support
        from test_quick_entry_runtime import java_tools

        java, javac = java_tools()
        with tempfile.TemporaryDirectory(prefix="widget-optimization-") as folder:
            out = Path(folder)
            sources = []
            for name, body in graphics_test_support.GRAPHICS.items():
                body = body.replace(
                    "elementId=com.veloster.dashboard.theme.ThemeTextMetrics.consumeDrawnElementId();",
                    "elementId=null;",
                )
                path = out / "android/graphics" / (name + ".java")
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text("package android.graphics;\n" + body, encoding="utf-8")
                sources.append(path)
            assets = out / "android/content/res/AssetManager.java"
            assets.parent.mkdir(parents=True)
            assets.write_text(
                "package android.content.res; public class AssetManager { public java.io.InputStream open(String p) throws java.io.IOException { return null; } }",
                encoding="utf-8",
            )
            sources.append(assets)
            engine = ROOT / "engines/widget_canvas/src/com/veloster/dashboard/engine/canvas"
            sources.extend(engine.rglob("*.java"))
            harness = out / "OptimizationTest.java"
            harness.write_text(
                '''import android.graphics.*;
import com.veloster.dashboard.engine.canvas.tree.WidgetNode; import com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine; import com.veloster.dashboard.engine.canvas.widget.TextWidget; import com.veloster.dashboard.engine.canvas.widget.GraphSample; import com.veloster.dashboard.engine.canvas.widget.MediaWidget; import com.veloster.dashboard.engine.canvas.widget.ShiftIndicatorWidget; import com.veloster.dashboard.engine.canvas.widget.ImageWidget; import com.veloster.dashboard.engine.canvas.widget.GraphSeries; import com.veloster.dashboard.engine.canvas.widget.BoxWidget; import com.veloster.dashboard.engine.canvas.widget.GaugeWidget; import com.veloster.dashboard.engine.canvas.widget.GraphWidget; import com.veloster.dashboard.engine.canvas.widget.ControlWidget; import com.veloster.dashboard.engine.canvas.style.ShiftIndicatorStyle; import com.veloster.dashboard.engine.canvas.style.ImageStyle; import com.veloster.dashboard.engine.canvas.style.ControlStyle; import com.veloster.dashboard.engine.canvas.style.GraphStyle; import com.veloster.dashboard.engine.canvas.style.GaugeStyle; import com.veloster.dashboard.engine.canvas.style.MediaStyle; import com.veloster.dashboard.engine.canvas.style.WidgetStyle; import com.veloster.dashboard.engine.canvas.material.LiquidGlassMaterial; import com.veloster.dashboard.engine.canvas.material.FlatMaterial;
import com.veloster.dashboard.engine.canvas.tree.WidgetNode;
public class OptimizationTest {
 static class RimCanvas extends Canvas {
  int strokes;
  RimCanvas(){super(32,32);}
  public void drawRoundRect(RectF r,float x,float y,Paint p){if(p.getStyle()==Paint.Style.STROKE)strokes++;super.drawRoundRect(r,x,y,p);}
  public void drawPath(Path path,Paint p){if(p.getStyle()==Paint.Style.STROKE)strokes++;super.drawPath(path,p);}
  public void drawRect(float l,float t,float r,float b,Paint p){if(p.getStyle()==Paint.Style.STROKE)strokes++;super.drawRect(l,t,r,b,p);}
 }
 private static int countColor(Canvas canvas, int w, int h, int target) {
  int count = 0;
  for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) if (canvas.pixel(x, y) == target) count++;
  return count;
 }
 private static void assertSameCanvas(Canvas a, Canvas b, int w, int h) {
  for (int y = 0; y < h; y++) {
   for (int x = 0; x < w; x++) {
    if (a.pixel(x, y) != b.pixel(x, y)) throw new AssertionError("pixel mismatch at " + x + "," + y);
   }
  }
 }
 private static void assertPaintRestored(Paint p, Paint.Style expectedStyle, Paint.Align expectedAlign, Typeface expectedFace) {
  if (p.getStyle() != expectedStyle) throw new AssertionError("Paint.Style leaked: " + p.getStyle());
  if (p.getTextAlign() != expectedAlign) throw new AssertionError("Paint.Align leaked: " + p.getTextAlign());
  if (p.getTypeface() != expectedFace) throw new AssertionError("Paint.Typeface leaked");
 }
 public static void main(String[] args) throws Exception {
  Bitmap backdrop = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888);
  int[] pixels = new int[1024];
  for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) pixels[y * 32 + x] = ((x / 4 + y / 4) % 2 == 0) ? 0xffff0000 : 0xff0000ff;
  backdrop.setPixels(pixels, 0, 32, 0, 0, 32, 32);
  LiquidGlassMaterial glass = new LiquidGlassMaterial();
  glass.setBackdrop(backdrop, 4);
  Canvas c = new Canvas(32, 32);
  glass.drawBox(c, new BoxWidget(0, 0, 32, 32), WidgetStyle.of(0x00000000, 0, 0, 0), new Paint(3));
  int blurred = c.pixel(16, 16);
  if (blurred == pixels[16 * 32 + 16] || blurred == 0) throw new AssertionError("blur must mix checkerboard pattern");
  Canvas again = new Canvas(32, 32);
  glass.drawBox(again, new BoxWidget(0, 0, 32, 32), WidgetStyle.of(0x00000000, 0, 0, 0), new Paint(3));
  if (again.pixel(16, 16) != blurred) throw new AssertionError("cached blur output changed");
  java.lang.reflect.Field cacheField=LiquidGlassMaterial.class.getDeclaredField("cache");
  cacheField.setAccessible(true);
  java.util.Map cache=(java.util.Map)cacheField.get(glass);
  Object radius4=cache.get(Integer.valueOf(4));
  glass.setBackdrop(backdrop, 6);
  glass.drawBox(new Canvas(32,32), new BoxWidget(0,0,32,32), WidgetStyle.of(0,0,0,0), new Paint(3));
  Object radius6=cache.get(Integer.valueOf(6));
  glass.setBackdrop(backdrop, 4);
  Canvas cachedAgain=new Canvas(32,32);
  glass.drawBox(cachedAgain,new BoxWidget(0,0,32,32),WidgetStyle.of(0,0,0,0),new Paint(3));
  if (cache.size()!=2 || radius4!=cache.get(Integer.valueOf(4)) || radius6==null || cachedAgain.pixel(16,16)!=blurred) throw new AssertionError("multi-radius cache");
  glass.setBackdropViewport(64,32); glass.setViewportTransform(4,2,2);
  Canvas viewport=new Canvas(30,30);
  glass.drawBox(viewport,new BoxWidget(2,2,26,26),WidgetStyle.of(0,0,0,0),new Paint(3));
  glass.setBackdropViewport(0,0); glass.setViewportTransform(-2,-9,1);
  Canvas expectedViewport=new Canvas(30,30);
  glass.drawBox(expectedViewport,new BoxWidget(2,2,26,26),WidgetStyle.of(0,0,0,0),new Paint(3));
  assertSameCanvas(viewport,expectedViewport,30,30);
  glass.setViewportTransform(2, 2, 1);
  glass.drawBox(again, new BoxWidget(4, 4, 20, 20), WidgetStyle.of(0x00000000, 0, 0, 8), new Paint(3));
  glass.setViewportTransform(0, 0, 1);
  glass.setBackdrop(null, 4);
  glass.drawBox(c, new BoxWidget(0, 0, 0, 1), WidgetStyle.of(0, 0, 0, 0), new Paint(3));
  glass.drawBox(c, new BoxWidget(0, 0, 1, 1), WidgetStyle.of(0x44ffffff, 0, 0, 4), new Paint(3));

  RimCanvas noRim=new RimCanvas(), withRim=new RimCanvas();
  new LiquidGlassMaterial(false).drawBox(noRim,new BoxWidget(0,0,32,32),WidgetStyle.of(0xff000000,0,0,0),new Paint(3));
  new LiquidGlassMaterial(true).drawBox(withRim,new BoxWidget(0,0,32,32),WidgetStyle.of(0xff000000,0,0,0),new Paint(3));
  if(noRim.strokes!=0 || withRim.strokes==0)throw new AssertionError("optional inner rim");
  LiquidGlassMaterial stretched=new LiquidGlassMaterial(false);stretched.setBackdrop(backdrop,4);
  stretched.setBackdropViewport(1920,720,false);stretched.setViewportTransform(0,0,1);
  stretched.drawBox(new Canvas(50,50),new BoxWidget(0,0,50,50),WidgetStyle.of(0,0,0,0),new Paint(3));
  java.lang.reflect.Field matrixField=LiquidGlassMaterial.class.getDeclaredField("matrix");matrixField.setAccessible(true);
  Object matrix=matrixField.get(stretched);
  java.lang.reflect.Field sx=matrix.getClass().getDeclaredField("sx"), sy=matrix.getClass().getDeclaredField("sy");sx.setAccessible(true);sy.setAccessible(true);
  if(Math.abs(sx.getFloat(matrix)/sy.getFloat(matrix)-1920f/720f)>.001f)throw new AssertionError("viewport stretch matrix");
  Canvas nanCanvas=new Canvas(100,50);
  GraphStyle nanStyle=GraphStyle.of(0xff000000,0xff00ff00,0xff888888,-1,1,2);
  new CanvasWidgetEngine().drawGraph(nanCanvas,new GraphWidget(0,0,100,50,new float[]{Float.NaN,0,1},new float[]{0,0,0},null),nanStyle,new Paint(3));
  if(countColor(nanCanvas,100,50,nanStyle.lineColor)==0)throw new AssertionError("valid samples after NaN");
  Canvas narrow=new Canvas(40,50);
  new CanvasWidgetEngine().drawMedia(narrow,new MediaWidget(0,0,25,50,"title","artist","stale"),MediaStyle.of(0xff000000,0xffffffff,0xff888888,0xff999999,0,8),new Paint(3));
  if(narrow.texts.contains("title")||narrow.texts.contains("artist")||!narrow.texts.contains("STALE"))throw new AssertionError("narrow media overlap");

  GaugeWidget gauge = new GaugeWidget(0, 0, 100, 100, 1, 0, 2, "u", "normal").withFormattedValue("custom");
  Canvas gc = new Canvas(100, 100);
  new CanvasWidgetEngine().drawGauge(gc, gauge, GaugeStyle.dashboard().withDialDecorations(true, true), new Paint(3));
  if (!gc.texts.contains("custom")) throw new AssertionError("custom formattedValue missing");
  Canvas gcNoText = new Canvas(100, 100);
  new CanvasWidgetEngine().drawGauge(gcNoText, gauge, GaugeStyle.dashboard().withShowText(false), new Paint(3));
  if (!gcNoText.texts.isEmpty()) throw new AssertionError("withShowText(false) must suppress gauge value/unit text");
  if (countColor(gcNoText, 100, 100, GaugeStyle.dashboard().valueColor) == 0) throw new AssertionError("withShowText(false) must still draw dial arc");
  if (GaugeStyle.linear().withZeroFraction(.5f).zeroFraction != .5f) throw new AssertionError("zero fraction");
  Canvas bipolarCanvas = new Canvas(100, 50);
  GaugeStyle bipolarStyle = GaugeStyle.of(0xff203040, 0xff00ff88, 0xffffffff, 0xff8899aa, 6f, GaugeStyle.LINEAR)
   .withZeroFraction(0.5f).withShowText(false);
  GaugeWidget bipolarNeg = new GaugeWidget(0, 0, 100, 50, -0.5f, -1f, 1f, "g", "normal");
  new CanvasWidgetEngine().drawGauge(bipolarCanvas, bipolarNeg, bipolarStyle, new Paint(3));
  int barY = Math.round(50 * 0.78f + 3f);
  if (bipolarCanvas.pixel(22, barY) != 0xff203040) throw new AssertionError("expected track left of bipolar -0.5 bar");
  if (bipolarCanvas.pixel(40, barY) != 0xff00ff88) throw new AssertionError("expected fill between 0.25 and 0.50 on bipolar -0.5 bar");
  if (bipolarCanvas.pixel(70, barY) != 0xff203040) throw new AssertionError("expected track right of center on bipolar -0.5 bar");

  Canvas negCanvas = new Canvas(120, 60);
  GraphSeries series = new GraphSeries(new GraphSample[]{
   new GraphSample(0, -0.5f, "normal"), new GraphSample(500, 0.5f, "normal")
  });
  int zeroColor = 0xffff00ff;
  GraphStyle negStyle = GraphStyle.of(0xff223344, 0xff00ff00, 0xff888888, -1f, 1f, 2f).withZeroLineColor(zeroColor);
  new CanvasWidgetEngine().drawGraph(negCanvas, GraphWidget.fromSeries(0, 0, 120, 60, series), negStyle, new Paint(3));
  if (countColor(negCanvas, 120, 60, zeroColor) == 0) throw new AssertionError("zero line must draw when minY < 0 < maxY");

  Canvas single=new Canvas(100,50);
  new CanvasWidgetEngine().drawGraph(single,new GraphWidget(0,0,100,50,new float[]{1},new float[]{0},null),negStyle,new Paint(3));
  if(countColor(single,100,50,negStyle.lineColor)==0) throw new AssertionError("single marker missing");
  Canvas isolated=new Canvas(100,50);
  new CanvasWidgetEngine().drawGraph(isolated,new GraphWidget(0,0,100,50,new float[]{0,1,2},new float[]{0,0,0},new boolean[]{false,true,false}),negStyle,new Paint(3));
  if(countColor(isolated,100,50,negStyle.lineColor)==0) throw new AssertionError("isolated marker missing");
  Canvas mediaCanvas=new Canvas(200,80);
  new CanvasWidgetEngine().drawMedia(mediaCanvas,new MediaWidget(0,0,200,80,"A VERY LONG MEDIA TITLE THAT MUST SHRINK", "A LONG ARTIST NAME", "stale"),MediaStyle.of(0xff000000,0xffffffff,0xff888888,0xff999999,0,8),new Paint(3));
  Canvas.TextDraw title=mediaCanvas.commands.get(0), artist=mediaCanvas.commands.get(1), badge=mediaCanvas.commands.get(2);
  float badgeLeft=badge.x-badge.width/2f;
  if(title.x+title.width>badgeLeft+0.01f || artist.x+artist.width>badgeLeft+0.01f) throw new AssertionError("media text overlaps badge");
  Canvas posCanvas = new Canvas(120, 60);
  GraphSeries posSeries = new GraphSeries(new GraphSample[]{
   new GraphSample(0, 2f, "normal"), new GraphSample(500, 4f, "normal")
  });
  GraphStyle posStyle = GraphStyle.of(0xff223344, 0xff00ff00, 0xff888888, 1f, 5f, 2f).withZeroLineColor(zeroColor);
  new CanvasWidgetEngine().drawGraph(posCanvas, GraphWidget.fromSeries(0, 0, 120, 60, posSeries), posStyle, new Paint(3));
  if (countColor(posCanvas, 120, 60, zeroColor) != 0) throw new AssertionError("zero line must not draw when minY >= 0");

  Paint textPaint = new Paint(3);
  textPaint.setStyle(Paint.Style.STROKE);
  textPaint.setTextAlign(Paint.Align.RIGHT);
  textPaint.setTypeface(Typeface.DEFAULT);
  textPaint.setTextSize(14f);
  Canvas tc = new Canvas(200, 60);
  TextWidget longText = new TextWidget(100, 30, "label", "VERY LONG TELEMETRY LABEL VALUE", 20f)
   .withLayout(Paint.Align.CENTER, true, 40f, null);
  new CanvasWidgetEngine().drawText(tc, longText, WidgetStyle.of(0, 0, 0xffffffff, 0), textPaint);
  if (tc.commands.size() != 1) throw new AssertionError("expected one text draw");
  Canvas.TextDraw cmd = tc.commands.get(0);
  if (cmd.size >= 20f || cmd.type != Typeface.DEFAULT_BOLD) throw new AssertionError("expected shrunk bold text: size=" + cmd.size);
  assertPaintRestored(textPaint, Paint.Style.STROKE, Paint.Align.RIGHT, Typeface.DEFAULT);

  Bitmap art = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888);
  art.setPixels(new int[256], 0, 16, 0, 0, 16, 16);
  WidgetNode root = WidgetNode.of("box", new BoxWidget(0, 0, 400, 240), WidgetStyle.of(0xff10141c, 0xff2b3544, 0xffffffff, 10f),
   WidgetNode.of("text", new TextWidget(20, 30, "title", "DASHBOARD HEADER", 18f).withLayout(Paint.Align.CENTER, true, 120f, null), WidgetStyle.of(0, 0, 0xffffffff, 0)),
   WidgetNode.gauge(new GaugeWidget(10, 40, 120, 90, 3500f, 0f, 8000f, "RPM", "normal").withFormattedValue("3500"), GaugeStyle.dashboard().withDialDecorations(true, true)),
   WidgetNode.graph(GraphWidget.fromSeries(140, 40, 140, 90, series), negStyle),
   WidgetNode.image(new ImageWidget(art, 290, 40, 80, 60, "normal"), ImageStyle.of(0xff18202c, 0x80202630, 8f, ImageStyle.Fit.COVER)),
   WidgetNode.control(new ControlWidget(10, 150, 90, 40, "PIT", "pit", true, false, false), ControlStyle.of(0xff202833, 0xff354254, 0xff445566, 0xffffffff, 0xff161a20, 0xff667788, 8f, 16f)),
   WidgetNode.media(new MediaWidget(110, 150, 160, 60, "Track One", "Artist", "playing"), MediaStyle.of(0xff141923, 0xffffffff, 0xff8899aa, 0x80202630, 8f, 10f)),
   WidgetNode.shiftIndicator(new ShiftIndicatorWidget(280, 150, 100, 60, 10, true, false, 6800, true), ShiftIndicatorStyle.dashboard())
  );
  CanvasWidgetEngine sharedEngine = new CanvasWidgetEngine(new FlatMaterial());
  Canvas pass1 = new Canvas(400, 240);
  Canvas pass2 = new Canvas(400, 240);
  Paint sharedPaint = new Paint(3);
  sharedPaint.setStyle(Paint.Style.STROKE);
  sharedPaint.setTextAlign(Paint.Align.RIGHT);
  sharedPaint.setTypeface(Typeface.DEFAULT);
  sharedPaint.setColor(0xff123456); sharedPaint.setStrokeWidth(3.5f); sharedPaint.setTextSize(17f);
  for (WidgetNode child : root.children) {
   sharedEngine.drawTree(new Canvas(400,240),child,sharedPaint);
   assertPaintRestored(sharedPaint,Paint.Style.STROKE,Paint.Align.RIGHT,Typeface.DEFAULT);
   if(sharedPaint.getColor()!=0xff123456 || sharedPaint.getStrokeWidth()!=3.5f || sharedPaint.getTextSize()!=17f) throw new AssertionError("Paint leaked for "+child.role);
  }
  sharedEngine.drawTree(pass1, root, sharedPaint);
  assertPaintRestored(sharedPaint, Paint.Style.STROKE, Paint.Align.RIGHT, Typeface.DEFAULT);
  if(sharedPaint.getColor()!=0xff123456 || sharedPaint.getStrokeWidth()!=3.5f || sharedPaint.getTextSize()!=17f) throw new AssertionError("Paint leaked for tree");
  sharedEngine.drawTree(pass2, root, sharedPaint);
  assertPaintRestored(sharedPaint, Paint.Style.STROKE, Paint.Align.RIGHT, Typeface.DEFAULT);
  if(sharedPaint.getColor()!=0xff123456 || sharedPaint.getStrokeWidth()!=3.5f || sharedPaint.getTextSize()!=17f) throw new AssertionError("Paint leaked for tree");
  assertSameCanvas(pass1, pass2, 400, 240);
 }
}''',
                encoding="utf-8",
            )
            sources.append(harness)
            subprocess.run([javac, "-encoding", "UTF-8", "-d", folder, *map(str, sources)], check=True, timeout=60)
            result = subprocess.run([java, "-Djava.awt.headless=true", "-cp", folder, "OptimizationTest"], capture_output=True, text=True, timeout=30)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
