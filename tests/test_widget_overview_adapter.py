"""Host checks for the opt-in Overview card adapter."""
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'tools'))
from dashboard_runtime import compile_runtime
from test_quick_entry_runtime import java_tools


class WidgetOverviewAdapterTests(unittest.TestCase):
    def test_compound_cards_and_text_ownership(self):
        with tempfile.TemporaryDirectory(prefix='overview-cards-') as folder:
            _, classes = compile_runtime(folder)
            source = Path(folder) / 'OverviewCardsHost.java'
            source.write_text('''
import android.graphics.Canvas;
import com.veloster.dashboard.theme.ThemeSpec;
import com.veloster.dashboard.vehicle.Telemetry;
import com.veloster.dashboard.view.overview.*;
import java.lang.reflect.Method;
public class OverviewCardsHost {
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 static int count(Canvas c,String s){int n=0;for(String t:c.texts)if(s.equals(t))n++;return n;}
 static Canvas render(boolean js,int signal,Telemetry t,long now){
  OverviewLayout l=new OverviewLayout();l.profile(!js,js,false);l.configuredSignals(new int[]{signal});l.viewport(800,480);
  Canvas c=new Canvas(800,480);Telemetry.Sample[] samples=t.snapshot(now);
  if(js){JsOverviewRenderer r=new JsOverviewRenderer();r.setTheme(ThemeSpec.original());r.draw(c,samples,l,false,true,t.dctTemperatures(now),Telemetry.JsDriveMode.NORMAL,0);}
  else {OverviewRenderer r=new OverviewRenderer();r.setTheme(ThemeSpec.original());r.draw(c,samples,l,true,false);}
  return c;
 }
 public static void main(String[] args)throws Exception{
  System.setProperty("dashboard.widget.overview","true");
  Method put=Telemetry.class.getDeclaredMethod("put",int.class,float.class,boolean.class,long.class);put.setAccessible(true);
  for(boolean js:new boolean[]{false,true}){
   Telemetry t=new Telemetry();t.profile(!js,js,false);
   int[] signals=js?new int[]{0,Telemetry.TPMS_FL,Telemetry.TCS,Telemetry.CLUSTER_FUEL,1}:new int[]{0,Telemetry.TPMS_FL,Telemetry.PD_TCS_ENABLED};
   for(int signal:signals){Canvas c=render(js,signal,t,1000);check(!c.texts.isEmpty(),"missing card "+js+"/"+signal);}
   for(int i=0;i<Telemetry.LABELS.length;i++)put.invoke(t,i,37f,true,1000L);
   put.invoke(t,0,2400f,true,1000L);
   if(js){byte[] reply=new byte[36];reply[0]=0x62;reply[1]=1;reply[2]=(byte)0xa4;reply[33]=60;reply[35]=70;t.jsDctTemperatureReply(reply,1000);}
   for(int signal:signals){Canvas c=render(js,signal,t,1000);check(!c.texts.isEmpty(),"normal card "+js+"/"+signal);Canvas stale=render(js,signal,t,61000);check(!stale.texts.isEmpty(),"stale card "+js+"/"+signal);}
   Canvas rpm=render(js,0,t,1000);check(count(rpm,"2400")==1,"single RPM readout "+rpm.texts);
   if(js){Canvas dct=render(true,1,t,1000);check(count(dct,"80")==1&&count(dct,"100")==1,"single DCT readouts "+dct.texts);Canvas stale=render(true,1,t,61000);check(count(stale,"80")==0&&count(stale,"100")==0,"expired DCT values absent");}
  }
  System.out.println("PASS profile card states and gauge text ownership");
 }
}
''', encoding='utf-8')
            java, javac = java_tools()
            subprocess.run([javac, '-encoding', 'UTF-8', '-cp', str(classes), '-d', str(classes), str(source)], check=True)
            result = subprocess.run([java, '-Djava.awt.headless=true', '-Ddashboard.assets=' + str(ROOT / 'apps/dashboard/src/0x1101L/assets'), '-cp', str(classes), 'OverviewCardsHost'], capture_output=True, text=True, timeout=90)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn('PASS profile card states and gauge text ownership', result.stdout)

    def test_preview_compiles_and_renders_themes(self):
        from js_ui_preview import Renderer
        with tempfile.TemporaryDirectory(prefix='overview-preview-') as folder:
            with patch.dict('os.environ', {'JAVA_TOOL_OPTIONS': '-Ddashboard.widget.overview=true'}):
                renderer = Renderer(folder)
                try:
                    for vehicle in ('js', 'pd'):
                        renderer.render(folder, [7], ['received'], ['en'],
                                        themes=('original', 'material_auto_cowork', 'f1_2'), vehicle=vehicle)
                finally:
                    renderer.close()

    def test_rpm_modes_and_freshness(self):
        with tempfile.TemporaryDirectory(prefix='overview-adapter-') as folder:
            _, classes = compile_runtime(folder)
            source = Path(folder) / 'OverviewAdapterHost.java'
            source.write_text('''
import android.graphics.Canvas;
import com.veloster.dashboard.theme.ThemeSpec;
import com.veloster.dashboard.vehicle.Telemetry;
import com.veloster.dashboard.view.gauge.GaugeRenderer;
import com.veloster.dashboard.view.overview.OverviewLayout;
import com.veloster.dashboard.view.overview.OverviewRenderer;
import java.lang.reflect.Field;
import java.util.Arrays;
public class OverviewAdapterHost {
 static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
 static void flags(String mode){System.clearProperty("dashboard.widget.engine");System.clearProperty("dashboard.widget.overview");System.clearProperty("dashboard.widget.overview.gauge");if(mode.length()>0)System.setProperty("dashboard.widget."+mode,"true");}
 static int[] render(OverviewRenderer r,OverviewLayout l,Telemetry.Sample[] s,String mode){flags(mode);Canvas c=new Canvas(800,480);r.draw(c,s,l,false,false);return c.image().getRGB(0,0,800,480,null,0,800);}
 static void rpm(Telemetry t,int v,long now){byte[] b=new byte[8];int raw=v*4;b[1]=(byte)(raw>>8);b[2]=(byte)raw;t.rpm(b,now);}
 public static void main(String[] args)throws Exception{
  Field f=Class.forName("com.veloster.dashboard.view.DashboardView").getDeclaredField("DATA");f.setAccessible(true);Telemetry t=(Telemetry)f.get(null);
  OverviewLayout l=new OverviewLayout();l.profile(true,false,false);l.configuredSignals(new int[]{0});l.style(0,0);l.viewport(800,480);
  OverviewRenderer r=new OverviewRenderer();r.setTheme(ThemeSpec.original());
  check(GaugeRenderer.min(0,Telemetry.UNITS[0])==0&&GaugeRenderer.max(0,Telemetry.UNITS[0])==8000&&"rpm".equals(Telemetry.UNITS[0]),"RPM range/unit");
  check(!t.snapshot(1000)[0].seen,"missing sample");
  int[] values={0,2400,6400,8000};int[] previous=null;
  for(int v:values){rpm(t,v,1000);Telemetry.Sample[] s=t.snapshot(1000);check(s[0].valid&&s[0].value==v,"integer rpm");int[] legacy=render(r,l,s,"");int[] narrow=render(r,l,s,"overview.gauge");int[] full=render(r,l,s,"overview");int[] master=render(r,l,s,"engine");check(Arrays.equals(full,master),"master and full");check(Arrays.equals(legacy,render(r,l,s,"")),"default off exact pixels");check(!Arrays.equals(legacy,narrow)&&!Arrays.equals(legacy,full),"enabled output");if(previous!=null)check(!Arrays.equals(previous,full),"full values differ");previous=full;}
  check(t.snapshot(60999)[0].valid,"fresh before 60s");check(t.snapshot(61000)[0].stale&&!t.snapshot(61000)[0].valid,"stale at 60s");
  flags("");System.out.println("PASS RPM modes and freshness");
 }
}
''', encoding='utf-8')
            java, javac = java_tools()
            subprocess.run([javac, '-encoding', 'UTF-8', '-cp', str(classes), '-d', str(classes), str(source)], check=True)
            result = subprocess.run([java, '-Djava.awt.headless=true', '-Ddashboard.assets=' + str(ROOT / 'apps/dashboard/src/0x1101L/assets'), '-cp', str(classes), 'OverviewAdapterHost'], capture_output=True, text=True, timeout=90)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn('PASS RPM modes and freshness', result.stdout)
