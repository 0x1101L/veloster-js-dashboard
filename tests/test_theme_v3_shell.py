"""Exercise v3 shell against the production DashboardView on a temporary asset overlay."""
import json
import base64
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
sys.path[:0] = [str(ROOT / 'studio'), str(ROOT / 'tools')]
import dashboard_runtime as runtime
from layout_editor_runtime import LayoutEditorModel
from layout_editor_host import _document

CHECK = '''
 static void stableReadouts()throws Exception{
  for(String vehicle:new String[]{"js","js_n","pd"}){
   fixture("received",vehicle);Activity a=new Activity();
   a.getSharedPreferences("dashboard_theme",0).edit().putString("theme_id","f1_2").apply();
   DashboardView view=create(a);
   ((com.veloster.dashboard.view.graph.GraphLayout)field(view,"graphLayout")).signal(0,0);
   Object data=field(DashboardView.class,"DATA");
   Method put=data.getClass().getDeclaredMethod("put",int.class,float.class,boolean.class,long.class);put.setAccessible(true);
   com.veloster.dashboard.theme.ThemeTextMetrics.setEnabled(true);
   for(String page:new String[]{"f1","overview","graphs","performance"}){
    editorPage(view,page);
    String id=page.equals("f1")?"f1.rpm.value":page.equals("overview")?"overview.signal.0.value":
        page.equals("graphs")?"graphs.instance.graph_1.value":"performance.engine.value";
    float size=-1,baseline=-1;
    for(int rpm:new int[]{999,1000,1111,8888,16384}){
     put.invoke(data,0,(float)rpm,true,2000L);
     android.graphics.Canvas frame=draw(view);
     Float current=com.veloster.dashboard.theme.ThemeTextMetrics.lastDrawn(id);
     android.graphics.Canvas.TextDraw reading=null;
     String printed=page.equals("performance")?String.format(java.util.Locale.US,"%,d",rpm):String.valueOf(rpm);
     for(android.graphics.Canvas.TextDraw t:frame.commands)if(t.text.equals(printed)&&current!=null&&Math.abs(current-t.size)<.001f){reading=t;break;}
     check(current!=null&&reading!=null&&Math.abs(current-reading.size)<.001f,"RPM is rendered and measured: "+vehicle+" "+page+" "+rpm);
     if(size<0){size=current;baseline=reading.y;}
     check(Math.abs(current-size)<.001f&&Math.abs(reading.y-baseline)<.001f,
        "RPM size and baseline remain stable: "+vehicle+" "+page+" "+rpm+" expected="+size+" actual="+current);
    }
   }
   com.veloster.dashboard.theme.ThemeTextMetrics.setEnabled(false);
  }
 }
 static final java.util.Set<String> emittedTextIds=new java.util.HashSet<String>();
 static String injectedElementId;
 static DashboardView injectedView;
 static android.graphics.Typeface injectedFace;
 static DashboardView currentDrawView;
 static int injectionHits;
 static void expectFont(android.graphics.Typeface actual,android.graphics.Typeface expected,String label){
  if(actual!=expected)throw new AssertionError(label);
 }
 static android.graphics.Typeface checkedFont(android.graphics.Typeface actual,String elementId,com.veloster.dashboard.theme.ThemeResources fonts){
  if(injectedView!=null&&injectedElementId.equals(elementId)){injectionHits++;return injectedFace;}
  return actual;
 }

 static android.graphics.Canvas drawAndCheckFont(DashboardView view)throws Exception{
  currentDrawView=view;
  android.graphics.Canvas frame;
  try{frame=draw(view);}finally{currentDrawView=null;}
  if(activeTheme(view).id.startsWith("f1_2")){
   com.veloster.dashboard.theme.ThemeResources fonts=(com.veloster.dashboard.theme.ThemeResources)field(view,"activeThemeResources");
   java.util.Set<android.graphics.Typeface> faces=new java.util.HashSet<android.graphics.Typeface>();
   for(int weight:new int[]{400,500,600,700}){
    com.veloster.dashboard.theme.ThemeResources.FontResolution font=fonts.resolveFontFile("pretendard",weight);
    check(!font.fallback,"Bundled Pretendard weight is available: "+weight);faces.add(font.face);
   }
   com.veloster.dashboard.theme.ThemeResources.FontResolution speed=fonts.resolveFont("f1.speed.value","f1");
   check(!speed.fallback&&speed.path.endsWith("InterMono-Bold.ttf"),"Liquid Glass speed readout uses its declared Inter Mono override");
   boolean speedValueDrawn=false;
   for(android.graphics.Canvas.TextDraw text:frame.commands){
    if("f1.speed.value".equals(text.elementId)){
     speedValueDrawn=true;
     expectFont(checkedFont(text.type,text.elementId,fonts),speed.face,"F1 speed draw uses explicit Inter Mono for value: "+text.text);
    } else {
     check(text.elementId!=null,"every observed dashboard text draw has an element ID");
     check(text.type!=speed.face,"non-speed draw must not reuse F1 speed Inter Mono: "+text.elementId);
     if(text.elementId.startsWith("f1.")){
      android.graphics.Typeface configured=fonts.resolveFont(text.elementId,"f1").face;
      expectFont(checkedFont(text.type,text.elementId,fonts),configured,"F1 general draw uses its configured Pretendard face: "+text.elementId);
      if(!"f1.speed.value".equals(text.elementId))check(faces.contains(configured),"F1 general element resolves within bundled Pretendard face set: "+text.elementId);
     }
     else check(faces.contains(text.type),"Non-speed Liquid Glass text uses Pretendard: "+text.elementId+" text="+text.text);
    }
   }
   if(((com.veloster.dashboard.view.DashboardPage.State)field(view,"pageState")).is(com.veloster.dashboard.view.DashboardPage.F1))check(speedValueDrawn,"F1 page visibly draws its identified speed readout");
  }
  return frame;
 }
 static void emitTextIds(String theme,String role){
  for(String id:com.veloster.dashboard.theme.ThemeTextMetrics.snapshot().keySet()){
   String line="TEXT_ID\\t"+theme+"\\t"+role+"\\t"+id;
   if(emittedTextIds.add(line))System.out.println(line);
  }
 }
 static void wrongFaceInjectionCheck()throws Exception{
  com.veloster.dashboard.theme.ThemeTextMetrics.setEnabled(true);
  com.veloster.dashboard.theme.ThemeTextMetrics.record("f1.speed.value",20);
  android.graphics.Canvas identityProbe=new android.graphics.Canvas(32,32);
  android.graphics.Paint identityPaint=new android.graphics.Paint(3);
  identityProbe.drawText("recorded",1,10,identityPaint);
  identityProbe.drawText("no-record",1,20,identityPaint);
  check("f1.speed.value".equals(identityProbe.commands.get(0).elementId),"recorded ID is consumed by exactly one draw");
  check(identityProbe.commands.get(1).elementId==null,"draw without a new record has no stale identity");
  com.veloster.dashboard.theme.ThemeTextMetrics.record("f1.speed.value",20);
  com.veloster.dashboard.theme.ThemeTextMetrics.setEnabled(false);
  android.graphics.Canvas disabledProbe=new android.graphics.Canvas(32,32);
  disabledProbe.drawText("record-disabled",1,10,identityPaint);
  check(disabledProbe.commands.get(0).elementId==null,"disabled metrics clear pending identity instead of leaking it");
  com.veloster.dashboard.theme.ThemeTextMetrics.setEnabled(true);

  fixture("received","js");Activity a=new Activity();LanguageSettings.save(a,"ko");
  a.getSharedPreferences("dashboard_theme",0).edit().putString("theme_id","f1_2").apply();
  DashboardView view=create(a);com.veloster.dashboard.theme.ThemeResources fonts=(com.veloster.dashboard.theme.ThemeResources)field(view,"activeThemeResources");
  android.graphics.Typeface expectedSpeed=fonts.resolveFont("f1.speed.value","f1").face;
  check(!fonts.resolveFont("f1.speed.value","f1").fallback,"expected speed face is configured, not fallback");
  check("themes/f1_2/fonts/InterMono-Bold.ttf".equals(fonts.resolveFont("f1.speed.value","f1").path),"F1 speed exception is sourced from F1-2 Inter Mono Bold");
  com.veloster.dashboard.theme.ThemeResources.FontResolution general=fonts.resolveFont("f1.rpm.value","f1");
  check(!general.fallback,"expected general F1 face is configured, not fallback");
  android.graphics.Typeface expectedGeneral=general.face;
  android.graphics.Typeface wrongSpeed=fonts.resolveFontFile("pretendard",700).face;
  check(!fonts.resolveFontFile("pretendard",700).fallback&&expectedSpeed!=wrongSpeed,"speed negative face is real Pretendard and differs from speed face");
  java.util.Set<android.graphics.Typeface> allowedPretendard=new java.util.HashSet<android.graphics.Typeface>();
  for(int weight:new int[]{400,500,600,700}){
   com.veloster.dashboard.theme.ThemeResources.FontResolution configured=fonts.resolveFontFile("pretendard",weight);
   check(!configured.fallback,"Pretendard contract face is bundled: "+weight);allowedPretendard.add(configured.face);
  }
  check(allowedPretendard.contains(expectedGeneral),"general F1 contract resolves to configured Pretendard");
  check(expectedGeneral!=expectedSpeed,"general and speed face contracts are distinct");
  editorPage(view,"f1");boolean sawSpeed=false;
  injectedView=view;injectedElementId="f1.speed.value";injectedFace=wrongSpeed;
  injectionHits=0;
  AssertionError speedFailure=null;try{drawAndCheckFont(view);}catch(AssertionError failure){speedFailure=failure;}
  finally{injectedView=null;injectedElementId=null;injectedFace=null;}
  check(injectionHits>0,"speed injection reached its identified draw assertion");
  check(speedFailure!=null&&speedFailure.getMessage()!=null&&speedFailure.getMessage().startsWith("F1 speed draw uses explicit Inter Mono for value:"),"speed injection fails at the expected speed face assertion, not setup");
  injectedView=view;injectedElementId="f1.rpm.value";injectedFace=expectedSpeed;
  injectionHits=0;
  AssertionError generalFailure=null;try{drawAndCheckFont(view);}catch(AssertionError failure){generalFailure=failure;}
  finally{injectedView=null;injectedElementId=null;injectedFace=null;}
  check(injectionHits>0,"non-speed injection reached its identified draw assertion");
  check(generalFailure!=null&&generalFailure.getMessage()!=null&&generalFailure.getMessage().startsWith("F1 general draw uses its configured Pretendard face:"),"speed face injection fails at the expected general face assertion, not setup");
  editorPage(view,"f1");
  for(android.graphics.Canvas.TextDraw text:drawAndCheckFont(view).commands)if("f1.speed.value".equals(text.elementId)){
   sawSpeed=true;check(text.type==expectedSpeed,"actual F1 speed draw uses its configured Inter Mono face");
  }
  check(sawSpeed,"F1 fixture observes identified speed element");
 }
 static void textIdentityCoverage()throws Exception{
  com.veloster.dashboard.theme.ThemeTextMetrics.setEnabled(true);
  Activity inspection=new Activity();ThemeCatalog catalog=ThemeCatalog.load(inspection);
  for(String theme:new String[]{"original","f1_2","duplicate_overview"})System.out.println("INSPECT\\t"+theme+"\\t"+LayoutEditorUi.inspect(catalog.find(theme),inspection,catalog));
  for(String theme:new String[]{"original","f1_2","f1_2_flat","f1_2_optics","duplicate_overview"})for(String vehicle:new String[]{"js","js_n","pd"})for(String sample:new String[]{"received","expired"}){
   fixture(sample,vehicle);Activity a=new Activity();LanguageSettings.save(a,"ko");
   a.getSharedPreferences("dashboard_theme",0).edit().putString("theme_id",theme).apply();
   DashboardView view=create(a);
   for(String role:new String[]{"overview","f1","gauges","graphs","performance","settings"}){
    editorPage(view,role);drawAndCheckFont(view);emitTextIds(theme,role);
   }
   if(vehicle.equals("js")&&sample.equals("received")){
    editorPage(view,"overview");
    com.veloster.dashboard.view.overview.OverviewLayout overview=(com.veloster.dashboard.view.overview.OverviewLayout)field(view,"overviewLayout");
    for(int signal=0;signal<com.veloster.dashboard.vehicle.Telemetry.LABELS.length;signal++)if(overview.available(signal)){
     if(overview.allCardIds().length==0)overview.configuredSignals(new int[]{signal});
     else overview.configuredCards(new String[]{overview.allCardIds()[0]},new int[]{signal});
     drawAndCheckFont(view);emitTextIds(theme,"overview");
    }
    menuNavigation(view,2);com.veloster.dashboard.view.gauge.GaugeLayout gauges=(com.veloster.dashboard.view.gauge.GaugeLayout)field(view,"gaugeLayout");
    gauges.dense(true);for(int style=0;style<3;style++){
     for(int i=0;i<com.veloster.dashboard.view.gauge.GaugeLayout.SLOTS;i++)gauges.set(i,gauges.signal(i),style);
     drawAndCheckFont(view);emitTextIds(theme,"gauges");
    }
    editorPage(view,"overview");com.veloster.dashboard.vehicle.MediaState mediaState=(com.veloster.dashboard.vehicle.MediaState)field(view,"mediaState");
    mediaState.mode(0x73);mediaState.update(3,true,"Midnight Drive",true,"Neon Avenue",true,79000,true,222000,false,1000);mediaState.playback(3,1);
    java.lang.reflect.Field buttonStyle=view.getClass().getDeclaredField("mediaButtonStyle");buttonStyle.setAccessible(true);buttonStyle.setInt(view,1);
    java.lang.reflect.Field media=view.getClass().getDeclaredField("media");media.setAccessible(true);
    media.setBoolean(view,false);drawAndCheckFont(view);emitTextIds(theme,"overview");
    media.setBoolean(view,true);drawAndCheckFont(view);emitTextIds(theme,"overview");media.setBoolean(view,false);
    for(int page:new int[]{0,1,2,3,4,5,6,7,8,9,10,12,13,14,16,17,18,19,27,28,29,30,31,32,33,36,37,38,40}){
     openSettingsPage(view,page);drawAndCheckFont(view);emitTextIds(theme,"settings");
     java.lang.reflect.Field scroll=editor(view).getClass().getDeclaredField("pageScrollY");scroll.setAccessible(true);
     scroll.setFloat(editor(view),Float.MAX_VALUE);drawAndCheckFont(view);emitTextIds(theme,"settings");
    }
    openSettingsPage(view,(Integer)field(com.veloster.dashboard.view.SettingsPageRenderer.class,"DIAGNOSTICS"));
    Object diag=field(field(view,"jsRenderer"),"diagnosticsRenderer");
    java.lang.reflect.Field tab=diag.getClass().getDeclaredField("diagnosticTab");tab.setAccessible(true);
    for(int i=0;i<5;i++){tab.setInt(diag,i);drawAndCheckFont(view);emitTextIds(theme,"diagnostics");}
    java.lang.reflect.Field vehiclePage=diag.getClass().getDeclaredField("vehicleDiagnosticPage");vehiclePage.setAccessible(true);
    tab.setInt(diag,2);vehiclePage.setInt(diag,1);drawAndCheckFont(view);emitTextIds(theme,"diagnostics");
   }
  }
  com.veloster.dashboard.theme.ThemeTextMetrics.setEnabled(false);
 }
 static void identityContractCoverage()throws Exception{
  for(String vehicle:new String[]{"js","js_n","pd"}){
   fixture("received",vehicle);Activity a=new Activity();LanguageSettings.save(a,"ko");
   a.getSharedPreferences("dashboard_theme",0).edit().putString("theme_id","f1_2").apply();
   DashboardView view=create(a);
   com.veloster.dashboard.theme.ThemeTextMetrics.setEnabled(true);
   editorPage(view,"overview");draw(view);
   java.util.Map<String,Float> ids=com.veloster.dashboard.theme.ThemeTextMetrics.snapshot();
   check(ids.containsKey("overview.signal.0.title")&&ids.containsKey("overview.signal.0.value"),"overview legacy signal IDs remain connected: "+vehicle);
   check(ids.containsKey("overview.card.tire_pressure.title")||ids.containsKey("overview.card.stability.title"),"overview kind IDs remain connected: "+vehicle);
   com.veloster.dashboard.view.overview.OverviewLayout overview=(com.veloster.dashboard.view.overview.OverviewLayout)field(view,"overviewLayout");
   if(overview.textInstanceIdAt(0)!=null){
    String overviewId="overview.instance."+overview.textInstanceIdAt(0)+".value";
    check(ids.containsKey(overviewId),"overview instance ID remains connected: "+vehicle+" "+overviewId);
   }
   editorPage(view,"graphs");draw(view);ids=com.veloster.dashboard.theme.ThemeTextMetrics.snapshot();
   check(ids.containsKey("graphs.instance.graph_1.title")&&ids.containsKey("graphs.instance.graph_1.axis.max")
      &&ids.containsKey("graphs.instance.graph_1.axis.middle")&&ids.containsKey("graphs.instance.graph_1.axis.min")
      &&ids.containsKey("graphs.instance.graph_1.time.start")&&ids.containsKey("graphs.instance.graph_1.time.middle")
      &&ids.containsKey("graphs.instance.graph_1.time.now")&&ids.containsKey("graphs.period.one_minute")
      &&ids.containsKey("graphs.period.five_minutes"),"graph ID contract and period IDs remain connected: "+vehicle+" "+ids.keySet());
   editorPage(view,"gauges");draw(view);ids=com.veloster.dashboard.theme.ThemeTextMetrics.snapshot();
   check(ids.containsKey("gauges.instance.gauge_1.title")&&ids.containsKey("gauges.instance.gauge_1.value")
      &&ids.containsKey("gauges.instance.gauge_1.unit")&&ids.containsKey("gauges.instance.gauge_1.axis.min")
      &&ids.containsKey("gauges.instance.gauge_1.axis.max"),"gauge instance IDs remain connected: "+vehicle);
   com.veloster.dashboard.theme.ThemeTextMetrics.setEnabled(false);
  }
 }
 static Object editor(DashboardView view)throws Exception{return field(view,"settingsEditor");}
 static void overviewLegacyMigrationCheck()throws Exception{
  fixture("received","js");Activity a=new Activity();LanguageSettings.save(a,"ko");
  a.getSharedPreferences("dashboard_theme",0).edit().putString("theme_id","duplicate_overview").apply();
  android.content.SharedPreferences prefs=a.getSharedPreferences("pit_vehicle_ui",0);
  prefs.edit().putString("overview_signals_v1_js","7,7").apply();
  DashboardView view=create(a);String key="overview_signals_v1_js_cards_duplicate_overview";
  check(prefs.getString(key,"").isEmpty(),"ambiguous legacy values must not be automatically migrated");
  openSettingsPage(view,36);
  check(java.util.Arrays.asList((String[])field(editor(view),"rowIds")).contains("migrate"),"migration entry missing");
  openSettingsPage(view,41);draw(view);
  java.lang.reflect.Field selected=editor(view).getClass().getDeclaredField("selected");selected.setAccessible(true);
  invoke(view,"applySettingsPage");check(prefs.getString(key,"").isEmpty(),"selection is required before migration");
  selected.setInt(editor(view),2);invoke(view,"applySettingsPage");
  check(prefs.getString(key,"").isEmpty(),"partial migration must not be saved");
  invoke(view,"settingsBack");check(prefs.getString(key,"").isEmpty(),"cancel must preserve legacy values");
  openSettingsPage(view,41);selected.setInt(editor(view),2);invoke(view,"applySettingsPage");
  String[] labels=(String[])field(editor(view),"labels");check(labels.length==2&&labels[1].equals("speed_a"),"already assigned card must not be offered twice");
  selected.setInt(editor(view),1);invoke(view,"applySettingsPage");
  check(prefs.getString(key,"").equals("speed_b:7,speed_a:7")&&prefs.getString("overview_signals_v1_js","").equals("7,7"),"migration must preserve chosen order and legacy source");
  DashboardView reopened=create(a);com.veloster.dashboard.view.overview.OverviewLayout layout=(com.veloster.dashboard.view.overview.OverviewLayout)field(reopened,"overviewLayout");
  check(layout.count()==2&&layout.textInstanceIdAt(0).equals("speed_b")&&layout.textInstanceIdAt(1).equals("speed_a"),"migrated choices must survive recreation");
  prefs.edit().putString(key,"").apply();view=create(a);openSettingsPage(view,41);
  selected.setInt(editor(view),0);invoke(view,"applySettingsPage");selected.setInt(editor(view),0);invoke(view,"applySettingsPage");
  check(prefs.getString(key,"").isEmpty(),"skipping every signal cannot save an empty layout");
  selected.setInt(editor(view),1);invoke(view,"applySettingsPage");
  check(prefs.getString(key,"").equals("speed_a:7"),"a skipped signal stays out of the migrated layout");
  prefs.edit().putString(key,"").putString("overview_signals_v1_js","7,7").apply();view=create(a);openSettingsPage(view,41);
  selected.setInt(editor(view),1);invoke(view,"applySettingsPage");prefs.edit().putString("overview_signals_v1_js","7").apply();
  selected.setInt(editor(view),1);invoke(view,"applySettingsPage");
  check(prefs.getString(key,"").isEmpty(),"changed legacy source cancels a pending migration");
 }
 static int overviewSignalsScreen()throws Exception{java.lang.reflect.Field f=com.veloster.dashboard.view.SettingsPageRenderer.class.getDeclaredField("OVERVIEW_SIGNALS");f.setAccessible(true);return f.getInt(null);}
 static void overviewDuplicateSelectionCheck()throws Exception{
  fixture("received","js");Activity a=new Activity();LanguageSettings.save(a,"ko");
  a.getSharedPreferences("dashboard_theme",0).edit().putString("theme_id","duplicate_overview").apply();
  DashboardView view=create(a);
  com.veloster.dashboard.theme.ThemeTextMetrics.setEnabled(true);menuNavigation(view,0);draw(view);
  java.util.Map<String,Float> drawn=com.veloster.dashboard.theme.ThemeTextMetrics.snapshot();
  check(drawn.containsKey("overview.instance.speed_a.value")&&drawn.containsKey("overview.instance.speed_b.value"),"duplicate overview cards must report independent rendered IDs: "+drawn.keySet());
  menuNavigation(view,1);draw(view);drawn=com.veloster.dashboard.theme.ThemeTextMetrics.snapshot();
  check(drawn.containsKey("f1.speed.value")&&!drawn.containsKey("overview.instance.speed_a.value"),"page switch must report current F1 IDs: "+drawn.keySet());
  com.veloster.dashboard.theme.ThemeTextMetrics.setEnabled(false);
  openSettingsPage(view,overviewSignalsScreen());
  String[] labels=(String[])field(editor(view),"labels");boolean[] checked=(boolean[])field(editor(view),"checked");
  check(labels.length==2&&labels[0].contains("speed_a")&&labels[1].contains("speed_b")&&checked[0]&&checked[1],"duplicate-source cards have distinct selection entries: "+java.util.Arrays.toString(labels)+" "+java.util.Arrays.toString(checked));
  com.veloster.dashboard.view.overview.OverviewLayout layout=(com.veloster.dashboard.view.overview.OverviewLayout)field(view,"overviewLayout");
  layout.configuredCards(new String[]{"speed_a","speed_b"},new int[]{0,7});
  checked[0]=false;invoke(view,"applySettingsPage");
  check(layout.count()==1&&"speed_b".equals(layout.textInstanceIdAt(0)),"selection removes only the requested card");
  view=create(a);layout=(com.veloster.dashboard.view.overview.OverviewLayout)field(view,"overviewLayout");
  check(layout.count()==1&&"speed_b".equals(layout.textInstanceIdAt(0)),"card ID selection survives view recreation");
  openSettingsPage(view,overviewSignalsScreen());checked=(boolean[])field(editor(view),"checked");
  check(!checked[0]&&checked[1],"saved individual selections reopen correctly");
  checked[0]=true;invoke(view,"applySettingsPage");
  check(layout.count()==2&&"speed_b".equals(layout.textInstanceIdAt(0))&&"speed_a".equals(layout.textInstanceIdAt(1))&&layout.signalAt(1)==0,"restored card retains its customized signal without moving the selected card");
 }
 static void pageHold(DashboardView view,String page)throws Exception{
  com.veloster.dashboard.theme.ThemeSpec t=(com.veloster.dashboard.theme.ThemeSpec)field(view,"activeTheme");
  com.veloster.dashboard.view.DashboardPage.Regions r=com.veloster.dashboard.view.DashboardPage.regions(view.getWidth(),view.getHeight(),t);
  draw(view);
  com.veloster.dashboard.view.DashboardPage.Bounds b=page.equals("gauges")?
   ((com.veloster.dashboard.view.gauge.GaugeLayout)field(view,"gaugeLayout")).card(0):
   ((com.veloster.dashboard.view.graph.GraphLayout)field(view,"graphLayout")).card(0);
  float x=b.atX(.5f)*r.scale,y=b.atY(.5f)*r.scale;
  touch(view,0,x,y);waitForTimers();touch(view,1,x,y);
 }
 static void menuNavigation(DashboardView view,int id)throws Exception{
  if(id==6&&(Boolean)field(view,"settingsVisible"))return;
  pressMenu(view,id);
 }
 static void pressMenu(DashboardView view,int id)throws Exception{
  com.veloster.dashboard.theme.ThemeSpec theme=(com.veloster.dashboard.theme.ThemeSpec)field(view,"activeTheme");
  com.veloster.dashboard.view.DashboardPage.Menu menu=(com.veloster.dashboard.view.DashboardPage.Menu)field(view,"pageMenu");
  com.veloster.dashboard.view.DashboardPage.Regions r=com.veloster.dashboard.view.DashboardPage.regions(view.getWidth(),view.getHeight(),theme);
  com.veloster.dashboard.view.DashboardPage.Bounds b=com.veloster.dashboard.view.DashboardPage.navigationBounds(theme,menu,id,r.logicalDisplayWidth);
  float x=b.x+b.width/2,y=b.y+b.height/2;
  tap(view,r.left+x*r.scale,r.top+y*r.scale);
 }
 static void settingsTap(DashboardView view,float x,float y)throws Exception{tapSettings(view,x,y);}
 static void rootSettings(DashboardView view)throws Exception{
  if(!(Boolean)field(view,"settingsVisible"))menuNavigation(view,6);
  while((Integer)field(editor(view),"screen")!=-1)settingsTap(view,70,88);
  check((Integer)field(editor(view),"screen")==-1,"settings opens on root");
 }
 static void selectEditorIndex(DashboardView view,int index)throws Exception{tapEditorIndex(view,index);}
 static void menuCheck()throws Exception{
  for(String vehicle:new String[]{"js","js_n","pd"})for(String themeId:new String[]{"shell_test","original"}){
   fixture("received",vehicle);Activity a=new Activity();LanguageSettings.save(a,"ko");
   a.getSharedPreferences("dashboard_theme",0).edit().putString("theme_id",themeId).apply();
   DashboardView view=create(a);draw(view);rootSettings(view);tapEditorLabel(view,UiText.t("UI 설정"));tapEditorLabel(view,UiText.t("표시할 페이지"));
   check((Integer)field(editor(view),"screen")==4,"page menu editor opens from UI group");
   String[] labels=(String[])field(editor(view),"labels");check(labels.length==5,"five page menu choices");
   check(labels[1].equals(UiText.t("전체 조망")),"overview menu option covers only overview");
   settingsTap(view,150,258);settingsTap(view,70,88);
   com.veloster.dashboard.view.DashboardPage.Menu menu=(com.veloster.dashboard.view.DashboardPage.Menu)field(view,"pageMenu");
   check(menu.mask()==31,"cancel leaves menu unchanged");
   tapEditorLabel(view,UiText.t("표시할 페이지"));selectEditorIndex(view,0);selectEditorIndex(view,2);settingsTap(view,700,88);
   check(menu.count()==3&&!menu.visible(1)&&!menu.visible(4),"apply hides individual page entries");
   android.graphics.Canvas frame=draw(view);check(!frame.texts.contains("F1")&&!frame.texts.contains(UiText.t("퍼포먼스")),"hidden entries are not drawn");
   com.veloster.dashboard.theme.ThemeSpec theme=(com.veloster.dashboard.theme.ThemeSpec)field(view,"activeTheme");
   if(theme.shell().left()){
    check(com.veloster.dashboard.view.DashboardPage.shellTop(theme,menu,7)==theme.shell().top,"clock pinned at top");
    com.veloster.dashboard.view.DashboardPage.Bounds back=com.veloster.dashboard.view.DashboardPage.navigationBounds(theme,menu,8);
    check(back.y+back.height==480-theme.shell().bottom,"square back stays pinned at bottom");
    check(com.veloster.dashboard.view.DashboardPage.shellHit(theme,menu,78,com.veloster.dashboard.view.DashboardPage.shellTop(theme,menu,0)+20)==0,"visible menu touch follows compact positions");
    tap(view,78,65);check((Boolean)field(view,"settingsVisible"),"old hidden performance target no longer navigates");
   }else{
    check(com.veloster.dashboard.view.DashboardPage.menuLeft(menu,0)==0,"top menu starts at the zero-inset display edge");
    tap(view,500,27);check((Boolean)field(view,"settingsVisible"),"empty old top target no longer navigates");
   }
   menuNavigation(view,0);check(!((Boolean)field(view,"settingsVisible")),"compacted visible page navigates");
   view=create(a);draw(view);menu=(com.veloster.dashboard.view.DashboardPage.Menu)field(view,"pageMenu");check(menu.mask()==13,"page visibility restored from preferences");
   rootSettings(view);tapEditorLabel(view,UiText.t("UI 설정"));tapEditorLabel(view,UiText.t("표시할 페이지"));
   boolean[] checked=(boolean[])field(editor(view),"checked");for(int i=0;i<5;i++)if(checked[i])selectEditorIndex(view,i);settingsTap(view,700,88);
   check(menu.mask()==0&&draw(view).texts.stream().anyMatch(s->s.contains(UiText.t("돌아가기"))),"all pages can hide while back remains visible");
   rootSettings(view);
   check(draw(view).texts.contains(UiText.t("진단"))==vehicle.equals("js"),"only JS settings exposes diagnostics");
   if(vehicle.equals("js")){
    tapEditorLabel(view,UiText.t("진단"));
    check(draw(view).texts.contains(UiText.t("HUD · 내비")),"diagnostics opens with all page buttons hidden");
    pressMenu(view,6);check(settingsScreen(view)==-1,"settings button returns to root from diagnostics");
   }
   tapEditorLabel(view,UiText.t("UI 설정"));tapEditorLabel(view,UiText.t("표시할 페이지"));for(int i=0;i<5;i++)selectEditorIndex(view,i);settingsTap(view,700,88);
   check(menu.mask()==31,"settings remains reachable and restores all page entries");
   menuNavigation(view,1);check(((com.veloster.dashboard.view.DashboardPage.State)field(view,"pageState")).is(1),"F1 remains reachable after settings");
  }
 }
 static void menuStyleCheck()throws Exception{
  Activity a=new Activity();LanguageSettings.save(a,"ko");
  a.getSharedPreferences("dashboard_theme",0).edit().putString("theme_id","f1_2").putInt("menu_position",com.veloster.dashboard.theme.ThemeSpec.MENU_TOP).apply();
  DashboardView view=create(a);
  com.veloster.dashboard.view.DashboardPage.Menu menu=(com.veloster.dashboard.view.DashboardPage.Menu)field(view,"pageMenu");
  check(menu.icons(),"F1-2 theme default selects icon navigation");
  rootSettings(view);tapEditorLabel(view,UiText.t("UI 설정"));
  String[] menuRows=(String[])field(editor(view),"labels");
  check(menuRows[1].equals("메뉴 배치")&&menuRows[2].equals("상단 메뉴 모양")&&menuRows[3].equals("상단 메뉴 표시"),"top menu settings follow placement, shape, then item display");
  rootSettings(view);tapEditorLabel(view,UiText.t("UI 설정"));tapEditorLabel(view,UiText.t("상단 메뉴 표시"));
  String[] choices=(String[])field(editor(view),"labels");
  check(choices.length==3&&choices[0].equals(UiText.t("테마 기본값"))&&choices[1].equals(UiText.t("텍스트"))&&choices[2].equals(UiText.t("아이콘")),"menu mode offers theme default and per-theme overrides");
  selectEditorIndex(view,1);settingsTap(view,700,88);
  check(!menu.icons(),"name override applies to the active theme");
  a.getSharedPreferences("dashboard_theme",0).edit().putString("theme_id","original").apply();
  view=create(a);menu=(com.veloster.dashboard.view.DashboardPage.Menu)field(view,"pageMenu");
  check(!menu.icons(),"Original theme retains its own label default");
  com.veloster.dashboard.theme.ThemeSpec originalTheme=(com.veloster.dashboard.theme.ThemeSpec)field(view,"activeTheme");
  com.veloster.dashboard.view.DashboardPage.Bounds firstButton=com.veloster.dashboard.view.DashboardPage.navigationBounds(originalTheme,menu,com.veloster.dashboard.view.DashboardPage.PERFORMANCE);
  for(int i=1;i<5;i++){
   com.veloster.dashboard.view.DashboardPage.Bounds nextButton=com.veloster.dashboard.view.DashboardPage.navigationBounds(originalTheme,menu,com.veloster.dashboard.view.DashboardPage.menuPageAt(i));
   check(Math.abs(firstButton.width-nextButton.width)<.01f,"button-style page items keep a 1:1 width ratio");
  }
  com.veloster.dashboard.view.DashboardPage.Regions originalRegions=com.veloster.dashboard.view.DashboardPage.regions(800,480,originalTheme);
  check(firstButton.x==18&&firstButton.y==8&&originalRegions.topMenu.x==0&&originalRegions.topMenu.y==0
        &&originalRegions.topMenu.width==800&&originalRegions.topMenu.height==52,
        "Original keeps its legacy top-menu button position and full-width lower edge");
  check(com.veloster.dashboard.view.DashboardPage.tap(originalTheme,menu,firstButton.x+firstButton.width/2,firstButton.y+firstButton.height/2,
        firstButton.x+firstButton.width/2,firstButton.y+firstButton.height/2,800)==com.veloster.dashboard.view.DashboardPage.PERFORMANCE,
        "Original equal-width buttons remain tappable at their restored position");
  a.getSharedPreferences("dashboard_theme",0).edit().putString("theme_id","f1_2").apply();
  view=create(a);menu=(com.veloster.dashboard.view.DashboardPage.Menu)field(view,"pageMenu");
  check(!menu.icons(),"F1-2 user override remains isolated to that theme");
  a.getSharedPreferences("dashboard_theme",0).edit().putInt("menu_position",com.veloster.dashboard.theme.ThemeSpec.MENU_LEFT).apply();
  view=create(a);menu=(com.veloster.dashboard.view.DashboardPage.Menu)field(view,"pageMenu");
  check(menu.icons(),"left navigation forces icons despite a saved name override");
  rootSettings(view);tapEditorLabel(view,UiText.t("UI 설정"));
  String[] displayLabels=(String[])field(editor(view),"labels");
  check(displayLabels[2].equals(UiText.t("왼쪽 메뉴 독"))
        &&!java.util.Arrays.asList(displayLabels).contains(UiText.t("상단 메뉴 표시")),
        "left navigation exposes its dock setting without top-menu display controls");
  a.getSharedPreferences("dashboard_theme",0).edit().putInt("menu_position",com.veloster.dashboard.theme.ThemeSpec.MENU_TOP).apply();
  view=create(a);menu=(com.veloster.dashboard.view.DashboardPage.Menu)field(view,"pageMenu");
  check(!menu.icons(),"returning to top navigation restores the saved name override");
  rootSettings(view);tapEditorLabel(view,UiText.t("UI 설정"));tapEditorLabel(view,UiText.t("상단 메뉴 표시"));selectEditorIndex(view,0);settingsTap(view,700,88);
  check(menu.icons(),"selecting theme default restores F1-2 icon navigation");
  rootSettings(view);tapEditorLabel(view,UiText.t("UI 설정"));tapEditorLabel(view,UiText.t("상단 메뉴 모양"));
  choices=(String[])field(editor(view),"labels");
  check(choices.length==2&&choices[0].equals(UiText.t("버튼형"))&&choices[1].equals(UiText.t("세그먼트형")),"top menu shape is independent from label/icon presentation");
  selectEditorIndex(view,1);settingsTap(view,700,88);
  check(menu.segmented(),"segmented top menu preference applies to the active theme");
  com.veloster.dashboard.theme.ThemeSpec active=(com.veloster.dashboard.theme.ThemeSpec)field(view,"activeTheme");
  for(int i=0;i<5;i++){
   int id=com.veloster.dashboard.view.DashboardPage.menuPageAt(i);
   com.veloster.dashboard.view.DashboardPage.Bounds bounds=com.veloster.dashboard.view.DashboardPage.navigationBounds(active,menu,id);
   float x=bounds.x+bounds.width/2,y=bounds.y+bounds.height/2;
   check(com.veloster.dashboard.view.DashboardPage.tap(active,menu,x,y,x,y,800)==id,"segmented top menu keeps each rendered segment tappable");
  }
  a.getSharedPreferences("dashboard_theme",0).edit().putString("theme_id","original").apply();
  view=create(a);menu=(com.veloster.dashboard.view.DashboardPage.Menu)field(view,"pageMenu");
  check(!menu.segmented(),"button menu shape remains the default for other themes");
  a.getSharedPreferences("dashboard_theme",0).edit().putString("theme_id","f1_2").apply();
  view=create(a);menu=(com.veloster.dashboard.view.DashboardPage.Menu)field(view,"pageMenu");
  check(menu.segmented(),"segmented menu shape remains saved for its selected theme");
  com.veloster.dashboard.theme.ThemePreviewController preview=new com.veloster.dashboard.theme.ThemePreviewController(a,false,true,false,com.veloster.dashboard.theme.ThemeSpec.MENU_LEFT);
  preview.setMenuIcons(false);preview.setDraft(com.veloster.dashboard.theme.ThemeSpec.original());
  check(((com.veloster.dashboard.view.DashboardPage.Menu)field(field(preview,"pit"),"pageMenu")).icons(),"left-menu theme preview also forces icons");
  Activity legacy=new Activity();legacy.getSharedPreferences("pit_vehicle_ui",0).edit().putInt("menu_icon_mode",1).apply();
  DashboardView migrated=create(legacy);
  check(((com.veloster.dashboard.view.DashboardPage.Menu)field(migrated,"pageMenu")).icons(),"legacy shared menu choice migrates to the active theme");
 }
 static void positionCheck()throws Exception{
  for(String vehicle:new String[]{"js","js_n","pd"}){
   fixture("received",vehicle);Activity a=new Activity();LanguageSettings.save(a,"ko");
   DashboardView view=create(a);rootSettings(view);tapEditorLabel(view,UiText.t("UI 설정"));tapEditorLabel(view,UiText.t("메뉴 배치"));
   check((Integer)field(editor(view),"screen")==5&&((String[])field(editor(view),"labels")).length==3,"menu position editor");
   settingsTap(view,150,258);settingsTap(view,70,88);
   check(!((com.veloster.dashboard.theme.ThemeSpec)field(view,"activeTheme")).shell().left(),"cancel retains top");
   tapEditorLabel(view,UiText.t("메뉴 배치"));tapEditorLabel(view,UiText.t("왼쪽"));settingsTap(view,700,88);
   check(draw(view).texts.contains(UiText.t("왼쪽")),"left setting is rendered");
   menuNavigation(view,1);check(((com.veloster.dashboard.view.DashboardPage.State)field(view,"pageState")).is(1),"left F1 touch navigates with Original");
   rootSettings(view);tapEditorLabel(view,UiText.t("UI 설정"));tapEditorLabel(view,UiText.t("테마 설정"));tapEditorLabel(view,UiText.t("테마"));
   String[] themes=(String[])field(editor(view),"labels");int focus=-1;for(int i=0;i<themes.length;i++)if(themes[i].equals("Aurora Focus"))focus=i;
   check(focus>=0,"Aurora Focus theme option exists");selectEditorIndex(view,focus);settingsTap(view,700,88);
   check(((com.veloster.dashboard.theme.ThemeSpec)field(view,"activeTheme")).shell().left(),"theme change preserves left position");
   view=create(a);check(((com.veloster.dashboard.theme.ThemeSpec)field(view,"activeTheme")).shell().left(),"left position restored");
   rootSettings(view);tapEditorLabel(view,UiText.t("UI 설정"));tapEditorLabel(view,UiText.t("메뉴 배치"));tapEditorLabel(view,UiText.t("상단"));settingsTap(view,700,88);
   check(draw(view).texts.contains(UiText.t("상단")),"top setting is rendered");
   menuNavigation(view,4);check(draw(view).texts.contains("PERFORMANCE"),"top touch navigates after switching");
   a.getSharedPreferences("dashboard_theme",0).edit().putString("theme_id","shell_test").apply();
   view=create(a);check(!((com.veloster.dashboard.theme.ThemeSpec)field(view,"activeTheme")).shell().left(),"top overrides theme sidebar");
   rootSettings(view);tapEditorLabel(view,UiText.t("UI 설정"));tapEditorLabel(view,UiText.t("메뉴 배치"));tapEditorLabel(view,UiText.t("테마 기본값"));settingsTap(view,700,88);
   check(((com.veloster.dashboard.theme.ThemeSpec)field(view,"activeTheme")).shell().left(),"theme default restores its sidebar");
  }
 }
 static void uiSettings(DashboardView view)throws Exception{
  rootSettings(view);tapEditorLabel(view,UiText.t("UI 설정"));
 }
 static com.veloster.dashboard.theme.ThemeSpec activeTheme(DashboardView view)throws Exception{
  return (com.veloster.dashboard.theme.ThemeSpec)field(view,"activeTheme");
 }
 static void screenCornerCheck()throws Exception{
  for(String id:new String[]{"original","aurora_focus","f1_2","f1_2_flat","f1_2_optics","square_glass","circle_glass","alias_glass"}){
   Activity a=new Activity();
   a.getSharedPreferences("dashboard_theme",0).edit().putString("theme_id",id).apply();
   com.veloster.dashboard.theme.ThemeSpec theme=activeTheme(create(a));
   int expected=id.startsWith("f1_2")||id.equals("circle_glass")||id.equals("alias_glass")?36:id.equals("square_glass")?1:0;
   check(id.equals(theme.id)&&theme.shell().screenCornerRadius==expected,id+" resolves its screen corner radius");
   boolean squircle=id.startsWith("f1_2")||id.equals("square_glass")||id.equals("alias_glass");
   check(theme.shell().screenCorner.name().equals(squircle?"SQUIRCLE":"CIRCLE"),id+" resolves its screen corner shape");
  }
  for(String vehicle:new String[]{"js","pd"}){
   fixture("received",vehicle);
   DashboardView[] views=new DashboardView[2];
   for(int i=0;i<views.length;i++){
    Activity a=new Activity();
    a.getSharedPreferences("dashboard_theme",0).edit().putString("theme_id",i==0?"f1_2":"square_glass")
      .putInt("menu_position",1).apply();
    views[i]=create(a);
    check(!activeTheme(views[i]).shell().left(),"top menu override applies");
   }
   com.veloster.dashboard.theme.ThemeCatalog catalog=(com.veloster.dashboard.theme.ThemeCatalog)field(views[0],"themeCatalog");
  android.graphics.Canvas circleCard=new android.graphics.Canvas(100,100),squircleCard=new android.graphics.Canvas(100,100);
  com.veloster.dashboard.theme.ThemeSurface cardSurface=new com.veloster.dashboard.theme.ThemeSurface();
  cardSurface.draw(circleCard,catalog.find("circle_glass"),com.veloster.dashboard.theme.ThemeSpec.SurfaceRole.DATA_CARD,
    10,10,80,80,0xffffffff,0xff000000);
  cardSurface.draw(squircleCard,catalog.find("f1_2"),com.veloster.dashboard.theme.ThemeSpec.SurfaceRole.DATA_CARD,
    10,10,80,80,0xffffffff,0xff000000);
  int circleOnly=0;
  for(int y=10;y<30;y++)for(int x=10;x<30;x++)if(circleCard.pixel(x,y)==0&&squircleCard.pixel(x,y)!=0)circleOnly++;
  check(circleOnly>0,
    "Liquid Glass component surfaces use the theme's squircle curve, while circle uses a circular arc");
   java.lang.reflect.Method apply=DashboardView.class.getDeclaredMethod("applyTheme",com.veloster.dashboard.theme.ThemeSpec.class);
   apply.setAccessible(true);
   for(int[] size:new int[][]{{800,480},{400,240},{1920,720}}){
    for(DashboardView v:views)v.setSize(size[0],size[1]);
    apply.invoke(views[0],catalog.find("f1_2"));
    android.graphics.Canvas squircle=draw(views[0]),square=draw(views[1]);
    apply.invoke(views[0],catalog.find("circle_glass"));
    android.graphics.Canvas circle=draw(views[0]);
    int right=size[0]-1,bottom=size[1]-1;
    int radius=size[1]*36/480; // Both comparison themes use the same 36-unit screen radius.
    for(int startX:new int[]{0,right})for(int startY:new int[]{0,bottom}){
     int dx=startX==0?1:-1,dy=startY==0?1:-1;
     int between=radius*11/48,safe=radius/2;
     int betweenX=startX+dx*between,betweenY=startY+dy*between;
     int safeX=startX+dx*safe,safeY=startY+dy*safe;
     check(squircle.pixel(startX,startY)==0xff000000&&circle.pixel(startX,startY)==0xff000000
       &&square.pixel(startX,startY)!=0xff000000,vehicle+" masks every screen corner at height "+size[1]);
     check(circle.pixel(betweenX,betweenY)==0xff000000&&squircle.pixel(betweenX,betweenY)==square.pixel(betweenX,betweenY),
       vehicle+" switches the cached shape and the squircle cuts less at height "+size[1]);
     check(squircle.pixel(safeX,safeY)==square.pixel(safeX,safeY),
       vehicle+" preserves the inside of every rounded corner at height "+size[1]);
     check(squircle.pixel(startX+dx*radius,startY)==square.pixel(startX+dx*radius,startY)
       &&squircle.pixel(startX,startY+dy*radius)==square.pixel(startX,startY+dy*radius),
       vehicle+" preserves the straight screen edges at height "+size[1]);
    }
   }
  }
 }
 static float clockSize(DashboardView view){
  for(android.graphics.Canvas.TextDraw t:draw(view).commands)if(t.text.matches("[0-9]{2}:[0-9]{2}"))return t.size;
  throw new AssertionError("navigation clock is drawn");
 }
 static void dockCheck()throws Exception{
  for(String vehicle:new String[]{"js","pd"}){
   fixture("received",vehicle);Activity a=new Activity();LanguageSettings.save(a,"ko");
   a.getSharedPreferences("dashboard_theme",0).edit().putString("theme_id","f1_2_flat").apply();
   DashboardView view=create(a);String dock=UiText.t("왼쪽 메뉴 독");
   check(activeTheme(view).shell().dock(),"Flat inherits the Liquid Glass dock default");
   uiSettings(view);tapEditorLabel(view,dock);tapEditorLabel(view,UiText.t("사용 안 함"));settingsTap(view,70,88);
   check(activeTheme(view).shell().dock(),"cancel leaves the theme-default dock enabled");
   tapEditorLabel(view,dock);tapEditorLabel(view,UiText.t("사용 안 함"));settingsTap(view,700,88);
   check(!activeTheme(view).shell().dock(),"explicit off overrides the Liquid Glass dock default");
   float normal=clockSize(view);
   tapEditorLabel(view,dock);tapEditorLabel(view,UiText.t("사용함"));settingsTap(view,700,88);
   check(activeTheme(view).shell().dock()&&Math.abs(clockSize(view)-normal*.9f)<.01f,"dock reduces the rendered clock by 10 percent");
   com.veloster.dashboard.theme.ThemeSpec theme=activeTheme(view);
   check(theme.blurFor(com.veloster.dashboard.theme.ThemeSpec.SurfaceRole.NAVIGATION_DOCK)==0,"Flat dock does not inherit Optics blur");
   com.veloster.dashboard.theme.ThemeSurface surface=new com.veloster.dashboard.theme.ThemeSurface();
   android.graphics.Paint paint=new android.graphics.Paint(3);
   android.graphics.Canvas buttons=new android.graphics.Canvas(50,50);
   surface.navigationButton(buttons,theme,null,paint,null,1,1,48,48,false,theme.accent);
   for(int y=0;y<50;y++)for(int x=0;x<50;x++)check(buttons.pixel(x,y)==0,"inactive dock button has no background or border");
   surface.navigationButton(buttons,theme,null,paint,null,1,1,48,48,true,theme.accent);
   check(buttons.pixel(25,25)!=0&&buttons.pixel(1,25)==0,"selected dock button retains only its inset highlight");
   pressMenu(view,1);
   check(((com.veloster.dashboard.view.DashboardPage.State)field(view,"pageState")).is(1),"dock keeps navigation hit targets");
   view=create(a);check(activeTheme(view).shell().dock(),"dock preference survives view recreation");
   uiSettings(view);tapEditorLabel(view,UiText.t("메뉴 배치"));tapEditorLabel(view,UiText.t("상단"));settingsTap(view,700,88);
   check(!activeTheme(view).shell().dock()&&!java.util.Arrays.asList((String[])field(editor(view),"labels")).contains(dock),"top menu hides the dock setting");
   tapEditorLabel(view,UiText.t("메뉴 배치"));tapEditorLabel(view,UiText.t("왼쪽"));settingsTap(view,700,88);
   check(activeTheme(view).shell().dock(),"returning left restores the dock override");
   tapEditorLabel(view,dock);tapEditorLabel(view,UiText.t("사용 안 함"));settingsTap(view,700,88);
   tapEditorLabel(view,UiText.t("테마 설정"));tapEditorLabel(view,UiText.t("테마"));tapEditorLabel(view,"Liquid Glass (Optics)");settingsTap(view,700,88);
   check(!activeTheme(view).shell().dock(),"explicit off wins over the Optics default after a theme change");
   settingsTap(view,70,88);
   tapEditorLabel(view,dock);tapEditorLabel(view,UiText.t("테마 기본값"));settingsTap(view,700,88);
   check(activeTheme(view).shell().dock(),"theme default restores Optics dock");
  }
 }
 static void settingsScrollCheck()throws Exception{
  fixture("received","js");Activity a=new Activity();LanguageSettings.save(a,"ko");
  a.getSharedPreferences("dashboard_theme",0).edit().putString("theme_id","f1_2").apply();
  DashboardView view=create(a);view.setSize(800,425);uiSettings(view);
  String[] labels=(String[])field(editor(view),"labels");
  int[] starts=(int[])field(editor(view),"sectionStarts");String[] titles=(String[])field(editor(view),"sectionTitles");
  check(starts.length==4&&starts[0]==0&&starts[1]==1&&titles[0].equals("테마")
        &&titles[1].equals("메뉴")&&titles[2].equals("미디어")&&titles[3].equals("모션"),"UI settings render theme, menu, media and motion as separate lists");
  check(labels[0].equals("테마 설정")&&labels[1].equals("메뉴 배치")&&labels[2].equals("왼쪽 메뉴 독")
        &&labels[3].equals("표시할 페이지"),"left navigation shows only its relevant menu appearance setting");
  check(!new com.veloster.dashboard.theme.ThemeSettingsStore(a).reduceMotion(),"motion initially off");
  tapEditorLabel(view,UiText.t("애니메이션 줄이기"));
  check(draw(view).texts.contains(UiText.t("꺼짐"))&&draw(view).texts.contains(UiText.t("켜짐")),"motion choices visible");
  tapEditorLabel(view,UiText.t("켜짐"));settingsTap(view,700,88);
  check(new com.veloster.dashboard.theme.ThemeSettingsStore(a).reduceMotion(),"motion on persists");
  tapEditorLabel(view,UiText.t("애니메이션 줄이기"));tapEditorLabel(view,UiText.t("꺼짐"));settingsTap(view,700,88);
  check(!new com.veloster.dashboard.theme.ThemeSettingsStore(a).reduceMotion(),"motion off persists");
  tapEditorLabel(view,UiText.t("테마 설정"));
  String[] themeLabels=(String[])field(editor(view),"labels");
  check(themeLabels.length==4&&themeLabels[0].equals("테마")&&themeLabels[1].equals("배경화면")
        &&themeLabels[2].equals("포인트 컬러")&&themeLabels[3].equals("Liquid Glass"),
        "theme selection, wallpaper, accent color and Liquid Glass effects share the Theme settings group");
  tapEditorLabel(view,"테마");settingsTap(view,400,88);
  check(settingsScreen(view)==11&&draw(view).texts.contains("예시 데이터"),"theme preview has a registered page and draws its sample note");
  settingsTap(view,70,88);settingsTap(view,70,88);
  Object themeLayout=settingsLayout(view);
  check((Float)field(themeLayout,"rowHeight")==44f&&(Float)field(themeLayout,"contentHeight")==176f,
        "short settings lists keep content-sized rows instead of stretching to fill the page");
  settingsTap(view,70,88);
  Object layout=settingsLayout(view);
  float first=(Float)field(layout,"firstRowY"),max=(Float)field(layout,"maxPageScroll");
  check(max>4,"UI settings overflow in the compact view");
  com.veloster.dashboard.view.DashboardPage.Bounds list=(com.veloster.dashboard.view.DashboardPage.Bounds)field(layout,"viewport");
  com.veloster.dashboard.view.DashboardPage.Regions r=viewRegions(view);
  float distance=Math.min(max/2,8);
  check(view.onGenericMotionEvent(new android.view.MotionEvent(android.view.MotionEvent.ACTION_SCROLL,
   r.left+list.atX(.5f)*r.scale,r.top+list.atY(.5f)*r.scale,-distance/44)),"wheel scrolls the settings page viewport");
  layout=settingsLayout(view);
  check(Math.abs((Float)field(layout,"pageScrollY")-distance)<.01,"wheel moves the whole settings page");
  dragSettingsPage(view,.8f,.2f);
  check(settingsScreen(view)==9&&(Float)field(settingsLayout(view),"pageScrollY")>distance,"drag scrolls outside the separate list groups");
  android.graphics.Canvas frame=draw(view);
  check(!frame.texts.contains("‹ 이전")&&!frame.texts.contains("다음 ›"),"settings list has no pager buttons");
  tapEditorLabel(view,"미디어 알림");check(settingsScreen(view)==13,"last settings row can be opened after scrolling");
  settingsTap(view,70,88);tapEditorLabel(view,"테마 설정");tapEditorLabel(view,"배경화면");
  int last=((String[])field(editor(view),"labels")).length-1;
  check(last>=6&&(Float)field(settingsLayout(view),"maxPageScroll")>0,"gallery has an additional row below the viewport");
  dragSettingsPage(view,.8f,.2f);
  check(settingsScreen(view)==14&&a.getSharedPreferences("dashboard_theme",0).getString("wallpaper_id","").isEmpty(),
        "dragging gallery does not select a wallpaper");
  tapEditorIndex(view,last);
  check(a.getSharedPreferences("dashboard_theme",0).getString("wallpaper_id","").equals("shell_test:color"),
        "a wallpaper in the scrolled grid can be applied");
 }
 static void shellCheck()throws Exception{
  fixture("received","js");Activity a=new Activity();LanguageSettings.save(a,"ko");
  a.getSharedPreferences("dashboard_theme",0).edit().putString("theme_id","shell_test").apply();
  a.getSharedPreferences("pit_vehicle_ui",0).edit().putInt("f1_order",1).apply();
  DashboardView view=create(a);
  com.veloster.dashboard.theme.ThemeSpec theme=(com.veloster.dashboard.theme.ThemeSpec)field(view,"activeTheme");
  check(theme.shell().left(),"v3 shell must load from asset files");
  check(((com.veloster.dashboard.view.DashboardPage.Menu)field(view,"pageMenu")).icons(),"left menu uses forced icon mode in the real renderer");
  menuNavigation(view,4);check(draw(view).texts.contains("PERFORMANCE"),"left performance navigation");
  rootSettings(view);String[] root=(String[])field(editor(view),"labels");
  check(root.length==5&&root[0].equals(UiText.t("UI 설정"))&&root[1].equals(UiText.t("페이지 설정"))&&root[2].equals(UiText.t("차량 설정"))&&root[3].equals(UiText.t("언어"))&&root[4].equals(UiText.t("진단")),"JS settings root exposes UI, page settings, vehicle settings, language and diagnostics");
  com.veloster.dashboard.view.SettingsPageRenderer.Layout rootLayout=settingsLayout(view);
  check((Integer)field(rootLayout,"rowPad")==12&&((Float)field(field(rootLayout,"back"),"width"))==120,
        "settings rows and header actions retain inner padding without adding an outer content inset");
  com.veloster.dashboard.view.DashboardPage.Bounds languageRow=settingsItemBounds(view,rootLayout,3);
  int languageHit=rootLayout.hit((com.veloster.dashboard.view.SettingsPageRenderer.Editor)editor(view),languageRow.atX(.25f),languageRow.atY(.5f));
  check(languageHit==3,"language row hit test uses its rendered bounds");
  tapEditorIndex(view,3);check((Integer)field(editor(view),"screen")==0,"language opens from settings root");
  settingsTap(view,70,88);settingsTap(view,150,158);check((Integer)field(editor(view),"screen")==9,"UI group opens from settings root");
  settingsTap(view,150,158);check((Integer)field(editor(view),"screen")==32,"theme settings group opens from UI settings");
  settingsTap(view,150,158);check((Integer)field(editor(view),"screen")==1,"theme row opens the theme picker");
  settingsTap(view,70,88);settingsTap(view,70,88);
  menuNavigation(view,1);check(((com.veloster.dashboard.view.DashboardPage.State)field(view,"pageState")).is(1),"left F1 navigation");
  boolean movedSpeed=false;for(android.graphics.Canvas.TextDraw command:draw(view).commands)if(command.text.equals("SPEED")&&command.deviceX>500&&Math.abs(command.size-16.8)<.01&&!command.type.bold)movedSpeed=true;
  check(movedSpeed,"configured speed component bounds and numeric font role are rendered");
  android.graphics.Canvas f1=draw(view);
  for(android.graphics.Canvas.TextDraw command:f1.commands)check(Math.abs(command.scaleX-command.scaleY)<0.001,"F1 glyphs must keep aspect ratio: "+command.text);
  check(f1.commands.stream().filter(t->t.text.equals("SPEED")).allMatch(t->Math.abs(t.scaleX-1)<0.001),"F1 reflows at native font scale");
  com.veloster.dashboard.view.DashboardPage.Content area=new com.veloster.dashboard.view.DashboardPage.Content(theme,"f1");
  com.veloster.dashboard.view.DashboardPage.Bounds speed=area.f1(theme,"speed");
  com.veloster.dashboard.view.DashboardPage.Content larger=new com.veloster.dashboard.view.DashboardPage.Content(theme,"f1",900,530);
  com.veloster.dashboard.view.DashboardPage.Bounds largerSpeed=larger.f1(theme,"speed");
  check(speed.x>500&&speed.right()<=area.x+area.width&&largerSpeed.width>speed.width&&largerSpeed.height>speed.height,
        "configured F1 components grow on both axes as the available area grows");
  tap(view,350,20);tap(view,720,20);check(!a.isFinishing(),"old top back target must not close left shell");check(((com.veloster.dashboard.view.DashboardPage.State)field(view,"pageState")).is(1),"old top navigation coordinates do not navigate");
  menuNavigation(view,0);draw(view);com.veloster.dashboard.view.overview.OverviewLayout overview=(com.veloster.dashboard.view.overview.OverviewLayout)field(view,"overviewLayout");
  check(overview.count()==4&&overview.signalAt(0)==7&&overview.signalAt(1)==2&&overview.signalAt(2)==0&&overview.signalAt(3)==34
        &&overview.widthAt(0)>overview.widthAt(1),"configured overview stays on one 5x4 screen and preserves order and spans");
  menuNavigation(view,2);check(((com.veloster.dashboard.view.DashboardPage.State)field(view,"pageState")).is(2),"left gauge navigation");
  draw(view);com.veloster.dashboard.view.gauge.GaugeLayout gauges=(com.veloster.dashboard.view.gauge.GaugeLayout)field(view,"gaugeLayout");
  com.veloster.dashboard.view.DashboardPage.Bounds firstGauge=gauges.card(0),secondGauge=gauges.card(1);
  float gapX=(firstGauge.right()+secondGauge.x)/2,gapY=firstGauge.atY(.5f);
  check(gauges.hit(gapX,gapY)<0,"configured spacing between gauge items is not a hit target");
  touch(view,0,gapX,gapY);waitForTimers();check(!(Boolean)field(view,"settingsVisible"),"gauge gap rejects long press");touch(view,1,gapX,gapY);
  pageHold(view,"gauges");check(settingsScreen(view)==20,"responsive gauge long press opens canvas editor");tapSettings(view,70,88);
  menuNavigation(view,3);check(((com.veloster.dashboard.view.DashboardPage.State)field(view,"pageState")).is(3),"left graph navigation");
  pageHold(view,"graphs");check(settingsScreen(view)==25,"responsive graph long press opens canvas editor");tapSettings(view,70,88);
  menuNavigation(view,1);
  com.veloster.dashboard.view.DashboardPage.Bounds toggle=area.footer(2);
  tapLogical(view,toggle.atX(.5f),toggle.atY(.5f));check((Boolean)field(view,"media"),"F1 footer artwork opens the common expanded panel");
  com.veloster.dashboard.view.DashboardPage.Regions split=viewRegions(view);
  com.veloster.dashboard.view.DashboardPage.Regions full=com.veloster.dashboard.view.DashboardPage.regions(split.displayWidth,split.displayHeight,(com.veloster.dashboard.theme.ThemeSpec)field(view,"activeTheme"));
  com.veloster.dashboard.theme.ThemeSpec active=(com.veloster.dashboard.theme.ThemeSpec)field(view,"activeTheme");
  float fixedNav=active.shell().left()?active.shell().width*split.scale:0;
  float expectedContent=fixedNav+(split.displayWidth-fixedNav-(split.media.x-split.contentWidth))*5f/7f;
  com.veloster.dashboard.vehicle.MediaState expandedTrack=(com.veloster.dashboard.vehicle.MediaState)field(view,"mediaState");
  boolean compactFooter=com.veloster.dashboard.view.MediaBar.footerVisible(split,(Integer)field(view,"mediaBarPolicy"),expandedTrack.snapshot(android.os.SystemClock.elapsedRealtime()));
  check(split.mediaPanelVisible&&!split.mediaEnabled&&split.contentWidth<split.displayWidth&&split.scale==full.scale
        &&split.logicalContentWidth<full.logicalContentWidth&&Math.abs(split.contentWidth-expectedContent)<.01f&&compactFooter,"compact player keeps the fixed menu, layout gap and 5:2 split while retaining the footer");
  for(int action=-1;action<=1;action++){
   float hx=-1,hy=-1;
   for(float py=split.media.y;py<split.media.bottom()&&hx<0;py+=2*split.scale)
    for(float px=split.media.x;px<split.media.right();px+=2*split.scale)
     if(com.veloster.dashboard.view.MediaBar.regionHit(active,split.media,px,py,split.mediaEnabled)==action){hx=px;hy=py;break;}
   check(hx>=0,"side media action hit region "+action);tap(view,hx,hy);waitForTimers();
  }
  check(com.veloster.dashboard.vehicle.MediaControl.previous==1&&com.veloster.dashboard.vehicle.MediaControl.toggles==1&&com.veloster.dashboard.vehicle.MediaControl.next==1,"side media previous, play and next actions");
  tapLogical(view,300,160);check((Boolean)field(view,"media"),"page content remains interactive beside the shared panel");
  float coverX=split.media.atX(.5f),coverY=split.media.atY(.25f);
  touch(view,0,coverX,coverY);touch(view,2,coverX,coverY+24);touch(view,1,coverX,coverY);
  check((Boolean)field(view,"media"),"dragging from the cover does not collapse the player");
  tap(view,coverX,coverY);
  check(!viewRegions(view).mediaPanelVisible,"tapping the expanded player cover closes the panel");
  java.lang.reflect.Field controls=DashboardView.class.getDeclaredField("mediaButtons");controls.setAccessible(true);
  controls.setBoolean(view,false);
  tapLogical(view,toggle.atX(.5f),toggle.atY(.5f));
  check(viewRegions(view).mediaPanelVisible,"the footer opens the player even with transport hidden");
  tap(view,coverX,coverY);
  check(!viewRegions(view).mediaPanelVisible,"the cover closes the player even with transport hidden");
  controls.setBoolean(view,true);
  check(com.veloster.dashboard.vehicle.MediaControl.previous==1&&com.veloster.dashboard.vehicle.MediaControl.toggles==1&&com.veloster.dashboard.vehicle.MediaControl.next==1,"the cover tap sends no transport command");
  menuNavigation(view,0);menuNavigation(view,0);
  check(((com.veloster.dashboard.view.DashboardPage.State)field(view,"pageState")).is(0)&&!draw(view).texts.contains(UiText.t("HUD · 내비")),"left overview button stays on overview");
  LanguageSettings.save(a,"en");rootSettings(view);android.graphics.Canvas englishRoot=draw(view);
  check(englishRoot.texts.contains(UiText.t("언어")),"English settings remains reachable");
  settingsTap(view,150,158);com.veloster.dashboard.theme.ThemeTextMetrics.setEnabled(true);android.graphics.Canvas english=draw(view);
  android.graphics.Canvas.TextDraw label=null,value=null;for(android.graphics.Canvas.TextDraw command:english.commands){if(command.text.equals(UiText.t("테마"))&&command.y>60)label=command;if(command.text.startsWith("Very long theme"))value=command;}
  check(label!=null&&value!=null&&value.x>=label.x+label.width+15.5f,"long theme name fits beside settings label");
  Float observed=com.veloster.dashboard.theme.ThemeTextMetrics.lastDrawn("settings.ui.row.theme.value");
  check(observed!=null&&Math.abs(observed-value.size)<.001f&&value.size<16,"observed setting size matches fitted canvas text");
  menuNavigation(view,1);draw(view);
  check(com.veloster.dashboard.theme.ThemeTextMetrics.lastDrawn("settings.ui.row.theme.value")==null,"frame change clears old text metrics");
  com.veloster.dashboard.theme.ThemeTextMetrics.setEnabled(false);
  view.setSize(400,240);menuNavigation(view,4);check(draw(view).texts.contains("PERFORMANCE"),"scaled viewport navigation");
  menuNavigation(view,8);check(a.isFinishing(),"left back action reaches real activity close");
  for(String vehicle:new String[]{"js","js_n","pd"}){
   fixture("received",vehicle);Activity other=new Activity();other.getSharedPreferences("dashboard_theme",0).edit().putString("theme_id","shell_test").apply();
   DashboardView screen=create(other);draw(screen);tap(screen,514,468);draw(screen);menuNavigation(screen,1);draw(screen);
   for(int[] size:new int[][]{{800,480},{800,425},{400,240},{1920,720}}){
    screen.setSize(size[0],size[1]);
    float scale=com.veloster.dashboard.view.DashboardPage.screenScale(size[0],size[1]);
    float left=com.veloster.dashboard.view.DashboardPage.screenLeft(size[0],size[1]);
    for(int[] nav:new int[][]{{77,4},{122,0},{167,1},{212,2},{257,3},{302,6}}){
      menuNavigation(screen,nav[1]);android.graphics.Canvas frame=draw(screen);
      for(android.graphics.Canvas.TextDraw command:frame.commands)check(Math.abs(command.scaleX-command.scaleY)<0.001,"all pages keep glyph aspect at "+size[0]+"x"+size[1]+": "+command.text);
    }
    menuNavigation(screen,4);check(draw(screen).texts.contains("PERFORMANCE"),"resized profile navigation "+vehicle);
   }
  }
  menuCheck();positionCheck();dockCheck();
  System.out.println("PASS production left shell navigation and transformed touch");
 }
 static void topMenuControlCheck()throws Exception{
  Activity a=new Activity();LanguageSettings.save(a,"ko");DashboardView view=create(a);
  com.veloster.dashboard.theme.ThemeCatalog catalog=(com.veloster.dashboard.theme.ThemeCatalog)field(view,"themeCatalog");
  com.veloster.dashboard.theme.ThemeSpec theme=catalog.find("top_menu_controls");
  check(theme!=null,"top-menu controls fixture loads");
  com.veloster.dashboard.view.DashboardPage.Menu menu=new com.veloster.dashboard.view.DashboardPage.Menu();menu.icons(true);
  com.veloster.dashboard.view.DashboardPage.Bounds button=com.veloster.dashboard.view.DashboardPage.navigationBounds(theme,menu,com.veloster.dashboard.view.DashboardPage.PERFORMANCE);
  com.veloster.dashboard.view.DashboardPage.Bounds clock=com.veloster.dashboard.view.DashboardPage.navigationBounds(theme,menu,com.veloster.dashboard.view.DashboardPage.CLOCK);
  check(theme.shell().topMenuButtonMargin.top==3&&theme.shell().topMenuButtonMargin.right==5
        &&theme.shell().topMenuButtonMargin.bottom==4&&theme.shell().topMenuButtonMargin.left==7
        &&"end".equals(theme.shell().topMenuContentAlignment)&&"start".equals(theme.shell().topMenuClockPosition),
        "top-menu margins, content alignment and clock position load from layout settings");
  check(Math.abs(button.x-20.74f)<.01f&&button.y==13&&Math.abs(button.width-72.52f)<.01f&&button.height==27
        &&Math.abs(com.veloster.dashboard.view.DashboardPage.topMenuContentX(theme,button)-85.26f)<.01f
        &&Math.abs(clock.x-615.6f)<.01f&&clock.y==10&&Math.abs(clock.width-66.64f)<.01f&&clock.height==34,
        "top-menu control settings update button bounds while retaining the clock slot: button="+button.x+","+button.y+","+button.width+","+button.height+" clock="+clock.x+","+clock.y+","+clock.width+","+clock.height+" contentX="+com.veloster.dashboard.view.DashboardPage.topMenuContentX(theme,button));
  System.out.println("PASS top-menu margins, content alignment and clock position");
 }
 static void layoutPaddingCheck()throws Exception{
  Activity a=new Activity();LanguageSettings.save(a,"ko");
  a.getSharedPreferences("dashboard_theme",0).edit().putString("theme_id","f1_2_optics").apply();
  DashboardView view=create(a);com.veloster.dashboard.theme.ThemeSpec theme=(com.veloster.dashboard.theme.ThemeSpec)field(view,"activeTheme");
  com.veloster.dashboard.view.DashboardPage.Regions regions=com.veloster.dashboard.view.DashboardPage.regions(800,480,theme);
  com.veloster.dashboard.view.DashboardPage.Content content=new com.veloster.dashboard.view.DashboardPage.Content(theme,"f1",regions,false);
  com.veloster.dashboard.view.DashboardPage.Bounds dock=com.veloster.dashboard.view.DashboardPage.leftMenuBounds(theme);
  check(theme.layoutSpacing().padding==16&&regions.content.x==16&&regions.content.y==16
        &&theme.shell().width==64&&theme.shell().top==8&&theme.shell().bottom==8
        &&content.x==88&&content.y==16&&content.x+content.width==784&&content.y+content.height==464,
        "Liquid Glass applies 16-unit outer layout padding and keeps left-menu content inset");
  check(dock.x==16&&dock.y==16&&dock.width==64&&dock.height==448,
        "Liquid Glass left-menu surface fills its fixed padded layout region");
  check(com.veloster.dashboard.view.DashboardPage.navigationBounds(theme,
        (com.veloster.dashboard.view.DashboardPage.Menu)field(view,"pageMenu"),com.veloster.dashboard.view.DashboardPage.CLOCK).x==16,
        "Liquid Glass left navigation shares the outer layout inset");
  draw(view);com.veloster.dashboard.view.overview.OverviewLayout overview=(com.veloster.dashboard.view.overview.OverviewLayout)field(view,"overviewLayout");
  check(overview.leftAt(0)==88&&overview.topAt(0)==16,"Liquid Glass Overview grid follows the padded dock and inherited 8-unit region gap");
  com.veloster.dashboard.theme.ThemeCatalog catalog=(com.veloster.dashboard.theme.ThemeCatalog)field(view,"themeCatalog");
  com.veloster.dashboard.theme.ThemeSpec horizontalPadding=catalog.find("left_padding_dock");
  check(horizontalPadding!=null,"left-padding dock fixture loads");
  com.veloster.dashboard.view.DashboardPage.Bounds paddedMenu=com.veloster.dashboard.view.DashboardPage.leftMenuBounds(horizontalPadding);
  com.veloster.dashboard.view.DashboardPage.Bounds paddedClock=com.veloster.dashboard.view.DashboardPage.navigationBounds(horizontalPadding,
        (com.veloster.dashboard.view.DashboardPage.Menu)field(view,"pageMenu"),com.veloster.dashboard.view.DashboardPage.CLOCK);
  check(horizontalPadding.shell().left==20&&horizontalPadding.shell().right==8
        &&com.veloster.dashboard.view.DashboardPage.shellWidth(horizontalPadding)==36
        &&paddedMenu.x==dock.x&&paddedMenu.y==dock.y&&paddedMenu.width==dock.width&&paddedMenu.height==dock.height
        &&paddedClock.x==36&&paddedClock.width==36,
        "increasing horizontal menu padding reduces content width but leaves the dock background full width");
  a.getSharedPreferences("dashboard_theme",0).edit().putString("theme_id","left_padding_dock").apply();
  android.graphics.Canvas dockFrame=draw(create(a));
  a.getSharedPreferences("dashboard_theme",0).edit().putString("theme_id","left_padding_buttons").apply();
  android.graphics.Canvas buttonFrame=draw(create(a));
  check(dockFrame.pixel(18,200)!=buttonFrame.pixel(18,200),
        "dock appearance paints the full left-menu background outside the padded content");
  a.getSharedPreferences("dashboard_theme",0).edit().putInt("menu_position",com.veloster.dashboard.theme.ThemeSpec.MENU_TOP).apply();
  view=create(a);theme=(com.veloster.dashboard.theme.ThemeSpec)field(view,"activeTheme");
  regions=com.veloster.dashboard.view.DashboardPage.regions(800,480,theme);
  check(regions.topMenu.x==16&&regions.topMenu.y==16&&regions.topMenu.width==768
        &&regions.content.y==regions.topMenu.y+regions.topMenu.height+theme.layoutSpacing().vertical,
        "Liquid Glass top navigation shares the outer layout inset and region gap");
 }
 static void f1MenuCheck()throws Exception{
  fixture("received","js");Activity a=new Activity();LanguageSettings.save(a,"ko");
  a.getSharedPreferences("dashboard_theme",0).edit().putString("theme_id","f1_2_flat").apply();
  DashboardView view=create(a);com.veloster.dashboard.theme.ThemeSpec theme=(com.veloster.dashboard.theme.ThemeSpec)field(view,"activeTheme");
  check(theme.shell().width==64&&theme.shell().left(),"F1-2 uses the shared 64px left menu");
  com.veloster.dashboard.view.DashboardPage.Bounds bounds=com.veloster.dashboard.view.DashboardPage.navigationBounds(theme,
   (com.veloster.dashboard.view.DashboardPage.Menu)field(view,"pageMenu"),0);
  check(Math.abs(bounds.x+bounds.width/2-(theme.layoutSpacing().horizontalPadding+theme.shell().width/2))<.01&&Math.abs(bounds.width-bounds.height)<.01,
    "F1-2 left menu buttons remain square and centered within the padded shell");
  android.graphics.Canvas menu=new android.graphics.Canvas(80,100);
  new com.veloster.dashboard.theme.ThemeSurface().navigationButton(menu,theme,null,new android.graphics.Paint(3),"Overview",bounds.x,5,bounds.width,bounds.height,true,theme.accent);
  com.veloster.dashboard.theme.ThemeCatalog catalog=(com.veloster.dashboard.theme.ThemeCatalog)field(view,"themeCatalog");
  android.graphics.Canvas circularMenu=new android.graphics.Canvas(80,100);
  new com.veloster.dashboard.theme.ThemeSurface().navigationButton(circularMenu,catalog.find("circle_glass"),null,new android.graphics.Paint(3),"Overview",bounds.x,5,bounds.width,bounds.height,true,theme.accent);
  int cornerDifferences=0;for(int y=5;y<5+bounds.height/3;y++)for(int x=(int)bounds.x;x<bounds.x+bounds.width/3;x++)
   if(menu.pixel(x,y)!=circularMenu.pixel(x,y))cornerDifferences++;
  check(cornerDifferences>0,"F1-2 squircle button differs from circular corner treatment");
  check((menu.pixel(Math.round(bounds.atX(.5f)),Math.round(5+bounds.height*.5f))>>>24)!=0,"F1-2 button paints its center");
  check((menu.pixel(Math.round(bounds.atX(.5f)),Math.round(5+bounds.height+4))>>>24)==0,"flat menu casts no shadow");

  a.getSharedPreferences("dashboard_theme",0).edit().putInt("menu_position",1).apply();
  view=create(a);
  theme=(com.veloster.dashboard.theme.ThemeSpec)field(view,"activeTheme");
  check(!theme.shell().left(),"F1-2 accepts the top menu override");
  com.veloster.dashboard.view.DashboardPage.Regions regions=com.veloster.dashboard.view.DashboardPage.regions(800,480,theme);
  check(regions.topMenu.height==theme.shell().topMenuHeight()&&regions.content.y==regions.topMenu.y+regions.topMenu.height+theme.layoutSpacing().vertical,
    "top menu uses its row height and the shared vertical layout gap");
  bounds=com.veloster.dashboard.view.DashboardPage.navigationBounds(theme,
   (com.veloster.dashboard.view.DashboardPage.Menu)field(view,"pageMenu"),com.veloster.dashboard.view.DashboardPage.PERFORMANCE,regions.logicalDisplayWidth);
  tap(view,bounds.atX(.5f),bounds.atY(.5f));
  check(draw(view).texts.contains("PERFORMANCE"),"padded top menu accepts a touch inside its button");
 }
'''


class ThemeV3ShellTests(unittest.TestCase):
    def test_real_dashboard_view_and_assets(self):
        with tempfile.TemporaryDirectory(prefix='theme-v3-shell-') as folder:
            root = Path(folder)
            assets = root / 'assets'
            shutil.copytree(ROOT / 'themes/assets', assets)
            catalog = assets / 'themes/catalog.json'
            data = json.loads(catalog.read_text())
            data['schemaVersion'] = 3
            corner_controls = {
                'square_glass': {'frame': {'cornerRadius': 1}},
                'circle_glass': {'frame': {'cornerShape': 'circle'}},
                'alias_glass': {'frame': {'cornerShape': 'sqircle'}},
                'top_menu_controls': {'navigationPosition': 'top', 'sideMenuBar': {'appearance': 'buttons'}, 'topMenuBar': {
                    'padding': {'top': 2, 'right': 4, 'bottom': 2, 'left': 6},
                    'buttonMargin': {'top': 3, 'right': 5, 'bottom': 4, 'left': 7},
                    'contentAlignment': 'end', 'clockPosition': 'start'}},
                'left_padding_dock': {'frame': {'padding': {'horizontal': 16, 'vertical': 16}},
                    'sideMenuBar': {'width': 64, 'padding': {'left': 20, 'right': 8, 'vertical': 12}, 'appearance': 'dock'}},
                'left_padding_buttons': {'frame': {'padding': {'horizontal': 16, 'vertical': 16}},
                    'sideMenuBar': {'width': 64, 'padding': {'left': 20, 'right': 8, 'vertical': 12}, 'appearance': 'buttons'}},
            }
            data['themeIds'].extend(['duplicate_overview', 'shell_test', *corner_controls])
            catalog.write_text(json.dumps(data))
            draft = assets / 'themes/shell_test'
            (draft / 'layouts').mkdir(parents=True)
            for theme_id, shell in corner_controls.items():
                control = assets / 'themes' / theme_id
                control.mkdir()
                (control / 'manifest.json').write_text(json.dumps({'schemaVersion': 3, 'id': theme_id,
                    'displayName': theme_id.replace('_', ' ').title(), 'extends': 'f1_2', 'files': {'shell': 'shell.json'}}))
                (control / 'shell.json').write_text(json.dumps({'shell': shell}))
            (draft / 'manifest.json').write_text(json.dumps({'schemaVersion': 3, 'id': 'shell_test', 'displayName': 'Very long theme name for settings row and fitting behavior test', 'extends': 'original', 'files': {'fonts': 'fonts.json', 'shell': 'layouts/shell.json', 'f1': 'layouts/f1.json', 'overview': 'layouts/overview.json', 'gauges': 'layouts/gauges.json'}}))
            (draft / 'fonts.json').write_text(json.dumps({'typography': {'gearSize': 200}, 'textStyles': {'common': {'sizeScale': 120}}}))
            (draft / 'layouts/shell.json').write_text(json.dumps({'shell': {'navigationPosition': 'left', 'frame': {'padding': 0, 'gap': {'horizontal': 0, 'vertical': 0}}, 'sideMenuBar': {'alignment': 'center', 'width': 160, 'gap': 5, 'itemGap': 5, 'buttonHeight': 40}}}))
            (draft / 'layouts/gauges.json').write_text(json.dumps({'viewport': {'alignment': 'end'}}))
            bounds = {'shift': (18, 60, 764, 48), 'gear': (294, 120, 212, 247), 'speed': (524, 120, 258, 158), 'boost': (524, 278, 258, 89), 'rpm': (18, 120, 258, 158), 'temperatures': (18, 278, 258, 89), 'pedal': (18, 377, 376, 57), 'brake': (406, 377, 376, 57)}
            f1 = {key: dict(zip(('x', 'y', 'width', 'height'), value)) for key, value in bounds.items()}
            f1['speed'].update({'colorRole': 'accent', 'alignment': 'center'})
            (draft / 'layouts/f1.json').write_text(json.dumps({'f1': f1}))
            cards = [dict(zip(('id', 'source', 'column', 'row', 'columnSpan', 'rowSpan'), card)) for card in [('speed', 7, 0, 0, 2, 1), ('temp', 2, 2, 0, 1, 1), ('rpm', 0, 3, 0, 1, 1), ('fuel', 34, 4, 0, 1, 1)]]
            (draft / 'layouts/overview.json').write_text(json.dumps({'overview': {'grid': {'columns': 5, 'rows': 4, 'itemGapX': 8, 'itemGapY': 0}, 'cards': cards}}))
            duplicate = assets / 'themes/duplicate_overview'
            duplicate.mkdir()
            (duplicate / 'manifest.json').write_text(json.dumps({'schemaVersion': 3, 'id': 'duplicate_overview', 'displayName': 'Duplicate overview', 'extends': 'shell_test', 'files': {'overview': 'overview.json'}}))
            (duplicate / 'overview.json').write_text(json.dumps({'overview': {'grid': {'columns': 5, 'rows': 4, 'itemGapX': 8, 'itemGapY': 0}, 'cards': [dict(id='speed_a', source=7, column=0, row=0, columnSpan=1, rowSpan=1), dict(id='speed_b', source=7, column=1, row=0, columnSpan=1, rowSpan=1)]}}))
            original = runtime.STUBS['DashboardDesktop.java']
            media_control = runtime.STUBS['com/veloster/dashboard/vehicle/MediaControl.java']
            try:
                runtime.STUBS['com/veloster/dashboard/vehicle/MediaControl.java'] = '''package com.veloster.dashboard.vehicle;
public class MediaControl {public static volatile int previous,next,toggles;
 public static boolean toggle(android.content.Context c,int mode,int state){toggles++;return true;}
 public static boolean step(android.content.Context c,boolean forward,int mode){if(forward)next++;else previous++;return true;}}
'''
                runtime.STUBS['DashboardDesktop.java'] = original.replace(' public static void main(String[] args)throws Exception{', CHECK + '''
 public static void main(String[] args)throws Exception{
  if(args.length>0&&args[0].equals("--stable-readout-check")){SwingUtilities.invokeAndWait(()->{try{stableReadouts();}catch(Exception e){throw new RuntimeException(e);}});return;}
  if(args.length>0&&args[0].equals("--shell-check")){SwingUtilities.invokeAndWait(()->{try{topMenuControlCheck();menuStyleCheck();layoutPaddingCheck();System.out.println("PASS theme-specific menu defaults and overrides");dockCheck();System.out.println("PASS Liquid Glass theme-default left dock and overrides");settingsScrollCheck();System.out.println("PASS separate settings lists and page-level scrolling");shellCheck();f1MenuCheck();screenCornerCheck();overviewDuplicateSelectionCheck();overviewLegacyMigrationCheck();}catch(Exception e){throw new RuntimeException(e);}});return;}
  if(args.length>0&&args[0].equals("--wrong-face-injection-check")){SwingUtilities.invokeAndWait(()->{try{wrongFaceInjectionCheck();System.out.println("PASS F1 speed/general wrong-face injection checks");}catch(Exception e){throw new RuntimeException(e);}});return;}
  if(args.length>0&&args[0].equals("--text-id-check")){SwingUtilities.invokeAndWait(()->{try{textIdentityCoverage();}catch(Exception e){throw new RuntimeException(e);}});return;}
  if(args.length>0&&args[0].equals("--identity-contract-check")){SwingUtilities.invokeAndWait(()->{try{identityContractCoverage();System.out.println("PASS overview, graph and gauge ID contracts for js/js_n/pd");}catch(Exception e){throw new RuntimeException(e);}});return;}

''', 1)
                java, classes = runtime.compile_runtime(folder)
            finally:
                runtime.STUBS['DashboardDesktop.java'] = original
                runtime.STUBS['com/veloster/dashboard/vehicle/MediaControl.java'] = media_control
            result = subprocess.run([java, '-Djava.awt.headless=true', '-Ddashboard.assets=' + str(assets), '-cp', str(classes), 'DashboardDesktop', '--stable-readout-check'], capture_output=True, text=True, timeout=30)
            self.assertEqual(result.returncode, 0, result.stderr + '\n' + result.stdout[-4000:])
            result = subprocess.run([java, '-Djava.awt.headless=true', '-Ddashboard.assets=' + str(assets), '-cp', str(classes), 'DashboardDesktop', '--shell-check'], capture_output=True, text=True, timeout=30)
            self.assertEqual(result.returncode, 0, result.stderr + '\n' + result.stdout[-4000:])
            self.assertIn('PASS production left shell', result.stdout)
            result = subprocess.run([java, '-Djava.awt.headless=true', '-Ddashboard.assets=' + str(assets), '-cp', str(classes), 'DashboardDesktop', '--identity-contract-check'], capture_output=True, text=True, timeout=30)
            self.assertEqual(result.returncode, 0, result.stderr + '\n' + result.stdout[-4000:])
            self.assertIn('PASS overview, graph and gauge ID contracts', result.stdout)

            result = subprocess.run([java, '-Djava.awt.headless=true', '-Ddashboard.assets=' + str(assets), '-cp', str(classes), 'DashboardDesktop', '--wrong-face-injection-check'], capture_output=True, text=True, timeout=30)
            self.assertEqual(result.returncode, 0, result.stderr + '\n' + result.stdout[-4000:])
            self.assertIn('PASS F1 speed/general wrong-face injection checks', result.stdout)

            result = subprocess.run([java, '-Djava.awt.headless=true', '-Ddashboard.assets=' + str(assets), '-cp', str(classes), 'DashboardDesktop', '--text-id-check'], capture_output=True, text=True, timeout=90)
            self.assertEqual(result.returncode, 0, result.stderr + '\n' + result.stdout[-4000:])
            model = LayoutEditorModel(assets, root / 'editor-assets')
            inspection = {parts[1]: json.loads(parts[2]) for line in result.stdout.splitlines()
                          if line.startswith('INSPECT\t') for parts in [line.split('\t', 2)]}
            self.assertEqual(set(inspection), {'original', 'f1_2', 'duplicate_overview'})
            model.inspect = lambda theme: inspection[theme]
            exposed = {}
            def collect(node):
                path = node['path']
                if len(path) == 4 and path[:3] == ['$fonts', 'textStyles', 'elements']:
                    yield path[3]
                for child in node['children']:
                    yield from collect(child)
            for theme in ('original', 'f1_2', 'duplicate_overview'):
                for role in ('shell', 'overview', 'f1', 'gauges', 'graphs', 'performance', 'settings', 'diagnostics'):
                    model.load(theme, role)
                    document = json.loads(base64.b64decode(_document(model).split('\t')[4]))
                    exposed[theme, role] = set(collect(document))
            observed = [line.split('\t') for line in result.stdout.splitlines() if line.startswith('TEXT_ID\t')]
            self.assertGreater(len(observed), 100)
            observed_ids = {(theme, role, identity) for _, theme, role, identity in observed if theme in inspection}
            for expected in (('original', 'f1', 'f1.speed.value'),
                             ('original', 'gauges', 'gauges.instance.gauge_12.value'),
                             ('original', 'overview', 'shell.media.transport.play'),
                             ('original', 'diagnostics', 'diagnostics.lighting.switch.state.title'),
                             ('duplicate_overview', 'overview', 'overview.instance.speed_a.value.front_left')):
                self.assertIn(expected, observed_ids, 'Expected dynamic rendering branch was not exercised')
            missing = set()
            for theme, role, identity in observed_ids:
                owner = 'shell' if identity.startswith('shell.') else role
                if identity not in exposed[theme, owner]:
                    missing.add((theme, owner, identity))
            self.assertFalse(missing, 'Rendered IDs missing from editor: ' + repr(sorted(missing)))


if __name__ == '__main__':
    unittest.main()
