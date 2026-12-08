"""Host contract tests for the semantic F1 shift-indicator widget."""
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ENGINE = ROOT / "engines/widget_canvas/src/com/veloster/dashboard/engine/canvas"
sys.path.insert(0, str(ROOT / "tests"))


class WidgetShiftIndicatorTests(unittest.TestCase):
    def test_tree_shift_indicator_matches_led_and_shift_cue_contract(self):
        import graphics_test_support
        from test_quick_entry_runtime import java_tools

        java, javac = java_tools()
        with tempfile.TemporaryDirectory(prefix="widget-shift-indicator-") as folder:
            out = Path(folder)
            graphics = out / "android/graphics"
            graphics.mkdir(parents=True)
            sources = []
            recorder = out / "com/veloster/dashboard/engine/canvas/plugins/ShiftCalls.java"
            recorder.parent.mkdir(parents=True)
            recorder.write_text("package com.veloster.dashboard.engine.canvas.plugins; public final class ShiftCalls { public static final java.util.List<float[]> circles=new java.util.ArrayList<float[]>(); public static final java.util.List<String> texts=new java.util.ArrayList<String>(); }", encoding="utf-8")
            sources.append(recorder)
            for name, body in graphics_test_support.GRAPHICS.items():
                if name == "Canvas":
                    anchor = "public void drawCircle(float a,float b,float c,Paint p){shape("
                    if body.count(anchor) != 1:
                        self.fail("graphics Canvas circle anchor changed")
                    body = body.replace(anchor,
                        "public void drawCircle(float a,float b,float c,Paint p){com.veloster.dashboard.engine.canvas.plugins.ShiftCalls.circles.add(new float[]{a,b,c,p.color});shape(", 1)
                    text_anchor = "public void drawText(String s,float x,float y,Paint p){texts.add(s);commands.add(new TextDraw(s,x,y,p,g.getTransform()));"
                    if body.count(text_anchor) != 1:
                        self.fail("graphics Canvas text anchor changed")
                    body = body.replace(text_anchor,
                        "public void drawText(String s,float x,float y,Paint p){com.veloster.dashboard.engine.canvas.plugins.ShiftCalls.texts.add(s);texts.add(s);commands.add(new TextDraw(s,x,y,p,g.getTransform()));", 1)
                    body = body.replace("elementId=com.veloster.dashboard.theme.ThemeTextMetrics.consumeDrawnElementId();", "elementId=null;")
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
            sources.extend(next(ENGINE.rglob(name + ".java")) for name in (
                "WidgetMaterial", "CornerShape", "ShapePathBuilder", "InteractiveMaterial", "WidgetMotion", "InteractionFeedback", "WidgetInteractionController", "WidgetTransitionState", "FlatMaterial", "MaterialSurfaceTokens", "LiquidGlassOptics", "MaterialAutoMaterial", "LiquidGlassMaterial",
                "WidgetStyle", "GaugeStyle", "GaugeWidget", "GraphSample", "GraphSeries",
                "GraphWidget", "GraphStyle", "ImageStyle", "ImageWidget", "ControlStyle",
                "ControlWidget", "ControlWidgetRenderer", "ControlActionRouter", "MediaWidget",
                "MediaStyle", "MediaWidgetRenderer", "ShiftIndicatorWidget", "ShiftIndicatorStyle",
                "BoxWidget", "TextWidget", "CanvasWidgetEngine"))
            plugin_dir = ENGINE / "plugins"
            sources.extend(plugin_dir / (name + ".java") for name in (
                "WidgetPlugin", "BoxWidgetPlugin", "TextWidgetPlugin", "GaugeWidgetPlugin",
                "GraphWidgetPlugin", "ImageWidgetPlugin", "ControlWidgetPlugin", "ShiftIndicatorWidgetPlugin",
                "MediaWidgetPlugin", "WidgetPluginRegistry", "WidgetPluginLoader"))
            sources.append(ENGINE / "tree/WidgetNode.java")
            harness = out / "WidgetShiftIndicatorContractTest.java"
            harness.write_text('''import android.graphics.*;
import com.veloster.dashboard.engine.canvas.tree.WidgetNode; import com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine; import com.veloster.dashboard.engine.canvas.widget.ShiftIndicatorWidget; import com.veloster.dashboard.engine.canvas.style.ShiftIndicatorStyle;
import com.veloster.dashboard.engine.canvas.plugins.ShiftCalls;
import com.veloster.dashboard.engine.canvas.tree.WidgetNode;
public final class WidgetShiftIndicatorContractTest {
 static void draw(int leds,boolean shift,boolean blink) {
  ShiftCalls.circles.clear();ShiftCalls.texts.clear();
  CanvasWidgetEngine engine=new CanvasWidgetEngine();
  if(engine.plugins().find("shift_indicator")==null)throw new AssertionError("shift indicator must be registered as a built-in role plugin");
  engine.drawTree(new Canvas(800,120),WidgetNode.shiftIndicator(new ShiftIndicatorWidget(18,10,764,48,leds,shift,blink,6000),ShiftIndicatorStyle.dashboard()),new Paint(3));
 }
 static void eq(int actual,int expected,String message){if(actual!=expected)throw new AssertionError(message+": expected "+expected+" got "+actual);}
 static int baseColorCount(int color){int result=0;for(float[] call:ShiftCalls.circles)if(call[2]>5.0f&&(int)call[3]==color)result++;return result;}
 static void verifyCount(int count){draw(count,false,false);ShiftIndicatorStyle s=ShiftIndicatorStyle.dashboard();eq(15,baseColorCount(s.lowColor)+baseColorCount(s.midColor)+baseColorCount(s.highColor)+baseColorCount(s.inactiveColor),"base LED circles for count "+count);eq(count<5?count:5,baseColorCount(s.lowColor),"low LEDs for count "+count);eq(count<=5?0:count<10?count-5:5,baseColorCount(s.midColor),"mid LEDs for count "+count);eq(count<=10?0:count-10,baseColorCount(s.highColor),"high LEDs for count "+count);eq(15-count,baseColorCount(s.inactiveColor),"inactive LEDs for count "+count);}
 public static void main(String[] args){
  int[] counts={0,1,5,6,10,11,15};for(int count:counts)verifyCount(count);
  if(!ShiftCalls.texts.contains("SHIFT / LED")||!ShiftCalls.texts.contains("6000 rpm"))throw new AssertionError("normal label or target missing");
  draw(4,true,true);eq(15,baseColorCount(ShiftIndicatorStyle.dashboard().highColor),"blink-on LED body color");eq(0,baseColorCount(ShiftIndicatorStyle.dashboard().inactiveColor),"blink-on inactive LED bodies");if(!ShiftCalls.texts.contains("SHIFT ↑"))throw new AssertionError("shift alert missing");
  draw(4,true,false);eq(0,baseColorCount(ShiftIndicatorStyle.dashboard().highColor),"blink-off active LED bodies");eq(15,baseColorCount(ShiftIndicatorStyle.dashboard().inactiveColor),"blink-off inactive LED bodies");
  ShiftCalls.circles.clear();ShiftCalls.texts.clear();new CanvasWidgetEngine().drawTree(new Canvas(800,120),WidgetNode.shiftIndicator(new ShiftIndicatorWidget(18,10,764,48,15,true,true,6000,false),ShiftIndicatorStyle.dashboard()),new Paint(3));
  eq(0,baseColorCount(ShiftIndicatorStyle.dashboard().highColor),"stale cue must not light shift LEDs");eq(15,baseColorCount(ShiftIndicatorStyle.dashboard().inactiveColor),"stale cue renders all LEDs inactive");if(!ShiftCalls.texts.contains("SHIFT / LED —"))throw new AssertionError("stale shift cue must be visibly distinguished");
  for(int invalid:new int[]{-1,16}){boolean rejected=false;try{new ShiftIndicatorWidget(0,0,10,10,invalid,false,false,6000);}catch(IllegalArgumentException expected){rejected=true;}if(!rejected)throw new AssertionError("invalid LED count accepted: "+invalid);}
  System.out.println("PASS: tree shift indicator LED, blink, labels and validation contract");
 }
}''', encoding="utf-8")
            sources.append(harness)
            subprocess.run([javac, "-encoding", "UTF-8", "-d", folder, *map(str, sources)], check=True, timeout=60)
            result = subprocess.run([java, "-Djava.awt.headless=true", "-cp", folder,
                                     "WidgetShiftIndicatorContractTest"], capture_output=True, text=True, timeout=30)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn("PASS:", result.stdout)


if __name__ == "__main__":
    unittest.main()
