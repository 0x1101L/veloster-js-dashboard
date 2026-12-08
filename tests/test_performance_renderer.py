"""Render the actual new dashboard page; fixtures never enter the APK."""
from pathlib import Path
import subprocess
import tempfile
import unittest
from graphics_test_support import GRAPHICS
from test_quick_entry_runtime import java_tools

ROOT = Path(__file__).resolve().parents[1]
UI_SOURCES = ('ArtworkLoader', 'ClusterRenderer', 'JsClusterRenderer', 'DashboardPage', 'GaugeEditor', 'GaugeLayout', 'GaugeRenderer', 'GraphEditor', 'GraphLayout', 'GraphRenderer', 'JsDiagnosticsRenderer', 'JsGaugeRenderer', 'JsOverviewRenderer', 'JsPerformanceRenderer', 'JsPitRenderer', 'OverviewLayout', 'OverviewRenderer', 'PerformanceRenderer', 'PitRenderer', 'SettingsPageRenderer', 'DashboardView')
HARNESS = '''import com.veloster.dashboard.vehicle.*;
import com.veloster.dashboard.view.*;
import com.veloster.dashboard.view.performance.*;
import com.veloster.dashboard.debugger.*;
import com.veloster.dashboard.debugger.view.*;
import com.veloster.dashboard.view.f1.*;
import com.veloster.dashboard.view.graph.*;
import com.veloster.dashboard.view.gauge.*;
import com.veloster.dashboard.view.overview.*;import com.veloster.dashboard.theme.ThemeSpec;import com.veloster.dashboard.theme.ThemeSurface;import com.veloster.dashboard.theme.ThemePreviewController;import com.veloster.dashboard.theme.ThemeSelectionDraft;import com.veloster.i18n.UiText;import android.graphics.Canvas;
public class PerformancePreview {
 static void check(boolean v,String m){if(!v)throw new AssertionError(m);}
 static int pixelDifference(Canvas a,Canvas b){int different=0;for(int y=0;y<480;y+=2)for(int x=0;x<800;x+=2)if(a.pixel(x,y)!=b.pixel(x,y))different++;return different;}
 static Telemetry fixture(){
  Telemetry t=new Telemetry();t.profile(false,false,true);t.speed(75,1000);t.units(new byte[]{2,60,108},1000);
  t.rpm(new byte[]{0,0x22,0x38,0,0,0,0,0},1000);t.temperatures(new byte[]{(byte)176,(byte)185},1000);
  byte[] a=new byte[40];a[4]=3;a[7]=55;a[1]=10;a[20]=(byte)0xff;a[21]=(byte)0x79;a[22]=1;a[29]=35;a[31]=37;a[33]=36;a[35]=35;t.additional(a,1000);
  t.gforce(new byte[]{(byte)0x89,0x31,0,0,0x7d,0x1f,0,0},1000);
  t.hscanJsn(0xc7,7,new byte[]{0,0,74,8,32,0,0,0},1000);t.hscanJsn(0xc7,0x23,new byte[]{0,0,100,0,0,0,0,0},1000);return t;
 }
 static void gear(Telemetry t,int function,int value,long time){
  t.hscanJs(0xc7,function,new byte[]{0,(byte)value,0,0,0,0,0,0},time);
 }
 static void jsF1Modes()throws Exception{
  Telemetry t=new Telemetry();t.profile(false,true,false);
  int[][] modes={{0x10,0xffa4d9ef},{0x30,0xffff4059},{0x20,0xff70d991},{0x50,0xffa4d9ef},{0xff,0xff91a5ae}};
  long now=1000;
  for(int[] mode:modes){
   t.hscanJs(0xc7,0x04,new byte[]{0,0,0,0,0,(byte)mode[0],0,0},now);
   for(boolean media:new boolean[]{false,true}){
    Canvas c=new Canvas(800,480);new JsPitRenderer().draw(c,800,480,true,t,now,6000,media,null);
    ThemeSpec theme=ThemeSpec.original();DashboardPage.Regions regions=DashboardPage.regions(800,480,theme,media);
    DashboardPage.Bounds gear=new DashboardPage.Content(theme,"f1",regions,true).f1(theme,"gear");
    int gearX=Math.round(gear.x+gear.width*.25f),gearY=Math.round(gear.y+gear.height*.18f);
    check(c.pixel(gearX,gearY)==mode[1],"F1 gear card mode color "+mode[0]+" media="+media+" actual="+Integer.toHexString(c.pixel(gearX,gearY)));
    check(c.texts.contains("BOOST")&&c.texts.contains("INTAKE")&&!c.texts.contains("OIL TEMP"),"F1 replacement labels");
   }
   now+=10;
  }
  t.hscanJs(0xc7,0x04,new byte[]{0,0,0,0,0,0x30,0,0},now);
  Canvas stale=new Canvas(800,480);new JsPitRenderer().draw(stale,800,480,true,t,now+2000);
  check(stale.pixel(299,125)==0xff91a5ae,"expired mode uses neutral color");
 }
 static void jsSpeedRetained(){
  Telemetry t=new Telemetry();t.profile(false,true,false);t.units(new byte[]{2,60,0},1000);t.speed(60,1000);
  for(int page=0;page<6;page++){
   Canvas c=new Canvas(800,480);JsPitRenderer r=new JsPitRenderer();
   if(page==1)r.setPerformancePage(true);
   if(page==2){GaugeLayout g=new GaugeLayout();g.set(0,7,2);r.setGaugeLayout(g);}
   if(page==3){GraphLayout g=new GraphLayout();g.signal(0,7);r.setGraphLayout(g);}
   r.draw(c,800,480,page>=4,t,5000,6000,page==5,null);
   check(c.texts.contains("60"),"held speed shown without prefix on page "+page+": "+c.texts);
   if(page==3)check(c.texts.contains(" km/h"),"graph speed unit remains independently rendered: "+c.texts);
   for(String text:c.texts)check(!text.contains("LAST 4s 60"),"speed has no LAST prefix");
  }
 }
 static void jsRpmAccent(String folder)throws Exception{
  Telemetry t=new Telemetry();t.profile(false,true,false);
  int[][] cases={{0x10,0xffa4d9ef},{0x30,0xffff4059},{0x20,0xff70d991},{0x50,0xffa4d9ef},{0x30,0xffff4059},{0xff,0xffa4d9ef}};
  long now=1000;
  OverviewLayout layout=new OverviewLayout();
  JsPitRenderer renderer=new JsPitRenderer();renderer.setOverviewLayout(layout);
  for(int[] mode:cases){
   t.hscanJs(0xc7,0x04,new byte[]{0,0,0,0,0,(byte)mode[0],0,0},now);
   Canvas c=new Canvas(800,480);renderer.draw(c,800,480,false,t,now++);
   int rpmPixel=c.pixel((int)layout.leftAt(1)+20,(int)layout.topAt(1)+1),speedPixel=c.pixel((int)layout.leftAt(0)+20,(int)layout.topAt(0)+1);
   check(rpmPixel==mode[1]&&speedPixel==0xffa4d9ef,"RPM accent only, mode="+mode[0]+" rpm="+Integer.toHexString(rpmPixel)+" speed="+Integer.toHexString(speedPixel));
   c.write(folder+"/js-rpm-mode-"+Integer.toHexString(mode[0])+".png");
  }
  t.hscanJs(0xc7,0x04,new byte[]{0,0,0,0,0,0x30,0,0},now);
  Canvas stale=new Canvas(800,480);new JsPitRenderer().draw(stale,800,480,false,t,now+2000);
  check(stale.pixel((int)layout.leftAt(1)+20,(int)layout.topAt(1)+1)==0xffa4d9ef,"expired SPORT falls back to standard accent");
  t.clear();check(t.jsDriveMode(now)==Telemetry.JsDriveMode.UNKNOWN,"ignition clears mode");
 }
 static void jsDctOverview(String folder)throws Exception{
  Telemetry t=new Telemetry();t.profile(false,true,false);
  t.temperatures(new byte[]{(byte)170,(byte)174},1000);t.units(new byte[]{2,63,0},1000);
  t.hscanJs(0xc7,0x0b,new byte[]{0,0,108,0,0,0,0,0},1000);
  byte[] reply=new byte[37];reply[0]=0x62;reply[1]=1;reply[2]=(byte)0xa4;reply[33]=68;reply[35]=49;
  t.jsDctTemperatureReply(reply,1000);
  t.jsDctTemperatureReply(new byte[]{0x62,1,(byte)0xa4},1200);
  UiText.configure("ko","ko");Canvas ko=new Canvas(800,425);new JsPitRenderer().draw(ko,800,425,false,t,1500);
  check(ko.texts.contains("DCT 온도")&&ko.texts.contains("L")&&ko.texts.contains("R")
      &&ko.texts.contains("96")&&ko.texts.contains("58")&&!ko.texts.contains("L 96 | R 58"),"DCT labels and values are drawn separately for independent typography");
  ko.write(folder+"/js-dct-ko.png");UiText.configure("en","en");
  for(String state:new String[]{"received","one-missing","stale"}){
   if(state.equals("one-missing")){reply[34]=(byte)0xff;reply[35]=(byte)0xff;t.jsDctTemperatureReply(reply,1500);}
   Canvas c=new Canvas(800,480);new JsPitRenderer().draw(c,800,480,false,t,state.equals("stale")?6500:1500);
   check(c.texts.contains("DCT temperature")&&!c.texts.contains("Odd")&&!c.texts.contains("Even")&&c.texts.contains("L")&&c.texts.contains("R")&&!c.texts.contains("Oil temperature"),"DCT replaces only JS overview oil card");
   check(c.texts.contains(state.equals("stale")?"—":"96")&&c.texts.contains(state.equals("received")?"58":"—"),"DCT values, independent invalid channel and expiry: "+state);
   c.write(folder+"/js-dct-"+state+".png");
  }
  t.clear();check(Float.isNaN(t.dctTemperatures(1600).oddC),"no DCT values across ignition reset");
  byte[] frame=new byte[8];frame[4]=100;t.jsTcu11Frame(0x111,frame,1700);
  Canvas single=new Canvas(800,480);new JsPitRenderer().draw(single,800,480,false,t,1800);
  check(single.texts.contains("60")&&!single.texts.contains("Temp")&&!single.texts.contains("Odd")&&!single.texts.contains("Even")
      &&!single.texts.contains("L")&&!single.texts.contains("R"),"single TCU11 value is numeric only and has no graph headers");
  Telemetry pd=new Telemetry();pd.profile(true,false,false);pd.jsDctTemperatureReply(reply,1000);
  check(Float.isNaN(pd.dctTemperatures(1000).oddC),"PD does not accept JS DCT reply");
 }
 static void focusOverview(String folder)throws Exception{
  ThemeSpec focusTheme=ThemeSpec.auroraFocus();Canvas backdrop=new Canvas(800,480);
  new ThemeSurface().backdrop(backdrop,focusTheme,null,800,480);
  check(backdrop.pixel(400,479)==focusTheme.background,"Focus backdrop base color is applied before page content");
  for(int profile=0;profile<3;profile++){
   Telemetry t=profile==0?fixture():new Telemetry();if(profile==1)t.profile(true,false,false);if(profile==2)t.profile(false,true,false);
   OverviewLayout layout=new OverviewLayout();layout.theme(focusTheme);
  for(int page=0;page<1;page++){
    Canvas c=new Canvas(800,480);
    if(profile==2){JsPitRenderer r=new JsPitRenderer();r.setTheme(focusTheme);r.setOverviewLayout(layout);r.draw(c,800,480,false,t,1000);}
    else {PitRenderer r=new PitRenderer();r.setTheme(focusTheme);r.setOverviewLayout(layout);r.draw(c,800,480,false,t,1000);}
   check(!c.texts.contains(" / 2"),"5x4 Focus overview has no pager");
    check(c.texts.size()>=20,"overview renderer draws the active profile page");
    c.write(folder+"/focus-profile-"+profile+"-page-"+page+".png");
   }
  }
  for(int profile=0;profile<3;profile++){
   ThemePreviewController preview=new ThemePreviewController(profile==1,profile==2,profile==0);
   ThemeSelectionDraft draft=new ThemeSelectionDraft(ThemeSpec.original());draft.choose(ThemeSpec.auroraFocus());preview.setDraft(draft.selected());
   check(preview.layout().count()==20&&preview.layout().theme().columns==5&&preview.layout().theme().rows==4,"preview controller uses the fixed 5x4 layout");
   Canvas c=new Canvas(800,480);preview.draw(c,800,480);
   check(!c.texts.contains(" / 2")&&c.texts.size()>=20,"preview uses renderer and fixed data without a redundant pager");
   c.write(folder+"/controller-profile-"+profile+"-page-0.png");
   ThemeSpec rollback=draft.cancel();check("original".equals(rollback.id),"preview cancel does not commit draft");
   ThemeSelectionDraft commit=new ThemeSelectionDraft(ThemeSpec.original());commit.choose(ThemeSpec.auroraFocus());
   check("aurora_focus".equals(commit.apply().id),"preview Apply exposes the draft ID");
  }
 }
 static void themedPages(){
  Telemetry t=fixture();
  for(int page=0;page<5;page++){
   Canvas original=new Canvas(800,480),focus=new Canvas(800,480);PitRenderer a=new PitRenderer(),b=new PitRenderer();b.setTheme(ThemeSpec.auroraFocus());
   if(page==1){a.setPerformancePage(true);b.setPerformancePage(true);}if(page==2){a.setGaugeLayout(new GaugeLayout());b.setGaugeLayout(new GaugeLayout());}if(page==3){a.setGraphLayout(new GraphLayout());b.setGraphLayout(new GraphLayout());}
   a.draw(original,800,480,page==4,t,1000);b.draw(focus,800,480,page==4,t,1000);
   check(pixelDifference(original,focus)>0,"theme changes pixels on overview/F1/performance/gauge/graph page "+page);
   check(original.texts.equals(focus.texts),"theme preserves displayed vehicle labels and values on page "+page);
  }
 }
 static void jsTransmissionTrial(){
  Telemetry t=new Telemetry();t.profile(false,true,false);
  check(!t.dctTemperatures(100).dctEstimate,"initial MT trial");
  byte[] r=new byte[36];r[0]=0x62;r[1]=1;r[2]=(byte)0xa4;r[34]=(byte)0xff;r[35]=(byte)0xff;
  t.jsDctTemperatureReply(r,100);check(!t.dctTemperatures(100).dctEstimate,"one channel does not imply DCT");
  r[34]=0;r[35]=30;t.jsDctTemperatureReply(r,101);check(t.dctTemperatures(101).dctEstimate,"two channels imply DCT trial");
  check(t.dctTemperatures(7000).dctEstimate,"trial persists after temperature expires");
  t.clear();check(!t.dctTemperatures(7000).dctEstimate,"ignition clears trial");
  gear(t,0x1d,8,7100);check(t.dctTemperatures(7100).dctEstimate,"manual gate implies DCT trial");
  gear(t,0x1d,5,7200);check(t.dctTemperatures(7200).dctEstimate,"DCT trial remains latched");
  t.clear();gear(t,0x1d,5,7300);check(!t.dctTemperatures(7300).dctEstimate,"ordinary D does not imply DCT");
  Telemetry pd=new Telemetry();pd.profile(true,false,false);pd.jsDctTemperatureReply(r,100);check(!pd.dctTemperatures(100).dctEstimate,"PD excluded");
 }
 static void jsGearPages(Telemetry t,long now,String mode,String number){
  for(int page=0;page<6;page++){
   Canvas c=new Canvas(800,480);JsPitRenderer r=new JsPitRenderer();
   if(page==1)r.setPerformancePage(true);
   if(page==2){GaugeLayout layout=new GaugeLayout();layout.set(0,8,2);r.setGaugeLayout(layout);}
   if(page==3){GraphLayout layout=new GraphLayout();layout.signal(0,8);r.setGraphLayout(layout);}
   r.draw(c,800,480,page>=4,t,now,6000,page==5,null);
   check(c.texts.contains(mode+number),"combined JS mode and gear on page "+page+": "+c.texts);
  }
 }
 public static void main(String[] args)throws Exception{
  java.lang.reflect.Method wallpaperId=SettingsPageRenderer.class.getDeclaredMethod("wallpaperElementId",String.class);
  wallpaperId.setAccessible(true);
  check(wallpaperId.invoke(null,"f1_2_blue").equals("settings.wallpaper.item.w_a04d98f33d4302351db5a094cc44aa08d3dfa185ad93913ffa18fddddb1efe1f"),"wallpaper text ID matches editor catalog identity");
  int rendered=0;
  for(String language:new String[]{"ko","en"})for(int height:new int[]{480,425})for(String state:new String[]{"received","waiting","stale","invalid"}){
   UiText.configure(language,language);Telemetry t=state.equals("waiting")?new Telemetry():fixture();if(state.equals("waiting"))t.profile(false,false,true);
   if(state.equals("invalid")){t.additional(null,1000);t.rpm(null,1000);t.temperatures(null,1000);t.gforce(null,1000);}
   Canvas c=new Canvas(800,height);PitRenderer renderer=new PitRenderer();renderer.setPerformancePage(true);renderer.draw(c,800,height,false,t,state.equals("stale")?61000:1000);
   check(c.texts.contains("PERFORMANCE")&&c.texts.contains("TPMS"),"new page rendered");
   for(String text:c.texts){check(!text.contains("NaN")&&!text.contains("Infinity"),"no invalid numeric text");if(language.equals("en"))check(!text.matches(".*[가-힣].*"),"English translation: "+text);}
   check(!c.texts.contains("D")&&!c.texts.contains("SPORT"),"no unsupported transmission/mode");
   if(state.equals("received")){check(c.texts.contains("2,190")&&c.texts.contains("75")&&c.texts.contains("3"),"received headline");check(c.texts.contains("14.20")&&c.texts.contains(" V")&&c.texts.contains("+13.5")&&c.texts.contains(" °")&&c.texts.contains("37"),"battery steering tires");}
   if(state.equals("waiting")||state.equals("stale")){check(!c.texts.contains("75")&&!c.texts.contains("2,190")&&!c.texts.contains("37"),"no absent/expired readings");int unknown=0;for(String text:c.texts)if(text.startsWith("—"))unknown++;check(unknown==17,"all 17 values unknown: "+unknown);}
   if(state.equals("invalid"))check(!c.texts.contains("2,190")&&!c.texts.contains("37"),"invalid packet clears readings");
   c.write(args[0]+"/performance-"+language+"-"+height+"-"+state+".png");rendered++;
  }
  UiText.configure("en","en");
  for(int page=0;page<4;page++){
   Canvas c=new Canvas(800,480);PitRenderer r=new PitRenderer();if(page==2)r.setGaugeLayout(new GaugeLayout());if(page==3)r.setGraphLayout(new GraphLayout());r.draw(c,800,480,page==1,fixture(),1000);
   check(!c.texts.contains("PERFORMANCE"),"existing page remains selectable");c.write(args[0]+"/existing-page-"+page+".png");
  }
  Telemetry js=new Telemetry();js.profile(false,true,false);
  js.temperatures(new byte[]{100,120},1000);
  js.hscanJs(0xc7,0x0a,new byte[]{0,0,0,(byte)142,0,0,0,0},1000);
  js.temperatures(new byte[]{(byte)255,(byte)255},2000);
  js.hscanJs(0xc7,0x0a,new byte[]{0,0,0,(byte)255,0,0,0,0},2000);
  for(long now:new long[]{3000,62000})for(int page=0;page<6;page++){
   Canvas c=new Canvas(800,480);JsPitRenderer r=new JsPitRenderer();
   if(page==1)r.setPerformancePage(true);
   if(page==2){GaugeLayout g=new GaugeLayout();g.set(0,Telemetry.BAT_VOLTAGE,2);r.setGaugeLayout(g);}
   if(page==3){GraphLayout g=new GraphLayout();g.signal(0,Telemetry.BAT_VOLTAGE);r.setGraphLayout(g);}
   r.draw(c,800,480,page>=4,js,now,6000,page==5,null);
   String expected=page>=4?"42.0":page==1?"14.2":"14.2";
   boolean displayed=c.texts.contains(expected)||(page>=4&&c.texts.contains(expected+" °C"));
   check(displayed,"last valid number on page "+page+" at "+now+": "+c.texts);
   if(page<4)check(c.texts.contains("V")||c.texts.contains(" V"),"voltage unit remains independently rendered: "+c.texts);
   for(String value:c.texts)check(!value.startsWith("LAST "),"no LAST prefix on page "+page);
  }
  Telemetry gearbox=new Telemetry();gearbox.profile(false,true,false);
  gear(gearbox,0x1d,5,4000);gear(gearbox,0x1e,3,4050);
  jsGearPages(gearbox,4050,"D","3");
  gear(gearbox,0x1d,4,4100);
  Canvas fallback=new Canvas(800,480);JsPitRenderer r=new JsPitRenderer();r.setPerformancePage(true);r.draw(fallback,800,480,false,gearbox,4100);
  check(fallback.texts.contains("M")&&!fallback.texts.contains("GEAR · M")&&!fallback.texts.contains("3"),"selector-only fallback keeps M without recycling the D gear");
  gear(gearbox,0x1e,3,4150);jsGearPages(gearbox,4150,"M","3");
  gear(gearbox,0x1e,4,4200);jsGearPages(gearbox,4200,"M","4");
  gear(gearbox,0x1e,3,4250);jsGearPages(gearbox,4250,"M","3");
  gear(gearbox,0x1e,7,4300);jsGearPages(gearbox,4300,"M","7");
  gear(gearbox,0x1d,5,4350);gear(gearbox,0x1e,6,4400);jsGearPages(gearbox,4400,"D","6");
  jsDctOverview(args[0]);focusOverview(args[0]);
  UiText.configure("ko","ko");
  Canvas settings=new Canvas(800,480);new SettingsPageRenderer().draw(settings,ThemeSpec.original(),new com.veloster.dashboard.theme.ThemeResources(),"한국어",true,new com.veloster.dashboard.view.DashboardPage.Content(ThemeSpec.original(),"settings"));
  check(settings.texts.contains("설정")&&settings.texts.contains("언어")&&settings.texts.contains("UI 설정")&&settings.texts.contains("페이지 설정"),"localized settings rows rendered");
  UiText.configure("en","en");Canvas englishSettings=new Canvas(800,480);new SettingsPageRenderer().draw(englishSettings,ThemeSpec.original(),new com.veloster.dashboard.theme.ThemeResources(),"English",true,new com.veloster.dashboard.view.DashboardPage.Content(ThemeSpec.original(),"settings"));
  check(englishSettings.texts.contains("Language")&&englishSettings.texts.contains("UI settings")&&!englishSettings.texts.contains("언어"),"English settings labels rendered");
  jsTransmissionTrial();themedPages();
  jsRpmAccent(args[0]);jsF1Modes();jsSpeedRetained();
  System.out.println("PASS "+rendered+" performance renders and 4 existing page renders");
 }
}'''

def render(folder):
    java, javac = java_tools()
    folder = Path(folder)
    folder.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix='vn-render-') as tmp:
        root = Path(tmp)
        sources = []
        for name, body in GRAPHICS.items():
            p = root / 'android/graphics' / (name + '.java')
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text('package android.graphics;\n' + body)
            sources.append(p)
        p = root / 'PerformancePreview.java'
        p.write_text(HARNESS)
        sources.append(p)
        groups = {'OverviewLayout': 'overview', 'OverviewRenderer': 'overview', 'OverviewCardRenderer': 'overview', 'JsOverviewRenderer': 'overview', 'GaugeEditor': 'gauge', 'GaugeLayout': 'gauge', 'GaugeRenderer': 'gauge', 'JsGaugeRenderer': 'gauge', 'GraphEditor': 'graph', 'GraphLayout': 'graph', 'GraphRenderer': 'graph', 'ClusterRenderer': 'cluster', 'JsClusterRenderer': 'cluster', 'JsDiagnosticsRenderer': 'diagnostics', 'PerformanceRenderer': 'performance', 'JsPerformanceRenderer': 'performance'}
        def source_path(name):
            if name == 'ThemeSpec': return ROOT / 'apps/dashboard/src/0x1101L/java/com/veloster/dashboard/theme/ThemeSpec.java'
            if name == 'ThemeTextMetrics': return ROOT / 'apps/dashboard/src/0x1101L/java/com/veloster/dashboard/theme/ThemeTextMetrics.java'
            if name == 'ThemePalette': return ROOT / 'apps/dashboard/src/0x1101L/java/com/veloster/dashboard/theme/ThemePalette.java'
            if name == 'ThemeSelectionDraft': return ROOT / 'apps/dashboard/src/0x1101L/java/com/veloster/dashboard/theme/ThemeSelectionDraft.java'
            if name == 'ThemePreviewController': return ROOT / 'apps/dashboard/src/0x1101L/java/com/veloster/dashboard/theme/ThemePreviewController.java'
            if name == 'ThemeResources': return ROOT / 'tests/java_stubs/com/veloster/dashboard/theme/ThemeResources.java'
            if name in ("JsDiagState", "JsLogger", "BluetoothRuntimeProbe", "JsDiagnosticsRenderer"): return ROOT / ("apps/dashboard/src/0x1101L/java/com/veloster/dashboard/debugger/view" if name == "JsDiagnosticsRenderer" else "apps/dashboard/src/0x1101L/java/com/veloster/dashboard/debugger") / (name + ".java")
            if name == "ThemeLayout": return ROOT / "apps/dashboard/src/0x1101L/java/com/veloster/dashboard/view/overview/ThemeLayout.java"
            if name in groups: return ROOT / "apps/dashboard/src/main/java/com/veloster/dashboard/view" / ("f1" if groups[name] == "cluster" else groups[name]) / (name + ".java")
            if name in UI_SOURCES: return ROOT / "apps/dashboard/src/main/java/com/veloster/dashboard/view" / (name + ".java")
            if name in ("JsPowertrain", "JsGearState", "JsTelemetryDecoder"): return ROOT / "apps/dashboard/src/main/java/com/veloster/dashboard/vehicle/js" / (name + ".java")
            if name in ("PdPowertrain", "PdGearState"): return ROOT / "apps/dashboard/src/main/java/com/veloster/dashboard/vehicle/pd" / (name + ".java")
            return ROOT / "apps/dashboard/src/main/java/com/veloster/dashboard/vehicle" / (name + ".java")
        sources += [source_path(name) for name in ('Telemetry','ThemeSpec','ThemeTextMetrics','ThemePalette','ThemeSelectionDraft','ThemePreviewController','ThemeResources','ThemeLayout','PdPowertrain','PdGearState','JsPowertrain','JsGearState','JsTelemetryDecoder','JsDiagState','BluetoothRuntimeProbe','JsPitRenderer','ClusterRenderer','JsClusterRenderer','OverviewRenderer','OverviewCardRenderer','JsOverviewRenderer','JsDiagnosticsRenderer','JsGaugeRenderer','JsPerformanceRenderer','PitRenderer','PerformanceRenderer','DashboardPage','SettingsPageRenderer','ShiftGuide','MediaState','GaugeLayout','GaugeRenderer','OverviewLayout','GraphLayout','GraphRenderer')]
        sources += [ROOT / 'apps/dashboard/src/main/java/com/veloster/dashboard/view' / (name + '.java') for name in ('MediaBar', 'MenuIcons')]
        sources.append(ROOT / "apps/dashboard/src/0x1101L/java/com/veloster/dashboard/theme/ThemeSurface.java")
        sources.append(ROOT / "apps/dashboard/src/0x1101L/java/com/veloster/dashboard/theme/LiquidGlassEngine.java")
        sources += [ROOT / "tests/java_stubs/android/content/Context.java",ROOT / "tests/java_stubs/android/content/res/AssetManager.java"]
        sources += [ROOT / "apps/dashboard/src/main/java/com/veloster/dashboard/vehicle/pd/PdTelemetryDecoder.java", ROOT / "apps/dashboard/src/main/java/com/veloster/dashboard/vehicle/jsn/JsnTelemetryDecoder.java"]
        sources.extend(ROOT / 'apps/dashboard/src/0x1101L/java/com/veloster/dashboard/theme' / name
                       for name in ('ThemeCatalog.java','ThemeJsonParser.java'))
        sources.append(ROOT / 'shared/src/com/veloster/i18n/UiText.java')
        sources.extend(sorted((ROOT / 'apps/dashboard/src/main/java/com/veloster/dashboard/view/widget').rglob('*.java')))
        sources.extend(sorted((ROOT / 'engines/widget_canvas/src').rglob('*.java')))
        result = subprocess.run([javac,'-encoding','UTF-8','-d',str(root),*map(str,sources)],capture_output=True,text=True)
        if result.returncode: raise AssertionError(result.stderr)
        result = subprocess.run([java,'-Djava.awt.headless=true','-cp',str(root),'PerformancePreview',str(folder.resolve())],capture_output=True,text=True,timeout=40)
        if result.returncode: raise AssertionError(result.stdout + result.stderr)
        return result.stdout.strip()

class PerformanceRendererTests(unittest.TestCase):
    def test_rendered_states(self):
        with tempfile.TemporaryDirectory() as tmp:
            self.assertIn('PASS 16',render(tmp))

if __name__ == '__main__':
    import sys
    if len(sys.argv)==3 and sys.argv[1]=='--out': print(render(sys.argv[2]))
    else: unittest.main()
