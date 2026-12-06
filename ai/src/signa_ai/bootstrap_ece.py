"""Đo độ bất định của COCO AP và hiệu chỉnh confidence từ dự đoán VN82 v1.1."""

from __future__ import annotations

import argparse
import csv
import gzip
import hashlib
import json
import math
from concurrent.futures import ProcessPoolExecutor
from contextlib import redirect_stdout
from dataclasses import dataclass
from importlib.metadata import version
from io import StringIO
from operator import itemgetter
from pathlib import Path
from time import perf_counter

import numpy as np
from pycocotools.coco import COCO
from pycocotools.cocoeval import COCOeval

from signa_ai.evaluate import coco_inputs, match, mean_ap
from signa_ai.labels import DEFAULT_PATH, LabelMap, load_label_map

METRICS = ("map_50", "map_50_95")
SPLIT_SHA256 = {
    "test": "38cad06f9b0c2960d4c4049f0ebd0de71f8bcefbef472022af10acc0031a9950",
    "val": "e3ccd276014eadd148030941675efeaf06db1c1ad8deddcd80747d40ec8b08e2",
}
PAIRS = (
    ("yolov5s-640-v1.1-main-s0", "yolov8s-640-v1.1-main-s0"),
    ("yolov8s-960-v1.1-syn-main-s0", "yolov8s-640-v1.1-main-s0"),
    ("yolov8s-640-v1.1-main-s0", "detr-r50-640-v1.1-main-s0"),
)
NAMES = {
    "detr-r50-640-v1.1-main-s0": "DETR-R50 640",
    "yolov5n-640-v1.1-main-s0": "YOLOv5n 640",
    "yolov5s-640-v1.1-main-s0": "YOLOv5s 640",
    "yolov8n-640-v1.1-main-s0": "YOLOv8n 640",
    "yolov8s-640-v1.1-main-s0": "YOLOv8s 640",
    "yolov8s-960-v1.1-main-s0": "YOLOv8s 960",
    "yolov8s-960-v1.1-syn-main-s0": "YOLOv8s 960-syn",
    "yolov8n-640-v1.1-main-s0-tflite-fp16": "YOLOv8n TFLite 640 FP16",
    "yolov8n-640-v1.1-syn-main-s0-tflite-fp16": "YOLOv8n-syn TFLite 640 FP16",
}


@dataclass(frozen=True)
class ModelRun:
    key: str
    test: Path
    val: Path | None
    published: dict


def load_runs(root: Path) -> list[ModelRun]:
    with (root / "test-v1.1.csv").open(encoding="utf-8", newline="") as stream:
        published = {row["run"]: row for row in csv.DictReader(stream)}

    found = {}
    for test in sorted(root.glob("*/*/predictions-test.json.gz")):
        key = test.parents[1].name
        val_dir = test.parent
        if test.parent.name.startswith("tflite-"):
            key += "-tflite-fp16"
        if test.parent.name == "tflite-test":
            val_dir = test.parents[1] / "tflite-val" / "640-fp16"
        repro = val_dir / "predictions-val-repro.json.gz"
        val_files = sorted(val_dir.glob("predictions-val*.json.gz"))
        val = repro if repro.is_file() else next(iter(val_files), None)
        if key in found:
            raise ValueError(f"Có nhiều tệp test cho {key}")
        reference = published.get(key)
        if reference is None:
            metrics = json.loads(test.with_name("metrics-test.json").read_bytes())
            reference = {**metrics, "threshold": metrics["operating_point"]["threshold"]}
        found[key] = ModelRun(key, test, val, reference)

    missing = published.keys() - found.keys()
    if missing:
        raise ValueError(f"Thiếu dự đoán test đã công bố: {', '.join(sorted(missing))}")
    return [found[key] for key in (*published, *sorted(found.keys() - published.keys()))]


def read_predictions(path: Path, expected_sha: str | None = None) -> tuple[list[dict], str]:
    raw = gzip.decompress(path.read_bytes())
    digest = hashlib.sha256(raw).hexdigest()
    if expected_sha and digest != expected_sha:
        raise ValueError(f"SHA-256 dự đoán không khớp: {path}")
    return json.loads(raw), digest


def bootstrap_draws(n_images: int, replicates: int, seed: int) -> np.ndarray:
    rng = np.random.default_rng(seed)
    draws = rng.integers(n_images, size=(replicates, n_images), dtype=np.int32)
    # COCO sắp theo ID ảnh trước khi xếp hạng ổn định các score bằng nhau.
    draws.sort(axis=1)
    return draws


class ImageBootstrap:
    def __init__(self, truth: COCO, predictions: COCO):
        self.coco = COCOeval(truth, predictions, "bbox")
        # Giữ phạm vi all và maxDets=100 của evaluate.py cho hai AP gộp.
        self.coco.params.areaRng = self.coco.params.areaRng[:1]
        self.coco.params.areaRngLbl = self.coco.params.areaRngLbl[:1]
        self.coco.params.maxDets = self.coco.params.maxDets[-1:]
        with redirect_stdout(StringIO()):
            self.coco.evaluate()
        self.per_image = np.asarray(self.coco.evalImgs, dtype=object).reshape(
            -1, len(self.coco.params.imgIds)
        )

    def score(self, draw: np.ndarray) -> tuple[float, float]:
        # Mỗi ô là một bản sao độc lập của kết quả ghép trong ảnh. COCOeval.accumulate
        # chỉ dùng các mảng match, ignore và score, nên ID ảnh lặp không bị gộp.
        self.coco.evalImgs = self.per_image[:, draw].ravel().tolist()
        with redirect_stdout(StringIO()):
            self.coco.accumulate()
        precision = self.coco.eval["precision"][:, :, :, 0, 0]
        ap50, ap5095 = mean_ap(precision[0]), mean_ap(precision)
        if ap50 is None or ap5095 is None:
            raise ValueError("Mẫu bootstrap không có nhãn hợp lệ")
        return ap50, ap5095


def correctness(truth: COCO, predictions: COCO) -> tuple[np.ndarray, np.ndarray]:
    scores, hits = [], []
    for image_id in sorted(truth.imgs):
        ordered = sorted(predictions.imgToAnns[image_id], key=itemgetter("score"), reverse=True)
        for ann, prediction in match(truth.imgToAnns[image_id], ordered, same_class=True):
            if prediction is not None:
                scores.append(prediction["score"])
                hits.append(ann is not None)
    return np.asarray(scores, dtype=float), np.asarray(hits, dtype=float)


def reliability(scores: np.ndarray, hits: np.ndarray, bins: int = 15) -> dict:
    if scores.size == 0:
        return {"ece": None, "detections": 0, "bins": []}

    edges = np.linspace(0, 1, bins + 1)
    assignment = np.searchsorted(edges[1:-1], scores, side="right")
    rows = []
    error = 0.0
    for index in range(bins):
        selected = assignment == index
        count = int(selected.sum())
        confidence = float(scores[selected].mean()) if count else None
        accuracy = float(hits[selected].mean()) if count else None
        if count:
            error += count * abs(confidence - accuracy)
        rows.append(
            {
                "lower": float(edges[index]),
                "upper": float(edges[index + 1]),
                "count": count,
                "confidence": confidence,
                "accuracy": accuracy,
            }
        )
    return {"ece": error / scores.size, "detections": scores.size, "bins": rows}


def logits(scores: np.ndarray) -> np.ndarray:
    clipped = np.clip(scores, 1e-6, 1 - 1e-6)
    return np.log(clipped / (1 - clipped))


def fit_platt(scores: np.ndarray, hits: np.ndarray) -> tuple[float, float]:
    from scipy.optimize import minimize
    from scipy.special import expit

    if not hits.size or hits.min() == hits.max():
        raise ValueError("Platt cần cả TP và FP trên val")
    x = logits(scores)

    def loss(params: np.ndarray) -> tuple[float, np.ndarray]:
        z = params[0] * x + params[1]
        error = expit(z) - hits
        nll = float(np.mean(np.logaddexp(0, z) - hits * z))
        return nll, np.array([np.mean(error * x), np.mean(error)])

    fit = minimize(loss, [1.0, 0.0], jac=True, bounds=[(1e-6, None), (None, None)])
    if not fit.success:
        raise ValueError(f"Không hội tụ khi khớp Platt trên val: {fit.message}")
    return float(fit.x[0]), float(fit.x[1])


def interval(values: np.ndarray) -> dict:
    low, high = np.quantile(values, [0.025, 0.975])
    return {"low": float(low), "high": float(high)}


def prepare_run(run: ModelRun, gt: dict, labels: LabelMap) -> tuple[ImageBootstrap, dict]:
    raw, digest = read_predictions(run.test, run.published.get("test_predictions_sha256"))
    with redirect_stdout(StringIO()):
        truth, predictions = coco_inputs(gt, raw, labels)
    bootstrap = ImageBootstrap(truth, predictions)
    scores = bootstrap.score(np.arange(len(truth.imgs)))
    point = dict(zip(METRICS, scores, strict=True))
    for metric, score in point.items():
        expected = float(run.published[metric])
        if not math.isclose(score, expected, rel_tol=0, abs_tol=1e-12):
            raise ValueError(f"Dừng bootstrap: {run.key} {metric} = {score}, công bố {expected}")
    return bootstrap, {"point": point, "test_sha256": digest}


def sample_run(run: ModelRun, gt: dict, labels: LabelMap, draws: np.ndarray) -> tuple:
    bootstrap, info = prepare_run(run, gt, labels)
    started = perf_counter()
    samples = np.asarray([bootstrap.score(draw) for draw in draws])
    elapsed = perf_counter() - started
    print(f"{run.key}: {len(draws)} mẫu trong {elapsed:.1f} s", flush=True)
    return samples, {"bootstrap_seconds": elapsed, **info}


def calibrate(run: ModelRun, gt_test: dict, gt_val: dict, labels: LabelMap) -> dict:
    from scipy.special import expit

    raw, _ = read_predictions(run.test)
    with redirect_stdout(StringIO()):
        truth, predictions = coco_inputs(gt_test, raw, labels)
    scores, hits = correctness(truth, predictions)
    threshold = float(run.published["threshold"])
    passing = scores >= threshold
    result = {
        "threshold": threshold,
        "raw": reliability(scores, hits),
        "raw_operating": reliability(scores[passing], hits[passing]),
        "platt": None,
    }
    if run.val is None:
        return result

    val, val_sha = read_predictions(run.val)
    with redirect_stdout(StringIO()):
        truth, predictions = coco_inputs(gt_val, val, labels)
    val_scores, val_hits = correctness(truth, predictions)
    slope, intercept = fit_platt(val_scores, val_hits)
    adjusted = expit(slope * logits(scores) + intercept)
    result.update(
        platt={"slope": slope, "intercept": intercept, "val_detections": len(val_scores)},
        val_file=str(run.val),
        val_sha256=val_sha,
        calibrated=reliability(adjusted, hits),
        calibrated_operating=reliability(adjusted[passing], hits[passing]),
    )
    return result


def plot_reliability(models: dict, path: Path) -> None:
    import matplotlib

    matplotlib.use("Agg")
    import matplotlib.pyplot as plt

    columns = 3
    rows = math.ceil(len(models) / columns)
    figure, axes = plt.subplots(
        rows, columns, figsize=(12, 3.8 * rows), squeeze=False, layout="constrained"
    )
    for ax, (key, model) in zip(axes.flat, models.items(), strict=False):
        ax.plot([0, 1], [0, 1], color="0.55", linestyle="--", linewidth=1)
        for field, label, color, marker in (
            ("raw", "Gốc", "#9f421f", "o"),
            ("calibrated", "Platt", "#155d8b", "s"),
        ):
            stats = model["calibration"].get(field)
            if stats and stats["ece"] is not None:
                occupied = [row for row in stats["bins"] if row["count"]]
                ax.plot(
                    [row["confidence"] for row in occupied],
                    [row["accuracy"] for row in occupied],
                    color=color,
                    marker=marker,
                    markersize=3,
                    linewidth=1.2,
                    label=f"{label} ({stats['ece'] * 100:.2f}%)",
                )
        ax.set(title=NAMES.get(key, key), xlim=(0, 1), ylim=(0, 1), aspect="equal")
        ax.set_xlabel("Confidence trung bình")
        ax.set_ylabel("Tỷ lệ phát hiện đúng")
        ax.legend(loc="upper left", fontsize=8, frameon=False)
        ax.grid(alpha=0.17)
    for ax in axes.flat[len(models) :]:
        ax.set_visible(False)
    figure.savefig(path, dpi=160)
    plt.close(figure)


def load_gt(dataset: Path, split: str) -> dict:
    raw = (dataset / "coco" / f"{split}.json").read_bytes()
    if hashlib.sha256(raw).hexdigest() != SPLIT_SHA256[split]:
        raise ValueError(f"SHA-256 nhãn {split} không khớp VN82 v1.1")
    return json.loads(raw)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--dataset", type=Path, required=True)
    parser.add_argument("--out", type=Path, required=True)
    parser.add_argument("--experiments", type=Path, default=Path("experiments"))
    parser.add_argument("--labels", type=Path, default=DEFAULT_PATH)
    parser.add_argument("--replicates", type=int, choices=(500, 1000), default=1000)
    parser.add_argument("--seed", type=int, default=20261205)
    parser.add_argument("--workers", type=int, default=1)
    args = parser.parse_args()
    if args.workers < 1 or args.seed < 0:
        parser.error("--workers phải ≥ 1 và --seed phải ≥ 0")

    started = perf_counter()
    runs = load_runs(args.experiments)
    labels = load_label_map(args.labels)
    gt_test, gt_val = (load_gt(args.dataset, split) for split in ("test", "val"))
    draws = bootstrap_draws(len(gt_test["images"]), args.replicates, args.seed)
    for run in runs:
        _, reference = prepare_run(run, gt_test, labels)
        print(f"{run.key}: mAP toàn tập khớp {reference['point']}", flush=True)

    models, samples = {}, {}
    with ProcessPoolExecutor(max_workers=args.workers) as pool:
        jobs = {run.key: pool.submit(sample_run, run, gt_test, labels, draws) for run in runs}
        for run in runs:
            samples[run.key], model = jobs[run.key].result()
            model["test_file"] = str(run.test)
            model["ci95"] = {
                metric: interval(samples[run.key][:, index]) for index, metric in enumerate(METRICS)
            }
            model["calibration"] = calibrate(run, gt_test, gt_val, labels)
            models[run.key] = model

    pairs = []
    for first, second in PAIRS:
        difference = samples[first] - samples[second]
        pairs.append(
            {
                "first": first,
                "second": second,
                "point": {
                    m: models[first]["point"][m] - models[second]["point"][m] for m in METRICS
                },
                "ci95": {metric: interval(difference[:, i]) for i, metric in enumerate(METRICS)},
            }
        )
    result = {
        "seed": args.seed,
        "replicates": args.replicates,
        "workers": args.workers,
        "elapsed_seconds": perf_counter() - started,
        "ground_truth_sha256": SPLIT_SHA256,
        "versions": {
            name: version(name) for name in ("numpy", "pycocotools", "scipy", "matplotlib")
        },
        "test_images": draws.shape[1],
        "ece_bins": 15,
        "models": models,
        "paired_differences": pairs,
    }
    args.out.mkdir(parents=True, exist_ok=True)
    plot_reliability(models, args.out / "reliability.png")
    (args.out / "results.json").write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
