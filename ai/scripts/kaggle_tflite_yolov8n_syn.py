"""Xuất và chấm ứng viên YOLOv8n 640 FP16 trên Kaggle CPU."""

from __future__ import annotations

import csv
import gzip
import json
import os
import shutil
import subprocess
import sys
from importlib.metadata import version
from pathlib import Path

OWNER = "nguynvnhna"
INPUT = Path("/kaggle/input")
WORK = Path("/kaggle/temp/signa-tflite")
OUTPUT = Path("/kaggle/working")
REPO = WORK / "repo"
REPO_COMMIT = "18e42c74e7de22710bd4b376c757df791248c758"
BASELINE_RUN = "yolov8n-640-v1.1-main-s0"
SYN_RUN = "yolov8n-640-v1.1-syn-main-s0"
CONFIG = "640-fp16"
SIZE, THREADS, TARGET_RECALL = 640, 2, 0.85

# Chỉ điền (SHA-256 của model.tflite, ngưỡng val chính xác) sau khi khóa trong PR.
TEST_LOCK: tuple[str, float] | None = None

# Cùng phiên bản với notebook export_tflite_v1.1.ipynb.
PACKAGES = {
    "torch": "2.8.0+cpu",
    "torchvision": "0.23.0+cpu",
    "ultralytics": "8.3.203",
    "ultralytics-thop": "2.2.5",
    "numpy": "1.26.4",
    "opencv-python": "4.11.0.86",
    "pillow": "11.3.0",
    "pyyaml": "6.0.2",
    "pycocotools": "2.0.10",
    "tensorflow": "2.19.0",
    "keras": "3.9.2",
    "tf-keras": "2.19.0",
    "onnx": "1.17.0",
    "onnx2tf": "1.28.2",
    "onnxruntime": "1.18.1",
    "onnxslim": "0.1.71",
    "onnx-graphsurgeon": "0.5.8",
    "ai-edge-litert": "1.2.0",
    "sng4onnx": "1.0.4",
    "protobuf": "5.29.5",
    "h5py": "3.11.0",
    "ml-dtypes": "0.5.1",
}


def prepare() -> None:
    WORK.mkdir(parents=True, exist_ok=True)
    subprocess.run(["git", "init", "-q", REPO], check=True)
    subprocess.run(
        [
            "git",
            "-C",
            REPO,
            "fetch",
            "-q",
            "--depth=1",
            "https://github.com/hana200804/DA.git",
            REPO_COMMIT,
        ],
        check=True,
    )
    subprocess.run(["git", "-C", REPO, "checkout", "-q", "--detach", "FETCH_HEAD"], check=True)
    subprocess.run([sys.executable, "-m", "pip", "install", "-q", "uv==0.9.7"], check=True)
    uv = (sys.executable, "-m", "uv")
    python = WORK / "venv/bin/python"
    subprocess.run([*uv, "venv", "--python", "3.11", python.parents[1]], check=True)
    subprocess.run(
        [
            *uv,
            "pip",
            "install",
            "--python",
            python,
            "--index",
            "https://download.pytorch.org/whl/cpu",
            "--index-strategy",
            "unsafe-best-match",
            *(f"{name}=={pin}" for name, pin in PACKAGES.items()),
        ],
        check=True,
    )
    subprocess.run([*uv, "pip", "check", "--python", python], check=True)
    env = dict(
        os.environ,
        CUDA_VISIBLE_DEVICES="-1",
        MPLBACKEND="Agg",
        PYTHONPATH=os.pathsep.join(map(str, (REPO / "ai", REPO / "ai/src"))),
        YOLO_AUTOINSTALL="false",
    )
    subprocess.run([python, "-u", Path(__file__).resolve(), "--score"], env=env, check=True)


def mount(slug: str) -> Path:
    for path in (INPUT / "datasets" / OWNER / slug, INPUT / slug):
        if path.is_dir():
            return path
    raise FileNotFoundError(f"Thiếu nguồn Kaggle {OWNER}/{slug} trong {INPUT}")


def score() -> None:
    from scripts.export_tflite import (
        IOU,
        MAX_DET,
        calibration_config,
        cpu_model,
        export_model,
        predict_val,
        sha256,
        split_paths,
    )
    from signa_ai.dataset import write_json
    from signa_ai.detection import EVAL_CONFIDENCE
    from signa_ai.evaluate import evaluate
    from signa_ai.labels import load_label_map

    experiments = REPO / "ai/experiments"
    baseline = json.loads(
        (experiments / BASELINE_RUN / "tflite-640-fp16-evaluation/test-config.json").read_text()
    )
    source = json.loads((experiments / SYN_RUN / "evaluation/export-config.json").read_text())
    split = "val" if TEST_LOCK is None else "test"
    dataset = mount("signa-v1-1") / "v1.1"
    manifest = dataset / "manifest.csv"
    gt_path = dataset / "coco" / f"{split}.json"
    labels_path = REPO / "ai/data/labels.yaml"
    input_hashes = {
        "manifest_sha256": sha256(manifest),
        "gt_sha256": sha256(gt_path),
        "label_map_sha256": sha256(labels_path),
    }
    if input_hashes != {
        "manifest_sha256": baseline["manifest_sha256"],
        "gt_sha256": baseline["splits"][split]["gt_sha256"],
        "label_map_sha256": baseline["label_map_sha256"],
    }:
        raise ValueError(f"SHA-256 của bộ chấm {split} lệch cấu hình v1.1")
    truth = json.loads(gt_path.read_text())
    images = truth["images"]
    labels = load_label_map(labels_path)
    if sorted(image["file_name"] for image in images) != split_paths(dataset, manifest, split):
        raise ValueError(f"Danh sách COCO {split} lệch manifest")

    cpu = {"cpu_count": os.cpu_count(), "cpu_model": cpu_model(), "cpu_threads": THREADS}
    identity = {
        "repo_commit": REPO_COMMIT,
        "runner_sha256": sha256(Path(__file__)),
        **input_hashes,
        "dataset": f"{OWNER}/signa-v1-1",
        "python": sys.version.split()[0],
        "versions": {name: version(name) for name in PACKAGES},
        "label_map_version": labels.version,
        "size": SIZE,
        "precision": "fp16",
        "batch": 1,
        "opset": 19,
        "nms_in_model": False,
        "conf": EVAL_CONFIDENCE,
        "iou": IOU,
        "max_det": MAX_DET,
        **cpu,
        "cpu_warmup": 5,
    }
    rows = []

    def measure(run: str, model: Path, directory: Path, threshold: float | None = None) -> None:
        directory.mkdir(parents=True, exist_ok=True)
        model_sha = sha256(model)
        predictions, cpu_ms, tensors = predict_val(
            model, dataset, images, labels, "yolov8", SIZE, False, num_threads=THREADS
        )
        if any(tensor["dtype"] != "float32" for tensor in tensors.values()):
            raise ValueError(f"TFLite của {run} lệch hợp đồng I/O float32")
        metrics = evaluate(
            truth,
            predictions,
            labels,
            manifest=manifest,
            threshold=threshold,
            target_prohibitory_recall=TARGET_RECALL if split == "val" else None,
        )
        size_bytes = model.stat().st_size
        size_mb = size_bytes / 1_000_000
        metrics["cost"].update(size_mb=size_mb, cpu_ms=cpu_ms)
        raw = json.dumps(predictions, separators=(",", ":"), allow_nan=False).encode()
        pred_path = directory / f"predictions-{split}.json.gz"
        pred_path.write_bytes(gzip.compress(raw, mtime=0))
        metrics_path = directory / f"metrics-{split}.json"
        write_json(metrics_path, metrics)
        if split == "val":
            phone = metrics["prohibitory_operating_point"]
            threshold = phone["threshold"]
            rows.append(
                {
                    "run": run,
                    "config": CONFIG,
                    "size_mb": size_mb,
                    "cpu_ms_per_image": cpu_ms,
                    **cpu,
                    "map_50": metrics["map_50"],
                    "map_50_95": metrics["map_50_95"],
                    "f1_conf": metrics["operating_point"]["threshold"],
                    "f1_prohibitory_recall": metrics["prohibitory_recall"],
                    "phone_conf": phone["threshold"],
                    "phone_prohibitory_recall": phone["prohibitory_recall"],
                    "phone_precision": phone["precision"],
                    "phone_target_met": phone["target_met"],
                }
            )
            print(rows[-1], flush=True)
        write_json(
            directory / ("export-meta.json" if split == "val" else "test-config.json"),
            {
                "identity": {
                    **identity,
                    "source_run": run,
                    "weights_sha256": (
                        source["weights_sha256"]
                        if run == SYN_RUN
                        else baseline["source_weights_sha256"]
                    ),
                },
                "evaluation_split": split,
                "operating_conf": threshold,
                "size_bytes": size_bytes,
                "size_mb": size_mb,
                "tensors": tensors,
                "sha256": {
                    "model.tflite": model_sha,
                    pred_path.name: sha256(pred_path),
                    metrics_path.name: sha256(metrics_path),
                },
            },
        )

    if TEST_LOCK is not None:
        locked_sha, threshold = TEST_LOCK
        matches = [
            path for path in INPUT.glob(f"**/{CONFIG}/model.tflite") if sha256(path) == locked_sha
        ]
        if len(matches) != 1 or not EVAL_CONFIDENCE <= threshold <= 1:
            raise ValueError("Cần đúng một tệp TFLite và ngưỡng khớp khóa val trong PR")
        measure(SYN_RUN, matches[0], OUTPUT / CONFIG, threshold)
    else:
        baseline_model = REPO / "mobile/app/src/main/assets/models/yolov8n-640-fp16.tflite"
        if sha256(baseline_model) != baseline["model_sha256"]:
            raise ValueError("SHA-256 TFLite đối chứng lệch hồ sơ")
        original_weights = mount("signa-yolov8n-640-syn-export-weights") / "best.pt"
        if sha256(original_weights) != source["weights_sha256"]:
            raise ValueError("SHA-256 best.pt của syn lệch evaluation/export-config.json")
        weights = WORK / "best.pt"
        shutil.copyfile(original_weights, weights)
        config, _ = calibration_config(
            WORK, dataset, labels, split_paths(dataset, manifest, "train"), "yolov8"
        )
        exported = export_model(weights, labels, "yolov8", SIZE, False, config, None)
        directory = OUTPUT / CONFIG
        directory.mkdir(parents=True, exist_ok=True)
        model = directory / "model.tflite"
        shutil.copyfile(exported, model)
        measure(SYN_RUN, model, directory)
        measure(BASELINE_RUN, baseline_model, OUTPUT / "baseline")
        with (OUTPUT / "tflite-summary.csv").open("w", encoding="utf-8", newline="") as stream:
            writer = csv.DictWriter(stream, fieldnames=list(rows[0]))
            writer.writeheader()
            writer.writerows(rows)
    # Dấu hoàn thành cho bot Kaggle đọc qua bộ lọc meta.json.
    write_json(
        OUTPUT / "meta.json",
        {"evaluation_split": split, "runner_sha256": identity["runner_sha256"]},
    )


if __name__ == "__main__":
    if sys.argv[1:] == ["--score"]:
        score()
    else:
        prepare()
