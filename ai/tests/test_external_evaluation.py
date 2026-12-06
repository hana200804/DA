"""Kiểm tra phép chiếu nhóm và vùng bỏ qua của lượt chấm Zalo."""

import csv
import gzip
import json
import subprocess
import sys
from pathlib import Path


def test_group_projection_ignores_crowd_without_hiding_true_positives(tmp_path):
    gt = {
        "images": [{"id": 1, "file_name": "a.png", "height": 100, "width": 100}],
        "categories": [{"id": 1, "name": "one"}, {"id": 2, "name": "two"}],
        "annotations": [
            {
                "id": 1,
                "image_id": 1,
                "category_id": 1,
                "bbox": [0, 0, 10, 10],
                "area": 100,
                "iscrowd": 0,
            },
            {
                "id": 2,
                "image_id": 1,
                "category_id": 2,
                "bbox": [20, 20, 10, 10],
                "area": 100,
                "iscrowd": 0,
            },
            {
                "id": 3,
                "image_id": 1,
                "category_id": 2,
                "bbox": [40, 40, 10, 10],
                "area": 100,
                "iscrowd": 1,
            },
        ],
    }
    predictions = [
        {"image_id": 1, "category_id": 0, "bbox": [0, 0, 10, 10], "score": 0.9},
        {"image_id": 1, "category_id": 1, "bbox": [20, 20, 10, 10], "score": 0.8},
        {"image_id": 1, "category_id": 1, "bbox": [40, 40, 10, 10], "score": 0.7},
        {"image_id": 1, "category_id": 2, "bbox": [60, 60, 10, 10], "score": 0.6},
    ]
    gt_path = tmp_path / "gt.json"
    gt_path.write_text(json.dumps(gt))
    predictions_path = tmp_path / "predictions.json.gz"
    with gzip.open(predictions_path, "wt") as stream:
        json.dump(predictions, stream)
    mapping_path = tmp_path / "mapping.csv"
    with mapping_path.open("w", newline="") as stream:
        writer = csv.writer(stream)
        writer.writerow(["signa_id", "zalo_group_id"])
        writer.writerows([[0, 1], [1, 2], [2, ""]])
    output_path = tmp_path / "metrics.json"
    script = Path(__file__).resolve().parents[1] / "experiments/ngoai-nguon-v1.1/evaluate_zalo.py"
    subprocess.run(
        [
            sys.executable,
            str(script),
            "--gt",
            str(gt_path),
            "--pred",
            str(predictions_path),
            "--map",
            str(mapping_path),
            "--mode",
            "group",
            "--threshold",
            "0.31",
            "--out",
            str(output_path),
        ],
        check=True,
        capture_output=True,
    )
    result = json.loads(output_path.read_text())
    assert result["ground_truth_boxes"] == 2
    assert result["operating_point"]["precision"] == 1.0
    assert result["operating_point"]["recall"] == 1.0
    assert result["map_50"] > 0.99
