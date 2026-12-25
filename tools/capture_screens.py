#!/usr/bin/env python3
"""Draw every page of the bundled themes to PNG files, or compare two such folders.

  python3 tools/capture_screens.py OUT            about 4,100 pictures in under a minute
  python3 tools/capture_screens.py --compare A B  lists the pictures that differ

Uses synthetic values and the desktop renderer. It never connects to a vehicle.
"""
import argparse
from concurrent.futures import ThreadPoolExecutor
import os
from pathlib import Path
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'studio'))
WORKERS = max(1, min(8, (os.cpu_count() or 4) // 2))
# Theme, size, language, menu, media and data combinations. Each one gets its own process and empty settings,
# so a picture never depends on what was drawn before it.
CASES = 126

HARNESS = r'''
import android.app.Activity;import android.view.MotionEvent;import com.veloster.dashboard.theme.*;import com.veloster.dashboard.vehicle.*;import com.veloster.dashboard.view.*;import com.veloster.i18n.LanguageSettings;import java.lang.reflect.*;
public class Shots{
 static DashboardView v;static String out;static boolean has=true;static Telemetry d;
 static Object get(Object o,String n)throws Exception{Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);return f.get(o);}
 static void call(String n,Class[] t,Object... a)throws Exception{Method m=DashboardView.class.getDeclaredMethod(n,t);m.setAccessible(true);m.invoke(v,a);}
 static void put(int s,float x){d.externalValue(s,x,true,android.os.SystemClock.now,"t");}
 static void shotQuick(String name)throws Exception{for(int i=0;i<3;i++){android.os.SystemClock.now+=400;values();DashboardDesktop.draw(v);}javax.imageio.ImageIO.write(DashboardDesktop.draw(v).image(),"png",new java.io.File(out,name+".png"));}
 static void values(){if(!has)return;put(0,3200);put(2,92);put(29,38);put(14,31);put(26,14.1f);put(35,420);put(34,12.3f);put(18,34);put(19,35);put(20,33);put(21,32);put(7,132);put(8,104);put(17,.8f);put(16,245);put(15,90);put(11,.6f);put(12,-.8f);put(9,40);put(10,5);put(13,12);put(30,35);put(31,1);put(32,1);put(33,0);}
 static void shot(String name)throws Exception{for(int i=0;i<10;i++){android.os.SystemClock.now+=230;values();DashboardDesktop.draw(v);}values();
  javax.imageio.ImageIO.write(DashboardDesktop.draw(v).image(),"png",new java.io.File(out,name+".png"));}
 static void tap(float x,float y,float dx){v.onTouchEvent(new MotionEvent(0,x,y));if(dx!=0)for(int i=1;i<=4;i++)v.onTouchEvent(new MotionEvent(2,x+dx*i/4,y));v.onTouchEvent(new MotionEvent(1,x+dx,y));}
 public static void main(String[] a)throws Exception{
  out=a[0];Activity act=new Activity();LanguageSettings.save(act,"ko");LanguageSettings.init(act);ThemeCatalog c=ThemeCatalog.load(act);PreviewProfile p=null;
  for(PreviewProfile x:PreviewProfile.ALL)if(x.id.equals("js"))p=x;
  DashboardDesktop.fixture("received",p.fixture);d=(Telemetry)DashboardDesktop.field(DashboardView.class,"DATA");
  int[] pages={DashboardPage.OVERVIEW,DashboardPage.F1,DashboardPage.GAUGES,DashboardPage.GRAPHS,DashboardPage.PERFORMANCE};String[] n={"overview","f1","gauges","graphs","performance"};

  int only=Integer.parseInt(a[1]),k=0;
  for(String t:new String[]{"auto_rail","glass_dock","glass_dock_dark","split_window_dark","split_window_light","side_view_dark","side_view_light"})for(String size:new String[]{"800x480","1920x720"})for(String lang:new String[]{"ko","en"})for(int menu=0;menu<2;menu++)for(String media:new String[]{"none","playing"})for(int data=0;data<2;data++){
   if(menu==1&&lang.equals("en")||data==0&&media.equals("playing"))continue;
   if(k++!=only)continue;
   LanguageSettings.save(act,lang);LanguageSettings.init(act);
   act.getSharedPreferences("dashboard_theme",0).edit().putInt("menu_position",menu==0?ThemeSpec.MENU_THEME:ThemeSpec.MENU_TOP).apply();
   v=DashboardDesktop.create(act,p,true);v.setSize(Integer.parseInt(size.split("x")[0]),Integer.parseInt(size.split("x")[1]));
   DashboardDesktop.refreshEditorTheme(act,v,c,t,false,"overview");d.externalInput(true);d.clear();d.externalInput(true);has=data==1;
   if(media.equals("playing")){MediaState m=(MediaState)get(v,"mediaState");m.mode(0x73);m.update(3,true,"Midnight Drive",true,"Neon Avenue",true,79000,true,222000,false,1000);m.playback(3,1);}
   String base=t+"-"+size+"-"+lang+"-"+(menu==0?"left":"top")+"-"+media+"-"+(has?"data":"empty");
   shotQuick(base+"-notice");
   for(int i=0;i<pages.length;i++){call("selectMenuTarget",new Class[]{int.class},pages[i]);shot(base+"-"+n[i]);}
   if(t.startsWith("glass_dock")&&menu==0){ // Pages that only this design has.
    float z=v.getHeight()/480f;
    call("selectMenuTarget",new Class[]{int.class},DashboardPage.OVERVIEW);shot(base+"-slide0");
    tap(300*z,250*z,-200*z);shot(base+"-slide1");tap(300*z,250*z,-200*z);shot(base+"-slide2");
    tap(43*z,242*z,0);shot(base+"-music");tap(43*z,440*z,0);shot(base+"-home0");tap(300*z,250*z,-200*z);shot(base+"-home1");tap(43*z,440*z,0);
   }
   call("selectMenuTarget",new Class[]{int.class},DashboardPage.SETTINGS);shot(base+"-settings");
   if(has&&lang.equals("ko"))for(int sc=0;sc<=42;sc++){if(sc==34||sc==35)continue;try{call("openSettingsPage",new Class[]{int.class},sc);}catch(InvocationTargetException e){continue;}shotQuick(base+"-set"+sc);}
   call("openSettingsPage",new Class[]{int.class},SettingsPageRenderer.DIAGNOSTICS);
   float w=v.getWidth();for(int tab=0;tab<5;tab++){tap(w*(.17f+.18f*tab),v.getHeight()*.05f,0);shotQuick(base+"-diag"+tab);}
  }
  if(only>=k)throw new IllegalArgumentException("case "+only);if(only==0&&k!=Integer.parseInt(a[2]))throw new IllegalStateException(k+" cases");
 }}
'''


def capture(out):
    from dashboard_runtime import compile_runtime
    out.mkdir(parents=True, exist_ok=True)
    if any(out.glob('*.png')):
        raise SystemExit('The folder already has pictures: ' + str(out))
    with tempfile.TemporaryDirectory(prefix='capture-') as folder:
        folder = Path(folder)
        java, classes = compile_runtime(folder)
        source = folder / 'Shots.java'
        source.write_text(HARNESS, encoding='utf-8')
        subprocess.run([str(Path(java).with_name('javac')), '-nowarn', '-encoding', 'UTF-8', '-cp', str(classes),
                        '-d', str(classes), str(source)], check=True, capture_output=True)

        def part(index):
            preferences = folder / ('preferences%d' % index)
            preferences.mkdir()
            return subprocess.run([java, '-Djava.awt.headless=true', '-Ddashboard.preview.clock=12:00',
                                   '-Ddashboard.assets=' + str(ROOT / 'themes/assets'),
                                   '-Ddashboard.preferences.dir=' + str(preferences), '-cp', str(classes),
                                   'Shots', str(out), str(index), str(CASES)], capture_output=True, text=True)
        with ThreadPoolExecutor(WORKERS) as pool:
            results = list(pool.map(part, range(CASES)))
    failed = [r.stderr[-1500:] for r in results if r.returncode]
    if failed:
        raise SystemExit('\n'.join(failed))
    print(len(list(out.glob('*.png'))), 'pictures in', out)


def compare(before, after):
    names = {p.name for folder in (before, after) for p in folder.glob('*.png')}
    if not names:
        raise SystemExit('No pictures to compare')
    different = [n for n in sorted(names) if not (before / n).is_file() or not (after / n).is_file()
                 or (before / n).read_bytes() != (after / n).read_bytes()]
    for name in different:
        print(name)
    print('%d of %d pictures differ' % (len(different), len(names)))
    return 1 if different else 0


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('out', nargs='?', type=Path)
    parser.add_argument('--compare', nargs=2, type=Path, metavar=('A', 'B'))
    args = parser.parse_args()
    if args.compare:
        return compare(*args.compare)
    if not args.out:
        parser.error('give a folder for the pictures, or --compare A B')
    capture(args.out.resolve())
    return 0


if __name__ == '__main__':
    sys.exit(main())
