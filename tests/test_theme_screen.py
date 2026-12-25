"""Pages described by a theme file, drawn and touched through the real DashboardView on the desktop renderer."""
from pathlib import Path
import json
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
sys.path[:0] = [str(ROOT / 'studio'), str(ROOT / 'tools')]

HARNESS = r'''
import android.app.Activity;import android.graphics.*;import android.view.MotionEvent;import com.veloster.dashboard.engine.canvas.core.CanvasWidgetEngine;import com.veloster.dashboard.engine.canvas.screen.*;import com.veloster.dashboard.theme.*;import com.veloster.dashboard.vehicle.*;import com.veloster.dashboard.view.*;import com.veloster.i18n.LanguageSettings;import java.lang.reflect.*;import java.util.*;
public class ScreenCheck{
 static DashboardView v;static Telemetry d;
 static void check(boolean ok,String m){if(!ok)throw new AssertionError(m);}
 static Object get(Object o,String n)throws Exception{Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);return f.get(o);}
 static void put(int s,float x){d.externalValue(s,x,true,android.os.SystemClock.now,"t");}
 static int count(List<String> l,String s){return Collections.frequency(l,s);}
 static void has(List<String> l,String... all){for(String x:all)check(l.contains(x),x+" missing in "+l);}
 static List<String> choose(int line)throws Exception{tap(360,75+62*line);DashboardDesktop.draw(v);android.os.SystemClock.now+=300;return DashboardDesktop.draw(v).texts;}
 static void tap(float x,float y){v.onTouchEvent(new MotionEvent(0,x,y));v.onTouchEvent(new MotionEvent(1,x,y));}
 static boolean page(int p)throws Exception{Object s=get(v,"pageState");Method m=s.getClass().getDeclaredMethod("is",int.class);m.setAccessible(true);return(Boolean)m.invoke(s,p);}
 static void go(int p)throws Exception{Method m=DashboardView.class.getDeclaredMethod("selectMenuTarget",int.class);m.setAccessible(true);m.invoke(v,p);}
 static ScreenLayout layout(String parts){return ScreenLayout.parse((Map<String,Object>)ThemeJsonParser.parse("{\"size\":[100,50],\"colors\":{\"a\":\"#FF102030\"},\"icons\":{\"i\":[{\"line\":\"M0 0a5 5 0 0 1 10 0\"}]},\"templates\":{\"t\":{\"type\":\"text\",\"at\":[0,9],\"text\":\"$k\"}},\"state\":{\"list\":\"one\"},\"pages\":{\"p\":"+parts+",\"q\":[]}}"));}
 static void rejected(String parts,String reason){
  try{layout(parts);}catch(IllegalArgumentException e){check(e.getMessage().contains(reason),"wrong reason: "+e.getMessage());return;}
  throw new AssertionError("accepted: "+parts);
 }
 /** Counts what is asked for; every value is the same object, as the contract requires. */
 static class Source implements ScreenSource{
  String value="5";float number=.5f;int tint;long now;boolean on=true;float[] track={1,2,Float.NaN,4,4};long revision;
  public String text(String k){return value;}public String label(String s){return s;}public float number(String k){return number;}public boolean flag(String k){return on;}
  public float[] track(String k){return track;}public long trackRevision(String k){return revision;}public float[] recent(String k){return track;}public int tint(String k){return tint;}public Bitmap image(String k){return null;}public Typeface face(int w){return Typeface.DEFAULT;}public long now(){return now;}
 }
 /** Five pages with one dock, which has to reach every other page and the settings. */
 static void sideView(Activity act,ThemeCatalog cat,PreviewProfile p,String name)throws Exception{
  v=DashboardDesktop.create(act,p,true);v.setSize(800,480);DashboardDesktop.refreshEditorTheme(act,v,cat,name,false,"overview");
  int[] pages={DashboardPage.OVERVIEW,DashboardPage.F1,DashboardPage.GAUGES,DashboardPage.GRAPHS};float[] x={37,286,438,514};int[] missing={10,8,9,10};
  d.externalInput(true);d.clear();d.externalInput(true);
  for(int i=0;i<4;i++){go(pages[i]);List<String> t=DashboardDesktop.draw(v).texts;check(count(t,"--")>=missing[i]-1,"empty page "+i+" "+t);}
  for(int i=0;i<3;i++){
   android.os.SystemClock.now+=500;put(2,92);put(29,38);put(14,31);put(26,14.1f);put(35,420);put(34,11.2f);put(17,.8f);put(18,34);put(19,35);put(20,33);put(21,32);
   put(0,2400);put(7,60);put(8,103);put(Telemetry.TORQUE,165);put(30,40);put(10,12);put(13,62);d.externalDct(70,78,android.os.SystemClock.now);d.externalJs(Telemetry.JsDriveMode.NORMAL,Float.NaN);DashboardDesktop.draw(v);
  }
  String[][] shown={{"92°","11.2","34","35","33","32","0.8","38°","14.1"},{"60","D3","2400","NORMAL","165","92°","78°"},{"92°","0.8","78°","38°","165","14.1","40"},{"92°","38°","40%","12","−62°","최고","최저"}};
  for(int i=0;i<4;i++){go(pages[i]);List<String> t=DashboardDesktop.draw(v).texts;has(t,"420","31°","10:24");has(t,shown[i]);check(!t.contains("--"),"page "+i+" "+t);}
  // From every page, and from the music page, to every other one.
  for(int from=0;from<4;from++)for(int i=0;i<4;i++){
   go(pages[from]);DashboardDesktop.draw(v);tap(x[i],458);check(page(pages[i]),"dock "+from+" to "+i);
   DashboardDesktop.draw(v);tap(362,458);check((Boolean)get(v,"media"),"music button");has(DashboardDesktop.draw(v).texts,"음악","420");
   tap(x[i],458);check(!(Boolean)get(v,"media")&&page(pages[i]),"from music to "+i);
  }
  go(DashboardPage.OVERVIEW);DashboardDesktop.draw(v);tap(120,376);check((Boolean)get(v,"media"),"music card");DashboardDesktop.draw(v);
  tap(686,458);check((Boolean)get(v,"settingsVisible"),"settings button");DashboardDesktop.draw(v);
  go(DashboardPage.GRAPHS);DashboardDesktop.draw(v);tap(120,384);check(count(DashboardDesktop.draw(v).texts,"−62°")==2,"steering graph");
  go(DashboardPage.F1);android.os.SystemClock.now+=100;put(0,6300);put(7,60);put(8,103);int side=DashboardDesktop.draw(v).pixel(300,140);check((side>>16&255)>(side&255)+80,"shift colour "+Integer.toHexString(side));
  go(DashboardPage.OVERVIEW);Bitmap b=((ThemeResources)get(v,"activeThemeResources")).art("car");check(b!=null&&b.getWidth()==928&&b.getHeight()==352,"car picture");
  v.setSize(1920,720);check(DashboardDesktop.draw(v).texts.contains("SPEED"),"wide display");
 }
 /** The view keeps asking for frames, so a failure has to end the program itself. */
 public static void main(String[] a){try{run(a);System.exit(0);}catch(Throwable e){e.printStackTrace();System.exit(1);}}
 static void run(String[] a)throws Exception{
  rejected("[{\"type\":\"dial\",\"at\":[0,0]}]","unknown part type");
  rejected("[{\"type\":\"box\",\"at\":[0,0,9,9],\"colour\":\"a\"}]","unknown property");
  rejected("[{\"type\":\"box\",\"at\":[0,0,9,9],\"color\":\"b\"}]","unknown colour");
  rejected("[{\"type\":\"icon\",\"at\":[0,0,9],\"icon\":\"none\"}]","unknown icon");
  rejected("[{\"use\":\"t\",\"with\":{\"other\":1}}]","no value for");
  rejected("[{\"type\":\"text\",\"at\":[0,0],\"text\":\"{a}{b}\"}]","one {key}");
  CanvasWidgetEngine engine=new CanvasWidgetEngine();Source s=new Source();
  ScreenLayout l=layout("[{\"use\":\"t\",\"with\":{\"k\":\"{x}\"}},{\"type\":\"text\",\"at\":[0,20],\"text\":\"<{x}>\"},{\"type\":\"graph\",\"at\":[0,0,100,50],\"key\":\"x\",\"color\":\"a\"},{\"type\":\"icon\",\"at\":[0,0,24],\"icon\":\"i\"},"
   +"{\"type\":\"box\",\"at\":[50,0,50,50],\"action\":\"go\",\"when\":\"on\",\"parts\":[{\"type\":\"box\",\"at\":[10,10,10,10],\"action\":\"inner\"}]}]");
  Canvas c=new Canvas(100,50);l.draw(c,engine,s,"p");check(c.texts.equals(Arrays.asList("5","<5>")),"texts "+c.texts);
  // Unchanged values keep their widgets; a changed or lost value replaces them.
  Object part=((Object[])get(l,"parts"))[1],graph=((Object[])get(l,"parts"))[2],text=get(part,"main"),curve=get(graph,"widget");
  l.draw(c,engine,s,"p");check(text==get(part,"main")&&curve==get(graph,"widget"),"widgets rebuilt without a change");
  s.value=null;s.revision++;c=new Canvas(100,50);l.draw(c,engine,s,"p");check(c.texts.equals(Arrays.asList("--","--")),"missing "+c.texts);check(curve!=get(graph,"widget"),"graph kept old points");
  Arrays.fill(s.track,Float.NaN);s.revision++;l.draw(c,engine,s,"p");check(get(graph,"widget")==null,"graph without values");
  check(l.touch(0,65,15,s)==null&&"inner".equals(l.touch(1,65,15,s)),"inner part first");
  l.touch(0,90,40,s);check("go".equals(l.touch(1,90,40,s)),"outer part");
  l.touch(0,90,40,s);l.touch(2,10,40,s);check(l.touch(1,90,40,s)==null,"finger left the part");
  l.touch(0,90,40,s);check(l.touch(3,90,40,s)==null&&l.touch(1,90,40,s)==null,"cancelled");
  l.touch(0,90,40,s);l.draw(c,engine,s,"q");l.draw(c,engine,s,"p");check(l.touch(1,90,40,s)==null,"page changed under the finger");
  try{l.draw(c,engine,s,"none");check(false,"unknown page");}catch(IllegalArgumentException e){}
  l.draw(c,engine,s,"p");s.on=false;l.touch(0,65,15,s);check(l.touch(1,65,15,s)==null,"hidden part took the tap");

  rejected("[{\"type\":\"box\",\"at\":[0,0,9,9],\"when\":\"other=one\"}]","unknown state");
  rejected("[{\"type\":\"box\",\"at\":[0,0,9,9],\"action\":\"other=one\"}]","unknown state");
  rejected("[{\"type\":\"box\",\"at\":[0,0,9,9],\"tint\":\"x\"}]","tint replaces");
  rejected("[{\"type\":\"dot\",\"at\":[0,0,9,9],\"across\":\"x\"}]","across and along");
  rejected("[{\"type\":\"bar\",\"at\":[0,0,9,9],\"key\":\"x\",\"range\":[0,1],\"grow\":\"down\"}]","unknown grow");
  // A choice stays in the layout; what it shows comes in from the side and then rests.
  s=new Source();l=layout("[{\"type\":\"box\",\"at\":[0,0,50,50],\"action\":\"list=two\"},{\"type\":\"box\",\"at\":[50,0,50,50],\"when\":\"list=two\",\"enter\":20,\"parts\":[{\"type\":\"text\",\"at\":[0,20],\"text\":\"in\"}]},{\"type\":\"text\",\"at\":[0,40],\"text\":\"out\",\"when\":\"!list=two\"}]");
  c=new Canvas(100,50);l.draw(c,engine,s,"p");check(c.texts.equals(Arrays.asList("out"))&&!l.moving(0),"first choice "+c.texts);
  l.touch(0,10,10,s);check(l.touch(1,10,10,s)==null&&l.moving(0),"a choice is not an action");
  c=new Canvas(100,50);l.draw(c,engine,s,"p");check(c.texts.equals(Arrays.asList("in"))&&c.commands.get(0).deviceX==70,"starts beside its place "+c.commands.get(0).deviceX);
  s.now=1000;c=new Canvas(100,50);l.draw(c,engine,s,"p");check(c.commands.get(0).deviceX==50&&!l.moving(1000),"at rest");
  l.draw(c,engine,s,"q");l.setMotion(false);l.draw(c=new Canvas(100,50),engine,s,"p");check(c.commands.get(0).deviceX==50&&!l.moving(1000),"no motion wanted");
  // Parts in a row stand side by side in the middle; a hidden one leaves no gap, for the eye and for the finger.
  rejected("[{\"type\":\"box\",\"at\":[0,0,9,9],\"row\":2}]","row needs parts");
  rejected("[{\"type\":\"box\",\"at\":[0,0,9,9],\"row\":2,\"parts\":[{\"type\":\"text\",\"at\":[0,0],\"text\":\"x\"}]}]","need a width");
  s=new Source();l=layout("[{\"type\":\"box\",\"at\":[10,0,80,20],\"row\":10,\"parts\":[{\"type\":\"box\",\"at\":[0,0,10,10],\"color\":\"#FFFF0000\",\"action\":\"one\"},{\"type\":\"box\",\"at\":[0,0,10,10],\"color\":\"#FF00FF00\",\"action\":\"two\",\"when\":\"on\"},{\"type\":\"box\",\"at\":[0,0,10,10],\"color\":\"#FF0000FF\",\"action\":\"three\"}]}]");
  l.draw(c=new Canvas(100,50),engine,s,"p");check(c.pixel(30,5)==0xffff0000&&c.pixel(50,5)==0xff00ff00&&c.pixel(70,5)==0xff0000ff&&c.pixel(40,5)==0,"three in the middle");
  l.touch(0,50,5,s);check("two".equals(l.touch(1,50,5,s)),"middle of three");l.touch(0,70,5,s);check("three".equals(l.touch(1,70,5,s)),"last of three");
  s.on=false;l.draw(c=new Canvas(100,50),engine,s,"p");check(c.pixel(40,5)==0xffff0000&&c.pixel(60,5)==0xff0000ff&&c.pixel(50,5)==0&&c.pixel(30,5)==0,"two in the middle");
  l.touch(0,60,5,s);check("three".equals(l.touch(1,60,5,s)),"last of two");l.touch(0,50,5,s);check(l.touch(1,50,5,s)==null,"between two");
  // A standing bar, a point that stays inside its circle, a turned box and a tinted one.
  s=new Source();l=layout("[{\"type\":\"bar\",\"at\":[0,0,10,40],\"key\":\"x\",\"range\":[0,1],\"color\":\"#FFFF0000\",\"grow\":\"up\"},{\"type\":\"dot\",\"at\":[20,0,40,40],\"across\":\"x\",\"along\":\"x\",\"range\":0.1,\"size\":4,\"color\":\"#FF00FF00\",\"trail\":5},{\"type\":\"box\",\"at\":[70,18,24,4],\"color\":\"#FF0000FF\",\"turn\":{\"key\":\"x\",\"scale\":10,\"limit\":90}}]");
  l.draw(c=new Canvas(100,50),engine,s,"p");check(c.pixel(5,30)==0xffff0000&&c.pixel(5,10)==0,"bar stands on its foot");check(c.pixel(54,6)==0xff00ff00,"point on the rim");check(c.pixel(72,20)==0xff0000ff,"box a little turned");
  s.number=9;l.draw(c=new Canvas(100,50),engine,s,"p");check(c.pixel(72,20)==0&&c.pixel(82,10)==0xff0000ff,"turned to its limit");
  s.number=Float.NaN;l.draw(c=new Canvas(100,50),engine,s,"p");check(c.pixel(5,30)==0&&c.pixel(54,6)==0&&c.pixel(72,20)==0xff0000ff,"missing values draw nothing and turn nothing");
  l=layout("[{\"type\":\"box\",\"at\":[0,0,100,50],\"color\":\"a\",\"tint\":\"x\"}]");l.draw(c=new Canvas(100,50),engine,s,"p");check(c.pixel(50,25)==0xff102030,"plain without a picture");
  s.tint=0xffc86432;l.draw(c=new Canvas(100,50),engine,s,"p");int top=c.pixel(50,2),low=c.pixel(50,47);check((top>>16&255)>(low>>16&255)&&(top>>16&255)<=100&&(top>>16&255)>(top&255),"tinted and dark");

  Activity act=new Activity();LanguageSettings.save(act,"ko");LanguageSettings.init(act);ThemeCatalog cat=ThemeCatalog.load(act);PreviewProfile p=null;
  for(PreviewProfile x:PreviewProfile.ALL)if(x.id.equals("js"))p=x;
  DashboardDesktop.fixture("received",p.fixture);d=(Telemetry)DashboardDesktop.field(DashboardView.class,"DATA");
  for(String name:a){
   check(cat.find(name)!=null,"theme did not load: "+name);
   if(name.startsWith("side_view")){sideView(act,cat,p,name);continue;}
   v=DashboardDesktop.create(act,p,true);v.setSize(800,480);DashboardDesktop.refreshEditorTheme(act,v,cat,name,false,"overview");go(DashboardPage.OVERVIEW);
   d.externalInput(true);d.clear();d.externalInput(true);
   List<String> t=DashboardDesktop.draw(v).texts;check(count(t,"--")==6,"empty list "+t);
   go(DashboardPage.GAUGES);t=DashboardDesktop.draw(v).texts;check(count(t,"--")==8,"empty driving page "+t);go(DashboardPage.OVERVIEW);
   for(int i=0;i<4;i++){
    android.os.SystemClock.now+=500;put(2,92);put(29,21);put(14,8);put(26,14.1f);put(25,82);put(35,420);put(34,11.2f);put(18,34);put(19,35);put(20,33);put(21,33);put(8,103);put(10,0);put(30,40);put(11,.3f);put(12,.4f);put(13,62);
    d.externalDct(70,78,android.os.SystemClock.now);d.externalJs(Telemetry.JsDriveMode.SPORT,Float.NaN);t=DashboardDesktop.draw(v).texts;
   }
   has(t,"SPORT","420","92°","78°","21°","8°");check(!t.contains("--")&&!t.contains("psi"),"list "+t);
   // Two tires share the lowest pressure.
   t=choose(1);has(t,"33","35","2","여러 바퀴","34");check(count(t,"psi")==7&&!t.contains("92°"),"tires "+t);
   put(21,34);t=DashboardDesktop.draw(v).texts;has(t,"뒤 왼쪽");
   has(choose(2),"14.1","82");has(choose(3),"11.2","420");
   tap(428,449);check(page(DashboardPage.GAUGES),"gauge button");t=DashboardDesktop.draw(v).texts;has(t,"D3","SPORT","0.50","−62°","92°","78°","21°");check(!t.contains("--"),"driving page "+t);
   tap(372,449);check((Boolean)get(v,"media"),"music button");t=DashboardDesktop.draw(v).texts;has(t,"10:24","12월 25일 금요일","8°","420","음악");
   tap(428,449);check(!(Boolean)get(v,"media")&&page(DashboardPage.GAUGES),"from music to gauges");
   tap(260,449);check(page(DashboardPage.OVERVIEW),"back to the car");has(DashboardDesktop.draw(v).texts,"11.2");
   DashboardDesktop.draw(v);tap(316,449);check(page(DashboardPage.F1),"F1 button");
   for(int rpm:new int[]{2400,6300}){
    android.os.SystemClock.now+=100;put(0,rpm);put(7,60);put(8,103);put(Telemetry.TORQUE,165);t=DashboardDesktop.draw(v).texts;has(t,rpm+"","60","D3","165","SPORT");
    // Past the shift point the bar turns red.
    int side=DashboardDesktop.draw(v).pixel(310,180);check((side>>16&255)>(side&255)+80==(rpm==6300),"shift colour at "+rpm+" "+Integer.toHexString(side));
   }
   tap(484,449);check(page(DashboardPage.GRAPHS),"graph button");android.os.SystemClock.now+=1000;put(2,95);t=DashboardDesktop.draw(v).texts;has(t,"최고","최저","95","92","°C");
   tap(120,310);DashboardDesktop.draw(v);android.os.SystemClock.now+=300;put(13,62);t=DashboardDesktop.draw(v).texts;check(count(t,"−62")==3&&!t.contains("°C"),"steering graph "+t);go(DashboardPage.OVERVIEW);
   DashboardDesktop.draw(v);tap(763,449);check((Boolean)get(v,"settingsVisible"),"settings");DashboardDesktop.draw(v);go(DashboardPage.OVERVIEW);
   // Pages switched off in the settings leave the dock and the rest moves together: car, music, gauges, apps.
   DashboardPage.Menu menu=(DashboardPage.Menu)get(v,"pageMenu");menu.visible(DashboardPage.F1,false);menu.visible(DashboardPage.GRAPHS,false);
   DashboardDesktop.draw(v);tap(400,449);check(!(Boolean)get(v,"media")&&page(DashboardPage.OVERVIEW),"between two buttons");
   tap(428,449);check(page(DashboardPage.GAUGES),"gauges after hiding");DashboardDesktop.draw(v);tap(316,449);check(page(DashboardPage.OVERVIEW),"car after hiding");
   DashboardDesktop.draw(v);tap(372,449);check((Boolean)get(v,"media"),"music after hiding");DashboardDesktop.draw(v);tap(763,449);check((Boolean)get(v,"settingsVisible"),"settings stay");
   go(DashboardPage.OVERVIEW);menu.visible(DashboardPage.F1,true);menu.visible(DashboardPage.GRAPHS,true);
   // The file states 800 by 480 only: other shapes keep the shared page.
   v.setSize(1920,720);check(DashboardDesktop.draw(v).texts.contains("SPEED"),"wide display");
  }
  System.out.println("ok");
 }}
'''


class ThemeScreenTest(unittest.TestCase):
    def test_theme_file_draws_and_handles_the_vehicle_page(self):
        from capture_trial_theme import bundled_names
        from dashboard_runtime import compile_runtime
        with tempfile.TemporaryDirectory(prefix='theme-screen-') as folder:
            folder = Path(folder)
            assets, names = ROOT / 'themes/assets', bundled_names()
            self.assertEqual(['split_window_dark', 'split_window_light', 'side_view_dark', 'side_view_light'], names)
            java, classes = compile_runtime(folder)
            source = folder / 'ScreenCheck.java'
            source.write_text(HARNESS, encoding='utf-8')
            for command in ([str(Path(java).with_name('javac')), '-nowarn', '-encoding', 'UTF-8', '-cp', str(classes), '-d', str(classes), str(source)],
                            [java, '-Djava.awt.headless=true', '-Ddashboard.preview.clock=10:24', '-Ddashboard.preview.date=12월 25일 금요일', '-Ddashboard.assets=' + str(assets),
                             '-Ddashboard.preferences.dir=' + str(folder / 'preferences'), '-cp', str(classes), 'ScreenCheck', *names]):
                result = subprocess.run(command, capture_output=True, text=True, timeout=120)
                self.assertEqual(0, result.returncode, result.stderr)

    def test_a_folder_of_other_themes_joins_a_copy_of_the_catalog(self):
        from capture_trial_theme import trial_assets
        with tempfile.TemporaryDirectory(prefix='theme-folder-') as folder:
            other = Path(folder) / 'other/some_theme'
            other.mkdir(parents=True)
            (other / 'manifest.json').write_text('{}', encoding='utf-8')
            assets, names = trial_assets(Path(folder), other.parent)
            self.assertEqual(['some_theme'], names)
            self.assertIn('some_theme', json.loads((assets / 'themes/catalog.json').read_text(encoding='utf-8'))['themeIds'])
            self.assertNotIn('some_theme', (ROOT / 'themes/assets/themes/catalog.json').read_text(encoding='utf-8'))


if __name__ == '__main__':
    unittest.main()
