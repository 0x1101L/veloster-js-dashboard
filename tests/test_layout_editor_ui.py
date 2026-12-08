"""Navigation, live settings, and panel sizing in the Dashboard editor."""
import subprocess
import tempfile
import unittest
import shutil
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
import sys
sys.path.insert(0, str(ROOT / "tools"))
from dashboard_runtime import compile_runtime


HARNESS = r"""
import android.app.Activity;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.io.*;
import java.lang.reflect.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.swing.*;
import javax.swing.plaf.basic.BasicSplitPaneUI;
import com.veloster.dashboard.theme.ThemeCatalog;
import com.veloster.dashboard.theme.ThemeSpec;
import com.veloster.dashboard.view.DashboardView;
import com.veloster.i18n.LanguageSettings;
import com.veloster.i18n.UiText;

public class LayoutEditorResizeCheck {
 static void layout(Container c){c.doLayout();for(Component x:c.getComponents())if(x instanceof Container)layout((Container)x);}
 static Object read(LayoutEditorUi ui,String field)throws Exception{
  Field f=LayoutEditorUi.class.getDeclaredField(field);f.setAccessible(true);return f.get(ui);
 }
 static JButton button(Container root,String name){
  for(Component x:root.getComponents()){
   if(x instanceof JButton&&name.equals(x.getAccessibleContext().getAccessibleName()))return (JButton)x;
   if(x instanceof Container){JButton found=button((Container)x,name);if(found!=null)return found;}
  }return null;
 }
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 interface Task {void run()throws Exception;}
 static void edt(Task task)throws Exception{
  SwingUtilities.invokeAndWait(()->{try{task.run();}catch(Exception e){throw new RuntimeException(e);}});
 }
 static void size(LayoutEditorUi ui,int width)throws Exception{
  edt(()->{ui.panel().setSize(width,640);layout(ui.panel());});
  edt(()->layout(ui.panel()));
 }
 static LayoutEditorUi editor;
 static DashboardView view;
 static int refreshRequests;
 static boolean deferredCloseInvoked;
 static String encode(String value){return Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));}
 static void document(String role)throws Exception{
  editor.handle("LAYOUT_EDITOR_DOC\t"+encode("f1_2")+"\t"+encode(role)+"\t"+encode("theme.json")+"\t"
      +encode("{\"path\":[],\"kind\":\"object\",\"children\":[]}")+"\t0");
  edt(()->{});
 }
 static void expectLoad(String role, Runnable action)throws Exception{
  ByteArrayOutputStream output=new ByteArrayOutputStream();PrintStream previous=System.out;
  try{System.setOut(new PrintStream(output));edt(action::run);}
  finally{System.setOut(previous);}
  check(output.toString().trim().equals("LAYOUT_EDITOR\tload\t"+encode("f1_2")+"\t"+encode(role)),
    "expected one load request for "+role+": "+output);
  document(role);
 }
 static void checkItems(JComboBox<?> box,String... expected){
  String[] actual=new String[box.getItemCount()];
  for(int i=0;i<actual.length;i++)actual[i]=box.getItemAt(i).toString();
  check(Arrays.equals(expected,actual),"unexpected menu: "+Arrays.toString(actual));
 }
 static void navigation()throws Exception{
  JComboBox<?> areas=(JComboBox<?>)read(editor,"areas"),docs=(JComboBox<?>)read(editor,"documents");
  edt(()->{
   checkItems(areas,"페이지","테마 설정");
   checkItems(docs,"전체 조망","F1","게이지","그래프","퍼포먼스","설정 페이지","진단");
  });
  expectLoad("settings",()->docs.setSelectedIndex(5));
  edt(()->check(DashboardDesktop.settingsScreen(view)==-1
      &&DashboardDesktop.draw(view).texts.contains(UiText.t("UI 설정")),"settings opens real root page"));
  expectLoad("shell",()->areas.setSelectedIndex(1));
  edt(()->checkItems(docs,"화면 틀","색상","글꼴","공통 표면·외형"));
  expectLoad("fonts",()->docs.setSelectedIndex(2));
  expectLoad("settings",()->areas.setSelectedIndex(0));
  expectLoad("fonts",()->areas.setSelectedIndex(1));
  edt(()->{
   button(editor.panel(),"앱 테마 설정").doClick();
   check(DashboardDesktop.draw(view).texts.contains(UiText.t("배경화면")),"app theme settings did not render");
   DashboardDesktop.tapEditorLabel(view,UiText.t("테마"));
   check(DashboardDesktop.settingsScreen(view)==1,"theme settings row did not receive real canvas touch");
   check(docs.getSelectedItem().toString().equals("글꼴"),"app settings changed the selected theme document");
  });
 }
 static void liveThemeRefresh(Activity activity)throws Exception{
  edt(()->{
   DashboardDesktop.openThemeSettings(view);
   Object settings=DashboardDesktop.field(view,"settingsEditor");
   int screen=DashboardDesktop.settingsScreen(view);
   Field scroll=settings.getClass().getDeclaredField("pageScrollY");
   scroll.setAccessible(true);scroll.setFloat(settings,20f);
   ThemeCatalog catalog=ThemeCatalog.load(activity);
   DashboardDesktop.refreshEditorTheme(activity,view,catalog,"f1_2_optics",true,"");
   ThemeSpec active=(ThemeSpec)DashboardDesktop.field(view,"activeTheme");
   check(active.id.equals("f1_2_optics")&&active.shell().width==64,"live view did not receive theme geometry");
   check(DashboardDesktop.settingsScreen(view)==screen&&scroll.getFloat(settings)==20f,
       "theme change reset the settings screen or its scroll position");
  });
 }
 static void verifyWidths(LayoutEditorUi ui,JSplitPane outer,JSplitPane inner)throws Exception{
    int width=ui.panel().getWidth();
    check(outer.getLeftComponent().getWidth()>=184,"structure panel clipped at "+width);
    check(inner.getLeftComponent().getWidth()>=480,"preview canvas clipped at "+width);
    check(inner.getRightComponent().getWidth()>=330,"property panel clipped at "+width);
    JButton theme=button(ui.panel(),"앱 테마 설정"),refresh=button(ui.panel(),"소스 새로고침"),capture=button(ui.panel(),"캔버스 캡처");
    check(theme.getWidth()==theme.getPreferredSize().width&&refresh.getWidth()==refresh.getPreferredSize().width
        &&capture.getWidth()==capture.getPreferredSize().width,
        "canvas actions clipped at "+width);
    JButton options=button(ui.panel(),"보기 옵션 ▾");
    int optionsEnd=SwingUtilities.convertPoint(options,options.getWidth(),0,ui.panel()).x;
    int themeStart=SwingUtilities.convertPoint(theme,0,0,ui.panel()).x;
    check(optionsEnd<themeStart,"canvas options overlap at "+width);
 }
 static void dragDivider(JSplitPane split,int delta){
  Component divider=((BasicSplitPaneUI)split.getUI()).getDivider();
  int x=divider.getWidth()/2,y=divider.getHeight()/2;
  long time=System.currentTimeMillis();
  divider.dispatchEvent(new MouseEvent(divider,MouseEvent.MOUSE_PRESSED,time,MouseEvent.BUTTON1_DOWN_MASK,
      x,y,1,false,MouseEvent.BUTTON1));
  divider.dispatchEvent(new MouseEvent(divider,MouseEvent.MOUSE_DRAGGED,time,MouseEvent.BUTTON1_DOWN_MASK,
      x+delta,y,0,false,MouseEvent.NOBUTTON));
  divider.dispatchEvent(new MouseEvent(divider,MouseEvent.MOUSE_RELEASED,time,0,x+delta,y,1,false,MouseEvent.BUTTON1));
 }
 static void resize()throws Exception{
  JSplitPane outer=(JSplitPane)read(editor,"workspaceSplit"),inner=(JSplitPane)read(editor,"canvasSplit");
  for(int width:new int[]{1040,1180,1360,1760}){
   size(editor,width);
   edt(()->verifyWidths(editor,outer,inner));
  }
  edt(()->dragDivider(outer,40));
  edt(()->{
   check(outer.getLeftComponent().getWidth()==260,"outline divider position did not apply");
   dragDivider(inner,-40);
  });
  edt(()->{
   check(inner.getRightComponent().getWidth()==420,"inspector divider position did not apply");
   verifyWidths(editor,outer,inner);
  });
  size(editor,1040);
  edt(()->verifyWidths(editor,outer,inner));
  size(editor,1360);
  edt(()->check(outer.getLeftComponent().getWidth()==260&&inner.getRightComponent().getWidth()==420,
    "preferred widths were lost when the window narrowed"));
 }
 static LayoutEditorUi makeEditor(Activity activity){
  return new LayoutEditorUi(view,new WidgetStudioPanel(),new JComboBox<>(new String[]{"JS"}),
     new JComboBox<>(new String[]{"received"}),()->{},()->{try{DashboardDesktop.openThemeSettings(view);}
     catch(Exception e){throw new RuntimeException(e);}},()->{},()->refreshRequests++,activity.getSharedPreferences("test-layout-panels",0),
     activity.getSharedPreferences("test-layout-panels",0).getString("active_theme","f1_2"),
     activity.getSharedPreferences("test-layout-panels",0).getString("active_role","overview"),
     (theme,follow,role)->{try{DashboardDesktop.editorPage(view,role);return "800 × 480";}
     catch(Exception e){throw new RuntimeException(e);}});
 }
 static void observedSize()throws Exception{
  Class<?> node=Class.forName("LayoutEditorUi$Node");
  Constructor<?> ctor=node.getDeclaredConstructor(Map.class,boolean.class);ctor.setAccessible(true);
  Method add=LayoutEditorUi.class.getDeclaredMethod("addProperty",node);add.setAccessible(true);
  com.veloster.dashboard.theme.ThemeTextMetrics.setEnabled(true);
  for(boolean prefixed:new boolean[]{false,true}){
   java.util.List<Object> path=new ArrayList<>();if(prefixed)path.add("$fonts");
   path.addAll(Arrays.asList("textStyles","elements","f1.speed.value","sizeScale"));
   Map<String,Object> data=new HashMap<>();data.put("path",path);data.put("kind","integer");
   data.put("children",Collections.emptyList());data.put("value",100);
   edt(()->{
    ((Map<?,?>)read(editor,"observedTextSizes")).clear();
    com.veloster.dashboard.theme.ThemeTextMetrics.beginFrame();add.invoke(editor,ctor.newInstance(data,false));
    Map<?,?> labels=(Map<?,?>)read(editor,"observedTextSizes");check(labels.size()==1,"size label missing for "+path);
    JLabel label=(JLabel)labels.keySet().iterator().next();check(label.getText().contains("렌더되지 않음"),"missing state not shown");
    com.veloster.dashboard.theme.ThemeTextMetrics.record("f1.speed.value",17.5f);editor.refreshObservedTextSize();
    check(label.getText().contains("17.5"),"observed size not shown");
    com.veloster.dashboard.theme.ThemeTextMetrics.beginFrame();editor.refreshObservedTextSize();
    check(label.getText().contains("렌더되지 않음"),"stale size retained");
   });
  }
  com.veloster.dashboard.theme.ThemeTextMetrics.setEnabled(false);
 }
 public static void main(String[] args)throws Exception{
  Activity activity=new Activity();
  edt(()->{
   DashboardPreviewUi.installLookAndFeel();
   LanguageSettings.init(activity);
   LanguageSettings.save(activity,"ko");
   com.veloster.dashboard.view.widget.WidgetEngineFlags.setEngineMode("legacy");
   view=DashboardDesktop.create(activity);
   check(DashboardDesktop.draw(view).image().getWidth()==800,"legacy pre-render frame");
   com.veloster.dashboard.view.widget.WidgetEngineFlags.setEngineMode("widget_canvas");
   DashboardView newEngineView=DashboardDesktop.create(activity);
   check(DashboardDesktop.draw(newEngineView).image().getWidth()==800,"widget canvas pre-render frame");
   check(LayoutEditorUi.engineName("legacy").equals("기존 엔진")&&LayoutEditorUi.engineName("widget_canvas").equals("새 엔진"),"engine labels");
   JComboBox<String> engines=new JComboBox<>(new String[]{"legacy","widget_canvas"});
   engines.addActionListener(e->com.veloster.dashboard.view.widget.WidgetEngineFlags.setEngineMode((String)engines.getSelectedItem()));
   LayoutEditorUi engineEditor=new LayoutEditorUi(view,new WidgetStudioPanel(),new JComboBox<>(new String[]{"JS"}),
       new JComboBox<>(new String[]{"received"}),()->{},()->{},()->{},()->{},
       activity.getSharedPreferences("engine-test",0),"original","overview",(theme,follow,role)->"",engines,()->{});
   check(SwingUtilities.isDescendingFrom(engines,engineEditor.panel()),"engine selector attached");
   engines.setSelectedItem("widget_canvas");
   check(com.veloster.dashboard.view.widget.WidgetEngineFlags.activeEngine().equals("widget_canvas"),"engine selector switch");
   engines.setSelectedItem("legacy");
   check(com.veloster.dashboard.view.widget.WidgetEngineFlags.activeEngine().equals("legacy"),"engine selector restore");
   editor=makeEditor(activity);
   editor.setThemes(Arrays.asList("original","f1_2","f1_2_optics"));
  });
  edt(()->{
   editor.requestCurrent();
   editor.requestClose(()->deferredCloseInvoked=true);
   check(!deferredCloseInvoked,"close must wait while the initial document request is pending");
  });
  editor.handle("LAYOUT_EDITOR_DOC\t"+encode("f1_2")+"\t"+encode("overview")+"\t"+encode("theme.json")+"\t"
      +encode("{\"path\":[],\"kind\":\"object\",\"children\":[]}")+"\t0");
  edt(()->{});
  check(deferredCloseInvoked,"a close request during initial loading must finish after the document arrives");
  document("overview");
  JTree tree=(JTree)read(editor,"tree");
  javax.swing.tree.TreeModel existingTree=tree.getModel();
  document("overview");
  check(tree.getModel()==existingTree,"same document replaced the tree");
  navigation();
  observedSize();
  edt(()->{
   JButton refresh=(JButton)read(editor,"refreshButton");refresh.doClick();
   check(refreshRequests==1,"source refresh button was not connected");
  });
  liveThemeRefresh(activity);
  resize();
  edt(()->editor.handle("LAYOUT_EDITOR_DOC\t"+encode("original")+"\t"+encode("colors")+"\t"+encode("theme.json")+"\t"
      +encode("{\"path\":[],\"kind\":\"object\",\"children\":[]}")+"\t0"));
  edt(()->{});
  LayoutEditorUi[] reopened=new LayoutEditorUi[1];
  edt(()->reopened[0]=makeEditor(activity));
  LayoutEditorUi restored=reopened[0];
  check(read(restored,"themeId").equals("original")&&read(restored,"role").equals("colors"),
      "last active theme and document were not restored");
  size(restored,1440);
  edt(()->check(((JSplitPane)read(restored,"workspaceSplit")).getLeftComponent().getWidth()==260
      &&((JSplitPane)read(restored,"canvasSplit")).getRightComponent().getWidth()==420,"restart did not restore widths"));
  System.out.println("PASS grouped navigation, real theme settings, and persistent panel widths");
 }
}
"""


class LayoutEditorUiTests(unittest.TestCase):
    def test_custom_card_order_survives_view_restart(self):
        with tempfile.TemporaryDirectory(prefix="layout-editor-card-order-") as temp:
            assets = Path(temp) / "assets"
            shutil.copytree(ROOT / "apps/dashboard/src/0x1101L/assets", assets)
            overview = assets / "themes/f1_2/layouts/overview.json"
            document = json.loads(overview.read_text())
            document["overview"]["cards"] = [dict(id=name, source=7, column=i, row=0, columnSpan=1, rowSpan=1)
                                                 for i, name in enumerate(("speed_a", "speed_b"))]
            overview.write_text(json.dumps(document))
            fonts = assets / "themes/f1_2/fonts.json"
            font_doc = json.loads(fonts.read_text())
            font_doc["textStyles"]["elements"]["gauges.instance.gauge_1.value"] = {"sizeScale": 200}
            font_doc["textStyles"]["elements"]["gauges.instance.gauge_2.value"] = {"sizeScale": 150}
            font_doc["textStyles"]["elements"]["performance.battery.unit"] = {"weight": 700}
            font_doc["textStyles"]["elements"]["performance.battery.value"] = {"weight": 400}
            font_doc["textStyles"]["elements"]["graphs.instance.graph_1.value"] = {"weight": 700}
            font_doc["textStyles"]["elements"]["graphs.instance.graph_2.value"] = {"weight": 400}
            fonts.write_text(json.dumps(font_doc))
            java, classes = compile_runtime(temp)
            source = Path(temp) / "CardOrderRestartCheck.java"
            source.write_text(r'''
import android.app.Activity;
import com.veloster.dashboard.view.DashboardView;
import com.veloster.dashboard.view.overview.OverviewLayout;
import com.veloster.dashboard.view.gauge.GaugeLayout;
import com.veloster.dashboard.view.gauge.GaugeEditor;
import com.veloster.dashboard.view.gauge.GaugeRenderer;
import com.veloster.dashboard.view.gauge.JsGaugeRenderer;
import com.veloster.dashboard.view.graph.GraphLayout;
import com.veloster.dashboard.view.graph.GraphRenderer;
import com.veloster.dashboard.view.graph.GraphEditor;
import com.veloster.dashboard.view.DashboardPage;
import com.veloster.dashboard.view.performance.PerformanceRenderer;
import com.veloster.dashboard.view.performance.JsPerformanceRenderer;
import com.veloster.dashboard.vehicle.Telemetry;
import android.graphics.Canvas;
import com.veloster.dashboard.view.SettingsPageRenderer;
import com.veloster.dashboard.theme.ThemeCatalog;
import com.veloster.dashboard.theme.ThemeSpec;
import java.lang.reflect.*;
public class CardOrderRestartCheck {
 static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
 static Object call(Object target,String name,Class<?>[] types,Object... args)throws Exception{
  Method method=target.getClass().getDeclaredMethod(name,types);method.setAccessible(true);return method.invoke(target,args);
 }
 static DashboardView view(Activity activity)throws Exception{
  Constructor<DashboardView> constructor=DashboardView.class.getDeclaredConstructor(Activity.class);
  constructor.setAccessible(true);return constructor.newInstance(activity);
 }
 static OverviewLayout layout(DashboardView view)throws Exception{
  Field field=DashboardView.class.getDeclaredField("overviewLayout");field.setAccessible(true);return (OverviewLayout)field.get(view);
 }
 public static void main(String[] args)throws Exception{
  Activity activity=new Activity();DashboardView first=view(activity);
  String legacy=(String)call(first,"overviewPreferenceKey",new Class<?>[]{});
  activity.getSharedPreferences("pit_vehicle_ui",0).edit().putString(legacy,"7").apply();
  ThemeSpec custom=ThemeCatalog.load(activity).find("f1_2");
  call(first,"applyTheme",new Class<?>[]{ThemeSpec.class},custom);
  OverviewLayout before=layout(first);
  before.configuredSignals(null);before.moveUp(1);
  call(first,"saveOverviewSignalPreference",new Class<?>[]{});
  check("7".equals(activity.getSharedPreferences("pit_vehicle_ui",0).getString(legacy,"")),"legacy signal preference is preserved");
  DashboardView second=view(activity);
  call(second,"applyTheme",new Class<?>[]{ThemeSpec.class},custom);
  OverviewLayout after=layout(second);
  check(after.count()==2&&"speed_b".equals(after.textInstanceIdAt(0))&&"speed_a".equals(after.textInstanceIdAt(1)),"independent card order survives view restart");
  Field gaugesField=DashboardView.class.getDeclaredField("gaugeLayout");gaugesField.setAccessible(true);
  Field editorField=DashboardView.class.getDeclaredField("gaugeEditor");editorField.setAccessible(true);
  GaugeLayout gauges=(GaugeLayout)gaugesField.get(second);gauges.set(0,7,2);gauges.set(1,7,2);
  for(boolean js:new boolean[]{false,true}){
   Canvas canvas=new Canvas(800,480);Telemetry telemetry=new Telemetry();
   if(js){JsGaugeRenderer renderer=new JsGaugeRenderer();renderer.setTheme(custom,null);renderer.draw(canvas,telemetry,1000,gauges);}
   else{GaugeRenderer renderer=new GaugeRenderer();renderer.setTheme(custom,null);renderer.draw(canvas,telemetry,1000,gauges);}
   java.util.List<Canvas.TextDraw> values=new java.util.ArrayList<Canvas.TextDraw>();
   for(Canvas.TextDraw command:canvas.commands)if(command.text.equals("—"))values.add(command);
   check(values.size()>=2&&values.get(0).size==96&&values.get(1).size==72,"each renderer uses the card's independent value style");
  }
  for(boolean js:new boolean[]{false,true}){
   Canvas canvas=new Canvas(800,480);DashboardPage.Content content=new DashboardPage.Content(custom,"performance");
   if(js){JsPerformanceRenderer renderer=new JsPerformanceRenderer();renderer.setTheme(custom,null);renderer.draw(canvas,new Telemetry(),1000,content);}
   else{PerformanceRenderer renderer=new PerformanceRenderer();renderer.setTheme(custom,null);renderer.draw(canvas,new Telemetry(),1000,content);}
   Canvas.TextDraw batteryValue=null,batteryUnit=null;
   for(Canvas.TextDraw command:canvas.commands){if(batteryValue==null&&command.text.equals("—"))batteryValue=command;if(command.text.equals(" V"))batteryUnit=command;}
   check(batteryValue!=null&&batteryUnit!=null&&!batteryValue.type.bold&&batteryUnit.type.bold,"battery value and unit use independent styles");
   check(batteryUnit.deviceX>batteryValue.deviceX,"separately measured unit follows the battery value");
  }
  GraphLayout graphs=new GraphLayout();graphs.signal(0,7);graphs.signal(1,7);
  GraphRenderer graphRenderer=new GraphRenderer();graphRenderer.setTheme(custom,null);
  Canvas graphCanvas=new Canvas(800,480);graphRenderer.draw(graphCanvas,new Telemetry(),1000,graphs);
  java.util.List<Canvas.TextDraw> graphValues=new java.util.ArrayList<Canvas.TextDraw>();
  for(Canvas.TextDraw command:graphCanvas.commands)if(command.text.equals("—"))graphValues.add(command);
  check(graphValues.size()==3&&graphValues.get(0).type.bold&&!graphValues.get(1).type.bold,"duplicate graph signals keep separate value styles");
  graphs.cardIds(new String[]{"graph_2","graph_1","graph_3"});
  GraphEditor graphEditor=new GraphEditor(activity,new GraphLayout(),()->{});
  graphEditor=new GraphEditor(activity,graphs,()->{});graphs.cardIds(new String[]{"graph_2","graph_1","graph_3"});graphEditor.save();
  GraphLayout restoredGraphs=new GraphLayout();new GraphEditor(activity,restoredGraphs,()->{});
  check("graph_2".equals(restoredGraphs.cardId(0))&&"graph_1".equals(restoredGraphs.cardId(1)),"graph identities persist independently of signals");
  gauges.set(0,7,0);
  ((GaugeEditor)editorField.get(second)).save();
  call(second,"beginSelectionEditor",new Class<?>[]{int.class,int.class},SettingsPageRenderer.GAUGE_MENU,0);
  call(second,"openSelectionPage",new Class<?>[]{int.class},SettingsPageRenderer.GAUGE_SWAP);
  Field settingsField=DashboardView.class.getDeclaredField("settingsEditor");settingsField.setAccessible(true);
  Object settings=settingsField.get(second);Field selected=settings.getClass().getDeclaredField("selected");selected.setAccessible(true);selected.setInt(settings,1);
  call(second,"commitSelectionEditor",new Class<?>[]{});
  check("gauge_2".equals(gauges.cardId(0))&&"gauge_1".equals(gauges.cardId(1)),"UI swap moves distinct card identities despite duplicate signals");
  DashboardView third=view(activity);GaugeLayout reloaded=(GaugeLayout)gaugesField.get(third);
  check("gauge_2".equals(reloaded.cardId(0))&&"gauge_1".equals(reloaded.cardId(1)),"gauge identities survive restart");
  reloaded.set(0,9,reloaded.style(0));((GaugeEditor)editorField.get(third)).save();
  DashboardView fourth=view(activity);GaugeLayout changed=(GaugeLayout)gaugesField.get(fourth);
  check(changed.signal(0)==9&&"gauge_2".equals(changed.cardId(0)),"signal change preserves card identity");
  System.out.println("PASS custom card preference restart");
 }
}
''', encoding="utf-8")
            compiled = subprocess.run(["javac", "-encoding", "UTF-8", "-cp", str(classes), "-d", str(classes), str(source)],
                                      capture_output=True, text=True, timeout=30)
            self.assertEqual(compiled.returncode, 0, compiled.stdout + compiled.stderr)
            result = subprocess.run([java, "-Djava.awt.headless=true", "-Ddashboard.assets=" + str(assets),
                                     "-cp", str(classes), "CardOrderRestartCheck"],
                                    capture_output=True, text=True, timeout=30)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn("PASS custom card preference restart", result.stdout)

    def test_grouped_navigation_live_settings_and_resizable_panels(self):
        with tempfile.TemporaryDirectory(prefix="layout-editor-resize-") as temp:
            java, classes = compile_runtime(temp)
            assets = ROOT / "apps/dashboard/src/0x1101L/assets"
            theme_ids = ",".join(json.loads((assets / "themes/catalog.json").read_text())["themeIds"])
            inspected = subprocess.run([java, "-Djava.awt.headless=true", "-Ddashboard.assets=" + str(assets),
                                        "-cp", str(classes), "DashboardDesktop", "--inspect-theme", "f1_2", theme_ids],
                                       capture_output=True, text=True, timeout=30)
            self.assertEqual(inspected.returncode, 0, inspected.stdout + inspected.stderr)
            self.assertIn("f1_2_blue", {item["id"] for item in json.loads(inspected.stdout)["wallpaperItems"]})
            source = Path(temp) / "LayoutEditorResizeCheck.java"
            source.write_text(HARNESS, encoding="utf-8")
            compiled = subprocess.run(
                ["javac", "-encoding", "UTF-8", "-cp", str(classes), "-d", str(classes), str(source)],
                capture_output=True, text=True, timeout=30)
            self.assertEqual(compiled.returncode, 0, compiled.stdout + compiled.stderr)
            result = subprocess.run(
                [java, "-Djava.awt.headless=true",
                 "-Djava.util.prefs.userRoot=" + str(Path(temp) / "user-prefs"),
                 "-Djava.util.prefs.systemRoot=" + str(Path(temp) / "system-prefs"),
                 "-Ddashboard.assets="
                 + str(ROOT / "apps/dashboard/src/0x1101L/assets"),
                 "-cp", str(classes), "LayoutEditorResizeCheck"],
                capture_output=True, text=True, timeout=30)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn("PASS grouped navigation, real theme settings, and persistent panel widths", result.stdout)


if __name__ == "__main__":
    unittest.main()
