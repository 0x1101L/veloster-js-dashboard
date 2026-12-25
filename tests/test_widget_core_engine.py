"""Host contract tests for isolated widget core engines."""
import subprocess
import tempfile
import unittest
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tests"))


def replace_once(source, anchor, replacement):
    count = source.count(anchor)
    if count != 1:
        raise AssertionError("fixture anchor must occur exactly once; found " + str(count))
    return source.replace(anchor, replacement, 1)


class WidgetCoreEngineTests(unittest.TestCase):
    def test_box_materials_clamp_corner_radius_to_widget_bounds(self):
        import graphics_test_support
        from test_quick_entry_runtime import java_tools

        java, javac = java_tools()
        with tempfile.TemporaryDirectory(prefix="widget-flat-radius-") as folder:
            out = Path(folder)
            sources = []
            for name, body in graphics_test_support.GRAPHICS.items():
                if name == "Canvas":
                    body = body.replace("elementId=com.veloster.dashboard.theme.ThemeTextMetrics.consumeDrawnElementId();", "elementId=null;")
                path = out / "android/graphics" / (name + ".java")
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text("package android.graphics;\n" + body, encoding="utf-8")
                sources.append(path)
            for relative, body in {
                    "android/content/res/AssetManager.java": "package android.content.res; public class AssetManager { public java.io.InputStream open(String p) throws java.io.IOException { return null; } }",
                    "com/veloster/dashboard/theme/ThemeTextMetrics.java": "package com.veloster.dashboard.theme; public final class ThemeTextMetrics { public static String consumeDrawnElementId(){ return null; } }",
            }.items():
                path = out / relative
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(body, encoding="utf-8")
                sources.append(path)
            engine = ROOT / "engine/widget_canvas/src/com/veloster/dashboard/engine/canvas"
            sources.extend(next(engine.rglob(name + ".java")) for name in
                           ("WidgetMaterial", "CornerShape", "ShapePathBuilder", "InteractiveMaterial", "WidgetMotion", "InteractionFeedback", "WidgetInteractionController", "WidgetTransitionState", "FlatMaterial", "MaterialSurfaceTokens", "LiquidGlassOptics", "MaterialAutoMaterial", "WidgetStyle", "BoxWidget"))
            harness = out / "MaterialAutoRadiusContractTest.java"
            harness.write_text('''import android.graphics.*;
import com.veloster.dashboard.engine.canvas.widget.BoxWidget; import com.veloster.dashboard.engine.canvas.style.WidgetStyle; import com.veloster.dashboard.engine.canvas.material.MaterialAutoMaterial;
public final class MaterialAutoRadiusContractTest {
 public static void main(String[] args){
  Bitmap bitmap=Bitmap.createBitmap(20,10,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(bitmap);
  new MaterialAutoMaterial().drawBox(canvas,new BoxWidget(0,0,20,10),WidgetStyle.of(0xff123456,0,50,0),new Paint(3));
  if(canvas.pixel(0,0)!=0||canvas.pixel(5,0)==0)throw new AssertionError("radius must be bounded by half the shorter edge");
  System.out.println("PASS: Material Auto radius is clamped to half the shorter edge");
 }
}''', encoding="utf-8")
            sources.append(harness)
            subprocess.run([javac, "-encoding", "UTF-8", "-d", folder, *map(str, sources)], check=True, timeout=60)
            result = subprocess.run([java, "-Djava.awt.headless=true", "-cp", folder,
                                     "MaterialAutoRadiusContractTest"], capture_output=True, text=True, timeout=30)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn("PASS:", result.stdout)

    def test_arc_gauge_values_status_and_pixel_contract(self):
        import graphics_test_support
        from test_quick_entry_runtime import java_tools

        java, javac = java_tools()
        with tempfile.TemporaryDirectory(prefix="widget-gauge-pixels-") as folder:
            out = Path(folder)
            graphics = out / "android/graphics"
            graphics.mkdir(parents=True)
            sources = []
            arc_calls = out / "com/veloster/dashboard/engine/canvas/plugins/ArcCalls.java"
            arc_calls.parent.mkdir(parents=True)
            arc_calls.write_text("package com.veloster.dashboard.engine.canvas.plugins; public final class ArcCalls { public static java.util.List<float[]> calls = new java.util.ArrayList<float[]>(); }", encoding="utf-8")
            sources.append(arc_calls)
            text_calls = out / "com/veloster/dashboard/engine/canvas/plugins/TextCalls.java"
            text_calls.write_text("package com.veloster.dashboard.engine.canvas.plugins; public final class TextCalls { public static java.util.List<String[]> calls = new java.util.ArrayList<String[]>(); }", encoding="utf-8")
            sources.append(text_calls)
            bar_calls = out / "com/veloster/dashboard/engine/canvas/plugins/BarCalls.java"
            bar_calls.write_text("package com.veloster.dashboard.engine.canvas.plugins; public final class BarCalls { public static java.util.List<float[]> calls = new java.util.ArrayList<float[]>(); }", encoding="utf-8")
            sources.append(bar_calls)
            for name, body in graphics_test_support.GRAPHICS.items():
                if name == "Canvas":
                    body = replace_once(body,
                        "public void drawArc(RectF r,float start,float sweep,boolean center,Paint p){shape(",
                        "public void drawArc(RectF r,float start,float sweep,boolean center,Paint p){com.veloster.dashboard.engine.canvas.plugins.ArcCalls.calls.add(new float[]{p.color,p.width,start,sweep});shape(")
                    body = replace_once(body,
                        "public void drawText(String s,float x,float y,Paint p){texts.add(s);commands.add(new TextDraw(s,x,y,p,g.getTransform()));",
                        "public void drawText(String s,float x,float y,Paint p){texts.add(s);commands.add(new TextDraw(s,x,y,p,g.getTransform()));com.veloster.dashboard.engine.canvas.plugins.TextCalls.calls.add(new String[]{s,Integer.toString(p.color),Integer.toString(p.align.ordinal())});")
                    body = replace_once(body,
                        "public void drawRoundRect(RectF r,float rx,float ry,Paint p){shape(new java.awt.geom.RoundRectangle2D.Float(",
                        "public void drawRoundRect(RectF r,float rx,float ry,Paint p){com.veloster.dashboard.engine.canvas.plugins.BarCalls.calls.add(new float[]{r.l,r.t,r.r,r.b,rx,p.color});shape(new java.awt.geom.RoundRectangle2D.Float(")
                    body = replace_once(body,
                        "elementId=com.veloster.dashboard.theme.ThemeTextMetrics.consumeDrawnElementId();",
                        "elementId=null;")
                    path = graphics / "Canvas.java"
                    path.write_text("package android.graphics;\n" + body, encoding="utf-8")
                    sources.append(path)
                    continue
                path = graphics / (name + ".java")
                path.write_text("package android.graphics;\n" + body, encoding="utf-8")
                sources.append(path)
            assets = out / "android/content/res/AssetManager.java"
            assets.parent.mkdir(parents=True)
            assets.write_text("package android.content.res; public class AssetManager { public java.io.InputStream open(String p) throws java.io.IOException { return null; } }", encoding="utf-8")
            sources.append(assets)
            metrics = out / "com/veloster/dashboard/theme/ThemeTextMetrics.java"
            metrics.parent.mkdir(parents=True)
            metrics.write_text("package com.veloster.dashboard.theme; public final class ThemeTextMetrics { public static String consumeDrawnElementId(){ return null; } }", encoding="utf-8")
            sources.append(metrics)

            engine = ROOT / "engine/widget_canvas/src/com/veloster/dashboard/engine/canvas"
            sources.append(engine / "tree/WidgetNode.java")
            plugin_dir = engine / "plugins"
            sources.extend(next(engine.rglob(name + ".java")) for name in
                           ("WidgetMaterial", "CornerShape", "ShapePathBuilder", "InteractiveMaterial", "WidgetMotion", "InteractionFeedback", "WidgetInteractionController", "WidgetTransitionState", "FlatMaterial", "MaterialSurfaceTokens", "LiquidGlassOptics", "MaterialAutoMaterial",
                            "LiquidGlassMaterial", "WidgetStyle", "GaugeStyle", "GaugeWidget", "GraphSample", "GraphSeries", "GraphWidget", "GraphStyle", "ImageStyle", "ImageWidget", "ControlStyle", "ControlWidget", "ControlWidgetRenderer", "ControlActionRouter", "MediaWidget", "MediaStyle", "MediaWidgetRenderer", "ShiftIndicatorWidget", "ShiftIndicatorStyle", "BoxWidget", "TextWidget", "CanvasWidgetEngine"))
            sources.extend(plugin_dir / (name + ".java") for name in
                           ("WidgetPlugin", "BoxWidgetPlugin", "TextWidgetPlugin", "GaugeWidgetPlugin", "GraphWidgetPlugin", "ImageWidgetPlugin", "ControlWidgetPlugin", "MediaWidgetPlugin", "ShiftIndicatorWidgetPlugin", "WidgetPluginRegistry", "WidgetPluginLoader"))

            harness = out / "GaugePixelContractTest.java"
            harness.write_text('''import android.graphics.*;
import com.veloster.dashboard.engine.canvas.tree.WidgetNode; import com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine; import com.veloster.dashboard.engine.canvas.widget.GaugeWidget; import com.veloster.dashboard.engine.canvas.style.GaugeStyle; import com.veloster.dashboard.engine.canvas.material.FlatMaterial;
import com.veloster.dashboard.engine.canvas.plugins.*;
import com.veloster.dashboard.engine.canvas.tree.WidgetNode;
public final class GaugePixelContractTest {
 static WidgetNode tree(float value,float min,float max,String unit,String status) {
  GaugeWidget gauge=new GaugeWidget(16,12,128,104,value,min,max,unit,status);
  return WidgetNode.gauge(gauge,GaugeStyle.dashboard());
 }
 static float[][] commands(float value,String status) {
  ArcCalls.calls.clear();Canvas canvas=new Canvas(160,140);Paint paint=new Paint(3);
  CanvasWidgetEngine engine=new CanvasWidgetEngine(new FlatMaterial());
  engine.drawTree(canvas,tree(value,0,8000,"rpm",status),paint);
  return ArcCalls.calls.toArray(new float[ArcCalls.calls.size()][]);
 }
 static java.util.List<String[]> text(String status) {
  ArcCalls.calls.clear();TextCalls.calls.clear();Canvas canvas=new Canvas(160,140);Paint paint=new Paint(3);
  CanvasWidgetEngine engine=new CanvasWidgetEngine(new FlatMaterial());
  engine.drawTree(canvas,tree(123.4f,0,8000,"rpm",status),paint);
  return new java.util.ArrayList<String[]>(TextCalls.calls);
 }
 static BarCallsResult linear(float value,String status) {
  BarCalls.calls.clear();ArcCalls.calls.clear();TextCalls.calls.clear();Canvas canvas=new Canvas(160,140);
  CanvasWidgetEngine engine=new CanvasWidgetEngine(new FlatMaterial());
  engine.drawTree(canvas,WidgetNode.gauge(new GaugeWidget(16,12,128,104,value,0,8000,"rpm",status),GaugeStyle.linear()),new Paint(3));
  return new BarCallsResult(BarCalls.calls.toArray(new float[BarCalls.calls.size()][]),ArcCalls.calls.size(),new java.util.ArrayList<String[]>(TextCalls.calls));
 }
 static final class BarCallsResult { final float[][] bars;final int arcs;final java.util.List<String[]> texts;BarCallsResult(float[][] b,int a,java.util.List<String[]> t){bars=b;arcs=a;texts=t;} }
 static void sameClamp(float[][] a,float[][] b) {
  if(a.length!=b.length)throw new AssertionError("arc count differs");
  for(int i=0;i<a.length;i++)if(a[i][0]!=b[i][0]||a[i][1]!=b[i][1]||a[i][2]!=b[i][2]||a[i][3]!=b[i][3])throw new AssertionError("clamped arc differs");
 }
 public static void main(String[] args) {
  float[][] min=commands(0,"normal"),below=commands(-500,"normal"),max=commands(8000,"normal"),above=commands(8500,"normal");
  sameClamp(min,below);sameClamp(max,above);
  if(commands(2000,"normal").length!=2||commands(6000,"normal").length!=2)throw new AssertionError("expected track and value arcs");
  if(commands(2000,"normal")[1][3]==commands(6000,"normal")[1][3])throw new AssertionError("normal values have equal sweep");
  if(min[1][3]==max[1][3])throw new AssertionError("minimum and maximum have equal sweep");
  for(float v:new float[]{-270,0,270}){
   ArcCalls.calls.clear();
   new CanvasWidgetEngine(new FlatMaterial()).drawGauge(new Canvas(160,140),new GaugeWidget(16,12,128,104,v,-540,540,"","normal"),GaugeStyle.dashboard().withZeroFraction(.5f),new Paint(3));
   float[] fill=ArcCalls.calls.get(1);
   if(Math.abs(fill[2]-(v<0?210:270))>.01f||Math.abs(fill[3]-Math.abs(v)/540*120)>.01f)throw new AssertionError("centred dial must fill from the top: "+v);
  }
  java.util.List<String[]> normal=text("normal"),missing=text("missing"),stale=text("stale");
  if(normal.size()!=2||!"123.4".equals(normal.get(0)[0])||!"rpm".equals(normal.get(1)[0]))throw new AssertionError("normal gauge did not render its exact value and unit");
  if(missing.size()!=2||!"—".equals(missing.get(0)[0])||!"rpm".equals(missing.get(1)[0]))throw new AssertionError("missing gauge output contract differs");
  if(stale.size()!=2||!"STALE".equals(stale.get(0)[0])||!"rpm".equals(stale.get(1)[0]))throw new AssertionError("stale gauge output contract differs");
  if(normal.get(0)[1].equals(missing.get(0)[1])||!missing.get(0)[1].equals(stale.get(0)[1]))throw new AssertionError("normal versus unavailable value colors differ from the renderer contract");
  if(!"1".equals(normal.get(0)[2])||!"1".equals(missing.get(0)[2]))throw new AssertionError("gauge value is not centered");
  if(commands(123,"missing").length!=1||commands(123,"stale").length!=1)throw new AssertionError("invalid status rendered a value arc");
  BarCallsResult linearMin=linear(0,"normal"),linearMid=linear(4000,"normal"),linearMax=linear(8000,"normal"),linearBelow=linear(-50,"normal"),linearAbove=linear(8050,"normal");
  if(linearMin.arcs!=0||linearMin.bars.length!=1||linearMid.bars.length!=2||linearMax.bars.length!=2)throw new AssertionError("linear variant must draw track and in-range value bars via tree dispatch");
  if(linearMid.bars[1][2]<=linearMin.bars[0][0]||linearMax.bars[1][2]<=linearMid.bars[1][2])throw new AssertionError("linear value bar must grow across min/mid/max");
  if(linearBelow.bars.length!=linearMin.bars.length||linearBelow.bars[0][2]!=linearMin.bars[0][2]||linearAbove.bars[1][2]!=linearMax.bars[1][2])throw new AssertionError("linear value bar must clamp at endpoints");
  BarCallsResult linearMissing=linear(4000,"missing"),linearStale=linear(4000,"stale");
  if(linearMissing.bars.length!=1||linearStale.bars.length!=1||linearMissing.arcs!=0||linearStale.arcs!=0)throw new AssertionError("unavailable linear gauge must not draw value bar");
  if(!"—".equals(linearMissing.texts.get(0)[0])||!"STALE".equals(linearStale.texts.get(0)[0]))throw new AssertionError("linear variant must preserve unavailable status labels");
  boolean rejected=false;try{new GaugeWidget(0,0,10,10,1,4,4,"rpm","normal");}catch(IllegalArgumentException expected){rejected=true;}
  if(!rejected)throw new AssertionError("invalid range was accepted");
  System.out.println("PASS: Gauge command clamp, sweep, range and status display contract");
 }
}''', encoding="utf-8")
            sources.append(harness)
            subprocess.run([javac, "-encoding", "UTF-8", "-d", folder, *map(str, sources)], check=True, timeout=60)
            result = subprocess.run([java, "-Djava.awt.headless=true", "-cp", folder,
                                     "GaugePixelContractTest"], capture_output=True, text=True, timeout=30)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn("PASS:", result.stdout)

    def test_material_engines_produce_distinct_box_pixels(self):
        import graphics_test_support
        from test_quick_entry_runtime import java_tools

        java, javac = java_tools()
        with tempfile.TemporaryDirectory(prefix="widget-material-pixels-") as folder:
            out = Path(folder)
            graphics = out / "android/graphics"
            graphics.mkdir(parents=True)
            sources=[]
            for name,body in graphics_test_support.GRAPHICS.items():
                if name == "Canvas":
                    body=body.replace("elementId=com.veloster.dashboard.theme.ThemeTextMetrics.consumeDrawnElementId();", "elementId=null;")
                path=graphics/(name+".java"); path.write_text("package android.graphics;\n"+body,encoding="utf-8"); sources.append(path)
            assets=out/"android/content/res/AssetManager.java"
            assets.parent.mkdir(parents=True)
            assets.write_text("package android.content.res; public class AssetManager { public java.io.InputStream open(String p) throws java.io.IOException { return null; } }",encoding="utf-8")
            sources.append(assets)
            metrics=out/"com/veloster/dashboard/theme/ThemeTextMetrics.java"
            metrics.parent.mkdir(parents=True)
            metrics.write_text("package com.veloster.dashboard.theme; public final class ThemeTextMetrics { public static String consumeDrawnElementId(){ return null; } }",encoding="utf-8")
            sources.append(metrics)
            engine=ROOT/"engine/widget_canvas/src/com/veloster/dashboard/engine/canvas"
            sources.extend(next(engine.rglob(name+".java")) for name in ("WidgetMaterial", "CornerShape", "ShapePathBuilder", "InteractiveMaterial", "WidgetMotion", "InteractionFeedback", "WidgetInteractionController", "WidgetTransitionState","FlatMaterial","MaterialSurfaceTokens","LiquidGlassOptics","MaterialAutoMaterial","LiquidGlassMaterial","WidgetStyle","GaugeStyle","GaugeWidget", "GraphSample", "GraphSeries", "GraphWidget", "GraphStyle","ImageStyle","ImageWidget","ControlStyle","ControlWidget","ControlWidgetRenderer","ControlActionRouter","MediaWidget", "MediaStyle", "MediaWidgetRenderer", "ShiftIndicatorWidget", "ShiftIndicatorStyle", "BoxWidget", "TextWidget", "CanvasWidgetEngine"))
            sources.extend(engine/"plugins"/(name+".java") for name in ("WidgetPlugin","BoxWidgetPlugin","TextWidgetPlugin","GaugeWidgetPlugin","GraphWidgetPlugin","ImageWidgetPlugin","ControlWidgetPlugin","MediaWidgetPlugin","ShiftIndicatorWidgetPlugin","WidgetPluginRegistry","WidgetPluginLoader"))
            sources.append(engine/"tree/WidgetNode.java")
            plugin_dir=engine/"plugins"
            harness=out/"MaterialPixelTest.java"
            harness.write_text('''import android.graphics.*;import com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine; import com.veloster.dashboard.engine.canvas.widget.BoxWidget; import com.veloster.dashboard.engine.canvas.style.WidgetStyle; import com.veloster.dashboard.engine.canvas.material.LiquidGlassMaterial; import com.veloster.dashboard.engine.canvas.material.WidgetMaterial; import com.veloster.dashboard.engine.canvas.material.MaterialAutoMaterial; import com.veloster.dashboard.engine.canvas.material.FlatMaterial;
public final class MaterialPixelTest { public static void main(String[] args){
 int[] flat=draw(new FlatMaterial()),auto=draw(new MaterialAutoMaterial()),glass=draw(new LiquidGlassMaterial());
 if(java.util.Arrays.equals(flat,auto))throw new AssertionError("material auto output equals flat output");
 if(java.util.Arrays.equals(flat,glass))throw new AssertionError("Liquid Glass output equals flat output");
 System.out.println("PASS: flat/material-auto/liquid-glass box pixel outputs differ");
 } static int[] draw(WidgetMaterial material){Bitmap bitmap=Bitmap.createBitmap(64,64,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(bitmap);new CanvasWidgetEngine(material).draw(c,new BoxWidget(8,8,56,56),WidgetStyle.of(0xff4080c0,0xfff0f0f0,10,3),new Paint(3));int[] pixels=new int[4096];bitmap.getPixels(pixels,0,64,0,0,64,64);return pixels;} }''',encoding="utf-8")
            sources.append(harness)
            subprocess.run([javac,"-encoding","UTF-8","-d",folder,*map(str,sources)],check=True,timeout=60)
            result=subprocess.run([java,"-Djava.awt.headless=true","-cp",folder,"MaterialPixelTest"],capture_output=True,text=True,timeout=30)
            self.assertEqual(result.returncode,0,result.stdout+result.stderr)
            self.assertIn("PASS:",result.stdout)

    def test_renderer_inventory_tracks_all_existing_renderer_families(self):
        inventory = ROOT / "docs/widget_renderer_inventory.md"
        self.assertTrue(inventory.is_file(), "renderer role inventory is missing")
        text = inventory.read_text(encoding="utf-8")
        docs_index = (ROOT / "docs/README.md").read_text(encoding="utf-8")
        self.assertIn("[Widget renderer inventory](widget_renderer_inventory.md)", docs_index,
                      "renderer inventory is not discoverable from the docs index")
        for renderer in (
                "ClusterRenderer", "JsClusterRenderer", "OverviewCardRenderer",
                "JsOverviewRenderer", "GaugeRenderer", "JsGaugeRenderer",
                "GraphRenderer", "PerformanceRenderer", "JsPerformanceRenderer",
                "JsDiagnosticsRenderer", "SettingsPageRenderer", "MediaBar",
                "PitRenderer", "JsPitRenderer"):
            self.assertIn(renderer, text, "inventory omits " + renderer)
        for role in ("Box / card", "Text", "Gauge / arc", "Graph / series",
                     "Image / artwork", "Control / button", "Media / state", "Shift indicator"):
            self.assertIn(role, text, "inventory omits semantic role " + role)
        for renderer in ("ClusterRenderer", "JsClusterRenderer", "OverviewCardRenderer",
                         "JsOverviewRenderer", "GaugeRenderer", "JsGaugeRenderer",
                         "GraphRenderer", "PerformanceRenderer", "JsPerformanceRenderer",
                         "JsDiagnosticsRenderer", "SettingsPageRenderer", "MediaBar",
                         "PitRenderer", "JsPitRenderer"):
            row = next((line for line in text.splitlines() if renderer in line), "")
            self.assertIn("미완료", row, "inventory row must state remaining migration/verification: " + renderer)
        for role in ("Box / card", "Text", "Gauge / arc", "Graph / series",
                     "Image / artwork", "Control / button", "Media / state", "Shift indicator"):
            self.assertIn("| " + role + " |", text,
                          "inventory omits role-level implementation/test mapping: " + role)
        self.assertIn("GaugeWidget", text)
        overview_row = next(line for line in text.splitlines() if "OverviewCardRenderer" in line)
        self.assertIn("dashboard.widget.overview.gauge", overview_row)
        self.assertIn("SPEED", overview_row)
        self.assertIn("host", overview_row)
        self.assertIn("미완료", overview_row)
        self.assertIn("ShiftIndicatorWidgetPlugin", text)
        self.assertIn("Graph/time series", text)
        self.assertIn("pixel equality", text)
        self.assertIn("동일 조건", text)

    def test_same_box_role_uses_one_widget_with_style_driven_rendering(self):
        from test_quick_entry_runtime import java_tools

        java, javac = java_tools()
        with tempfile.TemporaryDirectory(prefix="widget-core-engine-") as folder:
            out = Path(folder)
            graphics = out / "android/graphics"
            graphics.mkdir(parents=True)
            stubs = {
                "Bitmap.java": "package android.graphics; public class Bitmap { public enum Config {ARGB_8888} public static Bitmap createBitmap(int w,int h,Config c){return new Bitmap();} public void getPixels(int[] a,int b,int c,int d,int e,int f,int g){} public void setPixels(int[] a,int b,int c,int d,int e,int f,int g){} public int getWidth(){return 20;} public int getHeight(){return 10;} }",
                "Path.java": "package android.graphics; public class Path { public void moveTo(float x,float y){} public void lineTo(float x,float y){} public void cubicTo(float a,float b,float c,float d,float e,float f){} public void close(){} public void addRect(float l,float t,float r,float b,Direction d){} public enum Direction { CW } public void addRoundRect(RectF r,float x,float y,Direction d){} public void reset(){} }",
                "RectF.java": "package android.graphics; public class RectF { public float width(){return right-left;} public float height(){return bottom-top;} public float left,top,right,bottom; public RectF(float l,float t,float r,float b){set(l,t,r,b);} public void set(float l,float t,float r,float b){left=l;top=t;right=r;bottom=b;} }",
                "Paint.java": "package android.graphics; public class Paint { public enum Cap {BUTT,ROUND,SQUARE} public enum Join {MITER,ROUND,BEVEL} public void setStrokeCap(Cap c){} public void setStrokeJoin(Join j){} private Shader shader; public void setShader(Shader s){shader=s;} public Shader getShader(){return shader;} public enum Style { FILL, STROKE } public int color; public Style style=Style.FILL; public float strokeWidth,textSize; public Align align=Align.LEFT; public enum Align {LEFT,CENTER,RIGHT} public Typeface type=Typeface.DEFAULT; public Paint(int flags){} public void setTextAlign(Align a){align=a;} public Align getTextAlign(){return align;} public void setStyle(Style s){style=s;} public void setColor(int c){color=c;} public int getColor(){return color;} public void setStrokeWidth(float w){strokeWidth=w;} public Style getStyle(){return style;} public float getStrokeWidth(){return strokeWidth;} public void setTextSize(float s){textSize=s;} public float getTextSize(){return textSize;} public void setTypeface(Typeface t){type=t;} public Typeface getTypeface(){return type;} public float measureText(String s){return s==null?0:s.length()*textSize*.6f;} public static class FontMetrics { public float ascent,descent; } public FontMetrics getFontMetrics(){FontMetrics m=new FontMetrics();m.ascent=-textSize*.8f;m.descent=textSize*.2f;return m;} }",
                "Canvas.java": "package android.graphics; public class Canvas { public void translate(float x,float y){} public void scale(float x,float y){} public int calls; public int lastColor; public float radius; public String text; public Canvas(int w,int h){} public int save(){return 1;} public void restoreToCount(int n){} public void clipRect(float l,float t,float r,float b){} public void drawRect(float a,float b,float c,float d,Paint p){drawRoundRect(new RectF(a,b,c,d),0,0,p);} public void drawPath(Path p,Paint paint){} public void clipPath(Path p){} public void drawBitmap(Bitmap b,RectF src,RectF dst,Paint p){calls++;lastColor=p.getColor();} public void drawColor(int c){lastColor=c;} public void drawLine(float x,float y,float xx,float yy,Paint p){} public void drawCircle(float x,float y,float r,Paint p){calls++;lastColor=p.getColor();} public void drawArc(RectF r,float start,float sweep,boolean center,Paint p){calls++;} public void drawRoundRect(RectF r,float rx,float ry,Paint p){calls++;lastColor=p.getColor();radius=rx;} public void drawText(String s,float x,float y,Paint p){calls++;text=s;lastColor=p.getColor();} }",
            }
            sources = []
            stubs.update({
                "LinearGradient.java": "package android.graphics; public class LinearGradient extends Shader { public LinearGradient(float a,float b,float c,float d,int e,int f,TileMode t){} }",
                "Shader.java": "package android.graphics; public class Shader { public enum TileMode {CLAMP} }",
                "BitmapShader.java": "package android.graphics; public class BitmapShader extends Shader { public BitmapShader(Bitmap b,TileMode x,TileMode y){} public void setLocalMatrix(Matrix m){} }",
                "Matrix.java": "package android.graphics; public class Matrix { public void setScale(float x,float y){} public boolean postTranslate(float x,float y){return true;} }",
                "Typeface.java": "package android.graphics; public class Typeface { public static final Typeface DEFAULT=new Typeface(), DEFAULT_BOLD=new Typeface(); }",
            })
            for name, body in stubs.items():
                path = graphics / name
                path.write_text(body, encoding="utf-8")
                sources.append(path)
            engine = ROOT / "engine/widget_canvas/src/com/veloster/dashboard/engine/canvas"
            sources.extend(next(engine.rglob(name + ".java")) for name in
                           ("WidgetMaterial", "CornerShape", "ShapePathBuilder", "InteractiveMaterial", "WidgetMotion", "InteractionFeedback", "WidgetInteractionController", "WidgetTransitionState", "FlatMaterial", "MaterialSurfaceTokens", "LiquidGlassOptics", "MaterialAutoMaterial",
                            "LiquidGlassMaterial", "WidgetStyle", "GaugeStyle", "GaugeWidget", "GraphSample", "GraphSeries", "GraphWidget", "GraphStyle", "ImageStyle", "ImageWidget", "ControlStyle", "ControlWidget", "ControlWidgetRenderer", "ControlActionRouter", "MediaWidget", "MediaStyle", "MediaWidgetRenderer", "ShiftIndicatorWidget", "ShiftIndicatorStyle", "BoxWidget", "TextWidget", "CanvasWidgetEngine"))
            sources.append(engine / "tree" / "WidgetNode.java")
            plugin_dir = engine / "plugins"
            sources.extend(plugin_dir / (name + ".java") for name in
                           ("WidgetPlugin", "BoxWidgetPlugin", "TextWidgetPlugin", "GaugeWidgetPlugin", "GraphWidgetPlugin", "ImageWidgetPlugin", "ControlWidgetPlugin", "MediaWidgetPlugin", "ShiftIndicatorWidgetPlugin", "WidgetPluginRegistry", "WidgetPluginLoader"))
            harness = out / "BoxWidgetContractTest.java"
            harness.write_text('''import android.graphics.Canvas;
import android.graphics.Paint;
import com.veloster.dashboard.engine.canvas.widget.BoxWidget;
import com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine;
import com.veloster.dashboard.engine.canvas.style.WidgetStyle;
import com.veloster.dashboard.engine.canvas.plugins.WidgetPlugin;
import com.veloster.dashboard.engine.canvas.plugins.WidgetPluginLoader;
import com.veloster.dashboard.engine.canvas.plugins.WidgetPluginRegistry;
public final class BoxWidgetContractTest {
 public static void main(String[] args) {
  BoxWidget box=new BoxWidget(10,10,50,40);
  CanvasWidgetEngine engine=new CanvasWidgetEngine();
  Canvas flat=new Canvas(80,60), glass=new Canvas(80,60);
  engine.draw(flat,box,WidgetStyle.of(0xff123456,0xffeeeeee,0,0),new Paint(3));
  engine.draw(glass,box,WidgetStyle.of(0x99123456,0xcceeeeee,8,2),new Paint(3));
  if(flat.calls!=1 || glass.calls!=2) throw new AssertionError("box role was not rendered with expected fill/outline");
  if(flat.lastColor==glass.lastColor) throw new AssertionError("style did not change the same box rendering");
  if(flat.radius!=0 || glass.radius!=8) throw new AssertionError("corner radius is not a style property");
  WidgetPluginRegistry registry=WidgetPluginLoader.loadBuiltIns();
  WidgetPlugin plugin=registry.find("box");
  if(plugin==null || !"box".equals(plugin.getId())) throw new AssertionError("box plugin was not registered and loaded");
  Canvas loaded=new Canvas(80,60);
  plugin.drawBox(loaded,box,WidgetStyle.of(0xff123456,0xffeeeeee,4,0),new Paint(3));
  if(loaded.calls!=1 || loaded.radius!=4) throw new AssertionError("loaded plugin did not draw through shared widget engine");
  if(WidgetPluginLoader.loadBuiltIns().find("missing")!=null) throw new AssertionError("unknown plugin should not load");
  Canvas dispatched=new Canvas(80,60);
  engine.draw(dispatched,box,WidgetStyle.of(0xff123456,0xffeeeeee,5,0),new Paint(3));
  if(dispatched.calls!=1 || dispatched.radius!=5) throw new AssertionError("engine did not dispatch through the loaded plugin");
  System.out.println("PASS: one BoxWidget, style-driven appearance, registered plugin load and engine dispatch");
 }
}''', encoding="utf-8")
            sources.append(harness)
            subprocess.run([javac, "-encoding", "UTF-8", "-d", folder, *map(str, sources)], check=True)
            result = subprocess.run([java, "-Djava.awt.headless=true", "-cp", folder,
                                     "BoxWidgetContractTest"], capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn("PASS:", result.stdout)

    def test_renderer_plugins_dispatch_roles_through_material_neutral_engine(self):
        from test_quick_entry_runtime import java_tools

        java, javac = java_tools()
        with tempfile.TemporaryDirectory(prefix="widget-role-engine-") as folder:
            out = Path(folder)
            graphics = out / "android/graphics"
            graphics.mkdir(parents=True)
            stubs = {
                "Bitmap.java": "package android.graphics; public class Bitmap { public enum Config {ARGB_8888} public static Bitmap createBitmap(int w,int h,Config c){return new Bitmap();} public void getPixels(int[] a,int b,int c,int d,int e,int f,int g){} public void setPixels(int[] a,int b,int c,int d,int e,int f,int g){} public int getWidth(){return 20;} public int getHeight(){return 10;} }",
                "Path.java": "package android.graphics; public class Path { public void moveTo(float x,float y){} public void lineTo(float x,float y){} public void cubicTo(float a,float b,float c,float d,float e,float f){} public void close(){} public void addRect(float l,float t,float r,float b,Direction d){} public enum Direction { CW } public void addRoundRect(RectF r,float x,float y,Direction d){} public void reset(){} }",
                "RectF.java": "package android.graphics; public class RectF { public float width(){return right-left;} public float height(){return bottom-top;} public float left,top,right,bottom; public RectF(float l,float t,float r,float b){set(l,t,r,b);} public void set(float l,float t,float r,float b){left=l;top=t;right=r;bottom=b;} }",
                "Paint.java": "package android.graphics; public class Paint { public enum Cap {BUTT,ROUND,SQUARE} public enum Join {MITER,ROUND,BEVEL} public void setStrokeCap(Cap c){} public void setStrokeJoin(Join j){} private Shader shader; public void setShader(Shader s){shader=s;} public Shader getShader(){return shader;} public enum Style { FILL, STROKE } public int color; public Style style=Style.FILL; public float strokeWidth,textSize; public Align align=Align.LEFT; public enum Align {LEFT,CENTER,RIGHT} public Typeface type=Typeface.DEFAULT; public Paint(int flags){} public void setTextAlign(Align a){align=a;} public Align getTextAlign(){return align;} public void setStyle(Style s){style=s;} public void setColor(int c){color=c;} public int getColor(){return color;} public void setStrokeWidth(float w){strokeWidth=w;} public Style getStyle(){return style;} public float getStrokeWidth(){return strokeWidth;} public void setTextSize(float s){textSize=s;} public float getTextSize(){return textSize;} public void setTypeface(Typeface t){type=t;} public Typeface getTypeface(){return type;} public float measureText(String s){return s==null?0:s.length()*textSize*.6f;} public static class FontMetrics { public float ascent,descent; } public FontMetrics getFontMetrics(){FontMetrics m=new FontMetrics();m.ascent=-textSize*.8f;m.descent=textSize*.2f;return m;} }",
                "Canvas.java": "package android.graphics; public class Canvas { public void translate(float x,float y){} public void scale(float x,float y){} public int calls; public int lastColor; public float radius; public String text; public Canvas(int w,int h){} public int save(){return 1;} public void restoreToCount(int n){} public void clipRect(float l,float t,float r,float b){} public void drawRect(float a,float b,float c,float d,Paint p){drawRoundRect(new RectF(a,b,c,d),0,0,p);} public void drawPath(Path p,Paint paint){calls++;lastColor=paint.getColor();} public void clipPath(Path p){} public void drawBitmap(Bitmap b,RectF src,RectF dst,Paint p){calls++;lastColor=p.getColor();} public void drawColor(int c){lastColor=c;} public void drawLine(float x,float y,float xx,float yy,Paint p){} public void drawCircle(float x,float y,float r,Paint p){calls++;lastColor=p.getColor();} public void drawArc(RectF r,float start,float sweep,boolean center,Paint p){calls++;} public void drawRoundRect(RectF r,float rx,float ry,Paint p){calls++;lastColor=p.getColor();radius=rx;} public void drawText(String s,float x,float y,Paint p){calls++;text=s;lastColor=p.getColor();} }",
            }
            sources = []
            stubs.update({
                "LinearGradient.java": "package android.graphics; public class LinearGradient extends Shader { public LinearGradient(float a,float b,float c,float d,int e,int f,TileMode t){} }",
                "Shader.java": "package android.graphics; public class Shader { public enum TileMode {CLAMP} }",
                "BitmapShader.java": "package android.graphics; public class BitmapShader extends Shader { public BitmapShader(Bitmap b,TileMode x,TileMode y){} public void setLocalMatrix(Matrix m){} }",
                "Matrix.java": "package android.graphics; public class Matrix { public void setScale(float x,float y){} public boolean postTranslate(float x,float y){return true;} }",
                "Typeface.java": "package android.graphics; public class Typeface { public static final Typeface DEFAULT=new Typeface(), DEFAULT_BOLD=new Typeface(); }",
            })
            for name, body in stubs.items():
                path = graphics / name
                path.write_text(body, encoding="utf-8")
                sources.append(path)
            engine = ROOT / "engine/widget_canvas/src/com/veloster/dashboard/engine/canvas"
            sources.extend(next(engine.rglob(name + ".java")) for name in
                           ("WidgetMaterial", "CornerShape", "ShapePathBuilder", "InteractiveMaterial", "WidgetMotion", "InteractionFeedback", "WidgetInteractionController", "WidgetTransitionState", "FlatMaterial", "MaterialSurfaceTokens", "LiquidGlassOptics", "MaterialAutoMaterial",
                            "LiquidGlassMaterial", "WidgetStyle", "GaugeStyle", "GaugeWidget", "GraphSample", "GraphSeries", "GraphWidget", "GraphStyle", "ImageStyle", "ImageWidget", "ControlStyle", "ControlWidget", "ControlWidgetRenderer", "ControlActionRouter", "MediaWidget", "MediaStyle", "MediaWidgetRenderer", "ShiftIndicatorWidget", "ShiftIndicatorStyle", "BoxWidget",
                            "TextWidget", "CanvasWidgetEngine"))
            sources.append(engine / "tree" / "WidgetNode.java")
            plugin_dir = engine / "plugins"
            sources.extend(plugin_dir / (name + ".java") for name in
                           ("WidgetPlugin", "BoxWidgetPlugin", "TextWidgetPlugin", "GaugeWidgetPlugin", "GraphWidgetPlugin", "ImageWidgetPlugin", "ControlWidgetPlugin", "MediaWidgetPlugin", "ShiftIndicatorWidgetPlugin", "WidgetPluginRegistry", "WidgetPluginLoader"))
            harness = out / "WidgetRoleContractTest.java"
            harness.write_text('''import android.graphics.Canvas; import android.graphics.Paint; import android.graphics.Bitmap;
import com.veloster.dashboard.engine.canvas.tree.WidgetNode; import com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine; import com.veloster.dashboard.engine.canvas.widget.TextWidget; import com.veloster.dashboard.engine.canvas.widget.ImageWidget; import com.veloster.dashboard.engine.canvas.widget.BoxWidget; import com.veloster.dashboard.engine.canvas.plugins.WidgetPluginLoader; import com.veloster.dashboard.engine.canvas.plugins.WidgetPluginRegistry; import com.veloster.dashboard.engine.canvas.style.ImageStyle; import com.veloster.dashboard.engine.canvas.style.WidgetStyle; import com.veloster.dashboard.engine.canvas.material.LiquidGlassMaterial; import com.veloster.dashboard.engine.canvas.material.FlatMaterial;
import com.veloster.dashboard.engine.canvas.plugins.*;
import com.veloster.dashboard.engine.canvas.tree.WidgetNode;
public final class WidgetRoleContractTest {
 public static void main(String[] args) {
  WidgetPluginRegistry registry=WidgetPluginLoader.loadBuiltIns();
  if(registry.find("box")==null || registry.find("text")==null || registry.find("image")==null || registry.find("control")==null || registry.find("media")==null || registry.find("shift_indicator")==null || registry.all().size()!=8) throw new AssertionError("built-in roles not registered");
  CanvasWidgetEngine engine=new CanvasWidgetEngine(new FlatMaterial());
  Canvas boxCanvas=new Canvas(80,60),textCanvas=new Canvas(80,60);
  registry.find("box").drawBox(boxCanvas,new BoxWidget(0,0,30,20),WidgetStyle.of(0xff123456,0,5,0),new Paint(3));
  registry.find("text").drawText(textCanvas,new TextWidget(2,16,"speed","42 km/h",14),WidgetStyle.of(0,0,0xffabcdef,0,0),new Paint(3));
  if(boxCanvas.calls!=1 || boxCanvas.radius!=5) throw new AssertionError("box role did not dispatch");
  if(textCanvas.calls!=1 || !"42 km/h".equals(textCanvas.text) || textCanvas.lastColor!=0xffabcdef) throw new AssertionError("text role did not dispatch with style");
  Canvas material=new Canvas(80,60);
  new CanvasWidgetEngine(new LiquidGlassMaterial()).draw(material,new BoxWidget(0,0,30,20),WidgetStyle.of(0xff123456,0,4,0),new Paint(3));
  if(material.calls<2 || material.lastColor!=0xffffffff) throw new AssertionError("liquid glass material was not independently injected: calls="+material.calls+" color="+Integer.toHexString(material.lastColor));
  Canvas treeCanvas=new Canvas(80,60);
  WidgetNode tree=WidgetNode.of("box",new BoxWidget(0,0,30,20),WidgetStyle.of(0xff123456,0,4,0),
      WidgetNode.of("text",new TextWidget(2,16,"speed","42 km/h",14),WidgetStyle.of(0,0,0xffabcdef,0,0)));
  engine.drawTree(treeCanvas,tree,new Paint(3));
  if(treeCanvas.calls!=2 || !"42 km/h".equals(treeCanvas.text)) throw new AssertionError("semantic tree children were not rendered");
  Canvas imageCanvas=new Canvas(80,60);
  engine.drawTree(imageCanvas,WidgetNode.image(new ImageWidget(new Bitmap(),10,10,40,30,"normal"),ImageStyle.of(0xff334455,0,0,ImageStyle.Fit.CONTAIN)),new Paint(3));
  if(imageCanvas.calls!=1) throw new AssertionError("image widget did not render through registry and tree dispatch");
  Canvas missingCanvas=new Canvas(80,60);
  engine.drawTree(missingCanvas,WidgetNode.image(new ImageWidget(null,10,10,40,30,"missing"),ImageStyle.of(0xff334455,0,0,ImageStyle.Fit.CONTAIN)),new Paint(3));
  if(missingCanvas.calls==0) throw new AssertionError("missing image state did not draw placeholder");
  System.out.println("PASS: registered box/text roles, compositional tree and injected material");
 }
}''', encoding="utf-8")
            sources.append(harness)
            subprocess.run([javac, "-encoding", "UTF-8", "-d", folder, *map(str, sources)], check=True)
            result = subprocess.run([java, "-Djava.awt.headless=true", "-cp", folder,
                                     "WidgetRoleContractTest"], capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn("PASS:", result.stdout)

    def test_text_role_is_registered_and_rendered_by_plugin(self):
        from test_quick_entry_runtime import java_tools

        java, javac = java_tools()
        with tempfile.TemporaryDirectory(prefix="widget-text-engine-") as folder:
            out = Path(folder)
            graphics = out / "android/graphics"
            graphics.mkdir(parents=True)
            stubs = {
                "Bitmap.java": "package android.graphics; public class Bitmap { public enum Config {ARGB_8888} public static Bitmap createBitmap(int w,int h,Config c){return new Bitmap();} public void getPixels(int[] a,int b,int c,int d,int e,int f,int g){} public void setPixels(int[] a,int b,int c,int d,int e,int f,int g){} public int getWidth(){return 20;} public int getHeight(){return 10;} }",
                "Path.java": "package android.graphics; public class Path { public void moveTo(float x,float y){} public void lineTo(float x,float y){} public void cubicTo(float a,float b,float c,float d,float e,float f){} public void close(){} public void addRect(float l,float t,float r,float b,Direction d){} public enum Direction { CW } public void addRoundRect(RectF r,float x,float y,Direction d){} public void reset(){} }",
                "RectF.java": "package android.graphics; public class RectF { public float width(){return right-left;} public float height(){return bottom-top;} public float left,top,right,bottom; public RectF(float l,float t,float r,float b){set(l,t,r,b);} public void set(float l,float t,float r,float b){left=l;top=t;right=r;bottom=b;} }",
                "Paint.java": "package android.graphics; public class Paint { public enum Cap {BUTT,ROUND,SQUARE} public enum Join {MITER,ROUND,BEVEL} public void setStrokeCap(Cap c){} public void setStrokeJoin(Join j){} private Shader shader; public void setShader(Shader s){shader=s;} public Shader getShader(){return shader;} public enum Style { FILL, STROKE } public int color; public Style style=Style.FILL; public float strokeWidth,textSize; public Align align=Align.LEFT; public enum Align {LEFT,CENTER,RIGHT} public Typeface type=Typeface.DEFAULT; public Paint(int flags){} public void setTextAlign(Align a){align=a;} public Align getTextAlign(){return align;} public void setStyle(Style s){style=s;} public void setColor(int c){color=c;} public int getColor(){return color;} public void setStrokeWidth(float w){strokeWidth=w;} public Style getStyle(){return style;} public float getStrokeWidth(){return strokeWidth;} public void setTextSize(float s){textSize=s;} public float getTextSize(){return textSize;} public void setTypeface(Typeface t){type=t;} public Typeface getTypeface(){return type;} public float measureText(String s){return s==null?0:s.length()*textSize*.6f;} public static class FontMetrics { public float ascent,descent; } public FontMetrics getFontMetrics(){FontMetrics m=new FontMetrics();m.ascent=-textSize*.8f;m.descent=textSize*.2f;return m;} }",
                "Canvas.java": "package android.graphics; public class Canvas { public void translate(float x,float y){} public void scale(float x,float y){} public int calls; public int lastColor; public float radius; public String text; public Canvas(int w,int h){} public int save(){return 1;} public void restoreToCount(int n){} public void clipRect(float l,float t,float r,float b){} public void drawRect(float a,float b,float c,float d,Paint p){drawRoundRect(new RectF(a,b,c,d),0,0,p);} public void drawPath(Path p,Paint paint){} public void clipPath(Path p){} public void drawBitmap(Bitmap b,RectF src,RectF dst,Paint p){calls++;lastColor=p.getColor();} public void drawColor(int c){lastColor=c;} public void drawLine(float x,float y,float xx,float yy,Paint p){} public void drawCircle(float x,float y,float r,Paint p){calls++;lastColor=p.getColor();} public void drawArc(RectF r,float start,float sweep,boolean center,Paint p){calls++;} public void drawRoundRect(RectF r,float rx,float ry,Paint p){calls++;lastColor=p.getColor();radius=rx;} public void drawText(String s,float x,float y,Paint p){calls++;text=s;lastColor=p.getColor();} }",
            }
            sources = []
            stubs.update({
                "LinearGradient.java": "package android.graphics; public class LinearGradient extends Shader { public LinearGradient(float a,float b,float c,float d,int e,int f,TileMode t){} }",
                "Shader.java": "package android.graphics; public class Shader { public enum TileMode {CLAMP} }",
                "BitmapShader.java": "package android.graphics; public class BitmapShader extends Shader { public BitmapShader(Bitmap b,TileMode x,TileMode y){} public void setLocalMatrix(Matrix m){} }",
                "Matrix.java": "package android.graphics; public class Matrix { public void setScale(float x,float y){} public boolean postTranslate(float x,float y){return true;} }",
                "Typeface.java": "package android.graphics; public class Typeface { public static final Typeface DEFAULT=new Typeface(), DEFAULT_BOLD=new Typeface(); }",
            })
            for name, body in stubs.items():
                path = graphics / name
                path.write_text(body, encoding="utf-8")
                sources.append(path)
            engine = ROOT / "engine/widget_canvas/src/com/veloster/dashboard/engine/canvas"
            sources.extend(next(engine.rglob(name + ".java")) for name in
                           ("WidgetMaterial", "CornerShape", "ShapePathBuilder", "InteractiveMaterial", "WidgetMotion", "InteractionFeedback", "WidgetInteractionController", "WidgetTransitionState", "FlatMaterial", "MaterialSurfaceTokens", "LiquidGlassOptics", "MaterialAutoMaterial",
                            "LiquidGlassMaterial", "WidgetStyle", "GaugeStyle", "GaugeWidget", "GraphSample", "GraphSeries", "GraphWidget", "GraphStyle", "ImageStyle", "ImageWidget", "ControlStyle", "ControlWidget", "ControlWidgetRenderer", "ControlActionRouter", "MediaWidget", "MediaStyle", "MediaWidgetRenderer", "ShiftIndicatorWidget", "ShiftIndicatorStyle", "BoxWidget", "TextWidget", "CanvasWidgetEngine"))
            sources.append(engine / "tree" / "WidgetNode.java")
            plugin_dir = engine / "plugins"
            sources.extend(plugin_dir / (name + ".java") for name in
                           ("WidgetPlugin", "BoxWidgetPlugin", "TextWidgetPlugin", "GaugeWidgetPlugin", "GraphWidgetPlugin", "ImageWidgetPlugin", "ControlWidgetPlugin", "MediaWidgetPlugin", "ShiftIndicatorWidgetPlugin", "WidgetPluginRegistry", "WidgetPluginLoader"))
            harness = out / "TextWidgetContractTest.java"
            harness.write_text('''import android.graphics.Canvas; import android.graphics.Paint; import android.graphics.Bitmap;
import com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine;
import com.veloster.dashboard.engine.canvas.widget.TextWidget;
import com.veloster.dashboard.engine.canvas.style.WidgetStyle;
import com.veloster.dashboard.engine.canvas.plugins.WidgetPluginLoader;
import com.veloster.dashboard.engine.canvas.plugins.WidgetPluginRegistry;
public final class TextWidgetContractTest {
 public static void main(String[] args) {
  Canvas canvas=new Canvas(100,40);
  WidgetPluginRegistry registry=WidgetPluginLoader.loadBuiltIns();
  registry.find("text").drawText(canvas,new TextWidget(4,20,"speed","42 km/h",18),
      WidgetStyle.of(0xffffffff,0,0,0),new Paint(3));
  if(canvas.calls!=1 || !"42 km/h".equals(canvas.text)) throw new AssertionError("text plugin did not render semantic text widget");
  if(registry.all().size()!=8) throw new AssertionError("built-in role plugins are incomplete");
  System.out.println("PASS: text widget plugin registration and dispatch");
 }
}''', encoding="utf-8")
            sources.append(harness)
            subprocess.run([javac, "-encoding", "UTF-8", "-d", folder, *map(str, sources)], check=True)
            result = subprocess.run([java, "-Djava.awt.headless=true", "-cp", folder,
                                     "TextWidgetContractTest"], capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn("PASS:", result.stdout)


if __name__ == "__main__":
    unittest.main()
