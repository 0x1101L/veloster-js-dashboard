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
sys.path[:0] = [str(ROOT / 'studio'), str(ROOT / 'tools')]
from dashboard_runtime import compile_runtime, preference_directory
import dashboard_runtime


class DashboardRuntimeTests(unittest.TestCase):
    def test_overview_rpm_shared_and_legacy_have_scoped_visual_difference(self):
        with tempfile.TemporaryDirectory(prefix='dashboard-overview-rpm-mode-compare-') as folder:
            java, classes = compile_runtime(folder)
            harness = Path(folder) / 'OverviewRpmModeComparisonHostTest.java'
            harness.write_text('''import android.graphics.Canvas;import com.veloster.dashboard.theme.ThemeSpec;import com.veloster.dashboard.vehicle.Telemetry;import com.veloster.dashboard.view.overview.OverviewLayout;import com.veloster.dashboard.view.overview.OverviewRenderer;import java.lang.reflect.*;public final class OverviewRpmModeComparisonHostTest{static void check(boolean ok,String m){if(!ok)throw new AssertionError(m);}static int[] pixels(Canvas c){return c.image().getRGB(0,0,800,480,null,0,800);}static int changed(int[]a,int[]b,int x0,int x1){int n=0;for(int y=0;y<480;y++)for(int x=x0;x<x1;x++){int i=y*800+x;if(a[i]!=b[i])n++;}return n;}static void setRpm(Telemetry t,int v,long n){byte[] b=new byte[8];b[1]=(byte)(v>>8);b[2]=(byte)v;t.rpm(b,n);}public static void main(String[]a)throws Exception{android.os.SystemClock.now=1000;Field f=Class.forName("com.veloster.dashboard.view.DashboardView").getDeclaredField("DATA");f.setAccessible(true);Telemetry t=(Telemetry)f.get(null);setRpm(t,6400,1000);Telemetry.Sample[] samples=t.snapshot(1000);check(samples[0].valid&&samples[0].seen&&!samples[0].stale,"one identical fresh RPM sample feeds both render paths");OverviewLayout l=new OverviewLayout();l.theme(ThemeSpec.original());l.profile(true,false,false);l.configuredSignals(new int[]{0});l.style(0,0);l.viewport(800,480);OverviewRenderer r=new OverviewRenderer();r.setTheme(ThemeSpec.original());System.clearProperty("dashboard.widget.overview.gauge");Canvas legacy=new Canvas(800,480);r.draw(legacy,samples,l,false,false);int[] before=pixels(legacy);System.setProperty("dashboard.widget.overview.gauge","true");Canvas shared=new Canvas(800,480);r.draw(shared,samples,l,false,false);int[] after=pixels(shared);check(changed(before,after,0,800)>0,"shared opt-in and legacy opt-out differ in rendered output");int minX=800,maxX=-1,minY=480,maxY=-1;for(int y=0;y<480;y++)for(int x=0;x<800;x++)if(before[y*800+x]!=after[y*800+x]){if(x<minX)minX=x;if(x>maxX)maxX=x;if(y<minY)minY=y;if(y>maxY)maxY=y;}System.out.println("DIFF bbox="+minX+","+minY+".."+maxX+","+maxY);check(changed(before,after,200,800)==0,"unrelated right-side content remains pixel-identical");check(changed(before,after,0,200)>0,"expected RPM card/gauge region differs between modes");System.clearProperty("dashboard.widget.overview.gauge");System.out.println("PASS production OverviewRenderer same-sample RPM legacy/shared scoped visual comparison; stable left card region, changed shared gauge/value region");}}''', encoding='utf-8')
            from test_quick_entry_runtime import java_tools
            java_bin, javac = java_tools()
            subprocess.run([javac, '-encoding', 'UTF-8', '-cp', str(classes), '-d', str(classes), str(harness)], check=True)
            result = subprocess.run([java_bin, '-Djava.awt.headless=true', '-Ddashboard.assets=' + str(ROOT / 'themes/assets'), '-cp', str(classes), 'OverviewRpmModeComparisonHostTest'], capture_output=True, text=True, timeout=90)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn('PASS production OverviewRenderer same-sample RPM legacy/shared scoped visual comparison; stable left card region, changed shared gauge/value region', result.stdout)

    def test_overview_rpm_shared_gauge_uses_legacy_bounds_and_renders_endpoints(self):
        with tempfile.TemporaryDirectory(prefix='dashboard-overview-rpm-bounds-') as folder:
            java, classes = compile_runtime(folder)
            harness = Path(folder) / 'OverviewRpmBoundsHostTest.java'
            harness.write_text('''import android.graphics.Canvas;import com.veloster.dashboard.theme.ThemeSpec;import com.veloster.dashboard.vehicle.Telemetry;import com.veloster.dashboard.view.gauge.GaugeRenderer;import com.veloster.dashboard.view.overview.OverviewLayout;import com.veloster.dashboard.view.overview.OverviewRenderer;import java.lang.reflect.*;public final class OverviewRpmBoundsHostTest{static void check(boolean ok,String m){if(!ok)throw new AssertionError(m);}static int[] pixels(Canvas c){return c.image().getRGB(0,0,800,480,null,0,800);}static void set(Telemetry t,int rpm,long now){byte[] b=new byte[8];b[1]=(byte)(rpm>>8);b[2]=(byte)rpm;t.rpm(b,now);}public static void main(String[]a)throws Exception{check(GaugeRenderer.min(0,Telemetry.UNITS[0])==0&&GaugeRenderer.max(0,Telemetry.UNITS[0])==8000,"RPM bounds come from legacy GaugeRenderer");check("rpm".equals(Telemetry.UNITS[0]),"RPM unit comes from Telemetry");android.os.SystemClock.now=1000;Field f=Class.forName("com.veloster.dashboard.view.DashboardView").getDeclaredField("DATA");f.setAccessible(true);Telemetry t=(Telemetry)f.get(null);OverviewLayout l=new OverviewLayout();l.theme(ThemeSpec.original());l.profile(true,false,false);l.configuredSignals(new int[]{0});l.style(0,0);l.viewport(800,480);OverviewRenderer r=new OverviewRenderer();r.setTheme(ThemeSpec.original());System.setProperty("dashboard.widget.overview.gauge","true");int[][] out=new int[3][];int[] values={0,4000,8000};for(int i=0;i<values.length;i++){set(t,values[i],1000+i);Canvas c=new Canvas(800,480);r.draw(c,t.snapshot(1000+i),l,false,false);out[i]=pixels(c);}check(!java.util.Arrays.equals(out[0],out[1])&&!java.util.Arrays.equals(out[1],out[2]),"shared RPM ARC output responds at lower endpoint, midpoint and upper endpoint");System.clearProperty("dashboard.widget.overview.gauge");System.out.println("PASS production OverviewRenderer shared RPM range 0..8000 rpm endpoints/midpoint host output contract");}}''', encoding='utf-8')
            from test_quick_entry_runtime import java_tools
            java_bin, javac = java_tools()
            subprocess.run([javac, '-encoding', 'UTF-8', '-cp', str(classes), '-d', str(classes), str(harness)], check=True)
            result = subprocess.run([java_bin, '-Djava.awt.headless=true', '-Ddashboard.assets=' + str(ROOT / 'themes/assets'), '-cp', str(classes), 'OverviewRpmBoundsHostTest'], capture_output=True, text=True, timeout=90)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn('PASS production OverviewRenderer shared RPM range 0..8000 rpm endpoints/midpoint host output contract', result.stdout)

    def test_overview_rpm_shared_gauge_distinguishes_missing_from_stale(self):
        with tempfile.TemporaryDirectory(prefix='dashboard-overview-rpm-stale-runtime-') as folder:
            java, classes = compile_runtime(folder)
            harness = Path(folder) / 'OverviewRpmFreshnessHostTest.java'
            harness.write_text('''import android.graphics.Canvas;import com.veloster.dashboard.theme.ThemeSpec;import com.veloster.dashboard.vehicle.Telemetry;import com.veloster.dashboard.view.overview.OverviewLayout;import com.veloster.dashboard.view.overview.OverviewRenderer;import java.lang.reflect.*;public final class OverviewRpmFreshnessHostTest{static void check(boolean ok,String m){if(!ok)throw new AssertionError(m);}static int changed(Canvas a,Canvas b){int n=0;for(int y=0;y<480;y+=3)for(int x=0;x<800;x+=3)if(a.image().getRGB(x,y)!=b.image().getRGB(x,y))n++;return n;}static void setRpm(Telemetry t,int value,long now){byte[] b=new byte[8];b[1]=(byte)(value>>8);b[2]=(byte)value;t.rpm(b,now);}public static void main(String[]a)throws Exception{android.os.SystemClock.now=1000;Field f=Class.forName("com.veloster.dashboard.view.DashboardView").getDeclaredField("DATA");f.setAccessible(true);Telemetry t=(Telemetry)f.get(null);OverviewLayout l=new OverviewLayout();l.theme(ThemeSpec.original());l.profile(true,false,false);l.configuredSignals(new int[]{0});l.style(0,0);l.viewport(800,480);OverviewRenderer r=new OverviewRenderer();r.setTheme(ThemeSpec.original());System.setProperty("dashboard.widget.overview.gauge","true");Telemetry.Sample absent=t.snapshot(1000)[0];check(!absent.valid&&!absent.seen&&!absent.stale,"RPM starts missing, not stale");Canvas missing=new Canvas(800,480);r.draw(missing,t.snapshot(1000),l,false,false);setRpm(t,6400,1000);Telemetry.Sample fresh=t.snapshot(59999)[0];check(fresh.valid&&fresh.seen&&!fresh.stale,"single RPM injection remains normal just before the 60s threshold");Canvas freshCanvas=new Canvas(800,480);r.draw(freshCanvas,t.snapshot(59999),l,false,false);android.os.SystemClock.now=61000;Telemetry.Sample stale=t.snapshot(61000)[0];check(!stale.valid&&stale.seen&&stale.stale,"RPM reaches stale at the 60s threshold");Canvas staleCanvas=new Canvas(800,480);r.draw(staleCanvas,t.snapshot(61000),l,false,false);check(changed(missing,staleCanvas)>0,"stale RPM renders differently from missing RPM");check(changed(freshCanvas,staleCanvas)>0,"stale RPM removes the normal gauge value output");Telemetry.Sample expired=t.snapshot(121000)[0];check(!expired.valid&&expired.seen&&expired.stale,"RPM remains expired/stale when age exceeds the 60s threshold");Canvas expiredCanvas=new Canvas(800,480);r.draw(expiredCanvas,t.snapshot(121000),l,false,false);check(changed(staleCanvas,expiredCanvas)==0,"RPM has no separate expired visual state beyond stale");System.clearProperty("dashboard.widget.overview.gauge");System.out.println("PASS production OverviewRenderer RPM single-injection missing/normal/stale/expired host states; stale persists, no separate expired visual state");}}''', encoding='utf-8')
            from test_quick_entry_runtime import java_tools
            java_bin, javac = java_tools()
            subprocess.run([javac, '-encoding', 'UTF-8', '-cp', str(classes), '-d', str(classes), str(harness)], check=True)
            result = subprocess.run([java_bin, '-Djava.awt.headless=true', '-Ddashboard.assets=' + str(ROOT / 'themes/assets'), '-cp', str(classes), 'OverviewRpmFreshnessHostTest'], capture_output=True, text=True, timeout=90)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn('PASS production OverviewRenderer RPM single-injection missing/normal/stale/expired host states; stale persists, no separate expired visual state', result.stdout)

    def test_overview_rpm_standard_dial_draws_via_shared_gauge_with_legacy_fallback(self):
        with tempfile.TemporaryDirectory(prefix='dashboard-overview-rpm-widget-runtime-') as folder:
            java, classes = compile_runtime(folder)
            harness = Path(folder) / 'OverviewRpmWidgetBindingHostTest.java'
            harness.write_text('''import android.graphics.Canvas;import com.veloster.dashboard.theme.ThemeSpec;import com.veloster.dashboard.vehicle.Telemetry;import com.veloster.dashboard.view.overview.OverviewLayout;import com.veloster.dashboard.view.overview.OverviewRenderer;import java.lang.reflect.*;public final class OverviewRpmWidgetBindingHostTest{static void check(boolean ok,String m){if(!ok)throw new AssertionError(m);}static int changed(Canvas a,Canvas b){int n=0;for(int y=0;y<480;y+=3)for(int x=0;x<800;x+=3)if(a.image().getRGB(x,y)!=b.image().getRGB(x,y))n++;return n;}static int[] pixels(Canvas c){return c.image().getRGB(0,0,800,480,null,0,800);}static void setRpm(Telemetry t,int value,long now){byte[] b=new byte[8];b[1]=(byte)(value>>8);b[2]=(byte)value;t.rpm(b,now);}public static void main(String[]a)throws Exception{android.os.SystemClock.now=1000;Field f=Class.forName("com.veloster.dashboard.view.DashboardView").getDeclaredField("DATA");f.setAccessible(true);Telemetry t=(Telemetry)f.get(null);OverviewLayout l=new OverviewLayout();l.theme(ThemeSpec.original());l.profile(true,false,false);l.configuredSignals(new int[]{0});l.style(0,0);l.viewport(800,480);OverviewRenderer r=new OverviewRenderer();r.setTheme(ThemeSpec.original());Canvas missing=new Canvas(800,480);r.draw(missing,t.snapshot(1000),l,false,false);check(!t.snapshot(1000)[0].valid,"rpm starts missing");setRpm(t,2400,1001);Canvas lowLegacy=new Canvas(800,480);System.clearProperty("dashboard.widget.overview.gauge");r.draw(lowLegacy,t.snapshot(1001),l,false,false);setRpm(t,6400,1002);Canvas highLegacy=new Canvas(800,480);r.draw(highLegacy,t.snapshot(1002),l,false,false);check(changed(lowLegacy,highLegacy)>0,"legacy RPM dial responds to low/high valid values");System.setProperty("dashboard.widget.overview.gauge","true");Canvas highShared=new Canvas(800,480);r.draw(highShared,t.snapshot(1002),l,false,false);check(changed(highLegacy,highShared)>0,"RPM opt-in replaces the value readout with shared Gauge");setRpm(t,8000,1003);Canvas maxShared=new Canvas(800,480);r.draw(maxShared,t.snapshot(1003),l,false,false);check(changed(highShared,maxShared)>0,"shared Gauge responds across the RPM range");Canvas invalidWidget=new Canvas(800,480);t.rpm(new byte[7],1004);check(!t.snapshot(1004)[0].valid,"short RPM frame is invalid");r.draw(invalidWidget,t.snapshot(1004),l,false,false);check(changed(maxShared,invalidWidget)>0,"invalid RPM status changes shared Gauge output");Canvas invalidLegacy=new Canvas(800,480);System.clearProperty("dashboard.widget.overview.gauge");r.draw(invalidLegacy,t.snapshot(1004),l,false,false);check(changed(invalidLegacy,new Canvas(800,480))>0,"opt-out legacy RPM invalid state renders");System.out.println("PASS production OverviewRenderer RPM shared ARC path, range/status transitions and opt-out fallback");}}''', encoding='utf-8')
            from test_quick_entry_runtime import java_tools
            java_bin, javac = java_tools()
            subprocess.run([javac, '-encoding', 'UTF-8', '-cp', str(classes), '-d', str(classes), str(harness)], check=True)
            result = subprocess.run([java_bin, '-Djava.awt.headless=true', '-Ddashboard.assets=' + str(ROOT / 'themes/assets'), '-cp', str(classes), 'OverviewRpmWidgetBindingHostTest'], capture_output=True, text=True, timeout=90)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn('PASS production OverviewRenderer RPM shared ARC path, range/status transitions and opt-out fallback', result.stdout)

    def test_overview_oil_temperature_uses_shared_gauge_range_unit_and_legacy_fallback(self):
        with tempfile.TemporaryDirectory(prefix='dashboard-overview-oil-widget-runtime-') as folder:
            java, classes = compile_runtime(folder)
            harness = Path(folder) / 'OverviewOilWidgetBindingHostTest.java'
            harness.write_text('''import android.graphics.Canvas;import com.veloster.dashboard.theme.ThemeSpec;import com.veloster.dashboard.vehicle.Telemetry;import com.veloster.dashboard.view.overview.OverviewLayout;import com.veloster.dashboard.view.overview.OverviewRenderer;import java.lang.reflect.*;public final class OverviewOilWidgetBindingHostTest{static void check(boolean ok,String m){if(!ok)throw new AssertionError(m);}static int changed(Canvas a,Canvas b){int n=0;for(int y=0;y<480;y+=3)for(int x=0;x<800;x+=3)if(a.image().getRGB(x,y)!=b.image().getRGB(x,y))n++;return n;}static void setOil(Telemetry t,int raw,long now){t.temperatures(new byte[]{(byte)raw,0},now);}public static void main(String[]a)throws Exception{android.os.SystemClock.now=1000;Field f=Class.forName("com.veloster.dashboard.view.DashboardView").getDeclaredField("DATA");f.setAccessible(true);Telemetry t=(Telemetry)f.get(null);OverviewLayout l=new OverviewLayout();l.theme(ThemeSpec.original());l.profile(true,false,false);l.configuredSignals(new int[]{1});l.style(1,0);l.viewport(800,480);OverviewRenderer r=new OverviewRenderer();r.setTheme(ThemeSpec.original());Canvas missing=new Canvas(800,480);r.draw(missing,t.snapshot(1000),l,false,false);check(!t.snapshot(1000)[1].valid,"oil temperature starts missing");setOil(t,100,1001);Canvas lowLegacy=new Canvas(800,480);System.clearProperty("dashboard.widget.overview.gauge");r.draw(lowLegacy,t.snapshot(1001),l,false,false);setOil(t,200,1002);Canvas highLegacy=new Canvas(800,480);r.draw(highLegacy,t.snapshot(1002),l,false,false);check(changed(lowLegacy,highLegacy)>0,"legacy oil card responds to values in the -40..160 C range");System.setProperty("dashboard.widget.overview.gauge","true");Canvas highShared=new Canvas(800,480);r.draw(highShared,t.snapshot(1002),l,false,false);check(changed(highLegacy,highShared)>0,"oil opt-in replaces standard value with shared Gauge");setOil(t,150,1003);Canvas nextShared=new Canvas(800,480);r.draw(nextShared,t.snapshot(1003),l,false,false);check(changed(highShared,nextShared)>0,"shared Gauge responds to temperature change");check("°C".equals(Telemetry.UNITS[1]),"oil unit is Celsius");Canvas invalid=new Canvas(800,480);t.temperatures(new byte[]{(byte)255,0},1004);check(!t.snapshot(1004)[1].valid,"OEM invalid temperature sentinel stays invalid");r.draw(invalid,t.snapshot(1004),l,false,false);check(changed(nextShared,invalid)>0,"invalid oil status changes shared Gauge output");Canvas stale=new Canvas(800,480);r.draw(stale,t.snapshot(61004),l,false,false);check(!t.snapshot(61004)[1].valid&&t.snapshot(61004)[1].stale,"expired oil sample stays stale");System.clearProperty("dashboard.widget.overview.gauge");Canvas legacyInvalid=new Canvas(800,480);r.draw(legacyInvalid,t.snapshot(61004),l,false,false);check(changed(legacyInvalid,new Canvas(800,480))>0,"opt-out legacy oil invalid state renders");System.out.println("PASS production OverviewRenderer oil shared ARC range/unit/status and opt-out host path");}}''', encoding='utf-8')
            from test_quick_entry_runtime import java_tools
            java_bin, javac = java_tools()
            subprocess.run([javac, '-encoding', 'UTF-8', '-cp', str(classes), '-d', str(classes), str(harness)], check=True)
            result = subprocess.run([java_bin, '-Djava.awt.headless=true', '-Ddashboard.assets=' + str(ROOT / 'themes/assets'), '-cp', str(classes), 'OverviewOilWidgetBindingHostTest'], capture_output=True, text=True, timeout=90)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn('PASS production OverviewRenderer oil shared ARC range/unit/status and opt-out host path', result.stdout)

    def test_overview_coolant_temperature_uses_shared_gauge_range_unit_and_legacy_fallback(self):
        with tempfile.TemporaryDirectory(prefix='dashboard-overview-coolant-widget-runtime-') as folder:
            java, classes = compile_runtime(folder)
            harness = Path(folder) / 'OverviewCoolantWidgetBindingHostTest.java'
            harness.write_text('''import android.graphics.Canvas;import com.veloster.dashboard.theme.ThemeSpec;import com.veloster.dashboard.vehicle.Telemetry;import com.veloster.dashboard.view.gauge.GaugeRenderer;import com.veloster.dashboard.view.overview.OverviewLayout;import com.veloster.dashboard.view.overview.OverviewRenderer;import java.lang.reflect.*;public final class OverviewCoolantWidgetBindingHostTest{static void check(boolean ok,String m){if(!ok)throw new AssertionError(m);}static int changed(Canvas a,Canvas b){int n=0;for(int y=0;y<480;y+=3)for(int x=0;x<800;x+=3)if(a.image().getRGB(x,y)!=b.image().getRGB(x,y))n++;return n;}static void setCoolant(Telemetry t,int raw,long now){t.temperatures(new byte[]{0,(byte)raw},now);}public static void main(String[]a)throws Exception{check("°C".equals(Telemetry.UNITS[2]),"coolant unit is Celsius");check(GaugeRenderer.min(2,Telemetry.UNITS[2])==-40&&GaugeRenderer.max(2,Telemetry.UNITS[2])==160,"coolant range follows legacy GaugeRenderer");android.os.SystemClock.now=1000;Field f=Class.forName("com.veloster.dashboard.view.DashboardView").getDeclaredField("DATA");f.setAccessible(true);Telemetry t=(Telemetry)f.get(null);OverviewLayout l=new OverviewLayout();l.theme(ThemeSpec.original());l.profile(true,false,false);l.configuredSignals(new int[]{2});l.style(2,0);l.viewport(800,480);OverviewRenderer r=new OverviewRenderer();r.setTheme(ThemeSpec.original());Canvas missing=new Canvas(800,480);r.draw(missing,t.snapshot(1000),l,false,false);check(!t.snapshot(1000)[2].valid,"coolant temperature starts missing");setCoolant(t,100,1001);check(t.snapshot(1001)[2].value==27,"raw coolant temperature uses OEM conversion");Canvas lowLegacy=new Canvas(800,480);System.clearProperty("dashboard.widget.overview.gauge");r.draw(lowLegacy,t.snapshot(1001),l,false,false);setCoolant(t,200,1002);Canvas highLegacy=new Canvas(800,480);r.draw(highLegacy,t.snapshot(1002),l,false,false);check(changed(lowLegacy,highLegacy)>0,"legacy coolant card responds to valid values");System.setProperty("dashboard.widget.overview.gauge","true");Canvas highShared=new Canvas(800,480);r.draw(highShared,t.snapshot(1002),l,false,false);check(changed(highLegacy,highShared)>0,"coolant opt-in replaces standard value with shared Gauge");setCoolant(t,150,1003);Canvas nextShared=new Canvas(800,480);r.draw(nextShared,t.snapshot(1003),l,false,false);check(changed(highShared,nextShared)>0,"shared coolant Gauge responds to valid value changes");setCoolant(t,255,1004);Telemetry.Sample invalid=t.snapshot(1004)[2];check(!invalid.valid&&invalid.seen,"coolant 0xff is invalid but received");Canvas invalidShared=new Canvas(800,480);r.draw(invalidShared,t.snapshot(1004),l,false,false);check(changed(nextShared,invalidShared)>0,"invalid coolant state changes shared Gauge output");android.os.SystemClock.now=61004;Telemetry.Sample stale=t.snapshot(61004)[2];check(!stale.valid&&stale.seen&&stale.stale,"coolant transitions to stale after 60s");Canvas staleShared=new Canvas(800,480);r.draw(staleShared,t.snapshot(61004),l,false,false);check(changed(nextShared,staleShared)>0,"stale coolant state renders nonnumeric unavailable output");System.clearProperty("dashboard.widget.overview.gauge");Canvas staleLegacy=new Canvas(800,480);r.draw(staleLegacy,t.snapshot(61004),l,false,false);check(changed(staleShared,staleLegacy)>0,"opt-out retains legacy coolant output");System.out.println("PASS production OverviewRenderer coolant shared ARC range/unit/status and opt-out host path");}}''', encoding='utf-8')
            from test_quick_entry_runtime import java_tools
            java_bin, javac = java_tools()
            subprocess.run([javac, '-encoding', 'UTF-8', '-cp', str(classes), '-d', str(classes), str(harness)], check=True)
            result = subprocess.run([java_bin, '-Djava.awt.headless=true', '-Ddashboard.assets=' + str(ROOT / 'themes/assets'), '-cp', str(classes), 'OverviewCoolantWidgetBindingHostTest'], capture_output=True, text=True, timeout=90)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn('PASS production OverviewRenderer coolant shared ARC range/unit/status and opt-out host path', result.stdout)

    def test_overview_standard_cards_draw_live_and_unknown_data_via_production_renderer(self):
        with tempfile.TemporaryDirectory(prefix='dashboard-overview-widget-runtime-') as folder:
            java, classes = compile_runtime(folder)
            harness = Path(folder) / 'OverviewWidgetBindingHostTest.java'
            harness.write_text('''import android.graphics.Canvas;import android.graphics.Paint;import com.veloster.dashboard.engine.canvas.material.FlatMaterial;import com.veloster.dashboard.theme.ThemeSpec;import com.veloster.dashboard.vehicle.Telemetry;import com.veloster.dashboard.view.overview.OverviewLayout;import com.veloster.dashboard.view.overview.OverviewRenderer;import com.veloster.dashboard.engine.canvas.screen.WidgetCanvasAdapter;import com.veloster.dashboard.engine.canvas.core.WidgetFrame;import com.veloster.dashboard.engine.canvas.core.WidgetRenderer;import java.lang.reflect.*;public final class OverviewWidgetBindingHostTest{static void check(boolean ok,String m){if(!ok)throw new AssertionError(m);}static int changed(Canvas a,Canvas b){int n=0;for(int y=0;y<480;y+=3)for(int x=0;x<800;x+=3)if(a.image().getRGB(x,y)!=b.image().getRGB(x,y))n++;return n;}static WidgetRenderer.Node signal(int id,String value){String unit=Telemetry.UNITS[id];return new WidgetRenderer.Node("gauge",.08f,.12f,.82f,.72f,0xff17212c,Telemetry.LABELS[id],null,new WidgetRenderer.Node("text",.14f,.48f,.45f,.24f,0xfff1f4f8,value+" "+unit,null));}static int[] pixels(Canvas c){return c.image().getRGB(0,0,800,480,null,0,800);}static WidgetFrame frame(long now){return new WidgetFrame(800,480,now,now,Float.NaN,"missing",""," ");}public static void main(String[]a)throws Exception{android.os.SystemClock.now=1000;Field f=Class.forName("com.veloster.dashboard.view.DashboardView").getDeclaredField("DATA");f.setAccessible(true);Telemetry telemetry=(Telemetry)f.get(null);telemetry.units(new byte[]{0,0,0},1000);OverviewLayout layout=new OverviewLayout();layout.theme(ThemeSpec.original());layout.profile(true,false,false);layout.configuredSignals(new int[]{7});layout.viewport(800,480);OverviewRenderer renderer=new OverviewRenderer();renderer.setTheme(ThemeSpec.original());Telemetry.Sample[] samples=telemetry.snapshot(1000);check(!samples[7].valid,"unreceived speed begins unknown");WidgetCanvasAdapter adapter=new WidgetCanvasAdapter(new FlatMaterial());Canvas unknown=new Canvas(800,480);adapter.draw(unknown,frame(1000),signal(7,"—"),new Paint(3));telemetry.speed(87,1001);samples=telemetry.snapshot(1001);check(samples[7].valid&&samples[7].value==87,"real telemetry speed maps into overview sample");Canvas normal=new Canvas(800,480);adapter.draw(normal,frame(1001),signal(7,"87"),new Paint(3));telemetry.speed(-1,1002);samples=telemetry.snapshot(1002);check(!samples[7].valid,"invalid telemetry is represented as unknown");Canvas missing=new Canvas(800,480);adapter.draw(missing,frame(1002),signal(7,"—"),new Paint(3));check(changed(normal,unknown)>0,"normal and unreceived widget output differ");check(changed(normal,missing)>0,"normal and invalid widget output differ");Canvas production=new Canvas(800,480);renderer.draw(production,samples,layout,false,false);check(pixels(production).length==800*480,"production overview draws after telemetry frame conversion");Canvas single=new Canvas(800,480);adapter.draw(single,frame(1002),signal(7,"—"),new Paint(3));check(changed(production,single)>0,"production overview card geometry and style not reproduced by independent role widget");System.clearProperty("dashboard.widget.overview.gauge");Canvas fallback=new Canvas(800,480);renderer.draw(fallback,telemetry.snapshot(1002),layout,false,false);check(changed(fallback,production)==0,"overview shared gauge opt-out preserves legacy pixels");telemetry.speed(87,1003);System.setProperty("dashboard.widget.overview.gauge","true");Canvas opted=new Canvas(800,480);renderer.draw(opted,telemetry.snapshot(1003),layout,false,false);check(changed(fallback,opted)>0,"overview opt-in shared gauge changes production OverviewRenderer output");System.clearProperty("dashboard.widget.overview.gauge");System.out.println("PASS production OverviewRenderer live/unknown host path and shared role-widget telemetry fixture");}}''', encoding='utf-8')
            from test_quick_entry_runtime import java_tools
            java_bin, javac = java_tools()
            subprocess.run([javac, '-encoding', 'UTF-8', '-cp', str(classes), '-d', str(classes), str(harness)], check=True)
            result = subprocess.run([java_bin, '-Djava.awt.headless=true', '-Ddashboard.assets=' + str(ROOT / 'themes/assets'), '-cp', str(classes), 'OverviewWidgetBindingHostTest'], capture_output=True, text=True, timeout=90)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn('PASS production OverviewRenderer live/unknown host path and shared role-widget telemetry fixture', result.stdout)

    def test_f1_factory_opt_in_is_shared_by_dashboard_draw_and_studio_paint(self):
        with tempfile.TemporaryDirectory(prefix='dashboard-f1-studio-runtime-') as folder:
            java, classes = compile_runtime(folder)
            harness = Path(folder) / 'DashboardStudioFactoryHostTest.java'
            harness.write_text('''import android.app.Activity;import android.graphics.Canvas;import com.veloster.dashboard.view.DashboardView;import java.awt.*;import java.awt.image.*;import java.lang.reflect.*;import javax.swing.*;public final class DashboardStudioFactoryHostTest{static final int W=800,H=480;static int[] dashboard(DashboardView v){return DashboardDesktop.draw(v).image().getRGB(0,0,W,H,null,0,W);}static int[] studio(WidgetStudioPanel p)throws Exception{p.setSize(W,500);p.doLayout();Field f=WidgetStudioPanel.class.getDeclaredField("surface");f.setAccessible(true);Component s=(Component)f.get(p);s.setSize(W,H);BufferedImage i=new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB);Graphics2D g=i.createGraphics();s.paint(g);g.dispose();return i.getRGB(0,0,W,H,null,0,W);}static void check(boolean ok,String m){if(!ok)throw new AssertionError(m);}static void set(String speed,String gear){System.setProperty("dashboard.widget.speed",speed);System.setProperty("dashboard.widget.gear",gear);}static int[] normalize(int[] p,int bg){int[] out=p.clone();for(int i=0;i<out.length;i++)if((out[i]>>>24)==0xff&&(out[i]&0xffffff)==(bg&0xffffff))out[i]=0xff10151c;return out;}public static void main(String[] a)throws Exception{System.setProperty("dashboard.widget.preview","true");System.setProperty("dashboard.widget.f1.factory","true");System.setProperty("dashboard.widget.rpm","6420");System.setProperty("dashboard.widget.rpm.status","normal");DashboardView v=DashboardDesktop.create(new Activity());WidgetStudioPanel p=new WidgetStudioPanel();set("117","4");int[] d=dashboard(v),s=studio(p);int[] dn=normalize(d,0xff10151c),sn=normalize(s,0xff10151c);int first=-1;for(int i=0;i<dn.length;i++)if(dn[i]!=sn[i]){first=i;break;}check(java.util.Arrays.equals(dn,sn),"Dashboard draw and Studio paint consume identical factory output for speed/gear 117/4 first="+first+" d="+(first<0?"":Integer.toHexString(dn[first]))+" s="+(first<0?"":Integer.toHexString(sn[first])));set("218","4");int[] dSpeed=dashboard(v),sSpeed=studio(p);check(java.util.Arrays.equals(normalize(dSpeed,0xff10151c),normalize(sSpeed,0xff10151c)),"speed-only change stays pixel-identical across consumers");check(!java.util.Arrays.equals(d,dSpeed),"speed-only input changes rendered output");set("218","R");int[] dGear=dashboard(v),sGear=studio(p);check(java.util.Arrays.equals(normalize(dGear,0xff10151c),normalize(sGear,0xff10151c)),"gear-only change stays pixel-identical across consumers");check(!java.util.Arrays.equals(dSpeed,dGear),"gear-only input changes rendered output");System.clearProperty("dashboard.widget.f1.factory");int[] legacy=dashboard(v),oldStudio=studio(p);check(!java.util.Arrays.equals(legacy,dGear)&&!java.util.Arrays.equals(oldStudio,dGear),"default-off consumers retain legacy rendering paths");System.out.println("PASS shared F1 factory DashboardView/Studio paint parity and independent speed/gear changes");}}''', encoding='utf-8')
            from test_quick_entry_runtime import java_tools
            java_bin, javac = java_tools()
            subprocess.run([javac, '-encoding', 'UTF-8', '-cp', str(classes), '-d', str(classes), str(harness)], check=True)
            result = subprocess.run([java_bin, '-Djava.awt.headless=true', '-Ddashboard.assets=' + str(ROOT / 'themes/assets'), '-cp', str(classes), 'DashboardStudioFactoryHostTest'], capture_output=True, text=True, timeout=90)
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
            result = subprocess.run([java_bin, '-Djava.awt.headless=true', '-Ddashboard.assets=' + str(ROOT / 'themes/assets'), '-cp', str(classes), 'DashboardF1FactoryHostTest'], capture_output=True, text=True, timeout=90)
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
            result = subprocess.run([java_bin, '-Djava.awt.headless=true', '-Ddashboard.assets=' + str(ROOT / 'themes/assets'), '-cp', str(classes), 'DashboardF1TelemetryHostTest'], capture_output=True, text=True, timeout=90)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn('PASS live F1 telemetry fields, freshness boundary, stale and opt-out branches', result.stdout)

    def test_dashboard_widget_preview_opt_in_executes_real_view_draw(self):
        with tempfile.TemporaryDirectory(prefix='dashboard-widget-preview-') as folder:
            java, classes = compile_runtime(folder)
            harness = Path(folder) / 'DashboardWidgetPreviewHostTest.java'
            harness.write_text('''import android.app.Activity;import android.graphics.Canvas;import com.veloster.dashboard.view.DashboardView;import java.awt.*;import java.awt.image.*;import java.lang.reflect.*;import java.util.*;import javax.imageio.ImageIO;import javax.swing.*;public final class DashboardWidgetPreviewHostTest{static final int W=800,H=480;static int[] pixels(Canvas c){return c.image().getRGB(0,0,W,H,null,0,W);}static int[] studio(WidgetStudioPanel p)throws Exception{p.setSize(W,500);p.doLayout();Field f=WidgetStudioPanel.class.getDeclaredField("surface");f.setAccessible(true);Component s=(Component)f.get(p);s.setSize(W,H);BufferedImage i=new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB);Graphics2D g=i.createGraphics();s.paint(g);g.dispose();return i.getRGB(0,0,W,H,null,0,W);}static int[][] checkPair(DashboardView v,WidgetStudioPanel p,String status,int rpm,long now)throws Exception{System.setProperty("dashboard.widget.rpm",String.valueOf(rpm));System.setProperty("dashboard.widget.rpm.status",status);android.os.SystemClock.now=now;Field slider=WidgetStudioPanel.class.getDeclaredField("rpm");slider.setAccessible(true);((JSlider)slider.get(p)).setValue(rpm);Method setStatus=WidgetStudioPanel.class.getDeclaredMethod("setRpmStatus",String.class);setStatus.setAccessible(true);setStatus.invoke(p,status);return new int[][]{pixels(DashboardDesktop.draw(v)),studio(p)};}static int argb(BufferedImage i,int n){return i.getRGB(n%W,n/W);}static BufferedImage image(int[] p){BufferedImage i=new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB);i.setRGB(0,0,W,H,p,0,W);return i;}static void compare(String status,int rpm,int[] a,int[] b)throws Exception{BufferedImage ai=image(a),bi=image(b),normA=new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB),normB=new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB);Graphics2D ga=normA.createGraphics(),gb=normB.createGraphics();ga.setColor(new Color(16,21,28));ga.fillRect(0,0,W,H);gb.setColor(new Color(16,21,28));gb.fillRect(0,0,W,H);ga.drawImage(ai,0,0,null);gb.drawImage(bi,0,0,null);ga.dispose();gb.dispose();int raw=0,normalized=0;TreeMap<String,Integer> colors=new TreeMap<>();StringBuilder points=new StringBuilder();for(int n=0;n<W*H;n++){int x=n%W,y=n/W,aa=argb(ai,n),bb=argb(bi,n);if(aa!=bb){raw++;String key=String.format("%08x/%08x",aa,bb);colors.put(key,colors.getOrDefault(key,0)+1);if(points.length()<6000)points.append(" ("+x+","+y+") app=#"+key.substring(0,8)+" studio=#"+key.substring(9)+")");}if(normA.getRGB(x,y)!=normB.getRGB(x,y))normalized++;}String name=status+"-rpm-"+rpm;PathOutput.write(name+"-app.png",ai);PathOutput.write(name+"-studio.png",bi);PathOutput.write(name+"-diff.png",diff(ai,bi));PathOutput.write(name+"-same-background-app.png",normA);PathOutput.write(name+"-same-background-studio.png",normB);PathOutput.write(name+"-same-background-diff.png",diff(normA,normB));PathOutput.line("CASE "+name+" raw="+raw+" normalized="+normalized+" argb-pair-counts="+colors+" coordinates="+points);if(raw != 0 || normalized != 0)throw new AssertionError(name+" parity failed: raw="+raw+" normalized="+normalized);}static BufferedImage diff(BufferedImage a,BufferedImage b){BufferedImage d=new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB);for(int y=0;y<H;y++)for(int x=0;x<W;x++){int av=a.getRGB(x,y),bv=b.getRGB(x,y);d.setRGB(x,y,av==bv?0xff10151c:0xffff00ff);}return d;}static final class PathOutput{static java.io.File dir;static void write(String n,BufferedImage i)throws Exception{if(dir!=null){dir.mkdirs();ImageIO.write(i,"png",new java.io.File(dir,n));}}static void line(String s){System.out.println(s);}}static int[] changedStates(DashboardView v,WidgetStudioPanel p,String status)throws Exception{if("missing".equals(status)||"stale".equals(status)){long now="missing".equals(status)?1100:4000;int[][] first=checkPair(v,p,status,6420,now),second=checkPair(v,p,status,3000,now);if(!Arrays.equals(first[0],second[0])||!Arrays.equals(first[1],second[1]))throw new AssertionError(status+" state should suppress RPM changes");int n=0;for(int i=0;i<first[0].length;i++)if(first[0][i]!=first[1][i])n++;System.out.println("COMPARE status="+status+" rpm=6420/3000 pixelsDifferent="+n+" total="+first[0].length);return first[0];}int[][] first=checkPair(v,p,status,6420,1100),second=checkPair(v,p,status,3000,1100);if(Arrays.equals(first[0],second[0])||Arrays.equals(first[1],second[1]))throw new AssertionError("RPM change ignored by app or Studio for "+status);return first[0];}'''+'''public static void main(String[]a)throws Exception{if(a.length>0)PathOutput.dir=new java.io.File(a[0]);System.setProperty("dashboard.widget.preview","true");Activity activity=new Activity();DashboardView v=DashboardDesktop.create(activity);v.setSize(W,H);WidgetStudioPanel p=new WidgetStudioPanel();for(String s:new String[]{"normal","missing","stale"})for(int rpm:new int[]{6420,3000}){int[][] pair=checkPair(v,p,s,rpm,"missing".equals(s)?1100:"stale".equals(s)?4000:1100);compare(s,rpm,pair[0],pair[1]);}System.setProperty("dashboard.widget.preview","false");int[] legacy=pixels(DashboardDesktop.draw(v));Field rf=DashboardView.class.getDeclaredField("renderer"),df=DashboardView.class.getDeclaredField("DATA"),mf=DashboardView.class.getDeclaredField("mediaState"),pf=DashboardView.class.getDeclaredField("pageState"),sf=DashboardView.class.getDeclaredField("settingsVisible"),tf=DashboardView.class.getDeclaredField("shiftTarget"),medf=DashboardView.class.getDeclaredField("media");for(Field f:new Field[]{rf,df,mf,pf,sf,tf,medf})f.setAccessible(true);Object renderer=rf.get(v),data=df.get(null),mediaState=mf.get(v),page=pf.get(v);long now=android.os.SystemClock.now;Object track=mediaState.getClass().getMethod("snapshot",long.class).invoke(mediaState,now);Method regions=DashboardView.class.getDeclaredMethod("displayRegions");regions.setAccessible(true);Object display=regions.invoke(v);boolean cluster=!sf.getBoolean(v)&&(Boolean)page.getClass().getMethod("is",int.class).invoke(page,1);Method draw=null;for(Method m:renderer.getClass().getDeclaredMethods())if(m.getName().equals("draw")&&m.getParameterTypes().length==10)draw=m;if(draw==null)throw new AssertionError("direct PitRenderer draw missing");draw.setAccessible(true);Canvas direct=new Canvas(W,H);draw.invoke(renderer,direct,W,H,cluster,data,now,tf.getInt(v),medf.getBoolean(v),track,display);if(!Arrays.equals(legacy,pixels(direct)))throw new AssertionError("opt-in=false differs from direct PitRenderer");System.out.println("PASS opt-in=false matches direct PitRenderer output");}}''', encoding='utf-8')
            from test_quick_entry_runtime import java_tools
            java_bin, javac = java_tools()
            subprocess.run([javac, '-encoding', 'UTF-8', '-cp', str(classes), '-d', str(classes), str(harness)], check=True)
            evidence_dir = os.environ.get('WIDGET_CANVAS_EVIDENCE_DIR')
            args = [java_bin, '-Djava.awt.headless=true', '-Ddashboard.assets=' + str(ROOT / 'themes/assets'), '-cp', str(classes), 'DashboardWidgetPreviewHostTest']
            if evidence_dir:
                args.append(str(Path(evidence_dir) / ('comparison-' + str(int(time.time() * 1000)))))
            result = subprocess.run(args, capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn('CASE normal-rpm-6420 raw=', result.stdout)
            self.assertIn('CASE stale-rpm-6420 raw=', result.stdout)
            self.assertIn('PASS opt-in=false matches direct PitRenderer output', result.stdout)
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
                [java, '-Djava.awt.headless=true',
                 '-Ddashboard.assets=' + str(ROOT / 'themes/assets'),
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
                    [java, '-Djava.awt.headless=true',
                     '-Ddashboard.preferences.dir=' + str(preferences),
                     '-Ddashboard.assets=' + str(ROOT / 'themes/assets'),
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
                [java_bin, '-Djava.awt.headless=true',
                 '-Ddashboard.assets=' + str(ROOT / 'themes/assets'),
                 '-cp', str(classes), 'CaptureClipboardHostTest', folder],
                capture_output=True, text=True, timeout=30,
            )
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn('PASS capture opaque PNG encoding and isolated macOS NSPasteboardTypePNG contract', result.stdout)


if __name__ == '__main__':
    unittest.main()
