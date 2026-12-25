"""Host checks for theme-to-widget style translation."""
import re
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'tests'))
from theme_fixtures import fixture_assets
sys.path[:0] = [str(ROOT / 'studio'), str(ROOT / 'tools'), str(ROOT / 'tests')]
from dashboard_runtime import compile_runtime
from test_quick_entry_runtime import java_tools

RENDERERS = (
    'graph/GraphRenderer.java', 'gauge/JsGaugeRenderer.java',
    'performance/JsPerformanceRenderer.java',
    'f1/JsClusterRenderer.java',
    'overview/OverviewCardRenderer.java', 'MediaBar.java',
)


class WidgetThemeBridgeStylesTest(unittest.TestCase):
    def test_bridge_style_defaults_and_overrides(self):
        with tempfile.TemporaryDirectory(prefix='widget-bridge-styles-') as folder:
            java, classes = compile_runtime(folder)
            source = Path(folder) / 'WidgetBridgeStylesHost.java'
            source.write_text('''import com.veloster.dashboard.view.widget.WidgetThemeBridge;
import com.veloster.dashboard.engine.canvas.style.*;
import com.veloster.dashboard.theme.*;
public class WidgetBridgeStylesHost {
 static void ok(boolean b, String label) { if (!b) throw new AssertionError(label); }
 static void check(WidgetThemeBridge b, ThemeSpec t) {
  int track=t==null?0xff293943:t.stroke, accent=t==null?0xffa4d9ef:t.accent;
  int text=t==null?0xffe1edf2:t.textPrimary, muted=t==null?0xff8299a4:t.textSecondary;
  GaugeStyle g=b.gaugeStyle(t,0f,GaugeStyle.ARC);
  ok(g.trackColor==track && g.valueColor==accent && g.textColor==text && g.mutedColor==muted && g.strokeWidth==5f,"gauge defaults");
  g=b.gaugeStyle(t,0,0f,GaugeStyle.LINEAR);
  ok(g.valueColor==accent && g.strokeWidth==12f && g.variant==GaugeStyle.LINEAR,"gauge override fallback");
  g=b.gaugeStyle(t,123,3f,GaugeStyle.ARC); ok(g.valueColor==123 && g.strokeWidth==3f,"gauge override");
  g=b.gaugeStyle(t,1,2,0,0,-1f,GaugeStyle.ARC); ok(g.trackColor==1 && g.valueColor==2 && g.textColor==0 && g.mutedColor==0 && g.strokeWidth==5f,"gauge explicit zero");
  GraphStyle gr=b.graphStyle(t,-2f,8f);
  int expected=ThemePalette.accent(t,0xffa4d9ef);
  ok(gr.backgroundColor==0 && gr.lineColor==expected && gr.gridColor==0 && gr.minY==-2f && gr.maxY==8f && gr.strokeWidth==2f && gr.zeroLineColor==0xff49616c,"graph defaults");
  gr=b.graphStyle(t,1,0,3,-1f,1f,0f,4); ok(gr.backgroundColor==1 && gr.lineColor==expected && gr.gridColor==3 && gr.strokeWidth==2f && gr.zeroLineColor==4,"graph fallback");
  gr=b.graphStyle(t,1,2,3,-1f,1f,4f,5); ok(gr.lineColor==2 && gr.strokeWidth==4f && gr.zeroLineColor==5,"graph override");
  ImageStyle im=b.imageStyle(t,-1f,null); ok(im.placeholderColor==(t==null?0xff162129:t.panelRaised) && im.cornerRadius==(t==null?0f:Math.max(0f,t.material.radius)) && im.fit==ImageStyle.Fit.CONTAIN && im.staleOverlayColor==0x5510151c,"image defaults");
  im=b.imageStyle(t,0,3f,ImageStyle.Fit.COVER); ok(im.placeholderColor==0 && im.cornerRadius==3f && im.fit==ImageStyle.Fit.COVER,"image explicit zero");
  ShiftIndicatorStyle shift=b.shiftIndicatorStyle(t), ref=t==null?ShiftIndicatorStyle.dashboard():ShiftIndicatorStyle.of(t.accent,t.textPrimary,t.critical,t.stroke,t.critical,t.textPrimary,t.textSecondary);
  ok(shift.lowColor==ref.lowColor && shift.midColor==ref.midColor && shift.highColor==ref.highColor && shift.inactiveColor==ref.inactiveColor && shift.shiftColor==ref.shiftColor && shift.textColor==ref.textColor && shift.mutedColor==ref.mutedColor,"shift colors");
  MediaStyle m=b.mediaStyle(t,-1f,-2f); ok(m.backgroundColor==(t==null?0xff111415:t.panel) && m.textColor==(t==null?0xffeef4f6:t.textPrimary) && m.mutedColor==(t==null?0xff91a5ae:t.textSecondary) && m.staleOverlayColor==0x5510151c && m.cornerRadius==0f && m.padding==0f,"media defaults");
  m=b.mediaStyle(t,3f,4f,true); ok(m.backgroundColor==0 && m.cornerRadius==3f && m.padding==4f,"transparent media");
  ok(b.mediaStyle(t,3f,4f,false).backgroundColor==(t==null?0xff111415:t.panel),"opaque media");
 }
 public static void main(String[] args) {
  ok(WidgetThemeBridge.readableInk(0xff70d991,0xffffffff,0xff000000)==0xff000000,"white on eco green switches");
  ok(WidgetThemeBridge.readableInk(0xff2060ff,0xffffffff,0xff000000)==0xffffffff,"white on blue stays");
  ok(WidgetThemeBridge.readableInk(0xffa4d9ef,0xff040506,0xffffffff)==0xff040506,"dark on accent stays");
  int[] black=new int[8],white=new int[8];java.util.Arrays.fill(black,0xff000000);java.util.Arrays.fill(white,0xffffffff);
  ok(WidgetThemeBridge.veilFor(white,0xffffffff,0xff404a58)==0&&WidgetThemeBridge.veilFor(black,0xff040506,0xff91a5ae)==0,"matching wallpaper stays untouched");
  int light=WidgetThemeBridge.veilFor(black,0xffffffff,0xff404a58),dark=WidgetThemeBridge.veilFor(white,0xff040506,0xff91a5ae);
  ok((light&0xffffff)==0xffffff&&(light>>>24)>=102&&(light>>>24)<255,"dark wallpaper is lifted under dark text");
  ok((dark&0xffffff)==0x040506&&(dark>>>24)>=102&&(dark>>>24)<255,"light wallpaper is dimmed under light text");
  ok(WidgetThemeBridge.accentInk(0xff0040ff,0xff000000)==0xff0040ff,"legible accent keeps its colour");
  ok(WidgetThemeBridge.accentInk(0xffff9020,0xffffffff)==0xffff9020,"dark themes keep their accent");
  int orange=WidgetThemeBridge.accentInk(0xffff9020,0xff000000);
  ok(orange!=0xffff9020&&((orange>>16)&255)>((orange>>8)&255)&&((orange>>8)&255)>(orange&255),"orange text darkens but stays orange");
  ok(WidgetThemeBridge.centerFraction(-540f,540f)==.5f,"steering fills from centre");
  ok(Float.isNaN(WidgetThemeBridge.centerFraction(-40f,160f))&&Float.isNaN(WidgetThemeBridge.centerFraction(0f,100f)),"one-sided ranges fill from minimum");
  WidgetThemeBridge b=new WidgetThemeBridge(); check(b,null); check(b,ThemeSpec.original());
  ThemeCatalog catalog=ThemeCatalog.load(new android.content.Context());
  String[] ids={"glass_dock","glass_dock_dark","auto_rail","aurora_focus","f1_2","material_auto_cowork"};
  for (String id:ids) { ThemeSpec t=catalog.find(id); ok(t!=null,"theme "+id); check(b,t); }
  ThemeSpec original=ThemeSpec.original(), glass=catalog.find("glass_dock");
  ok(b.graphStyle(original,0f,1f).lineColor==ThemePalette.accent(original,0xffa4d9ef),"original graph fallback");
  ok(b.graphStyle(glass,0f,1f).lineColor==ThemePalette.accent(glass,0xffa4d9ef),"glass graph accent");
 }
}''', encoding='utf-8')
            _, javac = java_tools()
            compiled = subprocess.run([javac, '-encoding', 'UTF-8', '-cp', str(classes), '-d', str(classes), str(source)], capture_output=True, text=True)
            self.assertEqual(compiled.returncode, 0, compiled.stdout + compiled.stderr)
            result = subprocess.run([java, '-Djava.awt.headless=true', '-Ddashboard.assets=' + str(fixture_assets()), '-cp', str(classes), 'WidgetBridgeStylesHost'], capture_output=True, text=True, timeout=90)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)

    def test_included_renderers_delegate_widget_styles_to_bridge(self):
        root = ROOT / 'app/src/main/java/com/veloster/dashboard/view'
        pattern = re.compile(r'\b(?:GaugeStyle|GraphStyle|ImageStyle|ShiftIndicatorStyle|MediaStyle)\s*\.\s*of\s*\(')
        for renderer in RENDERERS:
            with self.subTest(renderer=renderer):
                self.assertIsNone(pattern.search((root / renderer).read_text(encoding='utf-8')))
