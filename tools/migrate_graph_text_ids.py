"""Explicitly migrate saved graph slot text styles, keeping a byte-for-byte backup.

Use --check first. This only processes paths provided by the caller; it does not
inspect or alter drafts held by a running Layout Studio process.
"""
import argparse
import copy
import json
import re
from pathlib import Path


def migrate(document):
    result = copy.deepcopy(document)
    styles = result.get("textStyles", {}).get("elements", {})
    if not isinstance(styles, dict):
        raise ValueError("textStyles.elements must be an object")
    changes = []
    suffixes = {"axis.0": "axis.max", "axis.1": "axis.middle", "axis.2": "axis.min",
                "time.0": "time.start", "time.1": "time.middle", "time.2": "time.now"}
    periods = {"graphs.period.0": "graphs.period.one_minute", "graphs.period.1": "graphs.period.five_minutes"}
    for old in list(styles):
        match = re.fullmatch(r"graphs\.slot\.([0-2])\.(.+)", old)
        current = re.fullmatch(r"graphs\.instance\.(graph_[1-3])\.(.+)", old)
        if match:
            card, suffix = "graph_" + str(int(match.group(1)) + 1), match.group(2)
        elif current:
            card, suffix = current.group(1), current.group(2)
        elif old in periods:
            card, suffix = None, None
        else:
            continue
        new = periods[old] if card is None else "graphs.instance." + card + "." + suffixes.get(suffix, suffix)
        if old == new:
            continue
        if new in styles and styles[new] != styles[old]:
            raise ValueError("conflicting graph styles: " + old + " and " + new)
        styles[new] = styles.pop(old)
        changes.append((old, new))
    return result, changes


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--check", action="store_true")
    mode.add_argument("--apply", action="store_true")
    parser.add_argument("paths", nargs="+", type=Path)
    args = parser.parse_args()
    staged = []
    seen = set()
    backups = set()
    for path in args.paths:
        resolved = path.resolve()
        if resolved in seen:
            raise ValueError(f"duplicate migration path: {path}")
        seen.add(resolved)
        backup = path.with_name(path.name + ".before-graph-id-migration")
        backup_key = backup.resolve()
        if backup_key in backups:
            raise ValueError(f"duplicate migration backup path: {backup}")
        backups.add(backup_key)
        original = path.read_bytes()
        result, changes = migrate(json.loads(original))
        staged.append((path, original, result, changes, backup))
        for old, new in changes:
            print(f"{path}: {old} -> {new}")
    if args.apply:
        for path, original, result, changes, backup in staged:
            if changes and backup.exists():
                raise FileExistsError("backup already exists: " + str(backup))
        for path, original, result, changes, backup in staged:
            if not changes:
                continue
            with backup.open("xb") as f:
                f.write(original)
            temporary = path.with_name(path.name + ".graph-id-migration.tmp")
            with temporary.open("x", encoding="utf-8") as f:
                json.dump(result, f, ensure_ascii=False, indent=2)
                f.write("\n")
            temporary.replace(path)


if __name__ == "__main__":
    main()
