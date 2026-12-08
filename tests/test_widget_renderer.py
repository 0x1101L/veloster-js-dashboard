"""Host smoke test for the new shared widget renderer, isolated from project assets."""
import subprocess
import tempfile
import unittest
from pathlib import Path
import sys
import os
import json
import datetime

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tests"))


class WidgetRendererTests(unittest.TestCase):
    def test_layout_studio_runtime_wires_widget_panel_into_live_canvas(self):
        runtime = (ROOT / "studio/dashboard_runtime.py").read_text(encoding="utf-8")
        ui = (ROOT / "studio/LayoutEditorUi.java").read_text(encoding="utf-8")
        panel = ROOT / "studio/WidgetStudioPanel.java"
        self.assertIn("LayoutEditorUi.java", runtime)
        self.assertIn("layoutEditorUi=new LayoutEditorUi", runtime)
        self.assertIn('JPanel display = new JPanel(new BorderLayout());', ui)
        self.assertIn('display.add(liveScreen); canvas.add(display,BorderLayout.CENTER);', ui)
        self.assertTrue(panel.is_file(), "shared renderer preview panel is not implemented")
        panel_source = panel.read_text(encoding="utf-8")
        self.assertIn("WidgetCanvasAdapter", panel_source)
        self.assertIn("setRpm", panel_source)
        self.assertIn("공유 위젯 프리뷰", ui)


    def test_f1_widget_screen_renders_and_expired_rpm_is_not_presented_as_fresh(self):
        import graphics_test_support
        from test_quick_entry_runtime import java_tools
        java, javac = java_tools()
        with tempfile.TemporaryDirectory(prefix="widget-renderer-") as folder:
            out = Path(folder)
            sources = []
            graphics = out / "android/graphics"
            graphics.mkdir(parents=True)
            for name, body in graphics_test_support.GRAPHICS.items():
                if name == "Canvas":
                    body = body.replace("elementId=com.veloster.dashboard.theme.ThemeTextMetrics.consumeDrawnElementId();", "elementId=null;")
                path = graphics / (name + ".java")
                path.write_text("package android.graphics;\n" + body, encoding="utf-8")
                sources.append(path)
            stubs = {
                "android/content/res/AssetManager.java": "package android.content.res; public class AssetManager { public java.io.InputStream open(String p) throws java.io.IOException { return null; } }",
                "com/veloster/dashboard/theme/ThemeTextMetrics.java": "package com.veloster.dashboard.theme; public final class ThemeTextMetrics { public static String consumeDrawnElementId(){ return null; } }",
            }
            for relative, body in stubs.items():
                path = out / relative
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(body, encoding="utf-8")
                sources.append(path)
            engine = ROOT / "engine/widget_canvas/src/com/veloster/dashboard/engine/canvas"
            sources.extend(next(engine.rglob(name + ".java")) for name in
                           ("WidgetMaterial", "CornerShape", "ShapePathBuilder", "InteractiveMaterial", "WidgetMotion", "InteractionFeedback", "WidgetInteractionController", "WidgetTransitionState", "FlatMaterial", "MaterialSurfaceTokens", "LiquidGlassOptics", "MaterialAutoMaterial",
                            "LiquidGlassMaterial", "WidgetStyle", "BoxWidget", "TextWidget", "ImageStyle", "ImageWidget",
                            "MediaWidget", "MediaStyle", "MediaWidgetRenderer", "ControlStyle", "ControlWidget", "ControlWidgetRenderer", "ControlActionRouter", "ShiftIndicatorWidget", "ShiftIndicatorStyle", "CanvasWidgetEngine", "WidgetScreenNode", "WidgetScreenAdapter"))
            sources.append(engine / "tree/WidgetNode.java")
            plugin_dir = engine / "plugins"
            sources.extend(plugin_dir / (name + ".java") for name in
            ("WidgetPlugin", "BoxWidgetPlugin", "TextWidgetPlugin", "GaugeWidgetPlugin", "GraphWidgetPlugin", "ImageWidgetPlugin", "ControlWidgetPlugin", "MediaWidgetPlugin", "ShiftIndicatorWidgetPlugin", "WidgetPluginRegistry", "WidgetPluginLoader"))
            sources.extend(next((ROOT / "engine/widget_canvas/src/com/veloster/dashboard/engine/canvas").rglob(name + ".java"))
                           for name in ("GaugeStyle", "GaugeWidget", "GraphStyle", "GraphWidget", "GraphSample", "GraphSeries", "ImageStyle", "ImageWidget"))
            sources.extend(next((ROOT / "engine/widget_canvas/src").rglob(name + ".java"))
                           for name in ("WidgetFrame", "WidgetRenderer", "WidgetCanvasAdapter"))
            sources.extend(sorted((ROOT / "engine/widget_canvas/src").rglob("*.java")))
            sources.extend(ROOT / "studio" / name for name in ("F1WidgetScreen.java", "WidgetStudioPreview.java"))
            sources.append(ROOT / "studio/WidgetStudioPanel.java")
            harness = out / "WidgetRendererHostTest.java"
            harness.write_text('''import android.graphics.Canvas; import android.graphics.Paint;
import com.veloster.dashboard.engine.canvas.core.WidgetFrame; import com.veloster.dashboard.engine.canvas.core.WidgetRenderer; import com.veloster.dashboard.engine.canvas.screen.F1WidgetScreen; import com.veloster.dashboard.engine.canvas.screen.WidgetCanvasAdapter;
public final class WidgetRendererHostTest {
 public static void main(String[] args) throws Exception {
  WidgetRenderer renderer=new WidgetRenderer();
  WidgetRenderer.Node tree=F1WidgetScreen.create();
  WidgetFrame fresh=new WidgetFrame(800,480,1000,1100,6420,"normal","sample","art");
  Canvas appCanvas=new Canvas(800,480);appCanvas.drawColor(0xff10151c);renderer.draw(appCanvas,fresh,tree,new Paint(3));
  appCanvas.write(args[1]);
  if(!appCanvas.texts.contains("6420") || !appCanvas.texts.contains("RPM") || !appCanvas.texts.contains("F1 DASHBOARD")) throw new AssertionError("fresh frame/widgets missing: "+appCanvas.texts);
  for(String label:new String[]{"SPEED","GEAR","BOOST","TEMP","THROTTLE","BRAKE","MEDIA"})
   if(!appCanvas.texts.contains(label)) throw new AssertionError("full dashboard element missing: "+label+" in "+appCanvas.texts);
  int[] appPixels=pixels(appCanvas);
  WidgetRenderer themedRenderer=new WidgetRenderer(new com.veloster.dashboard.engine.canvas.material.MaterialAutoMaterial());
  Canvas themedCanvas=new Canvas(800,480);themedCanvas.drawColor(0xff10151c);themedRenderer.draw(themedCanvas,fresh,tree,new Paint(3));
  if(java.util.Arrays.equals(appPixels,pixels(themedCanvas))) throw new AssertionError("Material Auto material did not affect the full-screen output");
  Canvas glassCanvas=new Canvas(800,480);new WidgetRenderer(new com.veloster.dashboard.engine.canvas.material.LiquidGlassMaterial()).draw(glassCanvas,fresh,tree,new Paint(3));
  if(java.util.Arrays.equals(appPixels,pixels(glassCanvas))) throw new AssertionError("Liquid Glass material did not affect the full-screen output");
  com.veloster.dashboard.engine.canvas.plugins.ImageWidgetPlugin imagePlugin=new com.veloster.dashboard.engine.canvas.plugins.ImageWidgetPlugin();
  com.veloster.dashboard.engine.canvas.style.ImageStyle contain=com.veloster.dashboard.engine.canvas.style.ImageStyle.of(0xff334455,0x66330000,8,com.veloster.dashboard.engine.canvas.style.ImageStyle.Fit.CONTAIN);
  android.graphics.Bitmap imageBitmap=android.graphics.Bitmap.createBitmap(4,3,android.graphics.Bitmap.Config.ARGB_8888);
  imageBitmap.setPixels(new int[]{0xffff0000,0xff00ff00,0xff0000ff,0xffffff00,
   0xff00ffff,0xffff00ff,0xff888888,0xffffffff,
   0xff880000,0xff008800,0xff000088,0xff888800},0,4,0,0,4,3);
  com.veloster.dashboard.engine.canvas.widget.ImageWidget image=new com.veloster.dashboard.engine.canvas.widget.ImageWidget(imageBitmap,100,100,80,80,"normal");
  Canvas imageCanvas=new Canvas(240,200);imageCanvas.drawColor(0xff000000);
  imagePlugin.drawImage(imageCanvas,image,contain,new Paint(3));
  if(imageCanvas.pixel(140,105)!=0xff000000 || imageCanvas.pixel(110,140)==0xff000000)throw new AssertionError("contain fit should letterbox and draw bitmap: "+Integer.toHexString(imageCanvas.pixel(140,105))+"/"+Integer.toHexString(imageCanvas.pixel(110,140)));
  com.veloster.dashboard.engine.canvas.style.ImageStyle stretch=com.veloster.dashboard.engine.canvas.style.ImageStyle.of(0xff334455,0x00000000,8,com.veloster.dashboard.engine.canvas.style.ImageStyle.Fit.STRETCH);
  Canvas stretchTree=new Canvas(240,200);stretchTree.drawColor(0xff000000);
  new com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine().drawTree(stretchTree,
   com.veloster.dashboard.engine.canvas.tree.WidgetNode.image(image,stretch),new Paint(3));
  if(stretchTree.pixel(110,110)!=0xffff0000||stretchTree.pixel(170,110)!=0xffffff00||
   stretchTree.pixel(110,170)!=0xff880000||stretchTree.pixel(170,170)!=0xff888800)
   throw new AssertionError("STRETCH tree pixel mapping differs from source corner pixels");
  boolean missingNormalRejected=false;
  try{new com.veloster.dashboard.engine.canvas.widget.ImageWidget(null,0,0,10,10,"normal");}catch(IllegalArgumentException expected){missingNormalRejected=true;}
  if(!missingNormalRejected)throw new AssertionError("normal image without bitmap must be rejected");
  boolean invalidStatusRejected=false;
  try{new com.veloster.dashboard.engine.canvas.widget.ImageWidget(image.bitmap,0,0,10,10,"unknown");}catch(IllegalArgumentException expected){invalidStatusRejected=true;}
  if(!invalidStatusRejected)throw new AssertionError("unknown image status must be rejected");
  boolean invalidBoundsRejected=false;
  try{new com.veloster.dashboard.engine.canvas.widget.ImageWidget(image.bitmap,Float.NaN,0,10,10,"normal");}catch(IllegalArgumentException expected){invalidBoundsRejected=true;}
  if(!invalidBoundsRejected)throw new AssertionError("non-finite image bounds must be rejected");
  boolean invalidFitRejected=false;
  try{com.veloster.dashboard.engine.canvas.style.ImageStyle.of(0,0,0,null);}catch(IllegalArgumentException expected){invalidFitRejected=true;}
  if(!invalidFitRejected)throw new AssertionError("null image fit must be rejected");
  com.veloster.dashboard.engine.canvas.style.ImageStyle cover=com.veloster.dashboard.engine.canvas.style.ImageStyle.of(0xff334455,0x00000000,8,com.veloster.dashboard.engine.canvas.style.ImageStyle.Fit.COVER);
  Canvas coverTree=new Canvas(240,200);coverTree.drawColor(0xff000000);
  new com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine().drawTree(coverTree,
   com.veloster.dashboard.engine.canvas.tree.WidgetNode.image(image,cover),new Paint(3));
  if(coverTree.pixel(108,110)!=0xffff0000||coverTree.pixel(135,110)!=0xff00ff00||
   coverTree.pixel(155,110)!=0xff0000ff||coverTree.pixel(175,110)!=0xffffff00||
   coverTree.pixel(108,170)!=0xff880000||coverTree.pixel(135,170)!=0xff008800||
   coverTree.pixel(155,170)!=0xff000088||coverTree.pixel(175,170)!=0xff888800||
   coverTree.pixel(95,120)!=0xff000000)
   throw new AssertionError("COVER tree crop/clip pixels differ from independently derived samples");
  if(coverTree.pixel(100,100)!=0xff000000||coverTree.pixel(109,109)==0xff000000)
   throw new AssertionError("rounded image corner must clip its outside pixel while preserving an inside pixel");
  Canvas containTree=new Canvas(240,200);containTree.drawColor(0xff000000);
  new com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine().drawTree(containTree,
   com.veloster.dashboard.engine.canvas.tree.WidgetNode.image(image,contain),new Paint(3));
  if(containTree.pixel(140,105)!=0xff000000||containTree.pixel(140,175)!=0xff000000||
   containTree.pixel(110,120)!=0xffff0000||containTree.pixel(130,120)!=0xff00ff00||
   containTree.pixel(150,120)!=0xff0000ff||containTree.pixel(170,120)!=0xffffff00||
   containTree.pixel(110,160)!=0xff880000||containTree.pixel(130,160)!=0xff008800||
   containTree.pixel(150,160)!=0xff000088||containTree.pixel(170,160)!=0xff888800)
   throw new AssertionError("CONTAIN tree letterbox/content pixels differ from expected");
  com.veloster.dashboard.engine.canvas.widget.ImageWidget staleImage=new com.veloster.dashboard.engine.canvas.widget.ImageWidget(image.bitmap,100,100,80,80,"stale");
  Canvas staleTree=new Canvas(240,200);staleTree.drawColor(0xff000000);
  new com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine().drawTree(staleTree,
   com.veloster.dashboard.engine.canvas.tree.WidgetNode.image(staleImage,contain),new Paint(3));
  if(staleTree.pixel(120,140)==containTree.pixel(120,140))throw new AssertionError("stale tree status must apply its overlay");
  Canvas missingTree=new Canvas(240,200);missingTree.drawColor(0xff000000);
  new com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine().drawTree(missingTree,
   com.veloster.dashboard.engine.canvas.tree.WidgetNode.image(new com.veloster.dashboard.engine.canvas.widget.ImageWidget(null,100,100,80,80,"missing"),contain),new Paint(3));
  if(missingTree.pixel(120,120)!=0xff334455)throw new AssertionError("missing tree status must draw placeholder");
  Canvas staleWithoutBitmapTree=new Canvas(240,200);staleWithoutBitmapTree.drawColor(0xff000000);
  new com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine().drawTree(staleWithoutBitmapTree,
   com.veloster.dashboard.engine.canvas.tree.WidgetNode.image(new com.veloster.dashboard.engine.canvas.widget.ImageWidget(null,100,100,80,80,"stale"),contain),new Paint(3));
  if(staleWithoutBitmapTree.pixel(120,140)==0xff334455)throw new AssertionError("stale image without bitmap must retain the stale overlay over its placeholder");

  Canvas staleCanvas=new Canvas(800,480);staleCanvas.drawColor(0xff10151c);
  WidgetFrame stale=new WidgetFrame(800,480,1000,5000,6420,"normal","sample","art");
  renderer.draw(staleCanvas,stale,tree,new Paint(3));
  if(staleCanvas.texts.contains("6420") || !staleCanvas.texts.contains("STALE")) throw new AssertionError("stale gauge was rendered as fresh");
  Canvas missingCanvas=new Canvas(800,480);missingCanvas.drawColor(0xff10151c);
  renderer.draw(missingCanvas,new WidgetFrame(800,480,1000,1100,6420,"missing","sample","art"),tree,new Paint(3));
  if(!missingCanvas.texts.contains("—")||missingCanvas.texts.contains("6420")) throw new AssertionError("missing gauge status/value not forwarded");
  Canvas expiredMissingCanvas=new Canvas(800,480);expiredMissingCanvas.drawColor(0xff10151c);
  renderer.draw(expiredMissingCanvas,new WidgetFrame(800,480,1000,5000,6420,"missing","sample","art"),tree,new Paint(3));
  if(!expiredMissingCanvas.texts.contains("—")) throw new AssertionError("expired missing input was incorrectly rewritten to stale");
  Canvas futureCanvas=new Canvas(800,480);futureCanvas.drawColor(0xff10151c);
  renderer.draw(futureCanvas,new WidgetFrame(800,480,1200,1100,6420,"normal","sample","art"),tree,new Paint(3));
  if(!futureCanvas.texts.contains("STALE")) throw new AssertionError("future-captured input was treated as fresh");
  int[] studioPixels=draw(new WidgetCanvasAdapter(new com.veloster.dashboard.engine.canvas.material.FlatMaterial()),fresh,tree);
  if(!java.util.Arrays.equals(appPixels,studioPixels)) throw new AssertionError("app and Studio adapter output differs for identical frame/tree");
  int[] changedPixels=draw(renderer,new WidgetFrame(800,480,1000,1100,3000,"normal","sample","art"),tree);
  if(java.util.Arrays.equals(appPixels,changedPixels)) throw new AssertionError("changed synthetic frame did not update widget pixels");
  com.veloster.dashboard.engine.canvas.screen.WidgetStudioPreview.main(new String[]{args[0]});
  final WidgetStudioPanel panel = new WidgetStudioPanel();
  panel.setSize(800, 500);
  panel.doLayout();
  java.awt.Component surface = panel.getComponent(0); surface.setSize(800, 480);
  java.awt.image.BufferedImage first = render(surface);
  int[] livePixels=first.getRGB(0, 0, 800, 480, null, 0, 800);
  if (!java.util.Arrays.equals(appPixels, livePixels)) {
   int diff=0;while(diff<appPixels.length&&appPixels[diff]==livePixels[diff])diff++;
   throw new AssertionError("live Studio panel pixels differ for identical input at "+(diff%800)+","+(diff/800)+" app="+Integer.toHexString(appPixels[diff])+" studio="+Integer.toHexString(livePixels[diff]));
  }
  java.lang.reflect.Field sliderField = WidgetStudioPanel.class.getDeclaredField("rpm"); sliderField.setAccessible(true);
  javax.swing.JSlider slider = (javax.swing.JSlider) sliderField.get(panel);
  slider.setValue(3000);
  java.awt.image.BufferedImage second = render(surface);
  if (java.util.Arrays.equals(first.getRGB(0, 0, 800, 480, null, 0, 800), second.getRGB(0, 0, 800, 480, null, 0, 800)))
   throw new AssertionError("synthetic RPM change did not update Studio preview frame");
  WidgetFrame changedFrame=new WidgetFrame(800,480,1000,1100,3000,"normal","Synthetic track","sample-album-art");
  int[] changedAppPixels=draw(renderer,changedFrame,tree);
  int[] changedStudioPixels=second.getRGB(0,0,800,480,null,0,800);
  if(!java.util.Arrays.equals(changedAppPixels,changedStudioPixels))
   throw new AssertionError("app and Studio output differ for changed synthetic frame");
  panel.setRpmStatus("missing");
  java.awt.image.BufferedImage missingStudio = render(surface);
  Canvas missingApp = new Canvas(800,480); missingApp.drawColor(0xff10151c);
  renderer.draw(missingApp,new WidgetFrame(800,480,1000,1100,3000,"missing","Synthetic track","sample-album-art"),tree,new Paint(3));
  if(!java.util.Arrays.equals(pixels(missingApp),missingStudio.getRGB(0,0,800,480,null,0,800)))
   throw new AssertionError("app and Studio output differ for missing RPM frame");
  panel.setRpmStatus("stale");
  java.awt.image.BufferedImage staleStudio = render(surface);
  Canvas staleApp = new Canvas(800,480); staleApp.drawColor(0xff10151c);
  renderer.draw(staleApp,new WidgetFrame(800,480,1000,5000,3000,"normal","Synthetic track","sample-album-art"),tree,new Paint(3));
  if(!java.util.Arrays.equals(pixels(staleApp),staleStudio.getRGB(0,0,800,480,null,0,800)))
   throw new AssertionError("app and Studio output differ for stale RPM frame");
  String[] materials={"Flat","MaterialAuto","LiquidGlass"}, variants={"Arc","Linear"}, screens={"F1","Overview","Gauge","Graph","Media","Diagnostics"};
  java.util.Map<String,int[]> all=new java.util.LinkedHashMap<String,int[]>();
  for(String m:materials)for(String v:variants)for(String sc:screens){
   panel.setMaterialMode(m); panel.setGaugeVariant(v); panel.setScreenMode(sc);
   int[] pix=render(surface).getRGB(0,0,800,480,null,0,800);java.util.HashSet<Integer> colors=new java.util.HashSet<Integer>();for(int px:pix)colors.add(px);
   if(colors.size()<5)throw new AssertionError("empty scene "+m+"/"+v+"/"+sc);
   String key=m+"/"+v+"/"+sc;all.put(key,pix);System.out.println("STUDIO_COMBO "+key+" "+colors.size());
  }
  for(String m:materials)for(String v:variants)for(String sc:screens){
   String key=m+"/"+v+"/"+sc;
   for(String other:all.keySet()){
    String[] parts=other.split("/");int changed=(m.equals(parts[0])?0:1)+(v.equals(parts[1])?0:1)+(sc.equals(parts[2])?0:1);
    if(changed!=1||key.compareTo(other)>=0)continue;
    int diff=0;int[] a=all.get(key),b=all.get(other);for(int i=0;i<a.length;i++)if(a[i]!=b[i])diff++;
    if(diff==0)throw new AssertionError("selector did not change pixels: "+key+" vs "+other);
    System.out.println("STUDIO_DIFF "+key+" "+other+" "+diff);
   }
  }
  System.out.println("PASS: app/Studio pixels match for normal, missing and stale frames; changed RPM updates output");
 }
 static int[] draw(WidgetRenderer renderer,WidgetFrame frame,WidgetRenderer.Node tree){Canvas canvas=new Canvas(800,480);canvas.drawColor(0xff10151c);renderer.draw(canvas,frame,tree,new Paint(3));return pixels(canvas);}
 static int[] draw(WidgetCanvasAdapter adapter,WidgetFrame frame,WidgetRenderer.Node tree){Canvas canvas=new Canvas(800,480);canvas.drawColor(0xff10151c);adapter.draw(canvas,frame,tree,new Paint(3));return pixels(canvas);}
 static int[] pixels(Canvas canvas){int[] pixels=new int[800*480];for(int y=0;y<480;y++)for(int x=0;x<800;x++)pixels[y*800+x]=canvas.pixel(x,y);return pixels;}

 static java.awt.image.BufferedImage render(java.awt.Component component){java.awt.image.BufferedImage image=new java.awt.image.BufferedImage(800,480,java.awt.image.BufferedImage.TYPE_INT_ARGB);java.awt.Graphics2D g=image.createGraphics();component.paint(g);g.dispose();return image;}
}''', encoding="utf-8")
            sources.append(harness)
            subprocess.run([javac, "-encoding", "UTF-8", "-d", folder, *map(str, sources)], check=True)
            preview = out / "studio-preview.png"
            full_dashboard = out / "new-renderer-full-dashboard.png"
            result = subprocess.run([java, "-Djava.awt.headless=true", "-cp", folder, "WidgetRendererHostTest", str(preview), str(full_dashboard)],
                                    capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn("PASS:", result.stdout)
            combinations, differences = [], []
            for line in result.stdout.splitlines():
                parts = line.split()
                if parts and parts[0] == "STUDIO_COMBO":
                    material, gauge, screen = parts[1].split("/")
                    combinations.append({"material": material, "gauge": gauge, "screen": screen,
                                         "distinct_colors": int(parts[2])})
                elif parts and parts[0] == "STUDIO_DIFF":
                    differences.append({"from": parts[1], "to": parts[2], "different_pixels": int(parts[3])})
            self.assertEqual(len(combinations), 36)
            self.assertEqual(len(differences), 144)
            report = {"kind": "headless-host-swing", "dimensions": [800, 480],
                      "limitation": "Host Swing and Android graphics test stubs; not a live GUI or Android device verification.",
                      "combinations": combinations, "pairwise_selector_differences": differences}
            (out / "studio_panel_verification.json").write_text(
                json.dumps(report, indent=2) + "\n", encoding="utf-8")
            self.assertTrue(preview.is_file() and preview.stat().st_size > 0)
            self.assertTrue(full_dashboard.is_file() and full_dashboard.stat().st_size > 0)

            evidence_root = os.environ.get("WIDGET_CANVAS_EVIDENCE_DIR")
            if evidence_root:
                evidence = Path(evidence_root).expanduser().resolve()
                evidence.mkdir(parents=True, exist_ok=True)
                run_id = datetime.datetime.now().strftime("%Y%m%d-%H%M%S-%f")
                run_dir = evidence / run_id
                run_dir.mkdir()
                (run_dir / "studio-preview-host-fixture.png").write_bytes(preview.read_bytes())
                (run_dir / "new-renderer-full-dashboard.png").write_bytes(full_dashboard.read_bytes())
                (run_dir / "result.json").write_text(json.dumps({
                    "kind": "headless-host-fixture-not-live-gui",
                    "command": "PYTHONDONTWRITEBYTECODE=1 python3 -m unittest tests.test_widget_renderer tests.test_widget_core_engine -v",
                    "result": result.stdout.strip(),
                    "input": {"size": [800, 480], "background": "#10151c",
                              "rpm": [6420, 3000], "statuses": ["normal", "missing", "stale"]},
                    "comparison": "pixel equality asserted in WidgetRendererHostTest",
                    "created_local_time": datetime.datetime.now().astimezone().isoformat(),
                }, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    unittest.main()
