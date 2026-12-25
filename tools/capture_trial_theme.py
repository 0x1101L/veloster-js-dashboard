#!/usr/bin/env python3
"""Draw every page of the themes whose file states the pages themselves ("screen").

  python3 tools/capture_trial_theme.py OUT [FOLDER]     without FOLDER the themes of the app; FOLDER holds themes that are not in it

Those are added to a temporary copy of the catalog. Uses synthetic values and the desktop renderer.
"""
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'studio'))
BUNDLED = ROOT / 'themes/assets/themes'

HARNESS = r'''
import android.app.Activity;import android.graphics.*;import android.view.MotionEvent;import com.veloster.dashboard.theme.*;import com.veloster.dashboard.vehicle.*;import com.veloster.dashboard.view.*;import com.veloster.i18n.LanguageSettings;import java.lang.reflect.*;
public class Trial{
 static DashboardView v;static Telemetry d;static String out;
 static Object get(Object o,String n)throws Exception{Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);return f.get(o);}
 static void put(int s,double x){d.externalValue(s,(float)x,true,android.os.SystemClock.now,"t");}
 /** Five made-up minutes that end in a gentle left-hand bend. */
 static void values(double i){
  put(2,92-9*Math.exp(-i/13)+Math.sin(i/4)*.7);put(29,21);put(14,8);put(26,14.1+.12*Math.sin(i/6));put(25,82);put(35,420);put(34,11.2-1.1*Math.exp(-i/22)+.25*Math.sin(i/7));
  put(18,35);put(19,34);put(20,33);put(21,34);put(0,2400);put(7,60);put(8,103);put(11,-.34+.2*Math.sin(i*2.6));put(12,.12+.1*Math.cos(i*2.6));put(13,62);put(Telemetry.TORQUE,165);put(30,38);put(10,0);
  d.externalDct(78,74,android.os.SystemClock.now);d.externalJs(Telemetry.JsDriveMode.NORMAL,Float.NaN);
 }
 static void shot(String n)throws Exception{DashboardDesktop.draw(v);android.os.SystemClock.now+=300;save(n);}
 static void page(String n)throws Exception{shot(n);v.setSize(1600,960);save(n+"-2x");v.setSize(800,480);}
 static void save(String n)throws Exception{javax.imageio.ImageIO.write(DashboardDesktop.draw(v).image(),"png",new java.io.File(out,n+".png"));}
 /** A drawn album cover in place of a received one. */
 static void cover()throws Exception{
  Bitmap b=Bitmap.createBitmap(148,148,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);Paint p=new Paint(3);
  p.setShader(new LinearGradient(0,0,0,148,0xfff3a35b,0xffd8486c,Shader.TileMode.CLAMP));c.drawRect(0,0,148,148,p);p.setShader(null);
  p.setColor(0xffffe3ae);c.drawCircle(90,60,28,p);p.setColor(0xff2a1744);c.drawCircle(60,250,150,p);
  Object loader=get(v,"artwork");Field f=loader.getClass().getDeclaredField("bitmap");f.setAccessible(true);f.set(loader,b);
 }
 static void tap(float x,float y){float k=v.getHeight()/480f;v.onTouchEvent(new MotionEvent(0,x*k,y*k));v.onTouchEvent(new MotionEvent(1,x*k,y*k));}
 public static void main(String[] a)throws Exception{
  out=a[0];Activity act=new Activity();LanguageSettings.save(act,"ko");LanguageSettings.init(act);ThemeCatalog c=ThemeCatalog.load(act);PreviewProfile p=null;
  for(PreviewProfile x:PreviewProfile.ALL)if(x.id.equals("js"))p=x;
  DashboardDesktop.fixture("received",p.fixture);d=(Telemetry)DashboardDesktop.field(DashboardView.class,"DATA");
  for(int t=1;t<a.length;t++){
   if(c.find(a[t])==null)throw new IllegalStateException("theme did not load: "+a[t]);
   v=DashboardDesktop.create(act,p,true);v.setSize(800,480);DashboardDesktop.refreshEditorTheme(act,v,c,a[t],false,"overview");
   Method m=DashboardView.class.getDeclaredMethod("selectMenuTarget",int.class);m.setAccessible(true);m.invoke(v,DashboardPage.OVERVIEW);
   d.externalInput(true);d.clear();d.externalInput(true);shot(a[t]+"-overview-empty");
   m.invoke(v,DashboardPage.GAUGES);shot(a[t]+"-gauges-empty");m.invoke(v,DashboardPage.F1);shot(a[t]+"-f1-empty");m.invoke(v,DashboardPage.GRAPHS);shot(a[t]+"-graphs-empty");Field media=DashboardView.class.getDeclaredField("media");media.setAccessible(true);media.set(v,true);shot(a[t]+"-media-empty");m.invoke(v,DashboardPage.OVERVIEW);
   MediaState s=(MediaState)get(v,"mediaState");s.mode(0x36);s.update(1,true,"Midnight Drive",true,"Neon Avenue",true,79000,true,222000,false,android.os.SystemClock.now);s.playback(1,1);
   for(int i=0;i<600;i++){android.os.SystemClock.now+=500;values(i*59/599.0);}
   s.update(1,true,"Midnight Drive",true,"Neon Avenue",true,79000,true,222000,false,android.os.SystemClock.now);DashboardDesktop.draw(v);cover();page(a[t]+"-overview");
   // The choices of the Split Window list.
   String[] list={"tires","battery","economy"};
   for(int i=0;i<(a[t].startsWith("split_window")?3:0);i++){tap(360,138+62*i);page(a[t]+"-"+list[i]);}
   media.set(v,true);page(a[t]+"-media");m.invoke(v,DashboardPage.GAUGES);for(int i=0;i<30;i++){android.os.SystemClock.now+=100;values(59+i*.03);DashboardDesktop.draw(v);}page(a[t]+"-gauges");m.invoke(v,DashboardPage.F1);page(a[t]+"-f1");values(62);put(0,6300);shot(a[t]+"-f1-shift");m.invoke(v,DashboardPage.GRAPHS);page(a[t]+"-graphs");if(a[t].startsWith("split_window")){tap(120,310);page(a[t]+"-graphs-steering");DashboardPage.Menu menu=(DashboardPage.Menu)get(v,"pageMenu");m.invoke(v,DashboardPage.OVERVIEW);menu.visible(DashboardPage.F1,false);menu.visible(DashboardPage.GRAPHS,false);page(a[t]+"-hidden-pages");menu.visible(DashboardPage.F1,true);menu.visible(DashboardPage.GRAPHS,true);}
   for(int id:new int[]{DashboardPage.SETTINGS,DashboardPage.PERFORMANCE}){m.invoke(v,id);DashboardDesktop.draw(v);android.os.SystemClock.now+=900;shot(a[t]+(id==DashboardPage.SETTINGS?"-settings":"-performance"));}
  }
  System.exit(0); // The view keeps asking for frames.
 }}
'''


def bundled_names():
    """The themes of the app that state their pages."""
    names = json.loads((BUNDLED / 'catalog.json').read_text(encoding='utf-8'))['themeIds']
    files = {name: BUNDLED / name / 'layouts/overview.json' for name in names}
    return [name for name in names if files[name].is_file() and 'screen' in json.loads(files[name].read_text(encoding='utf-8'))]


def trial_assets(folder, trial):
    """The assets of the app with the trial themes added to the catalog."""
    names = sorted(p.parent.name for p in trial.glob('*/manifest.json'))
    assets = Path(folder) / 'assets'
    (assets / 'themes').mkdir(parents=True)
    for path in (ROOT / 'themes/assets').iterdir():
        if path.name != 'themes':
            os.symlink(path, assets / path.name)
    for path in [*(ROOT / 'themes/assets/themes').iterdir(), *(trial / name for name in names)]:
        if path.name != 'catalog.json':
            os.symlink(path, assets / 'themes' / path.name)
    catalog = json.loads((ROOT / 'themes/assets/themes/catalog.json').read_text(encoding='utf-8'))
    catalog['themeIds'] += names
    (assets / 'themes/catalog.json').write_text(json.dumps(catalog), encoding='utf-8')
    return assets, names


def main():
    if len(sys.argv) not in (2, 3):
        raise SystemExit(__doc__)
    import graphics_support
    # Android scales a picture smoothly; the shared desktop stub does not, which matters for the small car only.
    canvas = graphics_support.GRAPHICS['Canvas']
    plain = 'g.drawImage(b.image,(int)d.left'
    if canvas.count(plain) != 1:
        raise SystemExit('desktop Canvas changed')
    graphics_support.GRAPHICS['Canvas'] = canvas.replace(
        plain, 'g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);' + plain)
    from dashboard_runtime import compile_runtime
    out = Path(sys.argv[1]).resolve()
    out.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix='trial-') as folder:
        folder = Path(folder)
        preferences = folder / 'preferences'
        preferences.mkdir()
        assets, names = trial_assets(folder, Path(sys.argv[2]).resolve()) if len(sys.argv) == 3 else (ROOT / 'themes/assets', bundled_names())
        java, classes = compile_runtime(folder)
        source = folder / 'Trial.java'
        source.write_text(HARNESS, encoding='utf-8')
        for command in ([str(Path(java).with_name('javac')), '-nowarn', '-encoding', 'UTF-8', '-cp', str(classes), '-d', str(classes), str(source)],
                        [java, '-Djava.awt.headless=true', '-Ddashboard.preview.clock=10:24', '-Ddashboard.preview.date=12월 25일 금요일', '-Ddashboard.assets=' + str(assets),
                         '-Ddashboard.preferences.dir=' + str(preferences), '-cp', str(classes), 'Trial', str(out), *names]):
            result = subprocess.run(command, capture_output=True, text=True)
            if result.returncode:
                raise SystemExit(result.stderr[-3000:])
            print(result.stdout, end='')
    print(len(list(out.glob('*.png'))), 'pictures in', out)


if __name__ == '__main__':
    main()
