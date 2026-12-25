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
import com.veloster.i18n.LanguageSettings;import java.lang.reflect.*;
public class GlassScreenHostTest {
 static DashboardView v;static Telemetry d;static PreviewProfile p;static ThemeCatalog catalog;static Activity act;static int checks;
 static void ok(boolean b,String m){checks++;if(!b)throw new AssertionError(m);}
 static Object get(Object o,String n)throws Exception{Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);return f.get(o);}
 static void set(Object o,String n,Object value)throws Exception{Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);f.set(o,value);}
 static void put(int signal,float value){d.externalValue(signal,value,true,android.os.SystemClock.now,"t");}
 static java.util.List<String> settle()throws Exception{for(int i=0;i<8;i++){android.os.SystemClock.now+=230;DashboardDesktop.draw(v);}values();return DashboardDesktop.draw(v).texts;}
 static java.util.List<String> values()throws Exception{put(2,92);put(29,38);put(14,31);put(26,14.1f);put(35,420);put(18,34);put(19,35);put(20,33);put(21,32);put(7,132);put(8,104);put(17,.8f);put(16,245);put(11,.6f);put(12,-.8f);put(30,92);put(10,0);return null;}
 static void drag(float x,float y,float dx)throws Exception{v.onTouchEvent(new MotionEvent(0,x,y));if(dx!=0)for(int i=1;i<=4;i++)v.onTouchEvent(new MotionEvent(2,x+dx*i/4,y));v.onTouchEvent(new MotionEvent(1,x+dx,y));}
 static java.util.List<String> tap(float x,float y)throws Exception{drag(x,y,0);return settle();}
 static int page()throws Exception{return (Integer)get(((JsPitRenderer)get(v,"jsRenderer")).glass(),"current");}
 static int held(float x,float y)throws Exception{ // rests a finger on a card until its editor opens
  Runnable hold=(Runnable)get(v,"glassHold");v.onTouchEvent(new MotionEvent(0,x,y));
  Object timer=((java.util.Map)callbacks.get(v)).get(hold);ok(timer!=null,"a card waits for a long press");
  v.onTouchEvent(new MotionEvent(2,x+3,y+2));ok(((java.util.Map)callbacks.get(v)).get(hold)==timer,"a trembling finger does not restart the wait");
  v.removeCallbacks(hold);hold.run();v.onTouchEvent(new MotionEvent(1,x+3,y+2));
  ok((Boolean)get(v,"selectionEditor")&&(Boolean)get(v,"settingsVisible"),"the editor is open");return (Integer)get(v,page0==GlassScreen.GRAPHS?"editingGraphSlot":"editingGaugeSlot");
 }
 static int screen()throws Exception{return DashboardDesktop.settingsScreen(v);}
 static int number(String name)throws Exception{Field f=SettingsPageRenderer.class.getDeclaredField(name);f.setAccessible(true);return f.getInt(null);}
 static void settings(String theme)throws Exception{
  java.util.List<String> t;String other=theme.equals("glass_dock")?"glass_dock_dark":"glass_dock";
  ok(screen()==number("UI_GROUP"),"opens on the display group");
  tap(700,377);ok(!(Boolean)get(v,"mediaButtons")&&saved("pit_vehicle_ui","media_buttons")==0,"the switch acts at once");tap(700,377);ok((Boolean)get(v,"mediaButtons"),"and back");
  tap(700,433);ok((Boolean)get(v,"reduceMotion"),"less motion");tap(700,433);ok(!(Boolean)get(v,"reduceMotion"),"motion again");
  float x=theme.equals("glass_dock")?420:560;tap(x,95);ok(((ThemeSpec)get(v,"activeTheme")).id.equals(other)&&screen()==number("UI_GROUP"),"the other theme picture");
  tap(980-x,95);ok(((ThemeSpec)get(v,"activeTheme")).id.equals(theme),"and this one again");
  t=tap(700,95);ok(screen()==number("THEME")&&t.contains("적용")&&t.contains("미리보기"),"all themes "+t);tap(365,33);ok(screen()==number("UI_GROUP"),"back to the group");
  t=tap(500,208);ok(screen()==number("WALLPAPER"),"wallpapers");tap(365,33);ok(screen()==number("UI_GROUP"),"back from wallpapers");
  tap(500,265);ok(screen()==number("LIQUID_GLASS_TRANSPARENCY"),"transparency");tap(500,262);tap(740,33);ok(screen()==number("UI_GROUP")&&((ThemeSpec)get(v,"activeTheme")).liquidGlassTransparencyLevel()==3,"applied and back");
  tap(500,265);tap(500,208);tap(740,33);ok(((ThemeSpec)get(v,"activeTheme")).liquidGlassTransparencyLevel()==0,"standard again");
  t=tap(200,160);ok(screen()==number("PAGE_GROUP")&&!t.contains("카드 순서"),"pages "+t);
  tap(700,178);ok(((DashboardPage.Menu)get(v,"pageMenu")).visible(DashboardPage.GAUGES)==false,"gauges leave the dock");tap(700,178);ok(((DashboardPage.Menu)get(v,"pageMenu")).visible(DashboardPage.GAUGES),"and return");
  tap(500,330);ok(screen()==number("SHIFT_TARGET"),"target rpm");tap(365,33);ok(screen()==number("PAGE_GROUP"),"back to pages");
  tap(200,222);ok(screen()==number("VEHICLE_SETTINGS"),"vehicle");tap(500,206);ok(screen()==number("TRANSMISSION"),"gearbox "+screen());tap(365,33);ok(screen()==number("VEHICLE_SETTINGS")&&(Boolean)get(v,"settingsVisible"),"back to vehicle");
  tap(500,206);tap(200,160);ok(screen()==number("PAGE_GROUP")&&!(Boolean)get(v,"selectionEditor"),"leaving an unfinished choice");
  final int[] star={0,1};v.setShortcutKeySetting(new DashboardView.ShortcutKeySetting(){public int presses(){return star[0];}public String label(){return "star "+star[0];}public boolean choose(int n){if(star[1]==0)return false;star[0]=n;return true;}});
  t=tap(200,222);ok(t.contains("star 0"),"star row "+t);t=tap(500,264);ok(screen()==number("SHORTCUT_KEY")&&t.contains("한 번 누르기"),"star page "+screen()+t);
  tap(500,206);t=tap(740,33);ok(screen()==number("VEHICLE_SETTINGS")&&star[0]==2&&t.contains("star 2"),"star chosen "+star[0]+t);
  star[1]=0;tap(500,264);t=tap(740,33);ok(screen()==number("SHORTCUT_KEY")&&t.contains("☆ 버튼을 바꾸지 못했습니다."),"a refused change says so "+t);tap(365,33);ok(screen()==number("VEHICLE_SETTINGS"),"back from star");
  tap(200,284);ok(screen()==number("LANGUAGE"),"language");t=tap(740,33);ok(screen()==number("LANGUAGE")&&t.contains("한국어"),"applying stays in the group "+t);
  tap(200,346);ok(screen()==number("DIAGNOSTICS")&&page()==GlassScreen.DIAGNOSTICS,"diagnostics");
  // The page before diagnostics is still fading out while the editor already holds the new one.
  for(float[] way:new float[][]{{200,98},{200,98,500,208},{200,160},{200,222},{200,284}}){
   tap(43,440);tap(353,308);for(int i=0;i<way.length;i+=2)tap(way[i],way[i+1]);
   ok(page()==GlassScreen.SETTINGS,"settings again");
   drag(200,346,0);for(int i=0;i<8;i++){android.os.SystemClock.now+=40;DashboardDesktop.draw(v);}
   ok(page()==GlassScreen.DIAGNOSTICS,"diagnostics from every page");
  }
  tap(43,440);tap(353,308);ok(screen()==number("UI_GROUP"),"settings start at the first group again");
 }
 static int page0;static Field callbacks;
 static void call(String name)throws Exception{Method m=DashboardView.class.getDeclaredMethod(name);m.setAccessible(true);m.invoke(v);}
 static int saved(String file,String key){return act.getSharedPreferences(file,0).getInt(key,-1);}
 /** Gauge pages, the graph list and the editors behind a long press. */
 static void cards(String theme)throws Exception{
  java.util.List<String> t=tap(43,306);com.veloster.dashboard.view.gauge.GaugeLayout g=(com.veloster.dashboard.view.gauge.GaugeLayout)get(v,"gaugeLayout");
  ok(t.contains("RPM")||t.contains("엔진 회전수"),"first six dials "+t);ok(t.contains("냉각수 온도")&&!t.contains("토크 (계산)"),"first six only "+t);
  page0=GlassScreen.GAUGES;ok(held(600,300)==5,"last dial of the first page");call("cancelSelectionEditor");ok(!(Boolean)get(v,"settingsVisible"),"closed again");settle();
  drag(300,250,-200);t=settle();ok(!t.contains("냉각수 온도"),"second six "+t);
  ok(held(200,100)==6,"first dial of the second page");
  int before=saved("nmode_vehicle_gauges","signal_6");((int[])get(v,"gaugeDraftSignals"))[6]=14;call("commitSelectionEditor");t=settle();
  ok(g.signal(6)==14&&saved("nmode_vehicle_gauges_glass","signal_6")==14,"the choice is kept");ok(saved("nmode_vehicle_gauges","signal_6")==before,"the shared design keeps its own");
  v.onTouchEvent(new MotionEvent(0,300,250));v.onTouchEvent(new MotionEvent(2,250,250));ok(((java.util.Map)callbacks.get(v)).get(get(v,"glassHold"))==null,"a slide is no long press");v.onTouchEvent(new MotionEvent(1,300,250));settle();
  tap(43,306);settle();ok(DashboardDesktop.draw(v).texts.contains("냉각수 온도"),"the dock icon returns to the first six");
  t=tap(43,370);com.veloster.dashboard.view.graph.GraphLayout r=(com.veloster.dashboard.view.graph.GraphLayout)get(v,"graphLayout");
  ok(r.count()==6&&r.window()==300000&&t.contains("5분 전"),"six signals over five minutes "+t);
  t=tap(405,46);ok(r.window()==60000&&t.contains("1분 전")&&saved("nmode_vehicle_graphs_glass","window")==60000,"one minute");
  t=tap(475,46);ok(r.window()==300000&&t.contains("5분 전"),"five minutes");
  String name=com.veloster.i18n.UiText.t(Telemetry.LABELS[r.signal(3)]);int n=java.util.Collections.frequency(t,name);
  t=tap(650,280);ok(java.util.Collections.frequency(t,name)==n+1,"the touched signal is the large graph "+t);
  page0=GlassScreen.GRAPHS;ok(held(650,430)==5,"the last signal opens its own editor");
  Field pick=SettingsPageRenderer.Editor.class.getDeclaredField("selected");pick.setAccessible(true);ok(!DashboardDesktop.draw(v).texts.contains("오일 온도"),"no oil temperature to choose");pick.setInt(get(v,"settingsEditor"),6);call("commitSelectionEditor");settle();
  ok(r.signal(5)==7&&saved("nmode_vehicle_graphs_glass","signal_5")==7,"kept for this design");
  int[] mine={g.signal(6),r.signal(5)};
  design("auto_rail");settle();ok(r.count()==3&&r.signal(0)==1&&r.window()==60000&&g.signal(6)==11&&!g.dense(),"the shared design is untouched");
  design(theme);settle();ok(r.count()==6&&r.signal(5)==mine[1]&&g.signal(6)==mine[0],"and comes back");
  act.getSharedPreferences("nmode_vehicle_gauges_glass",0).edit().putInt("signal_6",Telemetry.BOOST).apply();act.getSharedPreferences("nmode_vehicle_graphs_glass",0).edit().putInt("signal_5",Telemetry.BAT_VOLTAGE).apply();
  design("auto_rail");settle();design(theme);settle();
 }
 static void design(String id)throws Exception{
  Method m=DashboardView.class.getDeclaredMethod("reloadTheme",ThemeCatalog.class,String.class,int.class,int.class);m.setAccessible(true);m.invoke(v,catalog,id,get(v,"menuPosition"),get(v,"menuDock"));
 }
 static void open(String theme)throws Exception{
  v=DashboardDesktop.create(act,p,true);DashboardDesktop.refreshEditorTheme(act,v,catalog,theme,true,"overview");d.externalInput(true);d.clear();d.externalInput(true);values();
 }
 /** The 1920 by 720 frame; positions are given in its 1280 by 480 units. */
 static java.util.List<String> wtap(float x,float y)throws Exception{return tap(x*1.5f,y*1.5f);}
 static void wide()throws Exception{
  open("glass_dock_dark");v.setSize(1920,720);
  java.util.List<String> t=settle();
  ok(page()==GlassScreen.DASH&&t.contains("34")&&t.contains("5분 전")&&t.contains("부스트")&&t.contains("외기")&&!t.contains("최대"),"car, temperatures and cards together "+t);
  drag(1100,360,-300);t=settle();ok(t.contains("최대")&&t.contains("34")&&t.contains("냉각수")&&t.contains("부스트")&&!t.contains("5분 전"),"the middle panel slides alone "+t);
  drag(1100,360,-300);t=settle();ok(t.contains("최대"),"two slides only");
  t=wtap(43,114);ok(t.contains("5분 전"),"the dashboard icon returns to the first slide");
  t=wtap(1100,345);ok(page()==GlassScreen.MUSIC,"the media card on the right opens music");
  for(int i=-1;i<2;i++){v.onTouchEvent(new MotionEvent(0,(896+150*i)*1.5f,366*1.5f));ok((Integer)get(((JsPitRenderer)get(v,"jsRenderer")).glass(),"pressed")==GlassScreen.MEDIA_PLAY+i,"music button "+i);v.onTouchEvent(new MotionEvent(3,0,0));}
  wtap(43,114);v.onTouchEvent(new MotionEvent(0,1141*1.5f,439*1.5f));ok((Integer)get(((JsPitRenderer)get(v,"jsRenderer")).glass(),"pressed")==GlassScreen.MEDIA_PLAY,"play on the card");v.onTouchEvent(new MotionEvent(3,0,0));
  v.onTouchEvent(new MotionEvent(0,661*1.5f,418*1.5f));ok((Integer)get(((JsPitRenderer)get(v,"jsRenderer")).glass(),"pressed")==GlassScreen.HANDLED,"nothing where the narrow screen has its buttons");v.onTouchEvent(new MotionEvent(3,0,0));
  t=wtap(43,178);ok(page()==GlassScreen.F1&&t.contains("132")&&t.contains("G포스")&&t.contains("공기압 psi")&&t.contains("34"),"F1 "+t);
  t=wtap(43,306);ok(page()==GlassScreen.GAUGES&&t.contains("냉각수 온도")&&t.contains("토크 (계산)"),"twelve dials at once "+t);
  drag(900,360,-300);t=settle();ok(t.contains("냉각수 온도"),"no second gauge page");
  page0=GlassScreen.GAUGES;ok(held(1180*1.5f,350*1.5f)==11,"the last dial opens its editor");call("cancelSelectionEditor");settle();
  t=wtap(43,370);com.veloster.dashboard.view.graph.GraphLayout r=(com.veloster.dashboard.view.graph.GraphLayout)get(v,"graphLayout");
  ok(page()==GlassScreen.GRAPHS&&t.contains("3분"),"graph steps "+t);
  t=wtap(885,46);ok(r.window()==60000&&t.contains("30초"),"one minute "+t);wtap(955,46);ok(r.window()==300000,"five minutes");
  page0=GlassScreen.GRAPHS;ok(held(1130*1.5f,430*1.5f)==5,"the last signal opens its editor");call("cancelSelectionEditor");settle();
  t=wtap(43,440);ok(page()==GlassScreen.HOME&&t.contains("대시보드")&&t.contains("재시작"),"all apps on one page "+t);
  t=wtap(1010,122);ok(page()==GlassScreen.SETTINGS&&t.contains("미리보기")&&t.contains("1920 × 720"),"settings with the screen beside them "+t);
  t=wtap(200,160);ok(screen()==number("PAGE_GROUP"),"settings groups");
  t=wtap(1050,150);ok(screen()==number("PAGE_GROUP")&&page()==GlassScreen.SETTINGS,"the preview takes no touches");
  wtap(200,98);wtap(700,95);t=wtap(640,33);ok(screen()==number("THEME_PREVIEW")&&t.contains("예시 데이터"),"theme preview fills the page "+screen()+" "+t);
  javax.imageio.ImageIO.write(DashboardDesktop.draw(v).image(),"png",new java.io.File(System.getProperty("java.io.tmpdir"),"wide-theme-preview.png"));
  v.setSize(800,480);wtap(0,0);tap(43,114);t=settle();ok(page()==GlassScreen.DASH&&!t.contains("5분 전")&&t.contains("냉각수"),"back on the narrow frame "+t);
  design("auto_rail");v.setSize(1920,720);settle();
 }
 public static void main(String[] a)throws Exception{
  act=new Activity();callbacks=android.view.View.class.getDeclaredField("callbacks");callbacks.setAccessible(true);LanguageSettings.save(act,"ko");LanguageSettings.init(act);catalog=ThemeCatalog.load(act);
  for(PreviewProfile x:PreviewProfile.ALL)if(x.id.equals("js"))p=x;
  DashboardDesktop.fixture("received",p.fixture);d=(Telemetry)DashboardDesktop.field(DashboardView.class,"DATA");
  for(String theme:new String[]{"glass_dock","glass_dock_dark"}){
   open(theme);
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
   drag(300,250,200);settle();t=tap(353,308);ok(page()==GlassScreen.SETTINGS&&t.contains("화면")&&t.contains("배경화면")&&!t.contains("하단 미디어 바"),"settings from home "+t);
   settings(theme);
   t=tap(43,440);ok(page()==GlassScreen.HOME,"the home button leaves settings "+t);
   t=tap(353,122);ok(page()==GlassScreen.F1,"F1 from home");
   ((DashboardPage.Menu)get(v,"pageMenu")).visible(DashboardPage.F1,false);
   t=tap(43,210);ok(page()==GlassScreen.MUSIC,"a hidden page leaves the dock");
   t=tap(43,146);ok(page()==GlassScreen.DASH,"the remaining icons stay centred");
   ((DashboardPage.Menu)get(v,"pageMenu")).visible(DashboardPage.F1,true);
   tap(43,114);set(v,"mediaButtons",Boolean.FALSE);settle();tap(661,418);ok(page()==GlassScreen.MUSIC,"without buttons the whole card opens music");
   tap(43,114);v.onTouchEvent(new MotionEvent(0,43,178));v.onTouchEvent(new MotionEvent(2,43,320));v.onTouchEvent(new MotionEvent(1,43,320));settle();
   ok(page()==GlassScreen.DASH,"sliding off a dock icon does nothing");
   cards(theme);tap(43,114);
   d.clear();d.externalInput(true);for(int i=0;i<3;i++){android.os.SystemClock.now+=1000;t=DashboardDesktop.draw(v).texts;}
   ok(t.contains("--")&&!t.contains("0.0")&&!t.contains("34"),"nothing is invented without data "+t);
   for(String s:t)ok(!s.contains("오일"),"the JS dashboard has no oil temperature");
  }
  DashboardPage.Regions r=DashboardPage.regions(800,480,(ThemeSpec)get(v,"activeTheme"),false);
  for(String id:catalog.all().keySet())if(!id.startsWith("glass_dock"))ok(!GlassScreen.supports(catalog.find(id),DashboardPage.regions(800,480,catalog.find(id),false)),id+" keeps the shared shell");
  ThemeSpec glass=catalog.find("glass_dock");
  ok(GlassScreen.supports(glass,DashboardPage.regions(1920,720,glass,false))&&!DashboardPage.regions(1920,720,glass,false).mediaEnabled,"wide displays have their own frame");
  ok(DashboardPage.regions(1920,720,catalog.find("auto_rail"),false).mediaEnabled,"other themes keep the side player");
  ok(!GlassScreen.supports(glass,DashboardPage.regions(1280,720,glass,false)),"other shapes keep the shared shell");
  wide();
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
