"""Diagnostics renderer switch: touch, saved choice across processes, and recovery after a crash."""
import os
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'studio'))

HARNESS = '''package com.veloster.dashboard.view;
import android.app.Activity;
import android.graphics.Canvas;
import android.view.MotionEvent;
import com.veloster.dashboard.RenderEngineSetting;
import com.veloster.dashboard.vehicle.MediaState;
import com.veloster.dashboard.view.widget.WidgetEngineFlags;
import com.veloster.i18n.LanguageSettings;
import com.veloster.i18n.UiText;
public class RenderEngineSwitchHarness {
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 static java.lang.reflect.Field field(Class<?> type,String name)throws Exception{java.lang.reflect.Field f=type.getDeclaredField(name);f.setAccessible(true);return f;}
 static Canvas draw(DashboardView view)throws Exception{Canvas c=new Canvas(800,480);java.lang.reflect.Method m=DashboardView.class.getDeclaredMethod("onDraw",Canvas.class);m.setAccessible(true);m.invoke(view,c);return c;}
 static void tap(DashboardView view,float x,float y){view.onTouchEvent(new MotionEvent(MotionEvent.ACTION_DOWN,x,y));view.onTouchEvent(new MotionEvent(MotionEvent.ACTION_UP,x,y));}
 static String label(Canvas c){for(String text:c.texts)if(text.startsWith(UiText.t("화면 엔진")))return text;return null;}
 static boolean isNew(){return WidgetEngineFlags.activeEngine().equals("widget_canvas");}
 public static void main(String[] args)throws Exception{
  Activity activity=new Activity();LanguageSettings.init(activity);
  final RenderEngineSetting setting=new RenderEngineSetting(activity.getSharedPreferences("pit_vehicle_ui",0));
  setting.restore();
  String mode=args[0];
  if(mode.equals("state")){System.out.println(WidgetEngineFlags.activeEngine()+" "+setting.failure());return;}
  if(mode.equals("crash-other")){Thread other=new com.veloster.dashboard.OtherCrash();other.start();other.join();return;}
  if(mode.equals("crash-view"))throw new IllegalStateException("drawing");
  DashboardView.profile(false,true,false);
  final DashboardView view=DashboardView.attachStandalone(activity,new MediaState(),true);view.setSize(800,480);
  field(DashboardView.class,"settingsVisible").setBoolean(view,true);
  Object editor=field(DashboardView.class,"settingsEditor").get(view);field(editor.getClass(),"screen").setInt(editor,SettingsPageRenderer.DIAGNOSTICS);
  draw(view);
  // The five categories share the diagnostics width; the last one is Bindings.
  Object renderer=field(DashboardView.class,"jsRenderer").get(view);
  Object diagnostics=field(JsPitRenderer.class,"diagnosticsRenderer").get(renderer);
  java.lang.reflect.Method tab=diagnostics.getClass().getDeclaredMethod("tab",int.class);tab.setAccessible(true);
  DashboardPage.Bounds t=(DashboardPage.Bounds)tab.invoke(diagnostics,4);tap(view,t.atX(.5f),t.atY(.5f));
  check(label(draw(view))==null,"hosts without a switch draw no button");
  final int[] runs={0};
  view.setRenderEngineSwitch(new Runnable(){public void run(){runs[0]++;setting.toggle();view.setRenderEngineSwitch(this,setting.failure());}},setting.failure());
  Canvas legacy=draw(view);check(label(legacy)!=null&&label(legacy).contains(UiText.t("기존")),"legacy is the default: "+legacy.texts);
  java.lang.reflect.Method area=diagnostics.getClass().getDeclaredMethod("renderEngine");area.setAccessible(true);
  DashboardPage.Bounds b=(DashboardPage.Bounds)area.invoke(diagnostics);
  view.onTouchEvent(new MotionEvent(MotionEvent.ACTION_DOWN,b.atX(.5f),b.atY(.5f)));view.onTouchEvent(new MotionEvent(MotionEvent.ACTION_UP,b.atX(.5f),b.y-60));
  check(runs[0]==0&&!isNew(),"release outside the button cancels");
  tap(view,b.atX(.5f),b.atY(.5f));check(runs[0]==1&&isNew(),"tap selects the new engine");
  Canvas changed=draw(view);check(label(changed).contains(UiText.t("새 엔진")),"new engine label");
  if(args.length>1){legacy.write(args[1]+"/switch-legacy.png");changed.write(args[1]+"/switch-new.png");}
  if(mode.equals("back")){tap(view,b.atX(.5f),b.atY(.5f));check(!isNew()&&label(draw(view)).contains(UiText.t("기존")),"second tap restores legacy");}
 }
}'''


OTHER = 'package com.veloster.dashboard;public class OtherCrash extends Thread{public void run(){throw new IllegalStateException("other");}}'


class RenderEngineSettingTests(unittest.TestCase):
    def test_switch_survives_restart_and_recovers_from_drawing_crash(self):
        from dashboard_runtime import compile_runtime
        with tempfile.TemporaryDirectory(prefix='render-engine-setting-') as folder:
            java, classes = compile_runtime(folder)
            sources = Path(folder) / 'harness'
            sources.mkdir()
            (sources / 'RenderEngineSwitchHarness.java').write_text(HARNESS, encoding='utf-8')
            (sources / 'OtherCrash.java').write_text(OTHER, encoding='utf-8')
            javac = str(Path(java).with_name('javac'))
            built = subprocess.run([javac, '-encoding', 'UTF-8', '-cp', str(classes), '-d', str(classes),
                                    str(ROOT / 'app/src/main/java/com/veloster/dashboard/RenderEngineSetting.java'),
                                    *map(str, sources.glob('*.java'))], capture_output=True, text=True)
            self.assertEqual(built.returncode, 0, built.stderr)

            def run(mode, store, *extra):
                return subprocess.run([java, '-Djava.awt.headless=true',
                                       '-Ddashboard.assets=' + str(ROOT / 'themes/assets'),
                                       '-Ddashboard.preferences.dir=' + str(Path(folder) / store),
                                       '-Ddashboard.preview.clock=12:00', '-cp', str(classes),
                                       'com.veloster.dashboard.view.RenderEngineSwitchHarness', mode, *extra],
                                      capture_output=True, text=True, timeout=60)

            def state(store):
                result = run('state', store)
                self.assertEqual(result.returncode, 0, result.stderr)
                return result.stdout.strip()

            self.assertEqual(state('a'), 'legacy')
            out = os.environ.get('RENDER_ENGINE_SWITCH_OUT')
            tapped = run('new', 'a', *([out] if out else []))
            self.assertEqual(tapped.returncode, 0, tapped.stdout + tapped.stderr)
            self.assertEqual(state('a'), 'widget_canvas')
            unrelated = run('crash-other', 'a')
            self.assertIn('IllegalStateException: other', unrelated.stderr)
            self.assertEqual(state('a'), 'widget_canvas')
            crashed = run('crash-view', 'a')
            self.assertNotEqual(crashed.returncode, 0)
            self.assertEqual(state('a'), 'legacy IllegalStateException')
            back = run('back', 'b')
            self.assertEqual(back.returncode, 0, back.stdout + back.stderr)
            self.assertEqual(state('b'), 'legacy')


if __name__ == '__main__':
    unittest.main()
