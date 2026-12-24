import ast
import json
import py_compile
import re
import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'studio'))
from java_tools import java_tools
IDS = ('shell', 'overview', 'f1', 'graphs', 'gauges', 'performance', 'pit', 'media_bar')
TYPES = set('box text control media gauge graph image shiftIndicator'.split())
MODES = set('none box row column grid absolute'.split())
FIELDS = set('widgetType layoutMode rect padding gap grid signal action elementId children'.split())
FORBIDDEN = set('color colors fillColor strokeColor textColor mutedColor backgroundColor lineColor gridColor zeroLineColor trackColor valueColor accent warning critical font fontId fonts weight sizeScale material blur blurRadius cornerShape cornerRadius cornerMask topAlpha bottomAlpha highlightColor shadowColor backdrop tokens palette theme style'.split())

class ScreenAssetsTest(unittest.TestCase):
    def test_assets(self):
        directory = ROOT / 'screens'
        catalog = json.loads((directory / 'catalog.json').read_text())
        self.assertEqual(catalog, {'schemaVersion': 1, 'screens': {x: x + '.json' for x in IDS}})
        self.assertEqual({p.name for p in directory.glob('*.json')}, {'catalog.json'} | {x + '.json' for x in IDS})
        def no_visual(value):
            if isinstance(value, dict):
                self.assertFalse(set(value) & FORBIDDEN)
                for child in value.values(): no_visual(child)
            elif isinstance(value, list):
                for child in value: no_visual(child)
        no_visual(catalog)
        for screen_id in IDS:
            with self.subTest(screen=screen_id):
                doc = json.loads((directory / (screen_id + '.json')).read_text())
                no_visual(doc)
                self.assertEqual(set(doc), {'schemaVersion', 'screenId', 'rootId', 'nodes'})
                self.assertEqual((doc['schemaVersion'], doc['screenId'], doc['rootId']), (1, screen_id, 'root'))
                nodes = doc['nodes']; self.assertIn('root', nodes)
                visited = set(); active = set()
                def visit(key):
                    self.assertIn(key, nodes); self.assertNotIn(key, active); self.assertNotIn(key, visited)
                    active.add(key); visited.add(key)
                    node = nodes[key]; self.assertFalse(set(node) - FIELDS)
                    self.assertIn(node.get('widgetType'), TYPES)
                    self.assertIn(node.get('layoutMode', 'none'), MODES)
                    for field, keys in [('rect', {'x','y','width','height'}), ('padding', {'left','top','right','bottom'}), ('gap', {'horizontal','vertical'})]:
                        if field in node:
                            self.assertEqual(set(node[field]), keys)
                            for name, value in node[field].items():
                                self.assertTrue(isinstance(value, (int, float)) and not isinstance(value, bool))
                                if field != 'rect' or name in ('width', 'height'): self.assertGreaterEqual(value, 0)
                    for field in ('padding', 'children'):
                        if field in node: self.assertEqual(node['widgetType'], 'box')
                    for field in ('signal', 'action'):
                        if field in node: self.assertTrue(isinstance(node[field], str) and node[field].strip())
                    if 'elementId' in node: self.assertRegex(node['elementId'], r'^[A-Za-z0-9][A-Za-z0-9_.:-]*$')
                    if 'grid' in node:
                        grid = node['grid']; self.assertFalse(set(grid) - set('columns rows rowWeights columnWeights column row columnSpan rowSpan'.split()))
                        for k, v in grid.items():
                            if k in ('rowWeights','columnWeights'):
                                self.assertTrue(isinstance(v, list) and v)
                                self.assertTrue(all(isinstance(x, (int,float)) and not isinstance(x, bool) and x > 0 for x in v))
                            else:
                                self.assertTrue(type(v) is int and v >= (0 if k in ('row','column') else 1))
                    children = node.get('children', []); self.assertIsInstance(children, list)
                    self.assertTrue(all(isinstance(child, str) for child in children)); self.assertEqual(len(children), len(set(children)))
                    for child in children: visit(child)
                    active.remove(key)
                visit('root'); self.assertEqual(visited, set(nodes))

    def test_build_staging(self):
        build = ROOT / 'scripts' / 'build.py'; source = build.read_text()
        self.assertIn('if args.app == "dashboard":', source)
        self.assertIn('(ROOT / "engine").rglob("*.java")', source)
        with tempfile.TemporaryDirectory() as tmp:
            py_compile.compile(str(build), cfile=str(Path(tmp) / 'build.pyc'), doraise=True)
            tree = ast.parse(source)
            main = next(n for n in tree.body if isinstance(n, ast.FunctionDef) and n.name == 'main')
            index = next(i for i, n in enumerate(main.body) if isinstance(n, ast.Assign) and any(isinstance(t, ast.Name) and t.id == 'asset_roots' for t in n.targets))
            dashboard = main.body[index + 1]
            self.assertIsInstance(dashboard, ast.If)
            fragment = ast.fix_missing_locations(ast.Module(body=[dashboard], type_ignores=[]))
            class Args: app = 'dashboard'
            out = Path(tmp) / 'out'; out.mkdir()
            roots = []
            exec(compile(fragment, str(build), 'exec'), {'args': Args(), 'ROOT': ROOT, 'out': out, 'asset_roots': roots, 'shutil': shutil})
            self.assertIn(out / 'screen-assets', roots)
            self.assertEqual({p.name for p in (out / 'screen-assets' / 'screens').glob('*.json')}, {'catalog.json'} | {x + '.json' for x in IDS})
            for path in (ROOT / 'screens').glob('*.json'):
                self.assertEqual(path.read_bytes(), (out / 'screen-assets' / 'screens' / path.name).read_bytes())
            Args.app = 'hub'; roots = []
            exec(compile(fragment, str(build), 'exec'), {'args': Args(), 'ROOT': ROOT, 'out': out, 'asset_roots': roots, 'shutil': shutil})
            self.assertEqual(roots, [])

    def test_real_screens_catalog_loads_and_computes_bounds(self):
        java, javac = java_tools()
        sources = sorted((ROOT / 'engine/screen/src').rglob('*.java'))
        with tempfile.TemporaryDirectory() as tmp:
            out = Path(tmp)
            harness = out / 'RealScreensHarness.java'
            harness.write_text('''import com.veloster.dashboard.engine.screen.*;
import java.io.*;
import java.util.*;

public final class RealScreensHarness {
    static final class DirSource implements ScreenAssetSource {
        private final File base;
        DirSource(File base) { this.base = base; }
        public boolean exists(String relativePath) {
            ScreenAssetSource.Paths.validate(relativePath);
            return new File(base, relativePath).isFile();
        }
        public String readText(String relativePath) throws IOException {
            ScreenAssetSource.Paths.validate(relativePath);
            File f = new File(base, relativePath);
            BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            char[] buf = new char[4096];
            int n;
            try {
                while ((n = br.read(buf)) >= 0) sb.append(buf, 0, n);
            } finally {
                br.close();
            }
            return sb.toString();
        }
    }

    public static void main(String[] args) throws Exception {
        File assetRoot = new File(args[0]);
        ScreenAssetSource source = new DirSource(assetRoot);
        ScreenLayoutCatalog catalog = ScreenLayoutCatalog.load(source);
        String[] ids = {"shell", "overview", "f1", "graphs", "gauges", "performance", "pit", "media_bar"};
        float[][] viewports = {{800f, 480f}, {1920f, 720f}};
        for (int i = 0; i < ids.length; i++) {
            String id = ids[i];
            ScreenLayoutSpec spec = catalog.loadMerged(source, id, Collections.<String>emptyList());
            if (!id.equals(spec.screenId)) throw new AssertionError("screenId mismatch: " + id);
            for (int v = 0; v < viewports.length; v++) {
                Map<String, ScreenLayoutSpec.ComputedRect> bounds = spec.computeBounds(viewports[v][0], viewports[v][1]);
                if (bounds.size() != spec.nodes.size()) {
                    throw new AssertionError("bounds count mismatch for " + id + ": " + bounds.size() + " vs " + spec.nodes.size());
                }
                for (Map.Entry<String, ScreenLayoutSpec.ComputedRect> entry : bounds.entrySet()) {
                    ScreenLayoutSpec.ComputedRect r = entry.getValue();
                    if (Float.isNaN(r.x) || Float.isInfinite(r.x) || Float.isNaN(r.y) || Float.isInfinite(r.y)
                            || Float.isNaN(r.width) || Float.isInfinite(r.width) || r.width < 0f
                            || Float.isNaN(r.height) || Float.isInfinite(r.height) || r.height < 0f) {
                        throw new AssertionError("invalid rect on " + id + "." + entry.getKey());
                    }
                }
            }
        }
        System.out.println("REAL_SCREENS_OK " + ids.length);
    }
}
''', encoding='utf-8')
            subprocess.run([javac, '-encoding', 'UTF-8', '-d', str(out), *map(str, sources), str(harness)], check=True)
            result = subprocess.run([java, '-cp', str(out), 'RealScreensHarness', str(ROOT)],
                                    capture_output=True, text=True, check=True)
            self.assertIn('REAL_SCREENS_OK 8', result.stdout)

if __name__ == '__main__': unittest.main()
