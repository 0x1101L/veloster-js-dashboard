#!/usr/bin/env python3
"""Layout Studio for Dashboard theme and layout files."""
import argparse
from pathlib import Path

from dashboard_runtime import export_comparison

from layout_editor_host import run
from layout_editor_runtime import check


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="validate an isolated layout edit with the production renderer")
    parser.add_argument("--engine", choices=("legacy", "widget_canvas"))
    parser.add_argument("--export-comparison", type=Path)
    parser.add_argument("--vehicle", default="js", choices=("js", "js_n", "pd", "cn7"))
    parser.add_argument("--page", default="overview", choices=("overview", "f1", "gauges", "graphs", "performance", "settings", "diagnostics"))
    parser.add_argument("--state", default="received", choices=("received", "waiting", "invalid", "held", "expired"))
    parser.add_argument("--lang", default="ko", choices=("ko", "en"))
    parser.add_argument("--themes", default="original,material_auto_cowork,f1_2")
    parser.add_argument("--engines", default="legacy,widget_canvas")
    parser.add_argument("--asset-root", type=Path, help=argparse.SUPPRESS)
    args = parser.parse_args()
    if args.check:
        check()
        return
    if args.export_comparison:
        manifest = export_comparison(args.export_comparison, args.vehicle, args.page, args.state,
                                     args.lang, args.themes.split(","), args.engines.split(","), args.asset_root)
        for item in manifest["files"]:
            print(item["path"])
        print(Path(args.export_comparison).resolve() / "comparison_manifest.json")
        return
    run(engine=args.engine)


if __name__ == "__main__":
    main()
