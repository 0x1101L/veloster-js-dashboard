"""The Glass Dock design through the real DashboardView: touch, page changes and shown values."""
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
sys.path[:0] = [str(ROOT / 'studio'), str(ROOT / 'tools')]
from dashboard_runtime import compile_runtime

HARNESS = r'''
import android.app.Activity;import android.graphics.Canvas;import android.view.MotionEvent;
import com.veloster.dashboard.theme.*;import com.veloster.dashboard.vehicle.*;import com.veloster.dashboard.view.*;import com.veloster.dashboard.view.glass.GlassScreen;
import com.veloster.dashboard.view.widget.WidgetEngineFlags;import com.veloster.i18n.LanguageSettings;import java.lang.reflect.*;
public class GlassScreenHostTest {
 static DashboardView v;static Telemetry d;static PreviewProfile p;static ThemeCatalog catalog;static Activity act;static int checks;
 static void ok(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
 static Object get(Object o,String n)throws Exception{Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);return f.get(o);}
 static void set(Object o,String n,Object value)throws Exception{Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);f.set(o,value);}
 static void put(int signal,float value){d.externalValue(signal,value,true,android.os.SystemClock.now,"t");}
 static java.util.List<String> settle()throws Exception{for(int i=0;i<30;i++){android.os.SystemClock.now+=60;DashboardDesktop.draw(v);}values();return DashboardDesktop.draw(v).texts;}
 static java.util.List<String> values()throws Exception{put(2,92);put(29,38);put(14,31);put(26,14.1f);put(35,420);put(18,34);put(19,35);put(20,33);put(21,32);put(7,132);put(8,104);put(17,.8f);put(16,245);put(11,.6f);put(12,-.8f);put(30,92);put(10,0);return null;}
 static void drag(float x,float y,float dx)throws Exception{v.onTouchEvent(new MotionEvent(0,x,y));if(dx!=0)for(int i=1;i<=4;i++)v.onTouchEvent(new MotionEvent(2,x+dx*i/4,y));v.onTouchEvent(new MotionEvent(1,x+dx,y));}
 static java.util.List<String> tap(float x,float y)throws Exception{drag(x,y,0);return settle();}
 static int page()throws Exception{return (Integer)get(((JsPitRenderer)get(v,"jsRenderer")).glass(),"current");}
 static void open(String theme,String engine)throws Exception{
  WidgetEngineFlags.setEngineMode(engine);v=DashboardDesktop.create(act,p,true);DashboardDesktop.refreshEditorTheme(act,v,catalog,theme,true,"overview");d.externalInput(true);d.clear();d.externalInput(true);values();
 }
 public static void main(String[] a)throws Exception{
  act=new Activity();LanguageSettings.save(act,"ko");LanguageSettings.init(act);catalog=ThemeCatalog.load(act);
  for(PreviewProfile x:PreviewProfile.ALL)if(x.id.equals("js"))p=x;
  DashboardDesktop.fixture("received",p.fixture);d=(Telemetry)DashboardDesktop.field(DashboardView.class,"DATA");
  for(String theme:new String[]{"glass_dock","glass_dock_dark"}){
   open(theme,"widget_canvas");
   java.util.List<String> t=settle();
   ok(page()==GlassScreen.DASH&&t.contains("34")&&t.contains("32")&&t.contains("92°")&&t.contains("0.8")&&t.contains("부스트"),theme+" first slide "+t);
   ok(!t.contains("TCS 꺼짐")&&!t.contains("ABS 경고등"),"a signal that never arrived is not a warning");
   put(31,0);t=DashboardDesktop.draw(v).texts;ok(t.contains("TCS 꺼짐"),"switched off TCS");
   put(32,0);t=DashboardDesktop.draw(v).texts;ok(t.contains("TCS · ESC 꺼짐"),"both off");
   put(33,1);t=DashboardDesktop.draw(v).texts;ok(t.contains("ABS 경고등")&&!t.contains("TCS · ESC 꺼짐"),"the lamp comes first");
   put(31,1);put(32,1);put(33,0);
   drag(300,250,-50);t=settle();ok(t.contains("부스트"),"a short drag springs back");
   drag(300,250,200);t=settle();ok(t.contains("부스트"),"no slide before the first");
   drag(300,250,-200);t=settle();ok(t.contains("최대")&&t.contains("245")&&t.contains("1.0"),"second slide "+t);
   drag(300,250,-200);t=settle();ok(t.contains("5분 전")&&t.contains("배터리")&&!t.contains("DCT 클러치"),"third slide "+t);
   d.externalDctObserved(true);d.externalDct(84,81,android.os.SystemClock.now);t=DashboardDesktop.draw(v).texts;
   ok(t.contains("DCT 클러치")&&t.contains("84°")&&t.contains("81°")&&!t.contains("배터리"),"clutch temperatures replace battery and outside "+t);
   t=tap(43,114);ok(page()==GlassScreen.DASH&&t.contains("부스트")&&t.contains("34"),"the dashboard icon returns to the first slide");
   t=tap(600,340);ok(page()==GlassScreen.MUSIC,"the media card opens music");
   t=tap(43,178);ok(page()==GlassScreen.F1&&t.contains("4")&&t.contains("132")&&t.contains("횡가속"),"F1 "+t);
   t=tap(43,306);ok(page()==GlassScreen.GAUGES,"gauges");t=tap(43,370);ok(page()==GlassScreen.GRAPHS,"graphs");
   t=tap(43,440);ok(page()==GlassScreen.HOME&&t.contains("순정 화면"),"home "+t);
   t=tap(43,440);ok(page()==GlassScreen.GRAPHS,"home again returns");
   tap(43,440);drag(500,250,-200);t=settle();ok(t.contains("재시작"),"second home page");
   drag(178,122,2);t=settle();ok(page()==GlassScreen.HOME,"an app of the other program does not change the page");
   drag(300,250,200);settle();t=tap(353,308);ok(page()==GlassScreen.SETTINGS&&t.contains("UI 설정"),"settings from home "+t);
   t=tap(118,25);ok(page()==GlassScreen.HOME,"back from settings returns home "+t);
   t=tap(353,122);ok(page()==GlassScreen.F1,"F1 from home");
   ((DashboardPage.Menu)get(v,"pageMenu")).visible(DashboardPage.F1,false);
   t=tap(43,178);ok(page()==GlassScreen.MUSIC,"a hidden page leaves the dock");
   ((DashboardPage.Menu)get(v,"pageMenu")).visible(DashboardPage.F1,true);
   tap(43,114);set(v,"mediaButtons",Boolean.FALSE);settle();tap(661,418);ok(page()==GlassScreen.MUSIC,"without buttons the whole card opens music");
   tap(43,114);v.onTouchEvent(new MotionEvent(0,43,178));v.onTouchEvent(new MotionEvent(2,43,320));v.onTouchEvent(new MotionEvent(1,43,320));settle();
   ok(page()==GlassScreen.DASH,"sliding off a dock icon does nothing");
   d.clear();d.externalInput(true);for(int i=0;i<3;i++){android.os.SystemClock.now+=1000;t=DashboardDesktop.draw(v).texts;}
   ok(t.contains("--")&&!t.contains("0.0")&&!t.contains("34"),"nothing is invented without data "+t);
   for(String s:t)ok(!s.contains("오일"),"the JS dashboard has no oil temperature");
  }
  DashboardPage.Regions r=DashboardPage.regions(800,480,(ThemeSpec)get(v,"activeTheme"),false);
  WidgetEngineFlags.setEngineMode("legacy");ok(!GlassScreen.supports((ThemeSpec)get(v,"activeTheme"),r),"the legacy engine keeps the shared shell");
  WidgetEngineFlags.setEngineMode("widget_canvas");
  for(String id:catalog.all().keySet())if(!id.startsWith("glass_dock"))ok(!GlassScreen.supports(catalog.find(id),DashboardPage.regions(800,480,catalog.find(id),false)),id+" keeps the shared shell");
  ThemeSpec glass=catalog.find("glass_dock");ok(!GlassScreen.supports(glass,DashboardPage.regions(1920,720,glass,false)),"wide displays keep the shared shell");
  System.out.println("PASS glass screen "+checks);
 }
}
'''


class GlassScreenTests(unittest.TestCase):
    def test_touch_pages_and_values(self):
        with tempfile.TemporaryDirectory(prefix='dashboard-glass-screen-') as folder:
            java, classes = compile_runtime(folder)
            harness = Path(folder) / 'GlassScreenHostTest.java'
            harness.write_text(HARNESS, encoding='utf-8')
            subprocess.run([str(Path(java).with_name('javac')), '-nowarn', '-encoding', 'UTF-8', '-cp', str(classes),
                            '-d', str(classes), str(harness)], check=True)
            (Path(folder) / 'prefs').mkdir()
            result = subprocess.run([java, '-Djava.awt.headless=true', '-Ddashboard.assets=' + str(ROOT / 'themes/assets'),
                                     '-Ddashboard.preferences.dir=' + str(Path(folder) / 'prefs'),
                                     '-cp', str(classes), 'GlassScreenHostTest'], capture_output=True, text=True, timeout=120)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn('PASS glass screen', result.stdout)


if __name__ == '__main__':
    unittest.main()
