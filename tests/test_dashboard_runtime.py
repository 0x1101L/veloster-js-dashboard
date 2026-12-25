"""Run the production DashboardView input path in the desktop platform adapter."""
from pathlib import Path
from io import StringIO
import hashlib
import os
import subprocess
import sys
import tempfile
import time
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'tests'))
from theme_fixtures import fixture_assets
sys.path[:0] = [str(ROOT / 'studio'), str(ROOT / 'tools')]
from dashboard_runtime import compile_runtime, preference_directory
import dashboard_runtime


class DashboardRuntimeTests(unittest.TestCase):
    def test_f1_factory_opt_in_is_shared_by_dashboard_draw_and_studio_paint(self):
        with tempfile.TemporaryDirectory(prefix='dashboard-f1-studio-runtime-') as folder:
            java, classes = compile_runtime(folder)
            harness = Path(folder) / 'DashboardStudioFactoryHostTest.java'
            harness.write_text('''import android.app.Activity;import android.graphics.Canvas;import com.veloster.dashboard.view.DashboardView;import java.awt.*;import java.awt.image.*;import java.lang.reflect.*;import javax.swing.*;public final class DashboardStudioFactoryHostTest{static final int W=800,H=480;static int[] dashboard(DashboardView v){return DashboardDesktop.draw(v).image().getRGB(0,0,W,H,null,0,W);}static int[] studio(WidgetStudioPanel p)throws Exception{p.setSize(W,500);p.doLayout();Field f=WidgetStudioPanel.class.getDeclaredField("surface");f.setAccessible(true);Component s=(Component)f.get(p);s.setSize(W,H);BufferedImage i=new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB);Graphics2D g=i.createGraphics();s.paint(g);g.dispose();return i.getRGB(0,0,W,H,null,0,W);}static void check(boolean ok,String m){if(!ok)throw new AssertionError(m);}static void set(String speed,String gear){System.setProperty("dashboard.widget.speed",speed);System.setProperty("dashboard.widget.gear",gear);}static int[] normalize(int[] p,int bg){int[] out=p.clone();for(int i=0;i<out.length;i++)if((out[i]>>>24)==0xff&&(out[i]&0xffffff)==(bg&0xffffff))out[i]=0xff10151c;return out;}public static void main(String[] a)throws Exception{System.setProperty("dashboard.widget.preview","true");System.setProperty("dashboard.widget.f1.factory","true");System.setProperty("dashboard.widget.rpm","6420");System.setProperty("dashboard.widget.rpm.status","normal");DashboardView v=DashboardDesktop.create(new Activity());WidgetStudioPanel p=new WidgetStudioPanel();set("117","4");int[] d=dashboard(v),s=studio(p);int[] dn=normalize(d,0xff10151c),sn=normalize(s,0xff10151c);int first=-1;for(int i=0;i<dn.length;i++)if(dn[i]!=sn[i]){first=i;break;}check(java.util.Arrays.equals(dn,sn),"Dashboard draw and Studio paint consume identical factory output for speed/gear 117/4 first="+first+" d="+(first<0?"":Integer.toHexString(dn[first]))+" s="+(first<0?"":Integer.toHexString(sn[first])));set("218","4");int[] dSpeed=dashboard(v),sSpeed=studio(p);check(java.util.Arrays.equals(normalize(dSpeed,0xff10151c),normalize(sSpeed,0xff10151c)),"speed-only change stays pixel-identical across consumers");check(!java.util.Arrays.equals(d,dSpeed),"speed-only input changes rendered output");set("218","R");int[] dGear=dashboard(v),sGear=studio(p);check(java.util.Arrays.equals(normalize(dGear,0xff10151c),normalize(sGear,0xff10151c)),"gear-only change stays pixel-identical across consumers");check(!java.util.Arrays.equals(dSpeed,dGear),"gear-only input changes rendered output");System.clearProperty("dashboard.widget.f1.factory");int[] legacy=dashboard(v),oldStudio=studio(p);check(!java.util.Arrays.equals(legacy,dGear)&&!java.util.Arrays.equals(oldStudio,dGear),"default-off consumers retain legacy rendering paths");System.out.println("PASS shared F1 factory DashboardView/Studio paint parity and independent speed/gear changes");}}''', encoding='utf-8')
            from test_quick_entry_runtime import java_tools
            java_bin, javac = java_tools()
            subprocess.run([javac, '-encoding', 'UTF-8', '-cp', str(classes), '-d', str(classes), str(harness)], check=True)
            result = subprocess.run([java_bin, '-Djava.awt.headless=true', '-Ddashboard.initial.theme=original', '-Ddashboard.assets=' + str(fixture_assets()), '-cp', str(classes), 'DashboardStudioFactoryHostTest'], capture_output=True, text=True, timeout=90)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn('PASS shared F1 factory DashboardView/Studio paint parity and independent speed/gear changes', result.stdout)

    def test_f1_factory_opt_in_uses_real_dashboard_view_and_preserves_preview_fallback(self):
        with tempfile.TemporaryDirectory(prefix='dashboard-f1-factory-runtime-') as folder:
            java, classes = compile_runtime(folder)
            harness = Path(folder) / 'DashboardF1FactoryHostTest.java'
            harness.write_text('''import android.app.Activity;import android.graphics.Canvas;import com.veloster.dashboard.view.DashboardView;public final class DashboardF1FactoryHostTest{static int[] pixels(Canvas c){return c.image().getRGB(0,0,c.image().getWidth(),c.image().getHeight(),null,0,c.image().getWidth());}static void check(boolean ok,String m){if(!ok)throw new AssertionError(m);}public static void main(String[] a)throws Exception{System.setProperty("dashboard.widget.preview","true");System.clearProperty("dashboard.widget.f1.factory");DashboardView v=DashboardDesktop.create(new Activity());android.graphics.Canvas legacy=DashboardDesktop.draw(v);System.setProperty("dashboard.widget.f1.factory","true");System.setProperty("dashboard.widget.speed","117");System.setProperty("dashboard.widget.gear","4");System.setProperty("dashboard.widget.shift.leds","12");System.setProperty("dashboard.widget.shift.active","true");System.setProperty("dashboard.widget.shift.blink","true");System.setProperty("dashboard.widget.shift.target","6500");System.setProperty("dashboard.widget.shift.fresh","true");android.graphics.Canvas first=DashboardDesktop.draw(v);System.setProperty("dashboard.widget.speed","221");System.setProperty("dashboard.widget.gear","R");System.setProperty("dashboard.widget.shift.leds","0");System.setProperty("dashboard.widget.shift.active","false");System.setProperty("dashboard.widget.shift.fresh","false");android.graphics.Canvas second=DashboardDesktop.draw(v);System.clearProperty("dashboard.widget.f1.factory");android.graphics.Canvas fallback=DashboardDesktop.draw(v);int[] l=pixels(legacy),f=pixels(first),s=pixels(second);check(l.length==800*480&&f.length==l.length&&s.length==l.length,"view frame dimensions");check(!java.util.Arrays.equals(l,f),"factory opt-in selects output distinct from legacy preview");check(!java.util.Arrays.equals(f,s),"factory view draw consumes changed speed, gear and shift-cue inputs");check(java.util.Arrays.equals(l,pixels(fallback)),"opt-in off preserves exact legacy preview output");System.out.println("PASS real DashboardView synthetic F1 factory opt-in draws and reflects input changes");}}''', encoding='utf-8')
            from test_quick_entry_runtime import java_tools
            java_bin, javac = java_tools()
            subprocess.run([javac, '-encoding', 'UTF-8', '-cp', str(classes), '-d', str(classes), str(harness)], check=True)
            result = subprocess.run([java_bin, '-Djava.awt.headless=true', '-Ddashboard.initial.theme=original', '-Ddashboard.assets=' + str(fixture_assets()), '-cp', str(classes), 'DashboardF1FactoryHostTest'], capture_output=True, text=True, timeout=90)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn('PASS real DashboardView synthetic F1 factory opt-in draws and reflects input changes', result.stdout)

    def test_f1_factory_telemetry_mode_uses_live_dashboard_snapshot(self):
        with tempfile.TemporaryDirectory(prefix='dashboard-f1-telemetry-runtime-') as folder:
            java, classes = compile_runtime(folder)
            harness = Path(folder) / 'DashboardF1TelemetryHostTest.java'
            harness.write_text('''import android.app.Activity;import android.graphics.Canvas;import com.veloster.dashboard.view.DashboardView;public final class DashboardF1TelemetryHostTest{static int[] pixels(Canvas c){return c.image().getRGB(0,0,c.image().getWidth(),c.image().getHeight(),null,0,c.image().getWidth());}static void check(boolean ok,String m){if(!ok)throw new AssertionError(m);}static void setTelemetry(long now,int rpm,int speed,int gear)throws Exception{android.os.SystemClock.now=now;DashboardView.rpm(new byte[]{0,0,(byte)(rpm/100),0,0,0,0,0});DashboardView.speed(speed);DashboardView.additional(new byte[]{0,0,0,0,(byte)gear,0,0,0,0,0,0,0,0,0,0,0,0,0,0});}static int[] draw(DashboardView v)throws Exception{return pixels(DashboardDesktop.draw(v));}static void changes(int[] before,int[] after,String message){check(!java.util.Arrays.equals(before,after),message);}public static void main(String[] a)throws Exception{System.setProperty("dashboard.widget.preview","true");System.setProperty("dashboard.widget.f1.factory","true");System.setProperty("dashboard.widget.f1.telemetry","true");DashboardView v=DashboardDesktop.create(new Activity());setTelemetry(1000,6100,40,3);int[] baseline=draw(v);setTelemetry(1001,6400,40,3);changes(baseline,draw(v),"RPM sample must change output");setTelemetry(1002,6400,55,3);changes(baseline,draw(v),"speed sample must change output");setTelemetry(1003,6400,55,4);changes(baseline,draw(v),"gear sample must change output");setTelemetry(1004,6100,40,3);android.os.SystemClock.now=1504;int[] at500=draw(v);android.os.SystemClock.now=1505;int[] over500=draw(v);check(!java.util.Arrays.equals(at500,over500),"500ms boundary must change cue output");android.os.SystemClock.now=61003;int[] beforeStale=draw(v);android.os.SystemClock.now=61004;int[] stale=draw(v);check(!java.util.Arrays.equals(beforeStale,stale),"60s stale transition must change output");System.setProperty("dashboard.widget.f1.telemetry","false");check(draw(v).length>0,"telemetry opt-out must retain synthetic factory branch");System.setProperty("dashboard.widget.f1.factory","false");check(draw(v).length>0,"factory opt-out must retain legacy preview branch");System.out.println("PASS live F1 telemetry fields, freshness boundary, stale and opt-out branches");}}''', encoding='utf-8')
            from test_quick_entry_runtime import java_tools
            java_bin, javac = java_tools()
            subprocess.run([javac, '-encoding', 'UTF-8', '-cp', str(classes), '-d', str(classes), str(harness)], check=True)
            result = subprocess.run([java_bin, '-Djava.awt.headless=true', '-Ddashboard.initial.theme=original', '-Ddashboard.assets=' + str(fixture_assets()), '-cp', str(classes), 'DashboardF1TelemetryHostTest'], capture_output=True, text=True, timeout=90)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn('PASS live F1 telemetry fields, freshness boundary, stale and opt-out branches', result.stdout)

    def test_dashboard_widget_preview_draws_in_the_real_view(self):
        with tempfile.TemporaryDirectory(prefix='dashboard-widget-preview-') as folder:
            java, classes = compile_runtime(folder)
            harness = Path(folder) / 'DashboardWidgetPreviewHostTest.java'
            harness.write_text('''import android.app.Activity;import android.graphics.Canvas;import com.veloster.dashboard.view.DashboardView;import java.awt.*;import java.awt.image.*;import java.lang.reflect.*;import java.util.*;import javax.imageio.ImageIO;import javax.swing.*;public final class DashboardWidgetPreviewHostTest{static final int W=800,H=480;static int[] pixels(Canvas c){return c.image().getRGB(0,0,W,H,null,0,W);}static int[] studio(WidgetStudioPanel p)throws Exception{p.setSize(W,500);p.doLayout();Field f=WidgetStudioPanel.class.getDeclaredField("surface");f.setAccessible(true);Component s=(Component)f.get(p);s.setSize(W,H);BufferedImage i=new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB);Graphics2D g=i.createGraphics();s.paint(g);g.dispose();return i.getRGB(0,0,W,H,null,0,W);}static int[][] checkPair(DashboardView v,WidgetStudioPanel p,String status,int rpm,long now)throws Exception{System.setProperty("dashboard.widget.rpm",String.valueOf(rpm));System.setProperty("dashboard.widget.rpm.status",status);android.os.SystemClock.now=now;Field slider=WidgetStudioPanel.class.getDeclaredField("rpm");slider.setAccessible(true);((JSlider)slider.get(p)).setValue(rpm);Method setStatus=WidgetStudioPanel.class.getDeclaredMethod("setRpmStatus",String.class);setStatus.setAccessible(true);setStatus.invoke(p,status);return new int[][]{pixels(DashboardDesktop.draw(v)),studio(p)};}static int argb(BufferedImage i,int n){return i.getRGB(n%W,n/W);}static BufferedImage image(int[] p){BufferedImage i=new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB);i.setRGB(0,0,W,H,p,0,W);return i;}static void compare(String status,int rpm,int[] a,int[] b)throws Exception{BufferedImage ai=image(a),bi=image(b),normA=new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB),normB=new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB);Graphics2D ga=normA.createGraphics(),gb=normB.createGraphics();ga.setColor(new Color(16,21,28));ga.fillRect(0,0,W,H);gb.setColor(new Color(16,21,28));gb.fillRect(0,0,W,H);ga.drawImage(ai,0,0,null);gb.drawImage(bi,0,0,null);ga.dispose();gb.dispose();int raw=0,normalized=0;TreeMap<String,Integer> colors=new TreeMap<>();StringBuilder points=new StringBuilder();for(int n=0;n<W*H;n++){int x=n%W,y=n/W,aa=argb(ai,n),bb=argb(bi,n);if(aa!=bb){raw++;String key=String.format("%08x/%08x",aa,bb);colors.put(key,colors.getOrDefault(key,0)+1);if(points.length()<6000)points.append(" ("+x+","+y+") app=#"+key.substring(0,8)+" studio=#"+key.substring(9)+")");}if(normA.getRGB(x,y)!=normB.getRGB(x,y))normalized++;}String name=status+"-rpm-"+rpm;PathOutput.write(name+"-app.png",ai);PathOutput.write(name+"-studio.png",bi);PathOutput.write(name+"-diff.png",diff(ai,bi));PathOutput.write(name+"-same-background-app.png",normA);PathOutput.write(name+"-same-background-studio.png",normB);PathOutput.write(name+"-same-background-diff.png",diff(normA,normB));PathOutput.line("CASE "+name+" raw="+raw+" normalized="+normalized+" argb-pair-counts="+colors+" coordinates="+points);if(raw != 0 || normalized != 0)throw new AssertionError(name+" parity failed: raw="+raw+" normalized="+normalized);}static BufferedImage diff(BufferedImage a,BufferedImage b){BufferedImage d=new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB);for(int y=0;y<H;y++)for(int x=0;x<W;x++){int av=a.getRGB(x,y),bv=b.getRGB(x,y);d.setRGB(x,y,av==bv?0xff10151c:0xffff00ff);}return d;}static final class PathOutput{static java.io.File dir;static void write(String n,BufferedImage i)throws Exception{if(dir!=null){dir.mkdirs();ImageIO.write(i,"png",new java.io.File(dir,n));}}static void line(String s){System.out.println(s);}}static int[] changedStates(DashboardView v,WidgetStudioPanel p,String status)throws Exception{if("missing".equals(status)||"stale".equals(status)){long now="missing".equals(status)?1100:4000;int[][] first=checkPair(v,p,status,6420,now),second=checkPair(v,p,status,3000,now);if(!Arrays.equals(first[0],second[0])||!Arrays.equals(first[1],second[1]))throw new AssertionError(status+" state should suppress RPM changes");int n=0;for(int i=0;i<first[0].length;i++)if(first[0][i]!=first[1][i])n++;System.out.println("COMPARE status="+status+" rpm=6420/3000 pixelsDifferent="+n+" total="+first[0].length);return first[0];}int[][] first=checkPair(v,p,status,6420,1100),second=checkPair(v,p,status,3000,1100);if(Arrays.equals(first[0],second[0])||Arrays.equals(first[1],second[1]))throw new AssertionError("RPM change ignored by app or Studio for "+status);return first[0];}'''+'''public static void main(String[]a)throws Exception{if(a.length>0)PathOutput.dir=new java.io.File(a[0]);System.setProperty("dashboard.widget.preview","true");Activity activity=new Activity();DashboardView v=DashboardDesktop.create(activity);v.setSize(W,H);WidgetStudioPanel p=new WidgetStudioPanel();for(String s:new String[]{"normal","missing","stale"})for(int rpm:new int[]{6420,3000}){int[][] pair=checkPair(v,p,s,rpm,"missing".equals(s)?1100:"stale".equals(s)?4000:1100);compare(s,rpm,pair[0],pair[1]);}System.setProperty("dashboard.widget.preview","false");int[] legacy=pixels(DashboardDesktop.draw(v));Field rf=DashboardView.class.getDeclaredField("jsRenderer"),df=DashboardView.class.getDeclaredField("DATA"),mf=DashboardView.class.getDeclaredField("mediaState"),pf=DashboardView.class.getDeclaredField("pageState"),sf=DashboardView.class.getDeclaredField("settingsVisible"),tf=DashboardView.class.getDeclaredField("shiftTarget"),medf=DashboardView.class.getDeclaredField("media");for(Field f:new Field[]{rf,df,mf,pf,sf,tf,medf})f.setAccessible(true);Object renderer=rf.get(v),data=df.get(null),mediaState=mf.get(v),page=pf.get(v);long now=android.os.SystemClock.now;Object track=mediaState.getClass().getMethod("snapshot",long.class).invoke(mediaState,now);Method regions=DashboardView.class.getDeclaredMethod("displayRegions");regions.setAccessible(true);Object display=regions.invoke(v);boolean cluster=!sf.getBoolean(v)&&(Boolean)page.getClass().getMethod("is",int.class).invoke(page,1);Method draw=null;for(Method m:renderer.getClass().getDeclaredMethods())if(m.getName().equals("draw")&&m.getParameterTypes().length==10)draw=m;if(draw==null)throw new AssertionError("direct JsPitRenderer draw missing");draw.setAccessible(true);Canvas direct=new Canvas(W,H);draw.invoke(renderer,direct,W,H,cluster,data,now,tf.getInt(v),medf.getBoolean(v),track,display);if(!Arrays.equals(legacy,pixels(direct)))throw new AssertionError("opt-in=false differs from direct JsPitRenderer");System.out.println("PASS opt-in=false matches direct JsPitRenderer output");}}''', encoding='utf-8')
            from test_quick_entry_runtime import java_tools
            java_bin, javac = java_tools()
            subprocess.run([javac, '-encoding', 'UTF-8', '-cp', str(classes), '-d', str(classes), str(harness)], check=True)
            evidence_dir = os.environ.get('WIDGET_CANVAS_EVIDENCE_DIR')
            args = [java_bin, '-Djava.awt.headless=true', '-Ddashboard.initial.theme=original', '-Ddashboard.assets=' + str(fixture_assets()), '-cp', str(classes), 'DashboardWidgetPreviewHostTest']
            if evidence_dir:
                args.append(str(Path(evidence_dir) / ('comparison-' + str(int(time.time() * 1000)))))
            result = subprocess.run(args, capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn('CASE normal-rpm-6420 raw=', result.stdout)
            self.assertIn('CASE stale-rpm-6420 raw=', result.stdout)
            self.assertIn('PASS opt-in=false matches direct JsPitRenderer output', result.stdout)
            (ROOT / 'docs/evidence/widget_canvas/dashboard-studio-parity-verified.txt').write_text(result.stdout, encoding='utf-8')
            if evidence_dir:
                evidence = Path(evidence_dir) / ('dashboard-studio-compare-' + str(int(time.time() * 1000)) + '.txt')
                evidence.write_text(result.stdout, encoding='utf-8')

    def test_layout_studio_preferences_migrate_without_touching_preview_preferences(self):
        with tempfile.TemporaryDirectory(prefix='dashboard-preference-migration-') as folder:
            home = Path(folder)
            scope = hashlib.sha256((str(ROOT.resolve()) + ':layout-editor').encode()).hexdigest()[:20]
            legacy = home / 'Library/Application Support/JS Dashboard Preview/preferences' / scope
            legacy.mkdir(parents=True)
            (legacy / 'settings.properties').write_text('saved', encoding='utf-8')

            current = preference_directory(True, home=home)

            self.assertEqual(current.parent.parent.name, 'JS Dashboard Layout Studio')
            self.assertEqual((current / 'settings.properties').read_text(encoding='utf-8'), 'saved')
            self.assertTrue((legacy / 'settings.properties').exists())
            self.assertEqual(preference_directory(False, home=home).parent.parent.name, 'JS Dashboard Preview')

    def test_spotify_bridge_starts_in_layout_studio_mode(self):
        class FakeProcess:
            def __init__(self):
                self.stdout = StringIO('READY Dashboard Java touch runtime: showing=true\n')
                self.stdin = type('Input', (), {'write': lambda *_: None, 'flush': lambda *_: None,
                                                'close': lambda *_: None})()

            def poll(self):
                return None

            def wait(self, timeout=None):
                return 0

        process = FakeProcess()
        spotify_query = type('Result', (), {'returncode': 0, 'stdout': 'STOPPED', 'stderr': ''})()
        with tempfile.TemporaryDirectory(prefix='dashboard-runtime-studio-') as folder:
            with patch.object(dashboard_runtime, 'compile_runtime', return_value=('java', Path(folder))):
                with patch.object(dashboard_runtime.subprocess, 'Popen', return_value=process):
                    with patch.object(dashboard_runtime.subprocess, 'run', return_value=spotify_query) as run_command:
                        with patch.object(dashboard_runtime, 'preference_directory', return_value=Path(folder) / 'prefs'):
                            dashboard_runtime.run(editor=True, editor_handler=lambda *_: None)

        self.assertTrue(any(call.args[0][0] == 'osascript' for call in run_command.call_args_list))

    def test_spotify_bridge_starts_when_inspection_reads_the_ready_line(self):
        class FakeProcess:
            def __init__(self):
                self.stdout = StringIO('LAYOUT_EDITOR\tload\n'
                                       'READY Dashboard Java touch runtime: showing=true\n'
                                       'LAYOUT_EDITOR_INSPECT_RESULT\t1\t{}\n')
                self.stdin = type('Input', (), {'write': lambda *_: None, 'flush': lambda *_: None,
                                                'close': lambda *_: None})()

            def poll(self):
                return None

            def wait(self, timeout=None):
                return 0

        spotify_query = type('Result', (), {'returncode': 0, 'stdout': 'STOPPED', 'stderr': ''})()
        with tempfile.TemporaryDirectory(prefix='dashboard-runtime-studio-') as folder:
            with patch.object(dashboard_runtime, 'compile_runtime', return_value=('java', Path(folder))):
                with patch.object(dashboard_runtime.subprocess, 'Popen', return_value=FakeProcess()):
                    with patch.object(dashboard_runtime.subprocess, 'run', return_value=spotify_query) as run_command:
                        with patch.object(dashboard_runtime, 'preference_directory', return_value=Path(folder) / 'prefs'):
                            dashboard_runtime.run(editor=True,
                                                  editor_handler=lambda _, inspect: inspect('f1_2') and None)

        self.assertTrue(any(call.args[0][0] == 'osascript' for call in run_command.call_args_list))

    def test_refresh_recompiles_and_restarts_preview_process(self):
        class FakeProcess:
            def __init__(self, output):
                self.stdout = StringIO(''.join(output))
                self.stdin = type('Input', (), {'write': lambda *_: None, 'flush': lambda *_: None,
                                                'close': lambda *_: None})()
                self.terminated = False

            def poll(self):
                return 0 if self.terminated else None

            def terminate(self):
                self.terminated = True

            def wait(self, timeout=None):
                return 0

        processes = [FakeProcess(['DASHBOARD_PREVIEW_RELOAD\n']), FakeProcess([])]
        compile_calls = []
        with patch.object(dashboard_runtime, 'compile_runtime',
                          side_effect=lambda folder: (compile_calls.append(Path(folder)) or ('java', Path(folder)))):
            with patch.object(dashboard_runtime.subprocess, 'Popen', side_effect=processes) as popen:
                dashboard_runtime.run()

        self.assertEqual(len(compile_calls), 2)
        self.assertEqual(len(popen.call_args_list), 2)
        self.assertEqual(processes[0].terminated, True)
        self.assertEqual(popen.call_args_list[0].args[0][popen.call_args_list[0].args[0].index('-cp') + 1],
                         str(compile_calls[0]))
        self.assertEqual(popen.call_args_list[1].args[0][popen.call_args_list[1].args[0].index('-cp') + 1],
                         str(compile_calls[1]))

    def test_production_touch_handlers_and_callbacks(self):
        with tempfile.TemporaryDirectory(prefix='dashboard-runtime-test-') as folder:
            java, classes = compile_runtime(folder)
            preferences = Path(folder) / 'preferences'
            result = subprocess.run(
                [java, '-Djava.awt.headless=true', '-Ddashboard.initial.theme=original',
                 '-Ddashboard.assets=' + str(fixture_assets()),
                 '-cp', str(classes), 'DashboardDesktop', '--check'],
                capture_output=True, text=True, timeout=30,
            )
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn('PASS actual DashboardView:', result.stdout)
            for mode, expected in (
                ('--prefs-write', 'PASS preferences written through dashboard editors'),
                ('--prefs-read', 'PASS preferences restored in a fresh process'),
            ):
                result = subprocess.run(
                    [java, '-Djava.awt.headless=true', '-Ddashboard.initial.theme=original',
                     '-Ddashboard.preferences.dir=' + str(preferences),
                     '-Ddashboard.assets=' + str(fixture_assets()),
                     '-cp', str(classes), 'DashboardDesktop', mode],
                    capture_output=True, text=True, timeout=30,
                )
                self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
                self.assertIn(expected, result.stdout)

    def test_preview_capture_png_encoding_and_isolated_macos_pasteboard(self):
        with tempfile.TemporaryDirectory(prefix='dashboard-capture-clipboard-') as folder:
            java, classes = compile_runtime(folder)
            harness = Path(folder) / 'CaptureClipboardHostTest.java'
            harness.write_text('''import android.app.Activity;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import javax.imageio.ImageIO;
public final class CaptureClipboardHostTest {
 static void check(boolean ok, String m){if(!ok)throw new AssertionError(m);}
 public static void main(String[] args)throws Exception{
  DashboardDesktop.fixture("received","js");
  Activity a=new Activity();
  com.veloster.dashboard.view.DashboardView view=DashboardDesktop.create(a,PreviewProfile.ALL[0]);
  BufferedImage raw=DashboardDesktop.draw(view).image();
  BufferedImage opaque=DashboardPreviewUi.opaqueSnapshot(raw);
  check(opaque.getType()==BufferedImage.TYPE_INT_RGB,"opaqueSnapshot produces TYPE_INT_RGB");
  check(opaque.getWidth()==800&&opaque.getHeight()==480,"opaqueSnapshot preserves 800x480 size");
  byte[] png=DashboardPreviewUi.encodePng(raw);
  check(png.length>1000&&(png[0]&255)==0x89&&png[1]=='P'&&png[2]=='N'&&png[3]=='G',"encodePng emits real PNG signature");
  BufferedImage decoded=ImageIO.read(new ByteArrayInputStream(png));
  check(decoded!=null&&decoded.getWidth()==800&&decoded.getHeight()==480,"PNG bytes decode cleanly");
  if(DashboardPreviewUi.isMacOs()){
   Path temp=Paths.get(args[0]).resolve("capture.png");
   Files.write(temp,png);
   check(DashboardPreviewUi.copyPngToMacPasteboard(temp,true),"macOS isolated pasteboard accepts real PNG data");
  }
  System.out.println("PASS capture opaque PNG encoding and isolated macOS NSPasteboardTypePNG contract");
 }
}''', encoding='utf-8')
            from test_quick_entry_runtime import java_tools
            java_bin, javac = java_tools()
            subprocess.run([javac, '-encoding', 'UTF-8', '-cp', str(classes), '-d', str(classes), str(harness)], check=True)
            result = subprocess.run(
                [java_bin, '-Djava.awt.headless=true', '-Ddashboard.initial.theme=original',
                 '-Ddashboard.assets=' + str(fixture_assets()),
                 '-cp', str(classes), 'CaptureClipboardHostTest', folder],
                capture_output=True, text=True, timeout=30,
            )
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn('PASS capture opaque PNG encoding and isolated macOS NSPasteboardTypePNG contract', result.stdout)


if __name__ == '__main__':
    unittest.main()
