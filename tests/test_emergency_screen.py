"""A page that cannot be drawn must leave a readable screen, not end the app."""
import os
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
import com.veloster.dashboard.theme.*;import com.veloster.dashboard.vehicle.*;import com.veloster.dashboard.view.*;
import com.veloster.i18n.LanguageSettings;import java.lang.reflect.*;
public class EmergencyHostTest {
 static DashboardView v;static Telemetry d;
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);}
 static Field field(String n)throws Exception{Field f=DashboardView.class.getDeclaredField(n);f.setAccessible(true);return f;}
 static void put(int signal,float value){d.externalValue(signal,value,true,android.os.SystemClock.now,"t");}
 static Canvas draw(){android.os.SystemClock.now+=400;put(7,63);put(0,2400);put(2,91);Canvas c=new Canvas(v.getWidth(),v.getHeight());v.draw(c);return c;}
 static void touch(int action){v.onTouchEvent(new MotionEvent(action,400,240));}
 public static void main(String[] a)throws Exception{
  Activity act=new Activity();ThemeCatalog catalog=ThemeCatalog.load(act);
  PreviewProfile js=PreviewProfile.ALL[0];DashboardDesktop.fixture("received",js.fixture);d=(Telemetry)field("DATA").get(null);
  for(String theme:new String[]{"glass_dock","glass_dock_dark","auto_rail","split_window_dark","split_window_light","side_view_dark","side_view_light"})for(String language:new String[]{"ko","en"})for(int width:new int[]{800,1920}){
   LanguageSettings.save(act,language);LanguageSettings.init(act);
   v=DashboardDesktop.create(act,js,true);v.setSize(width,width==800?480:720);DashboardDesktop.refreshEditorTheme(act,v,catalog,theme,true,"overview");d.externalInput(true);
   Method open=DashboardView.class.getDeclaredMethod("selectMenuTarget",int.class);open.setAccessible(true);open.invoke(v,DashboardPage.SETTINGS);
   java.util.List<String> page=draw().texts;ok(field("drawFailure").get(v)==null&&!page.contains("NullPointerException"),"a normal page");
   Field broken=field("mediaState");Object media=broken.get(v);broken.set(v,null);
   Canvas c=draw();
   ok(c.texts.contains("63")&&c.texts.contains("2400")&&c.texts.contains("91")&&c.texts.contains("NullPointerException"),"speed, rpm and coolant stay readable "+c.texts);
   ok(c.texts.contains(language.equals("ko")?"화면을 그리지 못했습니다":"This page could not be drawn"),"the reason is translated "+c.texts);
   ok(c.pixel(2,2)==0xff000000&&c.pixel(width-3,2)==0xff000000,"nothing of the broken page shows through");
   if(theme.equals("glass_dock")&&width==800)javax.imageio.ImageIO.write(c.image(),"png",new java.io.File(a[0],"emergency-"+language+".png"));
   put(7,0);android.os.SystemClock.now+=Telemetry.STALE_MS+1;Canvas old=new Canvas(v.getWidth(),v.getHeight());v.draw(old);
   ok(old.texts.contains("--")&&!old.texts.contains("2400"),"old values are not shown as current "+old.texts);
   touch(1);ok(field("drawFailure").get(v)!=null,"only a whole tap retries");
   touch(0);touch(3);touch(1);ok(field("drawFailure").get(v)!=null,"a cancelled touch does not retry");
   touch(0);touch(1);c=draw();ok(c.texts.contains("NullPointerException"),"a page that is still broken comes back here");
   broken.set(v,media);touch(0);touch(1);draw();c=draw();
   ok(field("drawFailure").get(v)==null&&!(Boolean)field("settingsVisible").get(v)&&!c.texts.contains("NullPointerException")&&!c.texts.isEmpty(),"a tap returns to the overview "+c.texts);
  }
  System.out.println("PASS emergency screen");
 }
}
'''


class EmergencyScreenTests(unittest.TestCase):
    def test_broken_page_keeps_the_app_alive(self):
        with tempfile.TemporaryDirectory(prefix='dashboard-emergency-') as folder:
            java, classes = compile_runtime(folder)
            source = Path(folder) / 'EmergencyHostTest.java'
            source.write_text(HARNESS, encoding='utf-8')
            result = subprocess.run([str(Path(java).with_name('javac')), '-encoding', 'UTF-8', '-cp', str(classes),
                                     '-d', str(classes), str(source)], capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stderr)
            result = subprocess.run([java, '-Djava.awt.headless=true', '-Ddashboard.assets=' + str(ROOT / 'themes/assets'),
                                     '-cp', str(classes), 'EmergencyHostTest', os.environ.get('EMERGENCY_SHOTS', folder)],
                                    capture_output=True, text=True, timeout=90)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn('PASS emergency screen', result.stdout)


if __name__ == '__main__':
    unittest.main()
