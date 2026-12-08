"""Smoke and report contract for the desktop widget benchmark."""
import json
import math
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
REPORT = ROOT / 'docs/evidence/widget_canvas/performance_benchmark.json'
PAGES = {'overview', 'gauge', 'graph', 'cluster', 'performance', 'media', 'settings', 'pit', 'diagnostics'}
LIMIT = 'Desktop Java2D host double benchmark; not Android API 17 Dalvik/ART hardware, GPU surface, or real-vehicle measurement.'


def validate(test, path):
    data = json.loads(path.read_text(encoding='utf-8'))
    test.assertEqual(data['scope_limit'], LIMIT)
    probes = data['blur_verification']
    test.assertEqual(len(probes), 6)
    for probe in probes:
        test.assertEqual(probe['legacy'], probe['material'] == 'liquid_glass')
        test.assertEqual(probe['shared'], probe['material'] == 'liquid_glass')
    test.assertEqual({(p['material'], p['phase']) for p in probes}, {(m, phase) for m in ('flat', 'material_auto', 'liquid_glass') for phase in ('cold', 'warm')})
    cases = data['cases']
    keys = {(c['resolution'], c['profile'], c['page'], c['material'], c['phase'], c['engine']) for c in cases}
    for resolution in ('800x480', '1920x720'):
        for profile in ('pd', 'js'):
            for page in PAGES:
                for material in ('flat', 'material_auto', 'liquid_glass'):
                    for phase in (('cold', 'warm') if material == 'liquid_glass' else ('warm',)):
                        for engine in ('legacy', 'shared'):
                            test.assertIn((resolution, profile, page, material, phase, engine), keys)
    test.assertEqual(len(keys), len(cases))
    for case in cases:
        for name, value in case['metrics'].items():
            if name == 'alloc_bytes_per_frame' and value is None:
                continue
            test.assertTrue(math.isfinite(value) and value >= 0, (case, name))
        test.assertGreater(case['metrics']['mean_ms'], 0)
        test.assertAlmostEqual(case['metrics']['fps_equiv'], 1000 / case['metrics']['mean_ms'])
        test.assertTrue(math.isfinite(case['ratio_to_legacy']))
        test.assertTrue(math.isfinite(case['delta_ms']))
    for case in cases:
        legacy, shared = case['legacy_blur_executed'], case['shared_blur_executed']
        content_legacy, content_shared = case['content_legacy_blur_executed'], case['content_shared_blur_executed']
        test.assertIsInstance(legacy, bool)
        test.assertIsInstance(shared, bool)
        test.assertIsInstance(content_legacy, bool)
        test.assertIsInstance(content_shared, bool)
        test.assertEqual(case['blur_equivalent'], legacy == shared and content_legacy == content_shared)
        if case['material'] in ('flat', 'material_auto'):
            test.assertEqual((legacy, shared, content_legacy, content_shared), (False, False, False, False))
        if case['material'] == 'liquid_glass' and case['page'] in {'overview', 'cluster', 'media', 'settings', 'pit'}:
            test.assertEqual((legacy, shared, content_legacy, content_shared), (True, True, True, True), case)
        if case['material'] == 'liquid_glass' and case['page'] in {'gauge', 'graph', 'performance', 'diagnostics'}:
            test.assertEqual((legacy, shared, content_legacy, content_shared), (True, True, False, True), case)
    asymmetric = {(c['resolution'], c['profile'], c['page'], c['material'], c['phase'])
                  for c in cases if not c['blur_equivalent']}
    test.assertEqual(len(data['asymmetric_blur_cells']), 32)
    test.assertEqual(asymmetric, {(c['resolution'], c['profile'], c['page'], c['material'], c['phase'])
                                  for c in data['asymmetric_blur_cells']})
    test.assertTrue(all(c['reason'] for c in data['asymmetric_blur_cells']))
    for summary in data['equivalent_condition_summary']:
        selected = [c for c in cases if c['blur_equivalent'] and all(c[k] == summary[k] for k in ('material', 'phase', 'engine'))]
        test.assertEqual(summary['cell_count'], len(selected))
        test.assertEqual(summary['pages'], sorted({c['page'] for c in selected}))
        test.assertAlmostEqual(summary['mean_of_means_ms'], sum(c['metrics']['mean_ms'] for c in selected) / len(selected))
    test.assertEqual(sum(s['cell_count'] for s in data['equivalent_condition_summary']), sum(c['blur_equivalent'] for c in cases))
    return data


class WidgetBenchmarkTest(unittest.TestCase):
    def test_quick_cli(self):
        with tempfile.TemporaryDirectory() as tmp:
            output = Path(tmp) / 'quick.json'
            result = subprocess.run([sys.executable, str(ROOT / 'tools/benchmark_widget_canvas.py'), '--quick', '--output', str(output)],
                                    cwd=ROOT, env={**os.environ, 'PYTHONDONTWRITEBYTECODE': '1'}, capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertEqual(validate(self, output)['measured_frames_per_engine'], 1)

    def test_real_report(self):
        self.assertTrue(REPORT.is_file())
        self.assertGreater(validate(self, REPORT)['measured_frames_per_engine'], 1)


if __name__ == '__main__':
    unittest.main()
