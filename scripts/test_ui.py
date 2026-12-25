#!/usr/bin/env python3
"""Run the Python UI tests, each module as its own process, several at a time.

  python3 scripts/test_ui.py                    all modules, about a minute
  python3 scripts/test_ui.py test_glass_screen  only the named modules
"""
from concurrent.futures import ThreadPoolExecutor
import os
from pathlib import Path
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]


def run(name):
    result = subprocess.run([sys.executable, '-B', '-m', 'unittest', 'discover', '-s', 'tests', '-p', name + '.py'],
                            cwd=ROOT, capture_output=True, text=True)
    return name, result.returncode, result.stdout + result.stderr


def main():
    names = sys.argv[1:] or sorted(p.stem for p in (ROOT / 'tests').glob('test_*.py'))
    missing = [n for n in names if not (ROOT / 'tests' / (n + '.py')).is_file()]
    if missing:
        raise SystemExit('No such module: ' + ', '.join(missing))
    with ThreadPoolExecutor(max(1, min(8, (os.cpu_count() or 4) // 2))) as pool:
        results = list(pool.map(run, names))
    failed = [r for r in results if r[1]]
    for name, _, output in failed:
        print('=== ' + name + '\n' + output)
    for name, code, output in results:
        if not code and 'skipped=' in output:
            print('Has skipped tests: ' + name)
    print('%d of %d modules pass' % (len(results) - len(failed), len(results)))
    return 1 if failed else 0


if __name__ == '__main__':
    sys.exit(main())
