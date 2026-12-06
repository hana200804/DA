"""Chấm bộ ảnh Mapillary đã qua QC bằng các cấu hình khóa trên val VN82."""

from __future__ import annotations

import argparse
import json
import os
import tempfile
from dataclasses import dataclass
from pathlib import Path

import numpy as np
from PIL import Image

from scripts.export_tflite import predict_val
from scripts.mapillary_dataset import AI_ROOT, DEFAULT_CACHE, MANIFEST, records, sha256
from signa_ai.dataset import write_json
from signa_ai.detection import EVAL_CONFIDENCE, to_coco_predictions
from signa_ai.evaluate import evaluate
from signa_ai.labels import DEFAULT_PATH, LabelMap, load_label_map

STATE = Path.home() / ".local/state/signa-full-local"
SMOKE_COUNT = 10


@dataclass(frozen=True)
class Model:
    relative_path: Path
    digest: str
    threshold: float


MODELS = {
    "yolov5s": Model(
        Path("models/yolov5s/best.pt"),
        "f47138cc1af5db74e912d0a86ca397eee69edf2f644d2f82383a68452c966a0f",
        0.4176335334777832,
    ),
    "yolov8s-960-syn": Model(
        Path("models/yolov8s-960-syn/best.pt"),
        "0c112880f3ee2f90d645d129b9c80e53af93479f61f2ea57f77a1b8459b41f89",
        0.31058818101882935,
    ),
    "detr-r50": Model(
        Path("models/detr-r50/best.pt"),
        "d0f90fc5d92fa406ea2e4d96003c4714e075ca30b41f48febd3f68e57a50a179",
        0.706530917812261,
    ),
    "yolov8n-tflite": Model(
        Path("public-source/mobile/app/src/main/assets/models/yolov8n-640-fp16.tflite"),
        "63738ac0f4e006c1e0ec3aab341a624c64cf5eaf9790cded56cc3d329ff31ad0",
        0.05004703998565674,
    ),
}


def evaluation_input(truth: dict, manifest: list[dict], *, smoke: bool) -> dict:
    source = "mapillary-prelabels" if smoke else "human-qc"
    if truth.get("info", {}).get("source") != source:
        raise ValueError(f"Cần COCO có nguồn {source}")
    if truth["info"].get("split") != "test":
        raise ValueError("COCO Mapillary phải thuộc tập test")
    images = {image["id"]: image for image in truth["images"]}
    by_id = {int(row["image_id"]): row for row in manifest}
    if len(images) != len(truth["images"]) or images.keys() != by_id.keys():
        raise ValueError("Danh sách ảnh COCO không khớp manifest")
    for key, row in by_id.items():
        image = images[key]
        if (
            image["file_name"] != row["path"]
            or image["width"] != int(row["width"])
            or image["height"] != int(row["height"])
            or image["tags"] != [row["condition"]]
        ):
            raise ValueError(f"Ảnh COCO {key} không khớp metadata trong manifest")
    if not smoke:
        return truth
    if len(manifest) < SMOKE_COUNT:
        raise ValueError("Cần đủ 10 ảnh để chạy thử")
    # Manifest lưu theo thứ tự chọn mẫu, ưu tiên các chuỗi khác nhau ở đầu danh sách.
    ordered_ids = list(by_id)
    keep = set(ordered_ids[:SMOKE_COUNT])
    annotated_ids = {ann["image_id"] for ann in truth["annotations"]}
    if not keep & annotated_ids:
        # Một ảnh có box đủ để thử đường đi của nhãn qua bộ chấm.
        for key in ordered_ids[SMOKE_COUNT:]:
            if key in annotated_ids:
                keep.remove(ordered_ids[SMOKE_COUNT - 1])
                keep.add(key)
                break
    picked = [ann for ann in truth["annotations"] if ann["image_id"] in keep]
    if not picked:
        raise ValueError("10 ảnh chạy thử cần có ít nhất một box từ Mapillary")
    return {
        **truth,
        "images": [images[key] for key in by_id if key in keep],
        "annotations": picked,
    }


def predict(
    name: str, weights: Path, cache: Path, images: list[dict], labels: LabelMap, threads: int
) -> list[dict]:
    if name == "yolov8n-tflite":
        from ai_edge_litert.interpreter import Interpreter

        results, _, _ = predict_val(
            weights,
            cache,
            images,
            labels,
            "yolov8",
            640,
            False,
            num_threads=threads,
            interpreter_class=Interpreter,
        )
        return results

    import torch

    torch.set_num_threads(threads)
    if name == "detr-r50":
        from signa_ai.detr import load_detr_checkpoint, predict_detr

        detr = load_detr_checkpoint(weights, labels, device="cpu")
        output = []
        for image in images:
            with Image.open(cache / image["file_name"]) as source:
                detections = predict_detr(detr, source)
            output.extend(to_coco_predictions(image["id"], detections, labels))
        return output

    if name == "yolov5s":
        from service.yolov5 import YoloV5Detector

        os.environ.setdefault("SIGNA_YOLOV5_REPO", str(STATE / "yolov5"))
        detector = YoloV5Detector(weights, labels, "models-v1.1", "cpu")
    else:
        from service.yolov8 import YoloV8Detector

        detector = YoloV8Detector(weights, labels, "models-v1.1", "cpu", imgsz=960)

    output = []
    for image in images:
        with Image.open(cache / image["file_name"]) as source:
            pixels = np.asarray(source.convert("RGB"))
        detections = detector.predict(pixels, conf=EVAL_CONFIDENCE, iou=0.7)
        output.extend(to_coco_predictions(image["id"], detections, labels))
    return output


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--cache", default=DEFAULT_CACHE, type=Path)
    parser.add_argument("--gt", required=True, type=Path)
    parser.add_argument("--manifest", default=MANIFEST, type=Path)
    parser.add_argument("--model", required=True, choices=MODELS)
    parser.add_argument("--weights", type=Path)
    parser.add_argument("--threads", type=int, default=2)
    parser.add_argument("--smoke", action="store_true", help="Chỉ kiểm pipeline trên 10 ảnh")
    args = parser.parse_args()
    if args.threads < 1:
        parser.error("--threads phải dương")
    model = MODELS[args.model]
    weights = (args.weights or STATE / model.relative_path).expanduser().resolve()
    cache = args.cache.expanduser().resolve()
    if cache.is_relative_to(AI_ROOT.parent):
        parser.error("Cache Mapillary phải ở ngoài repo")
    destination = cache / "evaluation" / args.model
    os.environ["CUDA_VISIBLE_DEVICES"] = ""
    try:
        if not args.smoke and destination.exists():
            raise ValueError(f"Kết quả đã tồn tại: {destination}")
        manifest = records(args.manifest)
        gt = evaluation_input(
            json.loads(args.gt.read_text(encoding="utf-8")), manifest, smoke=args.smoke
        )
        hashes = {row["path"]: row["sha256"] for row in manifest}
        for image in gt["images"]:
            if sha256(cache / image["file_name"]) != hashes[image["file_name"]]:
                raise ValueError(f"Ảnh khác SHA-256 trong manifest: {image['id']}")
        if sha256(weights) != model.digest:
            raise ValueError(f"Trọng số {args.model} khác bản đã khóa trên val")
        labels = load_label_map(DEFAULT_PATH)
        predictions = predict(args.model, weights, cache, gt["images"], labels, args.threads)
        metrics = evaluate(
            gt, predictions, labels, manifest=args.manifest, threshold=model.threshold
        )
        if args.smoke:
            print(f"{args.model}: luồng CPU và bộ chấm đã chạy trên 10 ảnh")
            return

        destination.parent.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory(dir=destination.parent) as temporary:
            staging = Path(temporary) / args.model
            staging.mkdir()
            write_json(staging / "predictions.json", predictions)
            write_json(staging / "metrics.json", metrics)
            write_json(
                staging / "config.json",
                {
                    "model": args.model,
                    "device": "cpu",
                    "weights_sha256": model.digest,
                    "operating_threshold": model.threshold,
                    "export_confidence": EVAL_CONFIDENCE,
                    "ground_truth_sha256": sha256(args.gt),
                    "manifest_sha256": sha256(args.manifest),
                },
            )
            staging.rename(destination)
    except (OSError, ValueError) as error:
        parser.exit(1, f"Lỗi: {error}\n")


if __name__ == "__main__":
    main()
