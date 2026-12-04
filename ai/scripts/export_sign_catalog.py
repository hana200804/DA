"""Sinh danh mục đóng gói từ ai/data/labels.yaml."""

from __future__ import annotations

import argparse
import json
from pathlib import Path
from shutil import copyfile

from signa_ai.labels import load_label_map, write_labels_json

ROOT = Path(__file__).resolve().parents[2]


def write_catalog(path: Path, catalog: dict) -> None:
    path.write_text(json.dumps(catalog, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def sql_literal(value: str) -> str:
    return "'" + value.replace("\\", "\\\\").replace("'", "''") + "'"


def backfill_sql(items: list[dict], version: int) -> str:
    rows = "\n  UNION ALL\n".join(
        f"SELECT {sql_literal(item['code'])} AS code, "
        f"{sql_literal(item['description'])} AS description"
        for item in items
    )
    return f"""-- Sinh từ ai/data/labels.yaml bằng ai/scripts/export_sign_catalog.py.
UPDATE sign_types AS t
JOIN (
  {rows}
) AS seed ON seed.code = t.code
SET t.description = seed.description, t.updated_at = UTC_TIMESTAMP(3)
WHERE t.label_map_version = {version} AND t.label_id IS NOT NULL
  AND (t.description IS NULL OR t.description = '');
"""


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--migration", type=Path, help="Đường dẫn đến migration Flyway mới.")
    args = parser.parse_args()

    labels = load_label_map()
    categories = [
        {"code": code.upper(), "name": name, "sortOrder": order}
        for order, (code, name) in enumerate(labels.categories.items(), start=1)
    ]
    items = []
    for sign in sorted(labels.classes, key=lambda sign: sign.code.casefold()):
        if not sign.description:
            parser.error(f"{sign.code} thiếu description")
        item = {
            "code": sign.code,
            "categoryCode": sign.category.upper(),
            "name": sign.name,
            "description": sign.description,
        }
        if sign.speed_kmh is not None:
            item["speedKmh"] = sign.speed_kmh
        item["recognizable"] = True
        items.append(item)

    catalog = {
        "categories": categories,
        "types": {"labelMapVersion": labels.version, "items": items},
    }
    assets = ROOT / "mobile/app/src/main/assets"
    write_catalog(assets / f"sign-catalog-v{labels.version}.json", catalog)
    write_labels_json(assets / "models/labels.json", labels)
    write_catalog(ROOT / "web-admin/src/catalogDefaults.json", catalog)

    source = ROOT / "ai/data/sign-icons/128"
    icons = assets / "sign-icons"
    icons.mkdir(exist_ok=True)
    for item in items:
        filename = item["code"] + ".png"
        copyfile(source / filename, icons / filename)
    copyfile(source.parent / "ATTRIBUTION.md", icons / "ATTRIBUTION.txt")

    sql = backfill_sql(items, labels.version)
    demo = ROOT / "backend/src/main/resources/db/demo/R__demo_sign_descriptions.sql"
    demo.write_text(sql, encoding="utf-8")
    if args.migration:
        with args.migration.open("x", encoding="utf-8") as migration:
            migration.write(sql)
            migration.write(
                "\nUPDATE catalog_generation SET generation = generation + 1 "
                "WHERE id = 1 AND ROW_COUNT() > 0;\n"
            )


if __name__ == "__main__":
    main()
