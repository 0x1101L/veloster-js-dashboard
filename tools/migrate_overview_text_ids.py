"""Migrate unambiguous overview group text IDs with byte-for-byte backups.

Instance IDs and DCT numeric IDs cannot be inferred safely: a card's signal or
single/dual DCT presentation may have changed. Those require explicit review.
This tool cannot see unsaved drafts held by a running Layout Studio.
"""
import argparse
import copy
import json
import re
from pathlib import Path


KEYS = {
    "tire_pressure": ("front_left", "front_right", "rear_left", "rear_right"),
    "stability": ("tcs", "esc", "abs"),
    "fuel_economy": ("cluster", "range"),
}
PATTERN = re.compile(r"overview\.(card|instance)\.([a-z0-9_]+)\.(label|value)\.(\d+)")


def migrate(document):
    result = copy.deepcopy(document)
    elements = result.get("textStyles", {}).get("elements", {})
    if not isinstance(elements, dict):
        raise ValueError("textStyles.elements must be an object")
    changes, unresolved = [], []
    for old in list(elements):
        match = PATTERN.fullmatch(old)
        if not match:
            continue
        group, kind, field, index = match.groups()
        keys = KEYS.get(kind) if group == "card" else None
        index = int(index)
        if keys is None or index >= len(keys):
            unresolved.append(old)
            continue
        new = f"overview.card.{kind}.{field}.{keys[index]}"
        if new in elements and elements[new] != elements[old]:
            raise ValueError(f"conflicting overview styles: {old} and {new}")
        elements[new] = elements.pop(old)
        changes.append((old, new))
    return result, changes, unresolved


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
        backup = path.with_name(path.name + ".before-overview-id-migration")
        backup_key = backup.resolve()
        if backup_key in backups:
            raise ValueError(f"duplicate migration backup path: {backup}")
        backups.add(backup_key)
        original = path.read_bytes()
        result, changes, unresolved = migrate(json.loads(original))
        if args.apply and unresolved:
            raise ValueError(f"ambiguous overview IDs in {path}: {', '.join(unresolved)}")

        for old, new in changes:
            print(f"{path}: {old} -> {new}")
        for old in unresolved:
            print(f"{path}: manual review required: {old}")
        staged.append((path, original, result, changes, backup))
    if args.apply:
        for path, original, result, changes, backup in staged:
            if changes and backup.exists():
                raise FileExistsError("backup already exists: " + str(backup))
        for path, original, result, changes, backup in staged:
            if not changes:
                continue
            with backup.open("xb") as f:
                f.write(original)
            temporary = path.with_name(path.name + ".overview-id-migration.tmp")
            with temporary.open("x", encoding="utf-8") as f:
                json.dump(result, f, ensure_ascii=False, indent=2)
                f.write("\n")
            temporary.replace(path)


if __name__ == "__main__":
    main()
