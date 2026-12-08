# Theme text-ID migration safety

`tools/migrate_overview_text_ids.py` and `tools/migrate_graph_text_ids.py` rewrite only caller-supplied `fonts.json` paths. Run `--check` before `--apply`; neither command inspects drafts held by a running Layout Studio session. `--apply` stages and parses every supplied input before writing, refuses paths that alias each other, unresolved overview IDs, conflicting destinations, or an existing `.before-*-id-migration` backup. It creates a byte-for-byte backup before replacing a changed file. An existing backup is never overwritten or treated as proof that the current file is unchanged. A crash or I/O failure during a multi-file apply may still leave a partially migrated set; inspect each target and backup before retrying. Run against disposable fixtures first. Do not apply to users' saved theme data without approval.

Host regression coverage: `python3 tests/test_layout_editor.py -k migration`. The tests cover read-only check, ambiguity/conflict rejection, all-input validation before writes, alias rejection, existing backup preservation, newly-created backup preservation and idempotent reruns. Actual settings migration is outside host test scope.

`studio/layout_editor.py --check` validates editor/preview source isolation. This demonstrates that working drafts are separate from source until explicit save; it does not constitute a backup of in-memory drafts or recover a draft after process exit.

Verified limitation: in-memory drafts held by an active process are not backed up by the migration CLI. Save/export or capture an external copy before process exit when draft recovery is required.
