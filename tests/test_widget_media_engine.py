"""Host contract tests for the semantic media/playback state widget."""
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ENGINE = ROOT / "engine/widget_canvas/src/com/veloster/dashboard/engine/canvas"
sys.path.insert(0, str(ROOT / "tests"))


class WidgetMediaEngineTests(unittest.TestCase):
    def test_media_tree_renders_playback_states_and_rejects_invalid_input(self):
        import graphics_test_support
        from test_quick_entry_runtime import java_tools

        java, javac = java_tools()
        with tempfile.TemporaryDirectory(prefix="widget-media-engine-") as folder:
            out = Path(folder)
            graphics = out / "android/graphics"
            graphics.mkdir(parents=True)
            sources = []
            for name, body in graphics_test_support.GRAPHICS.items():
                if name == "Canvas":
                    body = body.replace(
                        "elementId=com.veloster.dashboard.theme.ThemeTextMetrics.consumeDrawnElementId();",
                        "elementId=null;")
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
                "ControlWidget", "ControlWidgetRenderer", "ControlActionRouter", "BoxWidget",
                "TextWidget", "ShiftIndicatorWidget", "ShiftIndicatorStyle", "MediaWidget", "MediaStyle", "MediaWidgetRenderer", "CanvasWidgetEngine"))
            plugin_dir = ENGINE / "plugins"
            sources.extend(plugin_dir / (name + ".java") for name in (
                "WidgetPlugin", "BoxWidgetPlugin", "TextWidgetPlugin", "GaugeWidgetPlugin",
                "GraphWidgetPlugin", "ImageWidgetPlugin", "ControlWidgetPlugin", "MediaWidgetPlugin", "ShiftIndicatorWidgetPlugin",
                "WidgetPluginRegistry", "WidgetPluginLoader"))
            sources.append(ENGINE / "tree/WidgetNode.java")
            harness = out / "WidgetMediaContractTest.java"
            harness.write_text('''import android.graphics.*;
import com.veloster.dashboard.engine.canvas.tree.WidgetNode; import com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine; import com.veloster.dashboard.engine.canvas.widget.MediaWidget; import com.veloster.dashboard.engine.canvas.style.MediaStyle;
import com.veloster.dashboard.engine.canvas.tree.WidgetNode;
public final class WidgetMediaContractTest {
 public static void main(String[] args) {
  CanvasWidgetEngine engine=new CanvasWidgetEngine();
  if(engine.plugins().find("media")==null || engine.plugins().find("shift_indicator")==null || engine.plugins().all().size()!=8) throw new AssertionError("media plugin registration");
  String[] states={"playing","paused","unknown","stale"};
  String[] expected={"Ⅱ","▶","—","STALE"};
  for(int i=0;i<states.length;i++){
   Canvas canvas=new Canvas(200,100);
   engine.drawTree(canvas,WidgetNode.media(new MediaWidget(10,10,180,80,"Song","Artist",states[i]),MediaStyle.of(0xff102030,0xffffffff,0xff405060,0xffaa5500,8,8)),new Paint(3));
   if(!canvas.texts.contains("Song")||!canvas.texts.contains("Artist")||!canvas.texts.contains(expected[i]))throw new AssertionError("tree media output mismatch for "+states[i]+": "+canvas.texts);
  }
  Canvas tiny=new Canvas(36,24);
  engine.drawTree(tiny,WidgetNode.media(new MediaWidget(0,0,36,24,"Song","Artist","playing"),MediaStyle.of(0xff102030,0xffffffff,0xff405060,0xffaa5500,5,4)),new Paint(3));
  if(tiny.texts.size()!=3)throw new AssertionError("tiny media layout should still emit title, artist and state");
  Paint p=new Paint(3);p.setColor(0xff123456);p.setTextSize(27);p.setTextAlign(Paint.Align.RIGHT);p.setStyle(Paint.Style.STROKE);p.setTypeface(Typeface.DEFAULT_BOLD);
  Canvas lines=new Canvas(300,100);
  com.veloster.dashboard.engine.canvas.renderer.MediaWidgetRenderer.drawLine(lines,p,"A long title",10,0,35,30,15,14,14,0xffffffff,Typeface.DEFAULT,false,0,0);
  if(!lines.texts.get(0).endsWith("…")||lines.commands.get(0).y!=15||lines.commands.get(0).x!=10)throw new AssertionError("footer ellipsis/baseline");
  com.veloster.dashboard.engine.canvas.renderer.MediaWidgetRenderer.drawLine(lines,p,"A very long marquee title",10,0,35,30,0,14,14,0xffffffff,Typeface.DEFAULT,true,2000,0);
  if(lines.commands.size()!=3||lines.commands.get(1).x>=10)throw new AssertionError("marquee scrolling");
  if(p.getColor()!=0xff123456||p.getTextSize()!=27||p.getTextAlign()!=Paint.Align.RIGHT||p.getStyle()!=Paint.Style.STROKE||p.getTypeface()!=Typeface.DEFAULT_BOLD)throw new AssertionError("paint restoration");
  Canvas noBadge=new Canvas(200,100);
  engine.drawMedia(noBadge,new MediaWidget(0,0,180,80,"Song","Artist","playing"),MediaStyle.of(0,0xffffffff,0xff405060,0,0,2).withoutBadge(),new Paint(3));
  if(!noBadge.texts.contains("Song")||!noBadge.texts.contains("Artist")||noBadge.texts.contains("Ⅱ"))throw new AssertionError("badge suppression");
  boolean badState=false;try{new MediaWidget(0,0,10,10,"Song","Artist","buffering");}catch(IllegalArgumentException expectedError){badState=true;}
  if(!badState)throw new AssertionError("unsupported state must reject");
  boolean badBounds=false;try{new MediaWidget(Float.NaN,0,10,10,"Song","Artist","playing");}catch(IllegalArgumentException expectedError){badBounds=true;}
  if(!badBounds)throw new AssertionError("non-finite bounds must reject");
  System.out.println("PASS: media state tree rendering and invalid-input contract");
 }
}''', encoding="utf-8")
            sources.append(harness)
            subprocess.run([javac, "-encoding", "UTF-8", "-d", folder, *map(str, sources)], check=True, timeout=60)
            result = subprocess.run([java, "-Djava.awt.headless=true", "-cp", folder, "WidgetMediaContractTest"], capture_output=True, text=True, timeout=30)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn("PASS:", result.stdout)


if __name__ == "__main__":
    unittest.main()
