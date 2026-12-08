#!/usr/bin/env python3
"""Headless host benchmark for the widget renderers (not an Android benchmark)."""
import argparse
import datetime
import json
import math
import os
from pathlib import Path
import platform
import statistics
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[1]
sys.path[:0] = [str(ROOT / 'tools'), str(ROOT / 'tests')]
from dashboard_runtime import compile_runtime
from test_quick_entry_runtime import java_tools

LIMIT = 'Desktop Java2D host double benchmark; not Android API 17 Dalvik/ART hardware, GPU surface, or real-vehicle measurement.'
PAGES = ('overview', 'gauge', 'graph', 'cluster', 'performance', 'media', 'settings', 'pit', 'diagnostics')
JAVA = r'''
import android.graphics.*;
import android.content.*;
import com.veloster.dashboard.vehicle.*;
import com.veloster.dashboard.view.*;
import com.veloster.dashboard.view.gauge.*;
import com.veloster.dashboard.view.graph.*;
import com.veloster.dashboard.view.overview.*;
import com.veloster.dashboard.theme.*;
import com.veloster.dashboard.view.widget.WidgetThemeBridge;
import com.veloster.dashboard.engine.canvas.widget.BoxWidget;
import com.veloster.dashboard.debugger.*;
import java.lang.management.ManagementFactory;
import java.util.*;

public final class WidgetBenchmark {
 static final long NOW=2000;
 static final com.sun.management.ThreadMXBean ALLOC=allocationBean();
 static com.sun.management.ThreadMXBean allocationBean(){
  try {com.sun.management.ThreadMXBean b=(com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();
   if(!b.isThreadAllocatedMemorySupported()) return null;
   if(!b.isThreadAllocatedMemoryEnabled()) b.setThreadAllocatedMemoryEnabled(true);return b;
  }catch(Throwable t){return null;}
 }
 static long allocated(){return ALLOC==null?-1:ALLOC.getThreadAllocatedBytes(Thread.currentThread().getId());}
 static ThemeSpec theme(String material)throws Exception{
  ThemeSpec t=ThemeSpec.original().withLiquidGlassOptions(0,1,1);
  java.lang.reflect.Method setter=ThemeSpec.class.getDeclaredMethod("surfaceMaterials",Map.class);setter.setAccessible(true);
  EnumMap<ThemeSpec.SurfaceRole,ThemeSpec.Material> map=new EnumMap<ThemeSpec.SurfaceRole,ThemeSpec.Material>(ThemeSpec.SurfaceRole.class);
  ThemeSpec.Material m=new ThemeSpec.Material(material,12,180,140,20,20);
  for(ThemeSpec.SurfaceRole role:ThemeSpec.SurfaceRole.values())map.put(role,m);
  setter.invoke(t,map);
  java.lang.reflect.Method blur=ThemeSpec.class.getDeclaredMethod("surfaceBlur",Map.class);blur.setAccessible(true);
  EnumMap<ThemeSpec.SurfaceRole,Integer> amounts=new EnumMap<ThemeSpec.SurfaceRole,Integer>(ThemeSpec.SurfaceRole.class);
  for(ThemeSpec.SurfaceRole role:ThemeSpec.SurfaceRole.values())amounts.put(role,material.equals("glass")?8:0);
  blur.invoke(t,amounts);return t;
 }
 static ThemeResources resources(ThemeSpec t,int w,int h)throws Exception{
  ThemeResources r=ThemeResources.load(new Context(),t);
  java.lang.reflect.Field f=ThemeResources.class.getDeclaredField("background");f.setAccessible(true);
  f.set(r,new Bitmap(w,h));return r;
 }
 static void verifyBlur(String style)throws Exception{
  ThemeSpec t=theme(style);ThemeResources r=resources(t,800,480);Canvas c=new Canvas(800,480);
  ThemeSurface surface=new ThemeSurface();WidgetThemeBridge bridge=new WidgetThemeBridge();
  surface.backdrop(c,t,r,800,480);
  java.lang.reflect.Field lf=ThemeSurface.class.getDeclaredField("blurShaders");lf.setAccessible(true);
  java.lang.reflect.Field gf=WidgetThemeBridge.class.getDeclaredField("glassMaterial");gf.setAccessible(true);
  Object glass=gf.get(bridge);java.lang.reflect.Field cf=glass.getClass().getDeclaredField("cache");cf.setAccessible(true);
  for(int i=0;i<2;i++){
   surface.draw(c,t,ThemeSpec.SurfaceRole.PANEL,10,10,200,100,t.panel,t.stroke);
   bridge.updateBackdrop(r,t,ThemeSpec.SurfaceRole.PANEL,0,0,1);
   bridge.engineFor(t,ThemeSpec.SurfaceRole.PANEL).drawBox(c,new BoxWidget(10,10,200,100),bridge.boxStyle(t,ThemeSpec.SurfaceRole.PANEL,t.panel,t.stroke,12,1),bridge.paint());
   boolean legacy=!((Map)lf.get(surface)).isEmpty(),shared=!((Map)cf.get(glass)).isEmpty();
   if(legacy!=style.equals("glass")||shared!=style.equals("glass"))throw new AssertionError("blur probe "+style+" "+i+" "+legacy+" "+shared);
   System.out.println("VERIFY\t"+style+"\t"+(i==0?"cold":"warm")+"\t"+legacy+"\t"+shared);
  }
 }
 static final class Frame {
  final int w,h;final String page;final Canvas c;final ThemeSpec theme;final ThemeResources res;
  final Telemetry t;final MediaState.Snapshot media; final JsDiagState.Snapshot diag;
  final PitRenderer pd;final JsPitRenderer js;final MediaBar bar;final ThemeSurface mediaSurface;
  Frame(String profile,String page,int w,int h,ThemeSpec theme,ThemeResources res){
   this.w=w;this.h=h;this.page=page;this.theme=theme;this.res=res;
   c=new Canvas(w,h);t=JsDiagnosticsPreview.fixture("received",profile);
   MediaState m=new MediaState();m.mode(0x73);m.update(3,true,"Example Track",true,"Example Artist",true,12000,true,180000,false,1000);media=m.snapshot(NOW);
   diag=JsDiagnosticsPreview.observations("received").snapshot(NOW);
   // PD has no diagnostics page. The explicit surrogate exercises JS diagnostics with PD telemetry.
   boolean useJs=profile.equals("js")||page.equals("diagnostics");
   pd=useJs?null:new PitRenderer();js=useJs?new JsPitRenderer():null;mediaSurface=new ThemeSurface();bar=new MediaBar(mediaSurface);
   OverviewLayout layout=new OverviewLayout();layout.theme(theme);
   if(js!=null){js.setTheme(theme,res);js.setOverviewLayout(layout);if(page.equals("settings"))js.setSettingsPage(true,"English","Original","default");
    if(page.equals("performance"))js.setPerformancePage(true);if(page.equals("gauge"))js.setGaugeLayout(new GaugeLayout());
    if(page.equals("graph"))js.setGraphLayout(new GraphLayout());if(page.equals("diagnostics"))js.setDiagnosticPage(true,diag);
   }else{pd.setTheme(theme,res);pd.setOverviewLayout(layout);if(page.equals("settings"))pd.setSettingsPage(true,"English","Original","default");
    if(page.equals("performance"))pd.setPerformancePage(true);if(page.equals("gauge"))pd.setGaugeLayout(new GaugeLayout());
    if(page.equals("graph"))pd.setGraphLayout(new GraphLayout());}
  }
  void draw(){
   if(page.equals("media")){
    mediaSurface.backdrop(c,theme,res,w,h);
    WidgetThemeBridge.pushViewport(0,0,1,w,h);
    try {bar.drawRegion(c,theme,res,media,null,new DashboardPage.Bounds(0,0,w,h));}
    finally {WidgetThemeBridge.popViewport();}
    return;
   }
   if(js!=null)js.draw(c,w,h,page.equals("cluster"),t,NOW,ShiftGuide.DEFAULT,false,media);
   else pd.draw(c,w,h,page.equals("cluster"),t,NOW,ShiftGuide.DEFAULT,false,media);
  }
  void clear(){c.texts.clear();c.commands.clear();}
 }
 static boolean[] blurState(Object root)throws Exception {
  boolean[] found=new boolean[2];
  if(root==null)return found;
  IdentityHashMap<Object,Boolean> seen=new IdentityHashMap<Object,Boolean>();
  ArrayDeque<Object> queue=new ArrayDeque<Object>();queue.add(root);
  while(!queue.isEmpty()){
   Object obj=queue.remove();if(seen.put(obj,Boolean.TRUE)!=null)continue;
   Class<?> cls=obj.getClass();
   if(obj instanceof ThemeSurface || obj instanceof com.veloster.dashboard.engine.canvas.material.LiquidGlassMaterial){
    java.lang.reflect.Field field=cls.getDeclaredField(obj instanceof ThemeSurface?"blurShaders":"cache");field.setAccessible(true);
    if(!((Map<?,?>)field.get(obj)).isEmpty())found[obj instanceof ThemeSurface?0:1]=true;
   }
   if(obj instanceof Map){for(Object value:((Map<?,?>)obj).values())if(value!=null)queue.add(value);continue;}
   if(obj instanceof Iterable){for(Object value:(Iterable<?>)obj)if(value!=null)queue.add(value);continue;}
   if(cls.isArray()){if(!cls.getComponentType().isPrimitive())for(Object value:(Object[])obj)if(value!=null)queue.add(value);continue;}
   String name=cls.getName();
   if(cls.isEnum()||!(name.equals("WidgetBenchmark$Frame")||name.startsWith("com.veloster.dashboard.view.")||name.startsWith("com.veloster.dashboard.debugger.")||name.startsWith("com.veloster.dashboard.engine.canvas.")||name.equals("com.veloster.dashboard.theme.ThemeSurface")))continue;
   for(Class<?> type=cls;type!=null&&type!=Object.class&&!type.getName().startsWith("java.");type=type.getSuperclass())for(java.lang.reflect.Field field:type.getDeclaredFields()){
    if(java.lang.reflect.Modifier.isStatic(field.getModifiers())||field.getType().isPrimitive())continue;
    field.setAccessible(true);Object value=field.get(obj);if(value!=null)queue.add(value);
   }
  }
  return found;
 }
 static Object contentTarget(Frame f)throws Exception {
  if("media".equals(f.page))return f.bar;
  Object shell=f.js!=null?(Object)f.js:(Object)f.pd;
  if("pit".equals(f.page))return shell;
  String name="overview".equals(f.page)?"overviewRenderer":"cluster".equals(f.page)?"clusterRenderer"
   :"gauge".equals(f.page)?"gaugeRenderer":"graph".equals(f.page)?"graphRenderer"
   :"performance".equals(f.page)?"performanceRenderer":"settings".equals(f.page)?"settingsRenderer"
   :"diagnostics".equals(f.page)?"diagnosticsRenderer":null;
  if(name==null)return shell;
  java.lang.reflect.Field field=shell.getClass().getDeclaredField(name);field.setAccessible(true);
  return field.get(shell);
 }
 static void reportFrameBlur(String base,String phase,Frame legacy,Frame shared)throws Exception{
  boolean[] a=blurState(legacy),b=blurState(shared);
  boolean[] ca=blurState(contentTarget(legacy)),cb=blurState(contentTarget(shared));
  System.out.println("FRAME_BLUR\t"+base+"\t"+phase+"\t"+a[0]+"\t"+b[1]+"\t"+ca[0]+"\t"+cb[1]);
 }
 static void sample(Frame f,boolean enabled,String key){
  System.setProperty("dashboard.widget.engine",Boolean.toString(enabled)); f.clear();
  long a=allocated(),start=System.nanoTime();f.draw();long elapsed=System.nanoTime()-start,b=allocated();
  System.out.println(key+"\t"+elapsed+"\t"+(a<0||b<0?-1:b-a));
 }
 public static void main(String[] args)throws Exception{
  int warm=Integer.parseInt(args[0]),n=Integer.parseInt(args[1]);
  com.veloster.i18n.UiText.configure("en","en");
  for(String style:new String[]{"legacy","auto","glass"})verifyBlur(style);
  String[] pages={"overview","gauge","graph","cluster","performance","media","settings","pit","diagnostics"};
  String[] styles={"legacy","auto","glass"};
  for(int[] size:new int[][]{{800,480},{1920,720}})for(String profile:new String[]{"pd","js"})for(String page:pages)for(String style:styles){
   ThemeSpec t=theme(style);ThemeResources r=resources(t,size[0],size[1]);
   Frame legacy=new Frame(profile,page,size[0],size[1],t,r), shared=new Frame(profile,page,size[0],size[1],t,r);
   String base=size[0]+"x"+size[1]+"\t"+profile+"\t"+page+"\t"+style;
   for(int i=0;i<warm;i++){System.setProperty("dashboard.widget.engine",i%2==0?"false":"true");(i%2==0?legacy:shared).draw();System.setProperty("dashboard.widget.engine",i%2==0?"true":"false");(i%2==0?shared:legacy).draw();legacy.clear();shared.clear();}
   for(int i=0;i<n;i++){
    if((i&1)==0){sample(legacy,false,base+"\tlegacy\twarm");sample(shared,true,base+"\tshared\twarm");}
    else{sample(shared,true,base+"\tshared\twarm");sample(legacy,false,base+"\tlegacy\twarm");}
    if(i==0)reportFrameBlur(base,"warm",legacy,shared);
    if(style.equals("glass")){
     Frame lc=new Frame(profile,page,size[0],size[1],t,r),sc=new Frame(profile,page,size[0],size[1],t,r);
     if((i&1)==0){sample(lc,false,base+"\tlegacy\tcold");sample(sc,true,base+"\tshared\tcold");}
     else{sample(sc,true,base+"\tshared\tcold");sample(lc,false,base+"\tlegacy\tcold");}
     if(i==0)reportFrameBlur(base,"cold",lc,sc);
    }
   }
  }
 }
}
'''


def metric(samples):
    times = sorted(row[0] / 1e6 for row in samples)
    mean = statistics.fmean(times)
    allocations = [row[1] for row in samples if row[1] >= 0]
    return {'mean_ms': mean, 'p50_ms': statistics.median(times),
            'p95_ms': times[math.ceil(.95 * len(times)) - 1],
            'fps_equiv': 1000 / mean, 'alloc_bytes_per_frame': statistics.fmean(allocations) if len(allocations) == len(samples) else None}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--quick', action='store_true')
    parser.add_argument('--output', type=Path, default=ROOT / 'docs/evidence/widget_canvas/performance_benchmark.json')
    args = parser.parse_args()
    warm, frames = (1, 1) if args.quick else (8, 16)
    with tempfile.TemporaryDirectory(prefix='widget-benchmark-') as tmp:
        java, classes = compile_runtime(tmp)
        source = Path(tmp) / 'WidgetBenchmark.java'
        source.write_text(JAVA, encoding='utf-8')
        _, javac = java_tools()
        subprocess.run([javac, '-encoding', 'UTF-8', '-cp', str(classes), '-d', str(classes), str(source)], check=True)
        result = subprocess.run([java, '-Djava.awt.headless=true', '-cp', str(classes), 'WidgetBenchmark', str(warm), str(frames)], check=True, capture_output=True, text=True)
    data = {}
    blur_verification = []
    frame_blur = {}
    styles = {'legacy': 'flat', 'auto': 'material_auto', 'glass': 'liquid_glass'}
    for line in result.stdout.splitlines():
        if line.startswith('FRAME_BLUR\t'):
            _, size, profile, page, style, phase, legacy_blur, shared_blur, content_legacy_blur, content_shared_blur = line.split('\t')
            frame_blur[(size, profile, page, styles[style], phase)] = (
                legacy_blur == 'true',
                shared_blur == 'true',
                content_legacy_blur == 'true',
                content_shared_blur == 'true',
            )
            continue
        if line.startswith('VERIFY\t'):
            _, style, phase, legacy_blur, shared_blur = line.split('\t')
            blur_verification.append(dict(material=styles[style], phase=phase, legacy=legacy_blur == 'true', shared=shared_blur == 'true'))
            continue
        size, profile, page, style, engine, phase, ns, allocation = line.split('\t')
        key = (size, profile, page, styles[style], phase, engine)
        data.setdefault(key, []).append((int(ns), int(allocation)))
    cases = []
    for key in sorted(data):
        size, profile, page, material, phase, engine = key
        values = metric(data[key])
        other = data.get((size, profile, page, material, phase, 'legacy'))
        base = metric(other)['mean_ms'] if other else None
        legacy_blur, shared_blur, content_legacy_blur, content_shared_blur = frame_blur[(size, profile, page, material, phase)]
        cases.append(dict(resolution=size, profile=profile, page=page, material=material, phase=phase, engine=engine,
                          legacy_blur_executed=legacy_blur, shared_blur_executed=shared_blur,
                          content_legacy_blur_executed=content_legacy_blur, content_shared_blur_executed=content_shared_blur,
                          blur_equivalent=(legacy_blur == shared_blur and content_legacy_blur == content_shared_blur),
                          metrics=values, ratio_to_legacy=values['mean_ms']/base if base else None,
                          delta_ms=values['mean_ms']-base if base else None))
    groups = {}
    for case in cases:
        if case['blur_equivalent']:
            groups.setdefault((case['material'], case['phase'], case['engine']), []).append(case)
    equivalent = []
    for (material, phase, engine), rows in sorted(groups.items()):
        allocations = [c['metrics']['alloc_bytes_per_frame'] for c in rows]
        equivalent.append(dict(material=material, phase=phase, engine=engine, cell_count=len(rows),
                               pages=sorted({c['page'] for c in rows}),
                               mean_of_means_ms=statistics.fmean(c['metrics']['mean_ms'] for c in rows),
                               alloc_bytes_mean=statistics.fmean(allocations) if all(a is not None for a in allocations) else None))
    asymmetric = []
    for c in cases:
        if c['engine'] == 'legacy' and not c['blur_equivalent']:
            entry = {k: c[k] for k in ('resolution','profile','page','material','phase','legacy_blur_executed','shared_blur_executed','content_legacy_blur_executed','content_shared_blur_executed')}
            if c['legacy_blur_executed'] == c['shared_blur_executed'] and c['content_legacy_blur_executed'] != c['content_shared_blur_executed']:
                entry['reason'] = 'Legacy page sub-renderer owns a private ThemeSurface without backdrop() initialization (shell blurred only), whereas shared WidgetThemeBridge executes backdrop blur on the page content.'
            else:
                entry['reason'] = 'The actual renderer paths execute different backdrop blur operations.'
            asymmetric.append(entry)
    version = subprocess.run([java, '-version'], capture_output=True, text=True, check=True).stderr.strip()
    report = {'timestamp_kst': datetime.datetime.now(datetime.timezone(datetime.timedelta(hours=9))).isoformat(),
              'java_version': version, 'os': platform.platform(), 'arch': platform.machine(), 'cpu_cores': os.cpu_count(),
              'warmup_frames_per_engine': warm, 'measured_frames_per_engine': frames,
              'cli_flags': sys.argv[1:], 'scope_limit': LIMIT, 'blur_verification': blur_verification,
              'equivalent_condition_summary': equivalent, 'asymmetric_blur_cells': asymmetric,
              'method_notes': ['Synthetic received telemetry and media; one reusable Java2D Canvas per steady-state engine.',
                               'Cold frames use new renderer instances, excluding construction from timing; only paths which use the glass material perform blur.',
                               'PD diagnostics is a JS renderer surrogate fed PD telemetry, not a supported PD page.',
                               'Pit is the renderer shell with overview content, and is not a separate page.',
                               'Canvas host double records text commands; its allocations and Java2D behavior differ from Android.'], 'cases': cases}
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(report, indent=2, ensure_ascii=False, allow_nan=False) + '\n', encoding='utf-8')
    print(f'Wrote {len(cases)} measured cases to {args.output}')


if __name__ == '__main__':
    main()
