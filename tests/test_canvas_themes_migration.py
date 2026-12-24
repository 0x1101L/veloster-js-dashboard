import json
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

from studio.java_tools import java_tools

ROOT = Path(__file__).resolve().parents[1]
LEGACY = ROOT / 'themes/assets/themes'
CANVAS = ROOT / 'themes/assets/canvas_themes'
IDS = ['original', 'aurora_focus', 'f1_2', 'f1_2_flat', 'f1_2_optics',
       'material_auto_cowork', 'gen5_standard_hyundai', 'gen5_standard_kia',
       'gen5w_standard_base']
TOKENS = ['background', 'panel', 'panelRaised', 'stroke', 'textPrimary',
          'textSecondary', 'accent', 'warning', 'critical', 'unavailable']

HARNESS = r'''
import java.io.*;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.*;
import com.veloster.dashboard.engine.canvastheme.*;
public class MigrationHarness {
  static class Dir implements CanvasThemeAssetSource {
    File base; Dir(String path) { base = new File(path); }
    public boolean exists(String p) { return new File(base, p).isFile(); }
    public String readText(String p) throws IOException {
      return new String(Files.readAllBytes(new File(base, p).toPath()), Charset.forName("UTF-8"));
    }
  }
  static void style(String id, String kind, String key, CanvasThemeSpec.TextStyle s) {
    System.out.println(id + "\tstyle\t" + kind + "\t" + key + "\t" + s.fontId + "\t" + s.weight + "\t" + s.sizeScale);
  }
  public static void main(String[] args) throws Exception {
    CanvasThemeCatalog c = CanvasThemeCatalog.load(new Dir(args[0]));
    System.out.println("count\t" + c.themeIds().size());
    for (String id : c.themeIds()) {
      CanvasThemeSpec t = c.get(id);
      t.resolveBox(null); t.resolveText(null); t.resolveControl(null); t.resolveMedia(null);
      t.resolveGauge(null); t.resolveGraph(null); t.resolveImage(null); t.resolveShiftIndicator(null);
      if ("f1_2".equals(id)) {
        if (t.resolveBox(null).cornerRadius != 32 || t.resolveBox("dataCard").cornerRadius != 38 ||
            !"liquid_glass".equals(t.resolveBox("dataCard").material) ||
            t.resolveBox("dataCard").strokeWidth != 1 || !"arc".equals(t.resolveGauge(null).variant))
          throw new AssertionError("widget resolution layers");
      }
      if ("f1_2_optics".equals(id) && (!"flat".equals(t.resolveBox("dataCard").material) ||
          t.resolveBox("dataCard").cornerRadius != 38 || t.resolveBox("dataCard").topAlpha != 203))
        throw new AssertionError("inherited element resolution");
      for (Map.Entry<String, Map<String, Object>> e : t.widgetElements().entrySet()) {
        if ("box".equals(e.getValue().get("widgetType"))) t.resolveBox(e.getKey());
        if ("control".equals(e.getValue().get("widgetType"))) t.resolveControl(e.getKey());
      }
      for (String token : CanvasThemeSpec.SEMANTIC_TOKENS)
        System.out.println(id + "\tcolor\t" + token + "\t" + (t.token(token) & 0xffffffffL));
      for (Map.Entry<String, CanvasThemeSpec.FontFamily> e : t.fontCatalog().entrySet()) {
        System.out.println(id + "\tfamily\t" + e.getKey() + "\t" + e.getValue().name);
        for (CanvasThemeSpec.FontWeight w : e.getValue().weights.values())
          System.out.println(id + "\tweight\t" + e.getKey() + "\t" + w.weight + "\t" + w.path);
      }
      style(id, "common", "-", t.commonTextStyle);
      for (Map.Entry<String, CanvasThemeSpec.TextStyle> e : t.scopeTextStyles().entrySet()) style(id, "scopes", e.getKey(), e.getValue());
      for (Map.Entry<String, CanvasThemeSpec.TextStyle> e : t.elementTextStyles().entrySet()) style(id, "elements", e.getKey(), e.getValue());
    }
  }
}
'''


def merge(a, b):
    for k, v in b.items():
        if isinstance(v, dict) and isinstance(a.get(k), dict):
            merge(a[k], v)
        else:
            a[k] = v
    return a


def legacy(id, kind):
    manifest = json.loads((LEGACY / id / 'manifest.json').read_text())
    result = legacy(manifest['extends'], kind) if 'extends' in manifest else {}
    if kind in manifest['files']:
        merge(result, json.loads((LEGACY / id / manifest['files'][kind]).read_text()))
    return result


class CanvasThemesMigrationTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.tmp = tempfile.TemporaryDirectory()
        cls.base = Path(cls.tmp.name)
        java, javac = java_tools()
        cls.java = java
        source = cls.base / 'MigrationHarness.java'
        source.write_text(HARNESS)
        sources = sorted((ROOT / 'engine/canvas_theme/src').rglob('*.java'))
        subprocess.run([javac, '-encoding', 'UTF-8', '-d', str(cls.base), *map(str, sources), str(source)], check=True)
        shutil.copytree(CANVAS, cls.base / 'canvas_themes')
        (cls.base / 'canvas_themes/catalog.json').write_text(json.dumps({'schemaVersion': 1, 'themeIds': IDS}))

    @classmethod
    def tearDownClass(cls):
        cls.tmp.cleanup()

    def run_catalog(self, base):
        return subprocess.run([self.java, '-cp', str(self.base), 'MigrationHarness', str(base)], check=True, capture_output=True, text=True).stdout.splitlines()

    def test_catalogs_and_parity(self):
        self.assertEqual(self.run_catalog(CANVAS.parent)[0], 'count\t6')
        lines = self.run_catalog(self.base)
        self.assertEqual(lines[0], 'count\t9')
        actual = {id: {'colors': {}, 'fontCatalog': {}, 'textStyles': {'scopes': {}, 'elements': {}}} for id in IDS}
        for line in lines[1:]:
            parts = line.split('\t'); id, kind = parts[:2]; data = actual[id]
            if kind == 'color': data['colors'][parts[2]] = int(parts[3])
            elif kind == 'family': data['fontCatalog'][parts[2]] = {'name': parts[3], 'weights': {}}
            elif kind == 'weight': data['fontCatalog'][parts[2]]['weights'][parts[3]] = parts[4]
            elif kind == 'style':
                value = {k: (int(v) if k != 'fontId' else v) for k, v in zip(('fontId', 'weight', 'sizeScale'), parts[4:]) if v != 'null'}
                if parts[2] == 'common': data['textStyles']['common'] = value
                else: data['textStyles'][parts[2]][parts[3]] = value
        for id in IDS:
            with self.subTest(theme=id):
                colors = legacy(id, 'colors')['tokens']
                expected = {k: int(colors[k][1:], 16) | (0xff000000 if len(colors[k]) == 7 else 0) for k in TOKENS}
                self.assertEqual(actual[id]['colors'], expected)
                fonts = legacy(id, 'fonts')
                self.assertEqual(actual[id]['fontCatalog'], fonts['fontCatalog'])
                self.assertEqual(actual[id]['textStyles'], fonts['textStyles'])

    def test_no_font_binaries(self):
        self.assertEqual([p for p in CANVAS.rglob('*') if p.is_file() and p.suffix.lower() in ('.otf', '.ttf', '.woff', '.woff2')], [])


if __name__ == '__main__':
    unittest.main()
