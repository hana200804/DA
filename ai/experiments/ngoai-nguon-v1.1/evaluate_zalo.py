"""Đánh giá COCO sau phép chiếu không phân lớp hoặc nhóm Zalo."""

import argparse
import csv
import gzip
import json
from collections import Counter
from contextlib import redirect_stdout
from io import StringIO
from pathlib import Path

from pycocotools.coco import COCO

from signa_ai.evaluate import coco_ap, match, operating_metrics

parser = argparse.ArgumentParser()
parser.add_argument("--gt", type=Path, required=True)
parser.add_argument("--pred", type=Path, required=True)
parser.add_argument("--map", type=Path, required=True)
parser.add_argument("--mode", choices=["detect", "group"], required=True)
parser.add_argument("--threshold", type=float, required=True)
parser.add_argument("--out", type=Path, required=True)
args = parser.parse_args()
gt = json.loads(args.gt.read_text())
with gzip.open(args.pred, "rt") as f:
    predictions = json.load(f)
with args.map.open(encoding="utf-8") as f:
    mapping = {
        int(row["signa_id"]): int(row["zalo_group_id"]) if row["zalo_group_id"] else None
        for row in csv.DictReader(f)
    }
filtered = []
for pred in predictions:
    category = 1 if args.mode == "detect" else mapping[pred["category_id"]]
    if category is None:
        continue
    row = dict(pred)
    row["category_id"] = category
    row["id"] = len(filtered) + 1
    row["area"] = row["bbox"][2] * row["bbox"][3]
    row["iscrowd"] = 0
    filtered.append(row)
with redirect_stdout(StringIO()):
    truth = COCO()
    truth.dataset = gt
    truth.createIndex()
    results = COCO()
    results.dataset = {
        "images": gt["images"],
        "categories": gt["categories"],
        "annotations": filtered,
    }
    results.createIndex()
    summary, per_class = coco_ap(truth, results, list(truth.imgs))
support = Counter(a["category_id"] for a in gt["annotations"] if not a.get("iscrowd", 0))
hits = Counter()
predicted = 0
for image_id in truth.imgs:
    selected = sorted(
        (p for p in results.imgToAnns[image_id] if p["score"] >= args.threshold),
        key=lambda p: p["score"],
        reverse=True,
    )
    for ann, det in match(truth.imgToAnns[image_id], selected, same_class=True):
        if det is not None:
            predicted += 1
            if ann is not None:
                hits[det["category_id"]] += 1
metric = operating_metrics(sum(hits.values()), predicted, sum(support.values()), args.threshold)
prohibitory_total = sum(support[x] for x in range(1, 6)) if args.mode == "group" else 0
result = {
    **summary,
    "images": len(gt["images"]),
    "ground_truth_boxes": sum(support.values()),
    "predictions": len(filtered),
    "operating_point": metric,
    "prohibitory_recall": sum(hits[x] for x in range(1, 6)) / prohibitory_total
    if prohibitory_total
    else None,
    "per_class": {
        c["name"]: {
            "ap_50_95": per_class[c["id"]],
            "support": support[c["id"]],
            "recall": hits[c["id"]] / support[c["id"]] if support[c["id"]] else None,
        }
        for c in gt["categories"]
    },
}
args.out.write_text(json.dumps(result, indent=2, ensure_ascii=False), encoding="utf-8")
print(json.dumps(result, ensure_ascii=False), flush=True)
