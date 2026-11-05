"""Append resource-backed translations without changing existing resource IDs.

Usage: python tools/sync_ui_resources.py path/to/additions.json
Input: {legacy_literal: {"en": english_copy, "id": indonesian_copy}}.
Preserves existing aliases/keys and rejects conflicting translations.
"""
from pathlib import Path
import hashlib
import json
import re
import sys
from xml.sax.saxutils import escape

ROOT = Path(__file__).resolve().parents[1]


def android_text(value):
    value = value.replace("\\", "\\\\").replace("'", "\\'").replace('"', '\\"')
    return escape(value.replace("\n", "\\n").replace("\t", "\\t"))


def sync(additions):
    assets = ROOT / "app/src/main/assets"
    catalog_path = assets / "ui-copy.json"
    index_path = assets / "ui-resource-index.json"
    catalog = json.loads(catalog_path.read_text(encoding="utf-8"))
    index = json.loads(index_path.read_text(encoding="utf-8"))
    pairs = {(row["en"], row["id"]): index[raw] for raw, row in catalog.items()}
    pending = {"en": [], "id": []}
    count = 0
    for raw, row in additions.items():
        assert set(row) == {"en", "id"} and all(isinstance(v, str) and v.strip() for v in row.values())
        if raw in catalog:
            assert catalog[raw] == row, f"Conflicting existing translation: {raw}"
            continue
        pair = (row["en"], row["id"])
        key = pairs.get(pair)
        if key is None:
            slug = re.sub(r"[^a-z0-9]+", "_", row["en"].lower()).strip("_")[:55]
            key = "ui_" + slug + "_" + hashlib.sha256(raw.encode("utf-8")).hexdigest()[:8]
            assert key not in index.values(), "Resource ID collision"
            for locale in pending:
                pending[locale].append(f'    <string name="{key}" formatted="false">{android_text(row[locale])}</string>')
            pairs[pair] = key
        index[raw] = key
        catalog[raw] = row
        count += 1
    # Validate everything before touching the source files.
    assert set(catalog) == set(index)
    updates = {}
    for locale, folder in [("en", "values"), ("id", "values-in")]:
        path = ROOT / f"app/src/main/res/{folder}/ui_strings.xml"
        source = path.read_text(encoding="utf-8")
        assert source.count("</resources>") == 1
        updates[path] = source.replace("</resources>", "\n".join(pending[locale]) + "\n</resources>") if pending[locale] else source
    updates[catalog_path] = json.dumps(catalog, ensure_ascii=False, indent=2) + "\n"
    updates[index_path] = json.dumps(index, ensure_ascii=False, indent=2) + "\n"
    for path, text in updates.items():
        path.write_text(text, encoding="utf-8")
    print(f"Added {count} aliases, {len(pending['en'])} paired resources")


if __name__ == "__main__":
    sync(json.loads(Path(sys.argv[1]).read_text(encoding="utf-8")))
