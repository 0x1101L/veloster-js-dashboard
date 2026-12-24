#!/usr/bin/env python3
"""Capture and compare deterministic Java2D Studio screen baselines."""
import argparse
import hashlib
import json
import os
import struct
import subprocess
import sys
import tempfile
from datetime import datetime, timedelta, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "studio"))
from dashboard_runtime import compile_runtime  # noqa: E402
from java_tools import java_tools  # noqa: E402

DEFAULT_VEHICLES = ("js", "js_n", "pd", "cn7")
DEFAULT_PAGES = ("overview", "f1", "gauges", "graphs", "performance")
DEFAULT_ENGINES = ("legacy", "widget_canvas")
DEFAULT_STATE = "received"
DEFAULT_LANG = "ko"
CLOCK = "12:00"
PNG_MAGIC = b"\x89PNG\r\n\x1a\n"
EVIDENCE = "host-java2d-synthetic-studio-runtime"


def csv_values(value, default):
    if value is None:
        return tuple(default)
    values = tuple(part.strip() for part in value.split(",") if part.strip())
    if not values:
        raise ValueError("CSV arguments must contain at least one value")
    return values


def default_themes():
    data = json.loads((ROOT / "themes/assets/themes/catalog.json").read_text(encoding="utf-8"))
    return tuple(data["themeIds"])


def png_metadata(path):
    data = path.read_bytes()
    if len(data) < 24 or data[:8] != PNG_MAGIC:
        raise ValueError("invalid PNG: " + str(path))
    width, height = struct.unpack(">II", data[16:24])
    return width, height, len(data), hashlib.sha256(data).hexdigest()


def git_head():
    result = subprocess.run(["git", "rev-parse", "--short", "HEAD"], cwd=ROOT,
                            capture_output=True, text=True, check=True)
    return result.stdout.strip()


def export_matrix(java, classes, folder, out_dir, vehicles, pages, themes, engines, state, lang, asset_root):
    assets = Path(asset_root).resolve() if asset_root else ROOT / "themes/assets"
    entries, pairwise = [], []
    for vehicle in vehicles:
        for page in pages:
            subdir = out_dir / vehicle / page
            subdir.mkdir(parents=True, exist_ok=True)
            prefs = Path(folder) / "preferences" / (vehicle + "-" + page)
            prefs.mkdir(parents=True, exist_ok=True)
            command = [java, "-Djava.awt.headless=true", "-Ddashboard.assets=" + str(assets),
                       "-Ddashboard.preferences.dir=" + str(prefs), "-Ddashboard.preview.clock=" + CLOCK,
                       "-cp", str(classes), "DashboardDesktop", "--export-comparison", str(subdir),
                       vehicle, page, state, lang, ",".join(themes), ",".join(engines)]
            result = subprocess.run(command, capture_output=True, text=True)
            if result.returncode:
                raise RuntimeError("comparison export failed: " + result.stderr)
            for line in result.stdout.splitlines():
                fields = line.split("\t")
                if fields[0] == "EXPORTED" and len(fields) == 6:
                    _, engine, theme, width, height, filepath = fields
                    path = Path(filepath).resolve()
                    actual_w, actual_h, size, digest = png_metadata(path)
                    if (actual_w, actual_h) != (int(width), int(height)):
                        raise ValueError("invalid PNG dimensions: " + str(path))
                    entries.append(dict(vehicle=vehicle, page=page, engine=engine, theme=theme,
                                        rel_path=path.relative_to(out_dir.resolve()).as_posix(),
                                        width=actual_w, height=actual_h, bytes=size, sha256=digest))
                elif fields[0] == "DIFF" and len(fields) == 4:
                    _, theme, changed, total = fields
                    changed, total = int(changed), int(total)
                    pairwise.append(dict(vehicle=vehicle, page=page, theme=theme,
                                         diff_pixels=changed, total_pixels=total,
                                         diff_ratio=changed / total if total else 0))
    expected = len(vehicles) * len(pages) * len(themes) * len(engines)
    if len(entries) != expected:
        raise RuntimeError("comparison export incomplete: expected %d PNGs, got %d" % (expected, len(entries)))
    return entries, pairwise


PIXEL_DIFF_SOURCE = r'''public final class PixelDiff {
 public static void main(String[] args) throws Exception {
  java.io.BufferedReader in=new java.io.BufferedReader(new java.io.InputStreamReader(System.in,"UTF-8"));
  String line;
  while((line=in.readLine())!=null){
   String[] p=line.split("\\t",-1);
   java.awt.image.BufferedImage a=javax.imageio.ImageIO.read(new java.io.File(p[0]));
   java.awt.image.BufferedImage b=javax.imageio.ImageIO.read(new java.io.File(p[1]));
   if(a.getWidth()!=b.getWidth()||a.getHeight()!=b.getHeight()){System.out.println(-1);continue;}
   long n=0;for(int y=0;y<a.getHeight();y++)for(int x=0;x<a.getWidth();x++)if(a.getRGB(x,y)!=b.getRGB(x,y))n++;
   System.out.println(n);
  }
 }
}'''


def pixel_diffs(java, javac, classes, folder, pairs):
    if not pairs:
        return []
    source = Path(folder) / "PixelDiff.java"
    source.write_text(PIXEL_DIFF_SOURCE, encoding="utf-8")
    subprocess.run([javac, "-encoding", "UTF-8", "-cp", str(classes), "-d", str(classes), str(source)],
                   check=True, capture_output=True, text=True)
    payload = "".join(str(a) + "\t" + str(b) + "\n" for a, b in pairs)
    result = subprocess.run([java, "-Djava.awt.headless=true", "-cp", str(classes), "PixelDiff"],
                            input=payload, capture_output=True, text=True, check=True)
    return [int(line) for line in result.stdout.splitlines()]


def render(args):
    out = Path(args.out) if args.command == "capture" else None
    if out:
        out.mkdir(parents=True, exist_ok=True)
    vehicles = csv_values(args.vehicles, DEFAULT_VEHICLES)
    pages = csv_values(args.pages, DEFAULT_PAGES)
    themes = csv_values(args.themes, default_themes())
    engines = csv_values(args.engines, DEFAULT_ENGINES)
    if any(e not in DEFAULT_ENGINES for e in engines):
        raise ValueError("engines must be legacy or widget_canvas")
    with tempfile.TemporaryDirectory(prefix="screen-layout-baseline-") as folder:
        java, classes = compile_runtime(folder)
        if args.command == "capture":
            entries, diffs = export_matrix(java, classes, folder, out, vehicles, pages, themes, engines,
                                           args.state, args.lang, args.asset_root)
            manifest = dict(timestamp=datetime.now(timezone(timedelta(hours=9))).isoformat(),
                            head=git_head(),
                            parameters=dict(vehicles=list(vehicles), pages=list(pages), themes=list(themes),
                                            engines=list(engines), state=args.state, lang=args.lang, clock=CLOCK),
                            entries=entries, pairwise_diffs=diffs, evidence_level=EVIDENCE)
            target = out / "baseline_manifest.json"
            target.write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
            print("CAPTURED %d PNGs -> %s" % (len(entries), target))
            return 0

        baseline = Path(args.baseline).resolve()
        manifest = json.loads((baseline / "baseline_manifest.json").read_text(encoding="utf-8"))
        index = {(e["vehicle"], e["page"], e["engine"], e["theme"]): baseline / e["rel_path"]
                 for e in manifest["entries"]}
        with tempfile.TemporaryDirectory(prefix="screen-layout-render-") as rendered:
            actual_root = Path(rendered)
            entries, _ = export_matrix(java, classes, folder, actual_root, vehicles, pages, themes, engines,
                                       args.state, args.lang, args.asset_root)
            pending, results = [], []
            for entry in entries:
                base_engine = args.compare_to_engine or entry["engine"]
                key = (entry["vehicle"], entry["page"], base_engine, entry["theme"])
                base = index.get(key)
                if base is None:
                    raise KeyError("baseline entry missing: " + repr(key))
                actual = actual_root / entry["rel_path"]
                _, _, _, base_sha = png_metadata(base)
                diff = 0 if base_sha == entry["sha256"] else None
                if diff is None:
                    pending.append((base, actual))
                results.append(dict(vehicle=entry["vehicle"], page=entry["page"], engine=entry["engine"],
                                    theme=entry["theme"], baseline=str(base), actual=str(actual), diff_pixels=diff))
            diff_values = iter(pixel_diffs(java, java_tools()[1], classes, folder, pending))
            for item in results:
                if item["diff_pixels"] is None:
                    item["diff_pixels"] = next(diff_values)
            mismatches = [r for r in results if r["diff_pixels"] != 0]
            total_diff = sum(max(0, r["diff_pixels"]) for r in results)
            print("COMPARED %d PNGs, mismatched=%d, total_diff_pixels=%d" %
                  (len(results), len(mismatches), total_diff))
            for engine in engines:
                group = [r for r in results if r["engine"] == engine]
                print("ENGINE %s: %d PNGs, mismatched=%d, total_diff_pixels=%d" %
                      (engine, len(group), sum(r["diff_pixels"] != 0 for r in group),
                       sum(max(0, r["diff_pixels"]) for r in group)))
            for item in mismatches[:20]:
                print("MISMATCH %s/%s/%s/%s diff_pixels=%d" %
                      (item["vehicle"], item["page"], item["engine"], item["theme"], item["diff_pixels"]))
            if args.out_report:
                Path(args.out_report).write_text(json.dumps(dict(results=results, mismatched=len(mismatches),
                                                                  total_diff_pixels=total_diff),
                                                           ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
            return 0 if not mismatches else 1


def parser():
    root = argparse.ArgumentParser(description=__doc__)
    subs = root.add_subparsers(dest="command", required=True)
    capture = subs.add_parser("capture")
    capture.add_argument("--out", required=True)
    compare = subs.add_parser("compare")
    compare.add_argument("--baseline", required=True)
    for sub in (capture, compare):
        sub.add_argument("--vehicles")
        sub.add_argument("--pages")
        sub.add_argument("--themes")
        sub.add_argument("--engines")
        sub.add_argument("--state", default=DEFAULT_STATE)
        sub.add_argument("--lang", default=DEFAULT_LANG)
        sub.add_argument("--asset-root")
    compare.add_argument("--compare-to-engine", choices=DEFAULT_ENGINES)
    compare.add_argument("--out-report")
    return root


if __name__ == "__main__":
    try:
        raise SystemExit(render(parser().parse_args()))
    except (OSError, ValueError, RuntimeError, KeyError, subprocess.CalledProcessError) as exc:
        print("ERROR: " + str(exc), file=sys.stderr)
        raise SystemExit(2)
