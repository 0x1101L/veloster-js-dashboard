"""Host smoke coverage for opt-in cluster and performance adapters."""
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path[:0] = [str(ROOT / 'studio'), str(ROOT / 'tools')]
sys.path.insert(0, str(ROOT / 'tests'))


class ClusterPerformanceAdapterSmokeTests(unittest.TestCase):
    def test_preview_opt_in_rendering_and_legacy_identity(self):
        self.check_rendering(False)

    def test_runtime_opt_in_rendering_and_legacy_identity(self):
        self.check_rendering(True)

    def check_rendering(self, runtime):
        from js_ui_preview import Renderer
        from dashboard_runtime import compile_runtime
        from test_quick_entry_runtime import java_tools

        with tempfile.TemporaryDirectory(prefix='cluster-performance-adapter-') as folder:
            if runtime:
                java, classes = compile_runtime(folder)
            else:
                renderer = Renderer(folder)
                java = renderer.compile()
                classes = renderer.classes
            _, javac = java_tools()
            source = Path(folder) / 'AdapterSmoke.java'
            source.write_text('''import android.graphics.Canvas;
import com.veloster.dashboard.vehicle.Telemetry;
import com.veloster.dashboard.view.PitRenderer;
import com.veloster.dashboard.view.JsPitRenderer;
public final class AdapterSmoke {
 static Canvas draw(boolean js, boolean f1, long now) {
  Telemetry t=new Telemetry();t.profile(!js,js,false);t.speed(75,1000);
  t.rpm(new byte[]{0,0x22,0x38,0,0,0,0,0},1000);
  Canvas c=new Canvas(800,480);
  if(js){JsPitRenderer r=new JsPitRenderer();r.setPerformancePage(!f1);r.draw(c,800,480,f1,t,now,6000,false,null);}
  else {PitRenderer r=new PitRenderer();r.setPerformancePage(!f1);r.draw(c,800,480,f1,t,now,6000,false,null);}
  return c;
 }
 static Telemetry.Sample sample(float value,boolean valid,boolean stale)throws Exception {
  java.lang.reflect.Constructor<Telemetry.Sample> c=Telemetry.Sample.class.getDeclaredConstructor(float.class,boolean.class,boolean.class,boolean.class,boolean.class,long.class,boolean.class,long.class,long.class,long.class,String.class);
  c.setAccessible(true);return c.newInstance(value,valid,false,true,stale,stale?10000L:0L,false,0L,0L,1L,"test");
 }
 static Canvas signedGauge(String type,float value,boolean valid,boolean stale)throws Exception {
  Object renderer=Class.forName("com.veloster.dashboard.view.performance."+type).getConstructor().newInstance();
  java.lang.reflect.Field area=renderer.getClass().getDeclaredField("area");area.setAccessible(true);
  area.set(renderer,new com.veloster.dashboard.view.DashboardPage.Bounds(14,60,772,406));
  Telemetry.Sample[] samples=new Telemetry().snapshot(1000);samples[11]=sample(value,valid,stale);
  java.lang.reflect.Field field=renderer.getClass().getDeclaredField("samples");field.setAccessible(true);field.set(renderer,samples);
  java.lang.reflect.Method bar=renderer.getClass().getDeclaredMethod("widgetBar",Canvas.class,float.class,float.class,float.class,float.class,int.class,float.class,float.class);
  bar.setAccessible(true);Canvas c=new Canvas(800,480);bar.invoke(renderer,c,100f,100f,100f,6f,11,-1f,1f);return c;
 }
 static void signedGauges()throws Exception {
  for(String type:new String[]{"PerformanceRenderer","JsPerformanceRenderer"}) {
   Canvas zero=signedGauge(type,0,true,false),negative=signedGauge(type,-.8f,true,false),positive=signedGauge(type,.8f,true,false);
   if(negative.pixel(125,103)==zero.pixel(125,103)||negative.pixel(175,103)!=zero.pixel(175,103))throw new AssertionError(type+" negative direction");
   if(positive.pixel(175,103)==zero.pixel(175,103)||positive.pixel(125,103)!=zero.pixel(125,103))throw new AssertionError(type+" positive direction");
   same(zero,signedGauge(type,.8f,false,false));same(zero,signedGauge(type,.8f,false,true));
  }
 }
 static void same(Canvas a,Canvas b) {
  for(int y=0;y<480;y++)for(int x=0;x<800;x++)
   if(a.pixel(x,y)!=b.pixel(x,y))throw new AssertionError("disabled changed pixels");
 }
 public static void main(String[] args)throws Exception{
  signedGauges();
  for(boolean js:new boolean[]{false,true})for(boolean f1:new boolean[]{false,true}){
   String flag=f1?"dashboard.widget.cluster":"dashboard.widget.performance";
   System.clearProperty(flag);Canvas legacy=draw(js,f1,1000);
   System.setProperty(flag,"false");same(legacy,draw(js,f1,1000));
   System.setProperty(flag,"true");Canvas enabled=draw(js,f1,1000);
   java.util.List<String> before=new java.util.ArrayList<String>(legacy.texts),after=new java.util.ArrayList<String>(enabled.texts);
   java.util.Collections.sort(before);java.util.Collections.sort(after);
   if(!before.equals(after))throw new AssertionError("engines must show the same text: "+before+" / "+after);
   if(!enabled.texts.contains(f1?"GEAR":"PERFORMANCE"))throw new AssertionError("missing page content: "+enabled.texts);
   Canvas stale=draw(js,f1,62000);
   if(!stale.texts.contains("—") && !stale.texts.contains("SHIFT / LED —"))throw new AssertionError("missing stale state");
   System.clearProperty(flag);
  }
 }
}''', encoding='utf-8')
            result = subprocess.run([javac, '-encoding', 'UTF-8', '-cp', str(classes),
                                     '-d', str(classes), str(source)], capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stderr)
            result = subprocess.run([java, '-Djava.awt.headless=true', '-cp', str(classes),
                                     'AdapterSmoke'], capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
