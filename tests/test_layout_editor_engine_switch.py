import json
import os
from pathlib import Path
import struct
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
sys.path[:0] = [str(ROOT / 'studio'), str(ROOT / 'tools'), str(ROOT / 'tests')]


class LayoutEditorEngineSwitchTest(unittest.TestCase):
    def test_studio_comparison_cli(self):
        with tempfile.TemporaryDirectory() as directory:
            result = subprocess.run(
                ['python3', str(ROOT / 'studio/layout_editor.py'), '--export-comparison', directory],
                cwd=ROOT, text=True, capture_output=True,
                env={**os.environ, 'PYTHONDONTWRITEBYTECODE': '1'}, timeout=180)
            self.assertEqual(result.returncode, 0, result.stderr)
            manifest = json.loads((Path(directory) / 'comparison_manifest.json').read_text())
            self.assertEqual(manifest['evidence_level'], 'host-java2d-synthetic-studio-runtime')
            self.assertEqual(len(manifest['files']), 6)
            self.assertEqual(len(manifest['pairwise_diffs']), 3)
            for engine in ('legacy', 'widget_canvas'):
                images = []
                for theme in ('original', 'material_auto_cowork', 'f1_2'):
                    path = Path(directory) / f'{engine}-{theme}.png'
                    data = path.read_bytes()
                    self.assertEqual(data[:8], b'\x89PNG\r\n\x1a\n')
                    self.assertEqual(struct.unpack('>II', data[16:24]), (800, 480))
                    images.append(data)
                    self.assertIn(str(path), result.stdout)
                self.assertEqual(len(set(images)), 3)
            for diff in manifest['pairwise_diffs']:
                self.assertGreater(diff['diff_pixels'], 0)
            self.assertEqual({entry['engine'] for entry in manifest['files']}, {'legacy', 'widget_canvas'})

    def test_prerender_engine_binding_and_studio_selector_ui(self):
        from dashboard_runtime import compile_runtime
        from test_quick_entry_runtime import java_tools
        java, javac = java_tools()
        assets = ROOT / 'themes/assets'
        with tempfile.TemporaryDirectory(prefix='studio-engine-ui-') as folder:
            _, classes = compile_runtime(folder)
            source = Path(folder) / 'StudioEngineSwitchProbe.java'
            source.write_text(r'''
import android.app.Activity;
import android.graphics.Canvas;
import com.veloster.dashboard.theme.ThemeCatalog;
import com.veloster.dashboard.view.DashboardView;
import com.veloster.i18n.UiText;
import com.veloster.dashboard.view.widget.WidgetEngineFlags;
import com.veloster.i18n.LanguageSettings;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.util.Arrays;
import javax.swing.*;

public final class StudioEngineSwitchProbe {
 static void check(boolean ok, String msg) { if(!ok) throw new AssertionError(msg); }
 static void layout(Container c) { c.doLayout(); for (Component x : c.getComponents()) if (x instanceof Container) layout((Container) x); }
 static int[] pixels(BufferedImage img) { return img.getRGB(0,0,img.getWidth(),img.getHeight(),null,0,img.getWidth()); }
 public static void main(String[] args) throws Exception {
  check(WidgetEngineFlags.ENGINE_LEGACY.equals(WidgetEngineFlags.activeEngine()), "fresh app defaults to legacy");
  WidgetEngineFlags.setEngineMode("widget_canvas");
  check(WidgetEngineFlags.ENGINE_WIDGET_CANVAS.equals(WidgetEngineFlags.activeEngine()), "pre-render mode set");
  Activity activity = new Activity();
  LanguageSettings.save(activity, "ko");
  LanguageSettings.init(activity);
  DashboardDesktop.fixture("received", "js");
  DashboardView view = DashboardDesktop.create(activity, PreviewProfile.ALL[0]);
  DashboardDesktop.refreshEditorTheme(activity, view, ThemeCatalog.load(activity), "material_auto_cowork", true, "overview");
  int[] canvasPixels = pixels(DashboardDesktop.draw(view).image());

  WidgetEngineFlags.setEngineMode("legacy");
  check(WidgetEngineFlags.ENGINE_LEGACY.equals(WidgetEngineFlags.activeEngine()), "switch back to legacy");
  int[] legacyPixels = pixels(DashboardDesktop.draw(view).image());
  check(!Arrays.equals(canvasPixels, legacyPixels), "engine switch must change rendered DashboardView pixels");

  Activity studioActivity = new Activity();
  LanguageSettings.save(studioActivity, "ko");
  DashboardView studioView = DashboardDesktop.create(studioActivity, PreviewProfile.ALL[0], false);
  DashboardDesktop.tap(studioView, 560, 20);
  java.util.List<String> settings = DashboardDesktop.draw(studioView).texts;
  check(settings.contains(UiText.t("차량 설정")), "Studio shows vehicle settings");
  check(!settings.contains(UiText.t("진단")), "Studio omits the app-only diagnostics entry");

  final JComboBox<String> engineBox = new JComboBox<String>(new String[]{"legacy", "widget_canvas"});
  engineBox.setSelectedItem("legacy");
  engineBox.addActionListener(e -> WidgetEngineFlags.setEngineMode(String.valueOf(engineBox.getSelectedItem())));
  final boolean[] exported = {false};
  final DashboardDesktop.Screen screen = new DashboardDesktop.Screen(view);
  final LayoutEditorUi[] uiHolder = {null};
  SwingUtilities.invokeAndWait(() -> {
   LayoutEditorUi ui = new LayoutEditorUi(
       screen, new WidgetStudioPanel(),
       new JComboBox<String>(new String[]{"Veloster", "i30 (N Line)"}),
       new JComboBox<String>(new String[]{"received"}),
       () -> {}, () -> {}, () -> {}, () -> {},
       activity.getSharedPreferences("test-engine-switch", 0),
       "f1_2", "overview", (t, f, r) -> "800 x 480",
       engineBox, () -> exported[0] = true);
   uiHolder[0] = ui;
   ui.panel().setSize(1040, 760);
   layout(ui.panel());
  });
  SwingUtilities.invokeAndWait(() -> layout(uiHolder[0].panel()));
  check(engineBox.getWidth() >= 90, "engine combo unclipped at 1040px: " + engineBox.getWidth());
  SwingUtilities.invokeAndWait(() -> engineBox.setSelectedItem("widget_canvas"));
  check("widget_canvas".equals(WidgetEngineFlags.activeEngine()), "selector updated active engine");
  Object renderedLabel = ((JLabel) engineBox.getRenderer().getListCellRendererComponent(new JList<String>(), "widget_canvas", 0, false, false)).getText();
  check("새 엔진".equals(renderedLabel), "expected engine label '새 엔진', got: " + renderedLabel);
  System.out.println("PASS: pre-render binding & Studio UI engine selector verified");
 }
}
''', encoding='utf-8')
            build = subprocess.run([javac, '-encoding', 'UTF-8', '-cp', str(classes), '-d', str(classes), str(source)],
                                   capture_output=True, text=True)
            self.assertEqual(build.returncode, 0, build.stderr)
            res = subprocess.run([java, '-Djava.awt.headless=true', f'-Ddashboard.assets={assets}',
                                  '-cp', str(classes), 'StudioEngineSwitchProbe'],
                                 capture_output=True, text=True)
            self.assertEqual(res.returncode, 0, res.stdout + res.stderr)


    def test_layout_editor_runtime_exposes_run_for_preview_module(self):
        runtime = ROOT / "studio" / "layout_editor_runtime.py"
        self.assertIn("def run(", runtime.read_text(encoding="utf-8"))
        import layout_editor_runtime
        self.assertTrue(callable(layout_editor_runtime.run))
        preview = (ROOT / "studio" / "layout_editor_preview.py").read_text(encoding="utf-8")
        self.assertIn("from layout_editor_runtime import run", preview)


if __name__ == '__main__':
    unittest.main()
