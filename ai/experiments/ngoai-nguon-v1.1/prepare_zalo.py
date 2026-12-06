"""Dựng GT Zalo và VN82 cùng hai phép chiếu; lưu trên ổ dữ liệu."""

import argparse
import csv
import json
from collections import defaultdict
from pathlib import Path

from signa_ai.labels import load_label_map

GROUPS = {
    1: "Cấm ngược chiều",
    2: "Cấm dừng và đỗ",
    3: "Cấm rẽ",
    4: "Giới hạn tốc độ",
    5: "Cấm còn lại",
    6: "Nguy hiểm",
    7: "Hiệu lệnh",
}


def group(code):
    if code == "P.102":
        return 1
    if code in {"P.130", "P.131a"}:
        return 2
    if code in {"P.103c", "P.123a", "P.123b", "P.124a", "P.124c", "P.124d", "P.137"}:
        return 3
    if code.startswith("P.127_"):
        return 4
    if code in {"P.103a", "P.104", "P.105", "P.106a", "P.117"}:
        return 5
    if code.startswith("W.") or code == "other_warning":
        return 6
    if code in {"R.302a", "R.303"}:
        return 7
    return None


def write_json(path, data):
    path.write_text(json.dumps(data, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--zalo", type=Path, required=True)
    p.add_argument("--filter", type=Path, required=True)
    p.add_argument("--vn82", type=Path, required=True)
    p.add_argument("--colab", type=Path, required=True)
    p.add_argument("--out", type=Path, required=True)
    p.add_argument("--map", type=Path, required=True)
    args = p.parse_args()
    args.out.mkdir(parents=True, exist_ok=True)
    labels = load_label_map()
    codes = labels.names
    groups = {k: group(v) for k, v in codes.items()}
    with args.map.open("w", newline="", encoding="utf-8") as f:
        w = csv.writer(f, lineterminator="\n")
        w.writerow(["signa_id", "signa_code", "zalo_group_id", "zalo_group"])
        for k, v in codes.items():
            w.writerow([k, v, groups[k] or "", GROUPS.get(groups[k], "ignore")])
    with args.filter.open() as f:
        kept = {row["image"] for row in csv.DictReader(f) if row["near"] == "0"}
    if len(kept) < 300:
        raise ValueError(f"Chỉ còn {len(kept)} ảnh sau lọc")
    source = json.loads((args.zalo / "train_traffic_sign_dataset.json").read_text())
    images = [im for im in source["images"] if im["file_name"] in kept]
    if len(images) != len(kept):
        raise ValueError("Không có đủ GT cho ảnh đã lọc")
    image_ids = {im["id"] for im in images}
    anns = [ann for ann in source["annotations"] if ann["image_id"] in image_ids]
    for mode in ("detect", "group"):
        gt = {
            "info": {},
            "images": images,
            "categories": [{"id": 1, "name": "Biển báo"}]
            if mode == "detect"
            else [{"id": k, "name": v} for k, v in GROUPS.items()],
            "annotations": [],
        }
        for a in anns:
            ann = dict(a)
            ann["id"] = len(gt["annotations"]) + 1
            if mode == "detect":
                ann["category_id"] = 1
            gt["annotations"].append(ann)
        write_json(args.out / f"zalo-{mode}.json", gt)
    target = json.loads((args.vn82 / "coco/test.json").read_text())
    source_images, source_anns = {}, defaultdict(list)
    for split in ("train", "val", "test"):
        d = json.loads((args.colab / "coco" / f"{split}.json").read_text())
        by_id = {im["id"]: im for im in d["images"]}
        for im in d["images"]:
            source_images[Path(im["file_name"]).name] = im
        for ann in d["annotations"]:
            source_anns[Path(by_id[ann["image_id"]]["file_name"]).name].append(ann)
    mapping_path = Path(__file__).resolve().parents[2] / "data/sources/vn82-to-signa.csv"
    fixes_path = Path(__file__).resolve().parents[2] / "data/reviews/vn82-box-fixes.csv"
    with mapping_path.open() as f:
        source_codes = {int(r["source_id"]): r["signa_code"] for r in csv.DictReader(f)}
    with fixes_path.open() as f:
        fixes = {(r["image"], int(r["box_index"])): r["signa_code"] for r in csv.DictReader(f)}
    for mode in ("detect", "group"):
        gt = {
            "info": {},
            "images": target["images"],
            "categories": [{"id": 1, "name": "Biển báo"}]
            if mode == "detect"
            else [{"id": k, "name": v} for k, v in GROUPS.items()],
            "annotations": [],
        }
        for image in target["images"]:
            name = Path(image["file_name"]).name
            src = source_images[name]
            for index, item in enumerate(source_anns[name], 1):
                source_id = item["category_id"]
                code = fixes.get((src["file_name"], index), source_codes[source_id])
                if mode == "detect":
                    # Đèn tín hiệu không thuộc đối tượng biển báo.
                    cat_ids = [1]
                    crowd = int(source_id in (54, 55))
                else:
                    cat = group(code)
                    cat_ids = [cat] if cat is not None else list(GROUPS)
                    crowd = int(cat is None)
                for cat in cat_ids:
                    gt["annotations"].append(
                        {
                            "id": len(gt["annotations"]) + 1,
                            "image_id": image["id"],
                            "category_id": cat,
                            "bbox": item["bbox"],
                            "area": item["area"],
                            "iscrowd": crowd,
                        }
                    )
        write_json(args.out / f"vn82-{mode}.json", gt)
    print("Zalo ảnh", len(images), "box", len(anns), "VN82 ảnh", len(target["images"]), flush=True)


if __name__ == "__main__":
    main()
