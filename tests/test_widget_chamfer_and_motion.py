"""Host contracts for widget interaction and animation timing."""
from pathlib import Path
import subprocess
import json
import shutil
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]

class WidgetMotionTests(unittest.TestCase):
    def test_interaction_and_transitions(self):
        from tests.test_quick_entry_runtime import java_tools
        java, javac = java_tools()
        engine = ROOT / 'engines/widget_canvas/src/com/veloster/dashboard/engine/canvas/core'
        with tempfile.TemporaryDirectory(prefix='widget-motion-') as folder:
            harness = Path(folder) / 'MotionHost.java'
            harness.write_text('''
import com.veloster.dashboard.engine.canvas.core.*;
public class MotionHost {
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);}
 static boolean near(float a,float b){return Math.abs(a-b)<.001f;}
 public static void main(String[] args){
  ok(WidgetInteractionController.PRESS_MS==80 && WidgetInteractionController.RELEASE_MS==180 && WidgetInteractionController.CANCEL_MS==110,"durations");
  WidgetInteractionController c=new WidgetInteractionController();c.onPress("a",1,2,0);
  InteractionFeedback f=c.feedbackFor("a",10);ok(f==c.feedbackFor("a",20),"feedback identity");
  ok(near(c.feedbackFor("a",80).press,1),"press duration");c.onCancel("a",80);ok(!c.hasActive(190),"cancel expiry");
  for(int i=0;i<8;i++)c.onPress("s"+i,0,0,200);c.onRelease("s0",200);ok(c.feedbackFor("s0",380)==InteractionFeedback.NONE,"release expiry");c.onPress("new",0,0,380);ok(c.feedbackFor("new",380)==f,"slot reuse");
  WidgetTransitionState t=new WidgetTransitionState();t.setMediaExpanded(true,0);ok(near(t.mediaProgress(0),1),"first frame snap");t.setMediaExpanded(false,10);ok(t.isMediaAnimating(100)&&near(t.mediaProgress(230),0),"media timing");
  t.setActiveNav(0,0,0,20,10,0);t.setActiveNav(1,40,0,40,10,10);ok(t.navX(100)>0&&t.navX(100)<40&&near(t.navW(190),40),"nav sliding");t.setActiveNav(2,50,50,20,10,200);ok(near(t.navX(200),50),"layout snap");
  t.dampGauge(16,0,true,0);float g=t.dampGauge(16,1,true,95);ok(g>.63f&&g<.64f&&t.hasActiveGauges(95)&&!t.hasActiveGauges(495),"gauge damping and timeout");
  ok(t.updateShiftLeds(1,false,false,true,0)[0]==1,"led attack");t.updateShiftLeds(0,false,false,true,10);ok(near(t.updateShiftLeds(0,false,false,true,80)[0],0),"led fade");
  t.reset();for(int i=0;i<32;i++)ok(near(t.dampGauge(i,i,true,200),i),"independent gauge slot "+i);boolean rejected=false;try{t.dampGauge(32,0,true,200);}catch(IllegalArgumentException e){rejected=true;}ok(rejected,"32 gauge slots");ok(Float.isNaN(t.dampGauge(16,Float.NaN,false,210)),"invalid gauge snap");
  t.setReduceMotion(true);t.setMediaExpanded(true,300);ok(near(t.mediaProgress(300),1)&&near(t.dampGauge(16,2,true,300),2),"reduced motion snap");
  t.setReduceMotion(false);c.setReduceMotion(false);c.clear();
  c.onPress("back",1,2,1000);ok(c.feedbackFor("back",900)==InteractionFeedback.NONE,"backward clock clears press");ok(!c.hasActive(900),"backward clock hasActive false");
  c.onPress("back2",1,2,1000);c.onRelease("back2",1010);ok(c.feedbackFor("back2",900)==InteractionFeedback.NONE,"backward clock clears release");
  t.reset();t.setMediaExpanded(false,1000);t.setMediaExpanded(true,1000);ok(t.isMediaAnimating(1050),"media anim forward");
  ok(near(t.mediaProgress(900),1)&&!t.isMediaAnimating(900),"backward clock snaps media progress");
  t.setActiveNav(0,0,0,20,10,1000);t.setActiveNav(1,0,40,20,10,1010);ok(t.isNavSliding(1050),"nav slide forward");
  ok(near(t.navY(900),40)&&!t.isNavSliding(900),"backward clock snaps nav");
  t.dampGauge(16,0,true,1000);t.dampGauge(16,10,true,1010);ok(near(t.dampGauge(16,5,true,900),5),"backward clock snaps gauge");
  t.updateShiftLeds(1,false,false,true,1000);t.updateShiftLeds(0,false,false,true,1010);ok(!t.hasActive(900),"backward clock clears fading LED");
 }
}''', encoding='utf-8')
            sources = [engine / (name + '.java') for name in ('WidgetMotion', 'InteractionFeedback', 'WidgetInteractionController', 'WidgetTransitionState')]
            subprocess.run([javac, '-d', folder, *map(str, sources), str(harness)], check=True)
            subprocess.run([java, '-cp', folder, 'MotionHost'], check=True)

    def test_material_geometry_feedback_and_preferences(self):
        import sys
        sys.path.insert(0, str(ROOT / "tools"))
        from dashboard_runtime import compile_runtime
        from tests.test_quick_entry_runtime import java_tools
        with tempfile.TemporaryDirectory(prefix="widget-geometry-") as folder:
            _, classes = compile_runtime(folder)
            assets = Path(folder) / "assets"
            shutil.copytree(ROOT / "apps/dashboard/src/0x1101L/assets", assets)
            catalog_path = assets / "themes/catalog.json"
            catalog = json.loads(catalog_path.read_text())
            shapes = ("round", "squircle", "chamfer", "chamfer_diag")
            schema = json.loads((ROOT / "theme/schema/components.schema.json").read_text())
            for shape in shapes:
                self.assertIn(shape, schema["properties"]["material"]["properties"]["cornerShape"]["enum"])
                theme_id = "motion_" + shape
                catalog["themeIds"].append(theme_id)
                theme = assets / "themes" / theme_id
                theme.mkdir()
                (theme / "manifest.json").write_text(json.dumps({"schemaVersion": 3, "id": theme_id,
                    "displayName": theme_id, "extends": "f1_2", "files": {"components": "components.json"}}))
                (theme / "components.json").write_text(json.dumps({"surfaceMaterials": {"navigationDock": {"cornerShape": shape}},
                    "surfaceBlur": {"navigationDock": 0}}))
            for theme_id, parent, components in (
                ("motion_reset_round", "f1_2", {"surfaceMaterials": {"navigationDock": {"cornerShape": "round", "chamferCorners": {"topLeft": False}}}}),
                ("motion_reset_glass", "f1_2", {"surfaceMaterials": {"navigationDock": {"chamferCorners": {"topLeft": False}}}}),
                ("motion_card", "f1_2", {"decorations": {"overviewCardTopLine": True}, "surfaceMaterials": {"dataCard": {"chamferCorners": {"topLeft": True, "bottomRight": True}}}}),
                ("motion_child", "motion_card", {"surfaceMaterials": {"dataCard": {"chamferCorners": {"topRight": False}}}}),
                ("motion_solid", "original", {"fills": {"settingsRow": "#FF224466", "settingsRowSelected": "#FF336699"}}),
            ):
                catalog["themeIds"].append(theme_id)
                theme = assets / "themes" / theme_id
                theme.mkdir()
                (theme / "manifest.json").write_text(json.dumps({"schemaVersion": 3, "id": theme_id,
                    "displayName": theme_id, "extends": parent, "files": {"components": "components.json"}}))
                (theme / "components.json").write_text(json.dumps(components))
            catalog_path.write_text(json.dumps(catalog))
            source = Path(folder) / "GeometryHost.java"
            source.write_text(r'''
import android.graphics.*;
import com.veloster.dashboard.engine.canvas.core.*;
import com.veloster.dashboard.engine.canvas.material.*;
import com.veloster.dashboard.engine.canvas.style.*;
import com.veloster.dashboard.engine.canvas.widget.*;
import com.veloster.dashboard.theme.*;
import com.veloster.dashboard.view.widget.WidgetThemeBridge;
import com.veloster.dashboard.view.widget.WidgetEngineFlags;
import com.veloster.dashboard.view.*;
import com.veloster.dashboard.view.overview.OverviewLayout;
public class GeometryHost {
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);}
 static Object field(Object o,String name)throws Exception{java.lang.reflect.Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);}
 static int delay(com.veloster.dashboard.view.DashboardView view)throws Exception{
  view.run();java.lang.reflect.Field f=android.view.View.class.getDeclaredField("callbacks");f.setAccessible(true);
  javax.swing.Timer timer=(javax.swing.Timer)((java.util.Map)f.get(view)).get(view);int n=timer.getDelay();view.removeCallbacks(view);return n;
 }
 static void runtimeChecks()throws Exception{
  android.app.Activity activity=new android.app.Activity();com.veloster.dashboard.view.DashboardView.attachStandalone(activity);
  com.veloster.dashboard.view.DashboardView view=(com.veloster.dashboard.view.DashboardView)activity.content.getComponent(0);view.setSize(800,480);
  WidgetInteractionController controller=(WidgetInteractionController)field(view,"interactionController");
  long now=android.os.SystemClock.elapsedRealtime();controller.onPress("test",1,1,now);
  ok(delay(view)==16,"active interaction schedules 16ms");controller.clear();
  Object renderer=field(view,"renderer");WidgetTransitionState transitions=(WidgetTransitionState)field(renderer,"transitions");
  transitions.setMediaExpanded(false,now);transitions.setMediaExpanded(true,now);
  ok(delay(view)==16,"active renderer transition schedules 16ms");
  transitions.setReduceMotion(true);ok(delay(view)==100,"settled schedules 100ms");transitions.setReduceMotion(false);
  com.veloster.dashboard.theme.ThemeSpec theme=(com.veloster.dashboard.theme.ThemeSpec)field(view,"activeTheme");
  com.veloster.dashboard.view.DashboardPage.Menu menu=(com.veloster.dashboard.view.DashboardPage.Menu)field(view,"pageMenu");
  ok(!theme.shell().left(),"top navigation fixture");
  com.veloster.dashboard.view.DashboardPage.Bounds b=com.veloster.dashboard.view.DashboardPage.navigationBounds(theme,menu,1);
  view.onTouchEvent(new android.view.MotionEvent(android.view.MotionEvent.ACTION_DOWN,b.atX(.5f),b.atY(.5f)));
  ok("nav.1".equals(field(view,"pressedInteractionId")),"top navigation press detected");
  view.onTouchEvent(new android.view.MotionEvent(android.view.MotionEvent.ACTION_MOVE,799,479));
  ok(field(view,"pressedInteractionId")==null,"drag cancels navigation press");view.removeCallbacks(view);
 }
 static void extendedChecks(ThemeCatalog catalog,android.content.Context context)throws Exception{
  ThemeSpec.SurfaceRole dock=ThemeSpec.SurfaceRole.NAVIGATION_DOCK,card=ThemeSpec.SurfaceRole.DATA_CARD;
  for(String id:new String[]{"motion_reset_round","motion_reset_glass"}){
   ThemeSpec t=catalog.find(id);ok(WidgetThemeBridge.resolveCornerMask(t,dock)==-1,id+" mask reset");
   ok(WidgetThemeBridge.resolveCornerShape(t,dock)==(id.endsWith("round")?CornerShape.ROUND:CornerShape.SQUIRCLE),id+" shape reset");
  }
  ThemeSpec custom=catalog.find("motion_card"),child=catalog.find("motion_child");
  int mask=CornerShape.TOP_LEFT|CornerShape.BOTTOM_RIGHT;
  ok(WidgetThemeBridge.resolveCornerMask(custom,card)==mask && WidgetThemeBridge.resolveCornerShape(custom,card)==CornerShape.CHAMFER_4,"card mask");
  ok(WidgetThemeBridge.resolveCornerMask(child,card)==mask,"child inherits corners");
  WidgetEngineFlags.setEngineMode(WidgetEngineFlags.ENGINE_WIDGET_CANVAS);
  OverviewLayout ol=new OverviewLayout();ol.theme(custom);ol.viewport(800,480);
  Class<?> cards=Class.forName("com.veloster.dashboard.view.overview.OverviewCardRenderer");
  java.lang.reflect.Constructor<?> ctor=cards.getDeclaredConstructors()[0];ctor.setAccessible(true);Object instance=ctor.newInstance(new ThemeSurface());
  java.lang.reflect.Method setTheme=cards.getDeclaredMethod("setTheme",ThemeSpec.class,ThemeResources.class);setTheme.setAccessible(true);setTheme.invoke(instance,custom,null);
  java.lang.reflect.Method frame=cards.getDeclaredMethod("frame",Canvas.class,OverviewLayout.class,int.class,ThemeSpec.OverviewCardStyle.class,int.class);frame.setAccessible(true);
  Canvas stripe=new Canvas(800,480);int accent=0xff12e456;frame.invoke(instance,stripe,ol,0,custom.overviewCardStyle(ThemeSpec.OverviewCardKind.STANDARD),accent);
  int x=Math.round(ol.leftAt(0)),y=Math.round(ol.topAt(0)),cut=Math.round(Math.min(custom.materialFor(card).radius,Math.min(ol.widthAt(0),ol.heightAt(0))*.5f));
  ok((stripe.pixel(x,y)>>>24)==0 && stripe.pixel(x+cut,y)==accent,"masked card stripe offset");
  for(String id:new String[]{"original","material_auto_cowork","f1_2"})ok((catalog.find(id).settingsRowFill(false)>>>24)==0,id+" transparent row");
  ThemeSpec solid=catalog.find("motion_solid");ok(solid.settingsRowFill(false)==0xff224466 && solid.settingsRowFill(true)==0xff336699,"solid row parsing");
  settingsChecks(catalog,context);
  android.app.Activity activity=new android.app.Activity();DashboardView.attachStandalone(activity);
  DashboardView view=(DashboardView)activity.content.getComponent(0);view.setSize(800,480);
  java.lang.reflect.Field visible=DashboardView.class.getDeclaredField("settingsVisible");visible.setAccessible(true);visible.setBoolean(view,true);
  ThemeSpec active=(ThemeSpec)field(view,"activeTheme");DashboardPage.Regions display=DashboardPage.regions(800,480,active);
  java.lang.reflect.Method contentMethod=DashboardView.class.getDeclaredMethod("pageContent",DashboardPage.Regions.class,boolean.class);contentMethod.setAccessible(true);
  DashboardPage.Content content=(DashboardPage.Content)contentMethod.invoke(view,display,false);
  SettingsPageRenderer.Layout layout=new SettingsPageRenderer.Layout(active,content,(SettingsPageRenderer.Editor)field(view,"settingsEditor"));
  DashboardPage.Bounds back=(DashboardPage.Bounds)field(layout,"back");
  java.lang.reflect.Method hit=DashboardView.class.getDeclaredMethod("interactionHit",DashboardPage.Regions.class,float.class,float.class);hit.setAccessible(true);
  ok("settings.back".equals(hit.invoke(view,display,display.left+back.atX(.5f)*display.scale,display.top+back.atY(.5f)*display.scale)),"settings back interaction");
  view.removeCallbacks(view);
 }
 static void settingsChecks(ThemeCatalog catalog,android.content.Context context)throws Exception{
  java.lang.reflect.Method root=SettingsPageRenderer.Editor.class.getDeclaredMethod("root",String.class,boolean.class);root.setAccessible(true);
  java.lang.reflect.Method row=SettingsPageRenderer.Layout.class.getDeclaredMethod("rowBounds",int.class);row.setAccessible(true);
  java.lang.reflect.Method box=SettingsPageRenderer.class.getDeclaredMethod("headerActionBox",DashboardPage.Bounds.class,ThemeResources.class,String.class,String.class,int.class,boolean.class);box.setAccessible(true);
  for(String id:new String[]{"original","material_auto_cowork","f1_2","motion_solid"}){
   ThemeSpec t=catalog.find(id);SettingsPageRenderer renderer=new SettingsPageRenderer();SettingsPageRenderer.Editor editor=new SettingsPageRenderer.Editor();root.invoke(editor,"한국어",false);
   DashboardPage.Content content=new DashboardPage.Content(t,"settings");SettingsPageRenderer.Layout layout=new SettingsPageRenderer.Layout(t,content,editor);
   DashboardPage.Bounds back=(DashboardPage.Bounds)field(layout,"back"),rb=(DashboardPage.Bounds)row.invoke(layout,0);
   ThemeResources resources=ThemeResources.load(context,t);Canvas c=new Canvas(800,480);renderer.draw(c,t,resources,editor,content);
   DashboardPage.Bounds visual=(DashboardPage.Bounds)box.invoke(renderer,back,resources,"settings.root.back","‹ 돌아가기",16,false);
   ok(back.width<=120 && back.height==40 && visual.width<120 && visual.height==32 && Math.abs(visual.y+visual.height/2-back.y-back.height/2)<.01,id+" header bounds");
   int chrome=0;for(int y=(int)visual.y;y<visual.bottom();y++)for(int x=(int)visual.x;x<visual.right();x++)if((c.pixel(x,y)>>>24)>0)chrome++;
   ok(chrome>0,id+" header chrome");
   if(id.equals("original")){
    ok(c.pixel((int)(rb.x+rb.width/2),(int)(rb.y+8))==t.panel,"transparent row retains group background");
    DashboardPage.Bounds second=(DashboardPage.Bounds)row.invoke(layout,1);
    ok(c.pixel((int)(rb.x+rb.width/2),(int)second.y)==t.stroke,"row divider");
   }
   if(id.equals("motion_solid"))ok(c.pixel((int)(rb.x+rb.width/2),(int)(rb.y+8))==0xff224466,"solid row rendered");
  }
 }
 public static void main(String[] args)throws Exception{
  runtimeChecks();
  WidgetMaterial[] materials={new FlatMaterial(),new MaterialAutoMaterial(),new LiquidGlassMaterial()};
  for(WidgetMaterial material:materials) for(CornerShape shape:CornerShape.values()) {
   Canvas canvas=new Canvas(100,100); CanvasWidgetEngine engine=new CanvasWidgetEngine(material);
   WidgetStyle style=WidgetStyle.of(0xff456789,0,20,0).withCornerShape(shape);
   engine.drawBox(canvas,new BoxWidget(10,10,80,80),style,new Paint(3));
   ok((canvas.pixel(50,50)>>>24)>0,material.getClass()+" "+shape+" center");
   if(shape==CornerShape.ROUND||shape==CornerShape.SQUIRCLE){
    ok((canvas.pixel(10,10)>>>24)==0 && (canvas.pixel(89,89)>>>24)==0,material.getClass()+" "+shape+" rounded corners");
    ok((canvas.pixel(50,10)>>>24)>0 && (canvas.pixel(10,50)>>>24)>0,material.getClass()+" "+shape+" edge centers");
   }
   if(shape==CornerShape.CHAMFER_4||shape==CornerShape.CHAMFER_DIAG){
    ok((canvas.pixel(88,12)>>>24)==0 && (canvas.pixel(12,88)>>>24)==0,material.getClass()+" "+shape+" diagonal cuts");
    boolean diagonal=shape==CornerShape.CHAMFER_DIAG;
    ok(((canvas.pixel(12,12)>>>24)>0)==diagonal && ((canvas.pixel(88,88)>>>24)>0)==diagonal,material.getClass()+" "+shape+" other corners");
   }
   WidgetInteractionController controller=new WidgetInteractionController(); controller.onPress("box",50,50,0);
   Canvas active=new Canvas(100,100);engine.drawBoxWithFeedback(active,new BoxWidget(10,10,80,80),style,new Paint(3),controller.feedbackFor("box",80));
   Canvas idle=new Canvas(100,100);engine.drawBoxWithFeedback(idle,new BoxWidget(10,10,80,80),style,new Paint(3),InteractionFeedback.NONE);
   int diff=0;for(int y=10;y<90;y++)for(int x=10;x<90;x++)if(active.pixel(x,y)!=idle.pixel(x,y))diff++;
   ok(diff>0,material.getClass()+" feedback pixels");
  }
  for(WidgetMaterial material:materials) for(int mask:new int[]{CornerShape.TOP_LEFT,CornerShape.DIAG_CORNERS,CornerShape.BOTTOM_RIGHT,CornerShape.ALL_CORNERS,0}) {
   Canvas c=new Canvas(100,100);
   new CanvasWidgetEngine(material).drawBox(c,new BoxWidget(10,10,80,80),WidgetStyle.of(0xff456789,0,20,0).withCornerShape(CornerShape.CHAMFER_4).withCornerMask(mask),new Paint(3));
   ok((c.pixel(50,50)>>>24)>0,"mask center "+mask);
   int[] xs={12,88,88,12},ys={12,12,88,88},bits={CornerShape.TOP_LEFT,CornerShape.TOP_RIGHT,CornerShape.BOTTOM_RIGHT,CornerShape.BOTTOM_LEFT};
   for(int i=0;i<4;i++)ok(((c.pixel(xs[i],ys[i])>>>24)==0)==((mask&bits[i])!=0),material.getClass()+" mask "+mask+" corner "+i);
  }
  android.content.Context context=new android.content.Context();
  ThemeCatalog catalog=ThemeCatalog.load(context);
  extendedChecks(catalog,context);
  String[] names={"round","squircle","chamfer","chamfer_diag"};
  ok(CornerShape.fromName("chamfer_4")==CornerShape.CHAMFER_4,"engine alias");
  CornerShape[] expected={CornerShape.ROUND,CornerShape.SQUIRCLE,CornerShape.CHAMFER_4,CornerShape.CHAMFER_DIAG};
  try {
   java.lang.reflect.Method blur=WidgetThemeBridge.class.getDeclaredMethod("effectiveBlurRadius",ThemeSpec.class,ThemeSpec.SurfaceRole.class);
   blur.setAccessible(true);
   for(int i=0;i<names.length;i++){
    ThemeSpec theme=catalog.find("motion_"+names[i]);ok(theme!=null,"JSON theme "+names[i]);
    ok(new WidgetThemeBridge().engineFor(theme,ThemeSpec.SurfaceRole.NAVIGATION_DOCK).getMaterial() instanceof LiquidGlassMaterial,"glass surface "+names[i]);
    ok(WidgetThemeBridge.resolveCornerShape(theme,ThemeSpec.SurfaceRole.NAVIGATION_DOCK)==expected[i],"JSON shape "+names[i]);
    ok(theme.hasExplicitBlur(ThemeSpec.SurfaceRole.NAVIGATION_DOCK)&&((Integer)blur.invoke(null,theme,ThemeSpec.SurfaceRole.NAVIGATION_DOCK))==0,"JSON zero blur "+names[i]);
   }
  }catch(Exception e){throw new RuntimeException(e);}
  new ThemeSettingsStore(context).saveReduceMotion(true);
  ok(new ThemeSettingsStore(context).reduceMotion(),"persist true");
  new ThemeSettingsStore(context).saveReduceMotion(false);
  ok(!new ThemeSettingsStore(context).reduceMotion(),"persist false");
  dockAndMediaMotionChecks();
 }
 static int diffRect(java.awt.image.BufferedImage a,java.awt.image.BufferedImage b,int x0,int x1,int y0,int y1){
  int n=0;for(int y=Math.max(0,y0);y<Math.min(480,y1);y++)for(int x=Math.max(0,x0);x<Math.min(800,x1);x++)if(a.getRGB(x,y)!=b.getRGB(x,y))n++;return n;
 }
 static void dockAndMediaMotionChecks()throws Exception{
  String prevClock=System.getProperty("dashboard.preview.clock");
  System.setProperty("dashboard.preview.clock","13:36");
  long prevNow=android.os.SystemClock.now;
  boolean prevLive=android.os.SystemClock.liveUiClock;
  try{
   WidgetEngineFlags.setEngineMode(WidgetEngineFlags.ENGINE_WIDGET_CANVAS);
   android.os.SystemClock.liveUiClock=false;
   DashboardDesktop.fixture("received","js");
   android.app.Activity a=new android.app.Activity();
   new ThemeSettingsStore(a).save("f1_2");
   a.getSharedPreferences("pit_vehicle_ui",0).edit().putInt("dashboard_page",DashboardPage.F1).apply();
   DashboardView cleanView=DashboardDesktop.create(a,PreviewProfile.ALL[0]);
   Canvas cleanF1=DashboardDesktop.draw(cleanView);
   ThemeSpec f1Theme=(ThemeSpec)field(cleanView,"activeTheme");
   DashboardPage.Bounds leftMenu=DashboardPage.leftMenuBounds(f1Theme);
   DashboardPage.Menu menu=(DashboardPage.Menu)field(cleanView,"pageMenu");
   DashboardView clickView=DashboardDesktop.create(a,PreviewProfile.ALL[0]);
   long t=2000L;android.os.SystemClock.now=t;
   for(int page:new int[]{DashboardPage.PERFORMANCE,DashboardPage.OVERVIEW,DashboardPage.GAUGES,DashboardPage.F1}){
    DashboardPage.Bounds nb=DashboardPage.navigationBounds(f1Theme,menu,page,800);
    DashboardDesktop.tap(clickView,nb.atX(.5f),nb.atY(.5f));
    t+=250L;android.os.SystemClock.now=t;
   }
   ok(!clickView.hasActiveUiMotion(),"dock click motion settles cleanly after 250ms");
   WidgetInteractionController ic=(WidgetInteractionController)field(clickView,"interactionController");
   ok(!ic.hasActive(t),"interaction controller has zero lingering dock slots");
   Canvas afterClicks=DashboardDesktop.draw(clickView);
   ok(diffRect(cleanF1.image(),afterClicks.image(),0,(int)Math.ceil(leftMenu.right()),0,480)==0,"zero ghost pixels remain on left dock after clicking multiple buttons");
   DashboardPage.Regions closedReg=DashboardPage.regions(800,480,f1Theme,false);
   DashboardPage.Content f1Content=new DashboardPage.Content(f1Theme,"f1",closedReg,true);
   DashboardPage.Bounds toggle=MediaBar.footerToggleBounds(f1Content,true);
   t=3000L;android.os.SystemClock.now=t;
   DashboardDesktop.tap(clickView,closedReg.left+toggle.atX(.5f)*closedReg.scale,closedReg.top+toggle.atY(.5f)*closedReg.scale);
   ok((Boolean)field(clickView,"media"),"bottom media bar toggle opens expanded right media mode");
   DashboardPage.Regions expReg=DashboardPage.regions(800,480,f1Theme,true);
   Canvas open0=DashboardDesktop.draw(clickView);
   ok(diffRect(afterClicks.image(),open0.image(),792,800,20,460)==0,"t=0ms has no 8px right-edge media sliver");
   t=3110L;android.os.SystemClock.now=t;
   Canvas openMid=DashboardDesktop.draw(clickView);
   ok(clickView.hasActiveUiMotion(),"media panel opening animates at 110ms");
   ok(diffRect(open0.image(),openMid.image(),(int)Math.ceil(expReg.media.x),800,(int)expReg.media.y,(int)expReg.media.bottom())>0,"right media panel slides into media region");
   ok(diffRect(open0.image(),openMid.image(),(int)Math.ceil(leftMenu.right()),(int)Math.floor(expReg.content.right()),(int)expReg.content.y,(int)expReg.content.bottom())==0,"opening transition never draws footer over F1 bottom cards");
   t=3260L;android.os.SystemClock.now=t;
   Canvas openSettled=DashboardDesktop.draw(clickView);
   ok(!clickView.hasActiveUiMotion(),"media opening settles by 260ms");
   ok(diffRect(open0.image(),openSettled.image(),(int)Math.ceil(leftMenu.right()),(int)Math.floor(expReg.content.right()),(int)expReg.content.y,(int)expReg.content.bottom())==0,"settled F1 content untouched by footer");
   boolean rightMediaText=false,footerLeak=false;
   for(android.graphics.Canvas.TextDraw cmd:openSettled.commands){
    if(cmd.deviceX>=expReg.media.x&&cmd.text.equals(com.veloster.i18n.UiText.t("미디어 데이터 없음")))rightMediaText=true;
    if(cmd.deviceX<expReg.media.x&&cmd.deviceY>=400&&cmd.text.equals(com.veloster.i18n.UiText.t("미디어 데이터 없음")))footerLeak=true;
   }
   ok(rightMediaText,"settled right media panel visibly renders track metadata");
   ok(!footerLeak,"settled expanded view renders no bottom footer over PEDAL/BRAKE");
   float[] closePt=null;
   for(float yy=expReg.media.y;yy<expReg.media.bottom()&&closePt==null;yy+=2f)
    for(float xx=expReg.media.x;xx<expReg.media.right();xx+=2f)
     if(MediaBar.regionHit(f1Theme,expReg.media,xx,yy,false)==MediaBar.TOGGLE){closePt=new float[]{xx+1f,yy+1f};break;}
   ok(closePt!=null,"expanded right panel cover toggle hit point exists");
   t=3500L;android.os.SystemClock.now=t;
   DashboardDesktop.tap(clickView,closePt[0],closePt[1]);
   ok(!(Boolean)field(clickView,"media"),"tapping right panel cover closes expanded media");
   Canvas close0=DashboardDesktop.draw(clickView);
   t=3610L;android.os.SystemClock.now=t;
   Canvas closeMid=DashboardDesktop.draw(clickView);
   ok(clickView.hasActiveUiMotion(),"closing transition animates bottom footer");
   t=3760L;android.os.SystemClock.now=t;
   Canvas closeSettled=DashboardDesktop.draw(clickView);
   ok(!clickView.hasActiveUiMotion(),"closing transition settles by 260ms");
   ok(diffRect(close0.image(),closeSettled.image(),(int)Math.ceil(leftMenu.right()),(int)(f1Content.x+f1Content.width),(int)f1Content.y,(int)Math.floor(f1Content.y+f1Content.height))==0,"closing right panel never overlaps re-expanded F1 content");
   ok(diffRect(closeMid.image(),closeSettled.image(),(int)Math.ceil(leftMenu.right()),(int)(f1Content.x+f1Content.width),(int)f1Content.y,(int)Math.floor(f1Content.y+f1Content.height))==0,"mid-close rising footer stays clipped below F1 content");
   ok(diffRect(close0.image(),closeMid.image(),(int)f1Content.x,(int)(f1Content.x+f1Content.width),(int)Math.ceil(f1Content.y+f1Content.height),480)>0,"footer slides cleanly inside reserved footer area");
   android.os.SystemClock.now=2000L;
   android.os.SystemClock.liveUiClock=true;
   long u0=android.os.SystemClock.uptimeMillis(),e0=android.os.SystemClock.elapsedRealtime();
   Thread.sleep(25);
   long u1=android.os.SystemClock.uptimeMillis(),e1=android.os.SystemClock.elapsedRealtime();
   ok(u1>u0&&e0==2000L&&e1==2000L,"liveUiClock advances uptimeMillis while preserving elapsedRealtime fixtures");
  }finally{
   android.os.SystemClock.liveUiClock=prevLive;
   android.os.SystemClock.now=prevNow;
   if(prevClock==null)System.clearProperty("dashboard.preview.clock");
   else System.setProperty("dashboard.preview.clock",prevClock);
  }
 }
} ''', encoding="utf-8")
            java, javac = java_tools()
            subprocess.run([javac, "-encoding", "UTF-8", "-cp", str(classes), "-d", str(classes), str(source)], check=True)
            subprocess.run([java, "-Djava.awt.headless=true", "-Ddashboard.preferences.dir=" + str(Path(folder) / "preferences"), "-Ddashboard.assets=" + str(assets), "-cp", str(classes), "GeometryHost"], check=True)

if __name__ == '__main__':
    unittest.main()
