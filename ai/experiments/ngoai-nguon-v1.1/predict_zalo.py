"""Suy luận trên tập Zalo đã lọc, giữ cấu hình test đã khóa."""

import argparse
import gzip
import json
from pathlib import Path

from signa_ai.labels import load_label_map

parser = argparse.ArgumentParser()
parser.add_argument("--gt", type=Path, required=True)
parser.add_argument("--images", type=Path, required=True)
parser.add_argument("--model", type=Path, required=True)
parser.add_argument("--kind", choices=["yolov8s", "tflite"], required=True)
parser.add_argument("--out", type=Path, required=True)
args = parser.parse_args()
gt = json.loads(args.gt.read_text())
labels = load_label_map()
if args.kind == "tflite":
    from ai_edge_litert.interpreter import Interpreter

    from scripts.export_tflite import predict_val

    records, latency, meta = predict_val(
        args.model,
        args.images,
        gt["images"],
        labels,
        "yolov8",
        640,
        False,
        num_threads=2,
        interpreter_class=Interpreter,
    )
    print("tflite ms per image", latency, "tensor metadata", meta, flush=True)
else:
    import torch
    from ultralytics import YOLO

    torch.set_num_threads(2)
    model = YOLO(str(args.model))
    if model.names != labels.names:
        raise ValueError("Checkpoint không khớp danh mục lớp")
    records = []
    for index, image in enumerate(gt["images"]):
        result = model.predict(
            str(args.images / image["file_name"]),
            imgsz=960,
            conf=0.001,
            iou=0.7,
            max_det=300,
            device="cpu",
            verbose=False,
        )[0]
        for xyxy, score, cls in zip(
            result.boxes.xyxy.cpu().tolist(),
            result.boxes.conf.cpu().tolist(),
            result.boxes.cls.cpu().tolist(),
            strict=True,
        ):
            x1, y1, x2, y2 = xyxy
            records.append(
                {
                    "image_id": image["id"],
                    "category_id": int(cls),
                    "bbox": [x1, y1, x2 - x1, y2 - y1],
                    "score": score,
                }
            )
        if index % 100 == 0:
            print("images", index, flush=True)
with gzip.open(args.out, "wt") as stream:
    json.dump(records, stream, separators=(",", ":"))
print("predictions", len(records), flush=True)
