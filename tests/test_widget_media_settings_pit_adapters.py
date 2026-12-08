"""Focused contracts for the widget flags and action router used by adapters."""
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ENGINE = ROOT / 'engines/widget_canvas/src/com/veloster/dashboard/engine/canvas'
FLAGS = ROOT / 'apps/dashboard/src/main/java/com/veloster/dashboard/view/widget/WidgetEngineFlags.java'

HARNESS = r'''
import com.veloster.dashboard.view.widget.WidgetEngineFlags;
import com.veloster.dashboard.engine.canvas.widget.ControlWidget;
import com.veloster.dashboard.engine.canvas.renderer.ControlActionRouter;
public class AdapterContract {
 public static void main(String[] args) {
  System.clearProperty(WidgetEngineFlags.MASTER);
  if(!WidgetEngineFlags.ENGINE_LEGACY.equals(WidgetEngineFlags.activeEngine())) throw new AssertionError("default mode");
  WidgetEngineFlags.setEngineMode(WidgetEngineFlags.ENGINE_WIDGET_CANVAS);
  if(!WidgetEngineFlags.ENGINE_WIDGET_CANVAS.equals(WidgetEngineFlags.activeEngine())) throw new AssertionError("canvas mode");
  WidgetEngineFlags.setEngineMode(WidgetEngineFlags.ENGINE_LEGACY);
  if(!WidgetEngineFlags.ENGINE_LEGACY.equals(WidgetEngineFlags.activeEngine())) throw new AssertionError("legacy mode");
  for(String mode:new String[]{null,"invalid"}) { try { WidgetEngineFlags.setEngineMode(mode); throw new AssertionError("accepted invalid mode"); } catch(IllegalArgumentException expected) { if(!expected.getMessage().equals("unsupported engine mode: "+mode)) throw new AssertionError(expected); } }
  System.clearProperty(WidgetEngineFlags.MASTER);
  String[] flags={WidgetEngineFlags.MEDIA,WidgetEngineFlags.SETTINGS,WidgetEngineFlags.PIT,WidgetEngineFlags.DIAGNOSTICS};
  for(String flag:flags) if(WidgetEngineFlags.isEnabled(flag)) throw new AssertionError(flag);
  System.setProperty(WidgetEngineFlags.MASTER,"true");
  for(String flag:flags) if(!WidgetEngineFlags.isEnabled(flag)) throw new AssertionError(flag);
  System.setProperty(WidgetEngineFlags.MEDIA,"false");
  if(WidgetEngineFlags.isEnabled(WidgetEngineFlags.MEDIA)) throw new AssertionError("override");
  final int[] count={0};
  ControlActionRouter.Listener listener=new ControlActionRouter.Listener(){public void onAction(String id){if(!"play".equals(id))throw new AssertionError(id);count[0]++;}};
  ControlWidget enabled=new ControlWidget(10,20,30,40,"Play","play",true,false,false);
  ControlWidget disabled=new ControlWidget(10,20,30,40,"Play","play",false,false,false);
  if(!ControlActionRouter.activate(enabled,10,20,listener))throw new AssertionError("inside");
  if(ControlActionRouter.activate(enabled,40,20,listener)||ControlActionRouter.activate(disabled,10,20,listener)||count[0]!=1)throw new AssertionError("blocked");
 }
}
'''

class WidgetAdapterContractTests(unittest.TestCase):
    def test_flags_and_action_router(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            source = root / 'AdapterContract.java'
            source.write_text(HARNESS)
            build = subprocess.run(['javac', '-d', str(root), str(source), str(FLAGS),
                                    str(ENGINE / 'widget/ControlWidget.java'), str(ENGINE / 'renderer/ControlActionRouter.java')],
                                   capture_output=True, text=True)
            self.assertEqual(build.returncode, 0, build.stderr)
            result = subprocess.run(['java', '-cp', str(root), 'AdapterContract'], capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)

class WidgetAdapterIntegrationTests(unittest.TestCase):
    def test_preview_compilation_and_pit_flags(self):
        self._check_pit(False)

    def test_runtime_compilation_and_pit_flags(self):
        self._check_pit(True)

    def _check_pit(self, runtime):
        import sys
        sys.path.insert(0, str(ROOT / 'tools'))
        sys.path.insert(0, str(ROOT / 'tests'))
        from js_ui_preview import Renderer
        from dashboard_runtime import compile_runtime
        from test_quick_entry_runtime import java_tools
        with tempfile.TemporaryDirectory(prefix='widget-adapter-') as folder:
            if runtime:
                java, classes = compile_runtime(folder)
            else:
                renderer = Renderer(folder)
                java = renderer.compile()
                classes = renderer.classes
            source = Path(folder) / 'AdapterIntegration.java'
            source.write_text(r'''
import android.graphics.Canvas;
import com.veloster.dashboard.vehicle.Telemetry;
import com.veloster.dashboard.view.PitRenderer;
import com.veloster.dashboard.view.JsPitRenderer;
public class AdapterIntegration {
 static Canvas draw(boolean js,boolean settings){
  Telemetry t=new Telemetry();t.profile(!js,js,false);t.speed(75,1000);
  Canvas c=new Canvas(800,480);
  if(js){JsPitRenderer r=new JsPitRenderer();if(settings)r.setSettingsPage(true,"한국어","Original","default");r.draw(c,800,480,false,t,1000);}
  else{PitRenderer r=new PitRenderer();if(settings)r.setSettingsPage(true,"한국어","Original","default");r.draw(c,800,480,false,t,1000);}
  return c;
 }
 static int difference(Canvas a,Canvas b){int n=0;for(int y=0;y<480;y++)for(int x=0;x<800;x++)if(a.pixel(x,y)!=b.pixel(x,y))n++;return n;}
 public static void main(String[] args){
  String flag="dashboard.widget.pit";
  for(String family:new String[]{"overview","gauge","graph","cluster","performance","media","diagnostics"})System.setProperty("dashboard.widget."+family,"false");
  for(boolean js:new boolean[]{false,true})for(boolean settings:new boolean[]{false,true}){
   System.clearProperty("dashboard.widget.engine");System.clearProperty(flag);Canvas legacy=draw(js,settings);
   System.setProperty(flag,"false");if(difference(legacy,draw(js,settings))!=0)throw new AssertionError("disabled pixels");
   System.setProperty("dashboard.widget.engine","true");
   System.setProperty(flag,"true");if(difference(legacy,draw(js,settings))==0)throw new AssertionError("enabled pixels");
   System.setProperty(flag,"false");System.setProperty("dashboard.widget.settings","false");
   if(difference(legacy,draw(js,settings))!=0)throw new AssertionError("master override disabled pixels");
   if(settings){System.setProperty("dashboard.widget.settings","true");if(difference(legacy,draw(js,true))==0)throw new AssertionError("settings enabled pixels");}
   System.clearProperty("dashboard.widget.settings");
  }
 }
}''', encoding='utf-8')
            _, javac = java_tools()
            build = subprocess.run([javac, '-encoding', 'UTF-8', '-cp', str(classes), '-d', str(classes), str(source)], capture_output=True, text=True)
            self.assertEqual(build.returncode, 0, build.stderr)
            result = subprocess.run([java, '-Djava.awt.headless=true', '-cp', str(classes), 'AdapterIntegration'], capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            if runtime:
                source.write_text(r"""
import android.graphics.*;
import com.veloster.dashboard.view.*;
import com.veloster.dashboard.view.widget.*;
import com.veloster.dashboard.theme.*;
import java.io.*;
import javax.imageio.ImageIO;
public class AdapterIntegration {
 static byte[] png(int color)throws Exception {java.awt.image.BufferedImage image=new java.awt.image.BufferedImage(64,64,2);for(int y=0;y<64;y++)for(int x=0;x<64;x++)image.setRGB(x,y,color);ByteArrayOutputStream b=new ByteArrayOutputStream();ImageIO.write(image,"png",b);return b.toByteArray();}
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 static int nonempty(Canvas c){int n=0;for(String s:c.texts)if(s.length()>0)n++;return n;}
 public static void main(String[] args)throws Exception{
  WidgetAssetLoader loader=new WidgetAssetLoader();byte[] original=png(0xffff0000);
  byte[] a=java.util.Arrays.copyOf(original,original.length+2),b=java.util.Arrays.copyOf(original,original.length+2);
  a[a.length-2]=0;a[a.length-1]=31;b[b.length-2]=1;b[b.length-1]=0;
  check(java.util.Arrays.hashCode(a)==java.util.Arrays.hashCode(b),"hash collision fixture");
  Bitmap first=loader.decodeBytes("art",a,64),second=loader.decodeBytes("art",b,64),small=loader.decodeBytes("art",a,16);
  check(first!=null&&second!=null&&small!=null,"decode");check(first!=second&&first!=small,"payload and dimension cache keys");check(first==loader.decodeBytes("art",a,64),"cache hit");
  check(a.length==b.length,"PNG fixtures have equal lengths");
  java.lang.reflect.Method digest=WidgetAssetLoader.class.getDeclaredMethod("sha256Hex",byte[].class);digest.setAccessible(true);
  check(!digest.invoke(null,(Object)a).equals(digest.invoke(null,(Object)b)),"sha256 distinguishes payloads");
  System.setProperty("dashboard.widget.media","true");MediaBar bar=new MediaBar();ThemeSpec t=ThemeSpec.original();
  Canvas hidden=new Canvas(480,800),icons=new Canvas(480,800),labels=new Canvas(480,800);DashboardPage.Bounds bounds=new DashboardPage.Bounds(0,0,480,800);
  Canvas adaptive=new Canvas(800,480);
  bar.drawAdaptive(adaptive,t,null,null,null,false,new DashboardPage.Content(t,"overview",800,480,true));
  check(adaptive.texts.contains("♪"),"adaptive artwork placeholder icon");
  bar.setControlsVisible(false);bar.drawRegion(hidden,t,null,null,null,bounds);
  bar.setControlsVisible(true);bar.setButtonIcons(true);bar.drawRegion(icons,t,null,null,null,bounds);
  bar.setButtonIcons(false);bar.drawRegion(labels,t,null,null,null,bounds);
  check(nonempty(labels)>nonempty(icons),"text labels shown");check(nonempty(hidden)<nonempty(labels),"hidden transport labels");
  int differences=0;for(int y=0;y<800;y++)for(int x=0;x<480;x++)if(hidden.pixel(x,y)!=icons.pixel(x,y))differences++;check(differences>0,"visible icons drawn");
  System.setProperty("dashboard.assets",System.getProperty("user.dir")+"/apps/dashboard/src/0x1101L/assets");
  android.content.Context context=new android.content.Context();
  ThemeCatalog catalog=ThemeCatalog.load(context);ThemeSpec optics=catalog.find("f1_2_optics");
  check(optics!=null && optics.blurFor(ThemeSpec.SurfaceRole.DATA_CARD)==10,"optics fixture");
  WidgetThemeBridge bridge=new WidgetThemeBridge();
  WidgetThemeBridge.pushViewport(0,0,1,800,480);
  try {
   ThemeResources opticsRes=ThemeResources.load(context,optics);
   bridge.updateBackdrop(opticsRes,optics,ThemeSpec.SurfaceRole.DATA_CARD,0,0,1);
   bridge.engineFor(optics,ThemeSpec.SurfaceRole.DATA_CARD).drawBox(new Canvas(200,100),new com.veloster.dashboard.engine.canvas.widget.BoxWidget(0,0,200,100),bridge.boxStyle(optics,ThemeSpec.SurfaceRole.DATA_CARD,0,0,-1,1),bridge.paint());
   java.lang.reflect.Field bf=WidgetThemeBridge.class.getDeclaredField("blurredFlatMaterial");bf.setAccessible(true);Object material=bf.get(bridge);
   java.lang.reflect.Field cache=material.getClass().getDeclaredField("cache");cache.setAccessible(true);
   check(!((java.util.Map)cache.get(material)).isEmpty(),"flat optics blur executed");
   System.setProperty("dashboard.widget.overview","true");
   PitRenderer pit=new PitRenderer();pit.setTheme(optics,opticsRes);
   com.veloster.dashboard.view.overview.OverviewLayout layout=new com.veloster.dashboard.view.overview.OverviewLayout();layout.theme(optics);pit.setOverviewLayout(layout);
   com.veloster.dashboard.vehicle.Telemetry telemetry=new com.veloster.dashboard.vehicle.Telemetry();telemetry.profile(true,false,false);telemetry.speed(75,1000);
   pit.draw(new Canvas(800,480),800,480,false,telemetry,1000);
   java.lang.reflect.Field of=PitRenderer.class.getDeclaredField("overviewRenderer");of.setAccessible(true);Object overview=of.get(pit);
   java.lang.reflect.Field cardsField=overview.getClass().getDeclaredField("cards");cardsField.setAccessible(true);Object cards=cardsField.get(overview);
   java.lang.reflect.Field wb=cards.getClass().getDeclaredField("widgetBridge");wb.setAccessible(true);Object cardBridge=wb.get(cards);
   check(!((java.util.Map)cache.get(bf.get(cardBridge))).isEmpty(),"overview card flat blur executed");
   ThemeSpec.Wallpaper wallpaper=catalog.findWallpaper("original:color");
   check(wallpaper!=null,"wallpaper fixture");
   ThemeResources selected=ThemeResources.load(context,optics,wallpaper);
   bridge.updateBackdrop(selected,optics,ThemeSpec.SurfaceRole.DATA_CARD,0,0,1);
   java.lang.reflect.Field base=WidgetThemeBridge.class.getDeclaredField("cachedBackdropBase");base.setAccessible(true);
   check(base.getInt(bridge)==selected.backdropColor(),"selected wallpaper color");
   java.lang.reflect.Field spec=WidgetThemeBridge.class.getDeclaredField("cachedBackdropSpec");spec.setAccessible(true);
   check(spec.get(bridge)==selected.backdrop(),"selected wallpaper gradient");
  } finally {WidgetThemeBridge.popViewport();}
  System.setProperty("dashboard.widget.preview","true");System.setProperty("dashboard.widget.rpm","bad");
  DashboardView v=DashboardDesktop.create(new android.app.Activity());v.setSize(800,480);
  System.setProperty("dashboard.widget.f1.factory","true");DashboardDesktop.draw(v);
  System.setProperty("dashboard.widget.f1.factory","false");DashboardDesktop.draw(v);
 }
}""", encoding='utf-8')
                build = subprocess.run([javac, '-encoding', 'UTF-8', '-cp', str(classes), '-d', str(classes), str(source)], capture_output=True, text=True)
                self.assertEqual(build.returncode, 0, build.stderr)
                result = subprocess.run([java, '-Djava.awt.headless=true', '-cp', str(classes), 'AdapterIntegration'], capture_output=True, text=True)
                self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
