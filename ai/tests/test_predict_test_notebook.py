"""Kiểm tra logic thuần của notebook chấm test mà không cần GPU, Drive hay mô hình."""

import ast
import hashlib
import json
import math
import os
import re
import subprocess
import sys
import time
from contextlib import contextmanager
from copy import deepcopy
from datetime import UTC, datetime
from importlib.metadata import PackageNotFoundError, version
from pathlib import Path
from types import SimpleNamespace

import numpy as np
import pytest
import yaml

AI_ROOT = Path(__file__).resolve().parents[1]
NOTEBOOK = "predict_test_v1.1.ipynb"


def git_show(commit, path):
    """Đọc tệp tại commit. CI cần fetch-depth: 0 (.github/workflows/ai.yml); không bỏ qua."""
    result = subprocess.run(
        ["git", "show", f"{commit}:{path}"], cwd=AI_ROOT, capture_output=True, text=True
    )
    assert result.returncode == 0, f"không đọc được {commit}:{path}: {result.stderr.strip()}"
    return result.stdout


def code_cells(filename, text=None):
    if text is None:
        text = (AI_ROOT / "notebooks" / filename).read_text(encoding="utf-8")
    notebook = json.loads(text)
    for cell in notebook["cells"]:
        if cell["cell_type"] == "code":
            source = "".join(cell["source"])
            yield "\n".join(line for line in source.splitlines() if not line.startswith("%"))


def top_level(filename, text=None):
    """Hằng literal viết hoa và các hàm ở mức đầu của mọi ô mã."""
    constants, functions = {}, {}
    for source in code_cells(filename, text):
        for node in ast.parse(source).body:
            if isinstance(node, ast.FunctionDef):
                functions[node.name] = node
            elif (
                isinstance(node, ast.Assign)
                and len(node.targets) == 1
                and isinstance(node.targets[0], ast.Name)
                and node.targets[0].id.isupper()
            ):
                try:
                    constants[node.targets[0].id] = ast.literal_eval(node.value)
                except ValueError:
                    pass
    return constants, functions


CONSTANTS, FUNCTIONS = top_level(NOTEBOOK)


@pytest.fixture
def nb():
    namespace = {
        **CONSTANTS,
        "LOG": None,
        "CPU_THREADS": 2,
        "gc": __import__("gc"),
        "subprocess": subprocess,
        # predict_val chỉ cần decorator khi định nghĩa; không chạy mô hình trong kiểm thử.
        "torch": SimpleNamespace(inference_mode=lambda: lambda function: function),
        "Path": Path,
        "PackageNotFoundError": PackageNotFoundError,
        "UTC": UTC,
        "contextmanager": contextmanager,
        "datetime": datetime,
        "hashlib": hashlib,
        "json": json,
        "math": math,
        "os": os,
        "sys": sys,
        "time": time,
        "traceback": __import__("traceback"),
        "version": version,
    }
    module = ast.Module(body=list(FUNCTIONS.values()), type_ignores=[])
    exec(compile(module, NOTEBOOK, "exec"), namespace)
    return namespace


def test_read_group_accepts_three_groups_and_rejects_others(nb):
    read_group = nb["read_group"]
    assert [read_group({"SIGNA_GROUP": name}) for name in ("yolov8", " YOLOv5 ", "detr")] == [
        "yolov8",
        "yolov5",
        "detr",
    ]
    for environ in ({}, {"SIGNA_GROUP": ""}, {"SIGNA_GROUP": "rtdetr"}):
        with pytest.raises(ValueError, match="SIGNA_GROUP"):
            read_group(environ)


def test_groups_cover_five_main_runs_once():
    runs = [run for group in CONSTANTS["GROUPS"].values() for run in group["runs"]]
    optional_runs = CONSTANTS["GROUPS"]["yolov8"]["optional_runs"]
    assert set(runs + optional_runs) == set(CONSTANTS["LOCKED"])
    assert set(optional_runs) == set(CONSTANTS["KAGGLE_RUNS"])
    assert len(runs + optional_runs) == len(set(runs + optional_runs))
    assert len(runs) == len(set(runs)) == 5
    detr = CONSTANTS["GROUPS"]["detr"]["packages"]
    assert f"transformers=={CONSTANTS['TRANSFORMERS_VERSION']}" in detr
    assert "ultralytics==8.3.203" in CONSTANTS["GROUPS"]["yolov8"]["packages"]


ROW = r"\| \[[^]]+\]\(([^/]+)/model_card\.json\) \| (\d+) \| ([\d,]+) \| `(\w+)`"


def locked_table():
    text = (AI_ROOT / "experiments/model-selection-v1.1.md").read_text(encoding="utf-8")
    section = text.split("## Chốt cấu hình trước khi đo test", 1)[1].split("\n## ", 1)[0]
    rows = {}
    for line in section.splitlines():
        match = re.match(ROW, line)
        if match:
            run, size, threshold, sha = match.groups()
            rows[run] = (int(size), float(threshold.replace(",", ".")), sha)
    return rows


def test_locked_config_matches_selection_doc_and_val_metrics():
    table = locked_table()
    assert set(table) == set(CONSTANTS["LOCKED"])
    for run, spec in CONSTANTS["LOCKED"].items():
        assert table[run] == (spec["imgsz"], spec["threshold"], spec["weights_sha256"])
        metrics = json.loads((AI_ROOT / f"experiments/{run}/metrics.json").read_text())
        assert metrics["operating_point"]["threshold"] == spec["threshold"]
        card = json.loads((AI_ROOT / f"experiments/{run}/model_card.json").read_text())
        assert card["weightsSha256"] == spec["weights_sha256"]
        standalone_weights = run.startswith("detr")
        assert spec["weights"] == ("best.pt" if standalone_weights else "weights/best.pt")
        assert spec["imgsz"] == card["inputSize"]


def find_key(data, key):
    if isinstance(data, dict):
        for name, value in data.items():
            if name == key:
                yield value
            yield from find_key(value, key)
    elif isinstance(data, list):
        for value in data:
            yield from find_key(value, key)


def test_val_gt_sha_matches_tflite_model_cards():
    shas = {
        sha
        for path in AI_ROOT.glob("experiments/*/model_card.json")
        for sha in find_key(json.loads(path.read_text()), "valGroundTruthSha256")
    }
    assert shas == {CONSTANTS["VAL_GT_SHA256"]}


def test_test_gt_sha_matches_published_runs():
    for run in CONSTANTS["LOCKED"]:
        config = AI_ROOT / "experiments" / run / "evaluation/test-config.json"
        if run in CONSTANTS["KAGGLE_RUNS"] and not config.exists():
            continue  # Lượt 960 chưa công bố hồ sơ test.
        assert json.loads(config.read_text())["test_gt_sha256"] == CONSTANTS["TEST_GT_SHA256"]


def test_check_archive_locks_the_zip(nb, tmp_path):
    archive = tmp_path / "signa-v1.1.zip"
    archive.write_bytes(b"archive")
    nb["ZIP_SHA256"] = hashlib.sha256(archive.read_bytes()).hexdigest()
    nb["check_archive"](archive)
    archive.write_bytes(b"modified")
    with pytest.raises(ValueError, match="SHA-256.*signa-v1.1.zip"):
        nb["check_archive"](archive)
    with pytest.raises(FileNotFoundError, match="signa-v1.1.zip"):
        nb["check_archive"](tmp_path / "missing" / archive.name)


def test_check_gt_locks_both_splits(nb, tmp_path):
    paths = {split: tmp_path / f"{split}.json" for split in ("val", "test")}
    expected = {}
    for split, path in paths.items():
        path.write_text(split)
        expected[split] = nb[f"{split.upper()}_GT_SHA256"] = nb["sha256_file"](path)
    assert nb["check_gt"](paths) == expected
    for split, path in paths.items():
        path.write_text("thay đổi")
        with pytest.raises(RuntimeError, match=rf"coco/{split}\.json: SHA-256"):
            nb["check_gt"](paths)
        path.write_text(split)


def test_detr_batch_matches_training_config():
    config = yaml.safe_load(
        (AI_ROOT / "experiments/detr-r50-640-v1.1-main-s0/config.yaml").read_text()
    )
    assert CONSTANTS["DETR_BATCH"] == config["batch"]


def test_repo_commit_has_detr_inference_and_evaluate_threshold():
    commit = CONSTANTS["REPO_COMMIT"]
    assert re.fullmatch(r"[0-9a-f]{40}", commit)
    detr = git_show(commit, "ai/src/signa_ai/detr.py")
    assert "def load_detr_checkpoint" in detr and "def predict_detr" in detr
    assert '"--threshold"' in git_show(commit, "ai/src/signa_ai/evaluate.py")


def test_960_repo_commit_has_both_locked_val_references():
    commit = CONSTANTS["REPO_COMMIT_960"]
    for run in CONSTANTS["GROUPS"]["yolov8"]["optional_runs"]:
        metrics = json.loads(git_show(commit, f"ai/experiments/{run}/metrics.json"))
        assert metrics["operating_point"]["threshold"] == CONSTANTS["LOCKED"][run]["threshold"]
    path = "ai/src/signa_ai/evaluate.py"
    assert git_show(commit, path) == git_show(CONSTANTS["REPO_COMMIT"], path)


@pytest.mark.parametrize(
    ("train_notebook", "train_name", "name"),
    [
        ("train_yolov8_main_v1.1.ipynb", "predict_with", "predict_with_yolov8"),
        ("train_yolov5_main_v1.1.ipynb", "predict_with", "predict_with_yolov5"),
        ("train_detr_main_v1.1.ipynb", "collate", "collate"),
        ("train_detr_main_v1.1.ipynb", "predict_val", "predict_val"),
    ],
)
def test_prediction_code_is_verbatim_from_train_notebook(train_notebook, train_name, name):
    """So với mọi bản notebook train tới REPO_COMMIT, vì meta.json không ghi bản nào đã chạy.

    Sau REPO_COMMIT, notebook YOLOv8 đổi imgsz=640 thành IMGSZ cho lượt 960; lượt 640 vẫn
    được xuất bằng bản cũ nên không so với main.
    """
    path = f"ai/notebooks/{train_notebook}"
    commits = subprocess.run(
        ["git", "log", "--format=%H", CONSTANTS["REPO_COMMIT"], "--", path],
        cwd=AI_ROOT.parent,
        capture_output=True,
        text=True,
        check=True,
    ).stdout.split()
    assert commits, f"không có lịch sử của {path}"
    copy = deepcopy(FUNCTIONS[name])
    copy.name = "f"
    if name == "predict_with_yolov8":
        current = deepcopy(top_level(train_notebook)[1][train_name])
        current.name = "f"
        assert ast.dump(copy) == ast.dump(current)
        [size] = [
            node for node in ast.walk(copy)
            if isinstance(node, ast.keyword) and node.arg == "imgsz"
        ]
        assert isinstance(size.value, ast.Name) and size.value.id == "IMGSZ"
        size.value = ast.Constant(640)
    for commit in commits:
        original = deepcopy(top_level(train_notebook, git_show(commit, path))[1][train_name])
        original.name = "f"
        assert ast.dump(copy) == ast.dump(original), commit


def test_check_weights_returns_sha_and_stops_on_mismatch(nb, tmp_path):
    weights = tmp_path / "best.pt"
    weights.write_bytes(b"weights")
    digest = hashlib.sha256(b"weights").hexdigest()
    assert nb["check_weights"](weights, digest) == digest
    with pytest.raises(RuntimeError, match="khác bảng chốt"):
        nb["check_weights"](weights, "0" * 64)
    with pytest.raises(FileNotFoundError):
        nb["check_weights"](tmp_path / "missing.pt", digest)


def test_reproduction_check_uses_two_tenths_of_a_point(nb):
    check = nb["reproduction_check"]
    reference = {"map_50_95": 0.6956, "map_50": 0.8403, "predictions": 10}
    within = check({"map_50_95": 0.6976, "map_50": 0.8383, "predictions": 11}, reference)
    assert within["passed"]
    assert within["delta_points"]["map_50_95"] == pytest.approx(0.2)
    assert within["delta_points"]["map_50"] == pytest.approx(-0.2)
    assert within["predictions"] == {"reference": 10, "reproduced": 11}
    assert not check({"map_50_95": 0.6956, "map_50": 0.8424}, reference)["passed"]
    assert not check({"map_50_95": 0.6935, "map_50": 0.8403}, reference)["passed"]
    with pytest.raises(ValueError, match="map_50"):
        check({"map_50_95": 0.6956, "map_50": None}, reference)


def test_training_pin_reads_drive_requirements_or_falls_back(nb):
    pin = nb["training_pin"]
    frozen = "torch==2.9.0\nUltralytics==8.4.205\nultralytics-thop==2.0.18\n"
    assert pin([frozen, frozen]) == ("8.4.205", "requirements.txt của lượt train trên Drive")
    version, source = pin([])
    assert version == CONSTANTS["YOLOV5_ULTRALYTICS_FALLBACK"] == "8.4.201"
    assert "cận dưới" in source
    with pytest.raises(RuntimeError, match="nhiều bản"):
        pin([frozen, "ultralytics==8.4.201\n"])


def test_yolov5_requirements_lower_bound_is_the_fallback():
    """Cận dưới ultralytics của YOLOv5 1e7cf74, theo export_tflite_yolov5_v1.1.ipynb."""
    text = (AI_ROOT / "notebooks/export_tflite_yolov5_v1.1.ipynb").read_text(encoding="utf-8")
    assert "ultralytics==8.4.201" in text
    assert CONSTANTS["YOLOV5_COMMIT"] in text


RUN = "yolov8s-640-v1.1-main-s0"


def gate_namespace(nb, tmp_path, delta, run=RUN, *, in_kaggle=False):
    """process() với mô hình, CLI chấm và đo thời gian giả; ghi lại thứ tự gọi."""
    reference = json.loads((AI_ROOT / f"experiments/{run}/metrics.json").read_text())
    calls = []
    weights_root = tmp_path / "kaggle-input"
    weights = (
        weights_root / "best.pt"
        if in_kaggle
        else tmp_path / "experiments" / run / nb["LOCKED"][run]["weights"]
    )
    weights.parent.mkdir(parents=True)
    weights.write_bytes(b"fake")
    locked = deepcopy(nb["LOCKED"])
    locked[run]["weights_sha256"] = hashlib.sha256(b"fake").hexdigest()

    def make_predictor(path):
        assert path == weights

        def predict_split(split):
            calls.append(("predict", split))
            return [{"image_id": 0, "category_id": 0, "bbox": [0, 0, 1, 1], "score": 0.5}]

        return predict_split

    def evaluate_cli(gt, predictions, out, threshold=None):
        calls.append(("evaluate", out.name, threshold))
        if out.name == "metrics-val-repro.json":
            metrics = {**reference, "map_50_95": reference["map_50_95"] + delta}
        else:
            metrics = reference
        out.write_text(json.dumps(metrics))
        return metrics

    def measure_latency(path, conf):
        calls.append(("latency", conf))
        timings = nb["latency_summary"]([1.0] * nb["LATENCY_IMAGES"])
        return {
            device: {**nb["latency_hardware"](device), "precision": "fp32", **timings}
            for device in ("cuda", "cpu")
        }

    nb.update(
        GROUP="yolov8",
        IN_KAGGLE=in_kaggle,
        LOCKED=locked,
        EXPERIMENTS=tmp_path / "experiments",
        WEIGHTS_ROOT=weights_root,
        REPO=AI_ROOT.parent,
        GT_PATHS={"val": tmp_path / "val.json", "test": tmp_path / "test.json"},
        GT_SHA256={"val": "val-sha", "test": "test-sha"},
        GROUND_TRUTH={"val": {"images": [{"id": i} for i in range(200)]}},
        MANIFEST=AI_ROOT / "data/manifests/v1.1.csv",
        GPU="Tesla T4" if in_kaggle else "NVIDIA A100-SXM4-40GB",
        CPU_COUNT=2,
        cpu_model=lambda: "CPU giả",
        cv2=SimpleNamespace(getNumThreads=lambda: 1),
        NOTEBOOK_COMMIT=None,
        EVAL_CONFIDENCE=0.001,
        label_map=SimpleNamespace(version=1),
        torch=SimpleNamespace(
            version=SimpleNamespace(cuda="fake"), cuda=SimpleNamespace(empty_cache=lambda: None)
        ),
        make_predictor=make_predictor,
        evaluate_cli=evaluate_cli,
        measure_latency=measure_latency,
    )
    return calls, tmp_path / "experiments" / run / "evaluation"


def test_failed_val_reproduction_stops_before_test(nb, tmp_path):
    calls, evaluation = gate_namespace(nb, tmp_path, delta=0.0021)
    with pytest.raises(RuntimeError, match="Không chạy test"):
        nb["process"](RUN)
    assert calls == [("predict", "val"), ("evaluate", "metrics-val-repro.json", None)]
    assert not json.loads((evaluation / "reproduce-val.json").read_text())["passed"]
    for name in ("predictions-test.json", "metrics-test.json", "test-config.json"):
        assert not (evaluation / name).exists()


def test_passed_val_reproduction_scores_test_at_locked_threshold_then_skips(nb, tmp_path):
    calls, evaluation = gate_namespace(nb, tmp_path, delta=0.0019)
    threshold = CONSTANTS["LOCKED"][RUN]["threshold"]
    nb["process"](RUN)
    assert calls == [
        ("predict", "val"),
        ("evaluate", "metrics-val-repro.json", None),
        ("predict", "test"),
        ("evaluate", "metrics-test.json", threshold),
        ("latency", threshold),
    ]
    config = json.loads((evaluation / "test-config.json").read_text())
    assert config["weights_sha256"] == nb["LOCKED"][RUN]["weights_sha256"]
    assert config["test_gt_sha256"] == "test-sha"
    assert config["operating_threshold"] == threshold and config["reproduction"]["passed"]
    assert config["predictions_test_sha256"] == nb["sha256_file"](
        evaluation / "predictions-test.json"
    )

    calls.clear()
    nb["process"](RUN)
    assert calls == []


def test_process_resumes_latency_after_verified_test(nb, tmp_path):
    calls, evaluation = gate_namespace(nb, tmp_path, delta=0)
    nb["process"](RUN)
    (evaluation / "latency.json").unlink()
    before = {path.name: path.read_bytes() for path in evaluation.iterdir()}

    calls.clear()
    nb["process"](RUN)
    assert calls == [("latency", nb["LOCKED"][RUN]["threshold"])]
    assert all((evaluation / name).read_bytes() == data for name, data in before.items())
    assert nb["latency_done"](evaluation, nb["test_identity"](RUN))


@pytest.mark.parametrize("in_kaggle", [False, True], ids=["colab", "kaggle"])
@pytest.mark.parametrize(("run", "threshold"), [
    ("yolov8s-960-v1.1-main-s0", 0.37945878505706787),
    ("yolov8s-960-v1.1-syn-main-s0", 0.31058818101882935),
])
def test_960_scores_once_at_locked_threshold_without_latency(
    nb, tmp_path, run, threshold, in_kaggle,
):
    calls, evaluation = gate_namespace(nb, tmp_path, delta=0, run=run, in_kaggle=in_kaggle)
    nb["process"](run)
    assert calls == [
        ("predict", "val"),
        ("evaluate", "metrics-val-repro.json", None),
        ("predict", "test"),
        ("evaluate", "metrics-test.json", threshold),
    ]
    config = json.loads((evaluation / "test-config.json").read_text())
    assert config["export"] == {"conf": 0.001, "imgsz": 960, "iou": 0.7, "max_det": 300}
    assert config["gpu"] == nb["GPU"]
    assert config["reproduction"]["passed"]

    calls.clear()
    nb["process"](run)
    assert calls == []


@pytest.mark.parametrize("group", ["yolov8", "yolov5", "detr"])
def test_colab_run_defaults_to_group_and_can_select_one(nb, group):
    read_runs = nb["read_colab_runs"]
    spec = nb["GROUPS"][group]
    assert read_runs({}, group) == spec["runs"]
    assert read_runs({"SIGNA_TEST_RUN": " "}, group) == spec["runs"]
    for run in spec["runs"] + spec.get("optional_runs", []):
        assert read_runs({"SIGNA_TEST_RUN": f" {run} "}, group) == [run]


@pytest.mark.parametrize(("group", "run"), [
    ("yolov8", "unknown"),
    ("yolov8", "yolov5s-640-v1.1-main-s0"),
    ("detr", "yolov8s-960-v1.1-syn-main-s0"),
])
def test_colab_run_rejects_unknown_or_other_groups(nb, group, run):
    with pytest.raises(ValueError, match="SIGNA_TEST_RUN"):
        nb["read_colab_runs"]({"SIGNA_TEST_RUN": run}, group)


def test_kaggle_run_selects_the_matching_private_weights(nb):
    read_kaggle_run = nb["read_kaggle_run"]
    assert read_kaggle_run({}) == nb["RUN_960"]
    syn = "yolov8s-960-v1.1-syn-main-s0"
    assert read_kaggle_run({"SIGNA_KAGGLE_TEST_RUN": syn}) == syn
    assert nb["KAGGLE_RUNS"][syn] == "nguynvnhna/signa-yolov8s-960-syn-test-weights"
    with pytest.raises(ValueError, match="SIGNA_KAGGLE_TEST_RUN"):
        read_kaggle_run({"SIGNA_KAGGLE_TEST_RUN": RUN})


@pytest.mark.parametrize("with_latency", [False, True])
def test_summary_displays_latency_only_when_available(nb, tmp_path, capsys, with_latency):
    run = nb["RUN_960"]
    _, evaluation = gate_namespace(nb, tmp_path, delta=0, run=run)
    nb["process"](run)
    capsys.readouterr()
    if with_latency:
        (evaluation / "latency.json").write_text(
            json.dumps({"cuda": {"p95_ms": 20.5}, "cpu": {"p95_ms": 201.5}})
        )

    summary_cell = list(code_cells(NOTEBOOK))[-1]
    exec(compile(summary_cell, NOTEBOOK, "exec"), {**nb, "RUNS": [run]})

    summary = capsys.readouterr().out
    assert run in summary and "mAP@0.5" in summary and "recall biển cấm" in summary
    if with_latency:
        assert "p95 GPU 20.5 ms · p95 CPU 201.5 ms" in summary
    else:
        assert "NFR-02 chưa đo" in summary and "p95 GPU" not in summary


@pytest.mark.parametrize(
    ("name", "change", "field"),
    [
        ("test-config.json", {"operating_threshold": 0.9}, "operating_threshold"),
        ("test-config.json", {"weights_sha256": "other"}, "weights_sha256"),
        ("test-config.json", {"test_gt_sha256": "other"}, "test_gt_sha256"),
        ("test-config.json", {"export": {"imgsz": 480, "conf": 0.1}}, "export"),
        ("reproduce-val.json", {"passed": False}, "cổng tái tạo val"),
        ("reproduce-val.json", {"delta": {"map_50": 0, "map_50_95": 0.1}}, "cổng tái tạo val"),
        ("metrics-test.json", {}, "operating_point"),
        ("metrics-test.json", {"operating_point": {"threshold": 0.9}}, "threshold"),
        ("predictions-test.json", None, "thiếu tệp"),
        ("predictions-test.json", [], "predictions_test_sha256"),
        ("latency.json", {"conf": 0.9}, "conf"),
        ("latency.json", {"imgsz": 480}, "imgsz"),
        ("latency.json", {"images": 100}, "images"),
        ("latency.json", {"warmup": 5}, "warmup"),
        ("latency.json", {"image_ids": [1]}, "image_ids"),
        ("latency.json", {"predictions_test_sha256": "other"}, "predictions_test_sha256"),
        ("latency.json", {"cpu": {"device": "khác"}}, "device"),
    ],
)
def test_process_stops_without_overwriting_mismatched_results(nb, tmp_path, name, change, field):
    calls, evaluation = gate_namespace(nb, tmp_path, delta=0)
    nb["process"](RUN)
    path = evaluation / name
    if change is None:
        path.unlink()
    elif change and isinstance(change, dict):
        path.write_text(json.dumps({**json.loads(path.read_text()), **change}))
    else:
        path.write_text(json.dumps(change))
    before = {path.name: path.read_bytes() for path in evaluation.iterdir()}

    calls.clear()
    with pytest.raises(RuntimeError, match=field):
        nb["process"](RUN)
    assert calls == []
    assert {path.name: path.read_bytes() for path in evaluation.iterdir()} == before


@pytest.mark.parametrize(
    ("device", "field", "value"),
    [
        ("cpu", "torch_threads", 4),
        ("cpu", "cv2_threads", 2),
        ("cuda", "device", "GPU khác"),
        ("cuda", "precision", "fp16 autocast"),
        ("cuda", "n", 100),
        ("cuda", "p95_ms", None),
    ],
)
def test_latency_done_requires_hardware_and_complete_timings(nb, tmp_path, device, field, value):
    _, evaluation = gate_namespace(nb, tmp_path, delta=0)
    nb["process"](RUN)
    path = evaluation / "latency.json"
    report = json.loads(path.read_text())
    report[device][field] = value
    path.write_text(json.dumps(report))
    with pytest.raises(RuntimeError, match=field):
        nb["latency_done"](evaluation, nb["test_identity"](RUN))


@pytest.mark.parametrize("name", ["metrics-test.json", "latency.json"])
def test_process_preserves_partial_reports(nb, tmp_path, name):
    calls, evaluation = gate_namespace(nb, tmp_path, delta=0)
    evaluation.mkdir()
    path = evaluation / name
    path.write_text("{}")
    with pytest.raises(RuntimeError, match="Kiểm tra tay"):
        nb["process"](RUN)
    assert calls == []
    assert list(evaluation.iterdir()) == [path] and path.read_text() == "{}"


def test_evaluate_cli_logs_stderr_and_keeps_output_on_failure(nb, tmp_path):
    nb.update(MANIFEST=AI_ROOT / "data/manifests/v1.1.csv", LABELS=AI_ROOT / "data/labels.yaml")
    out = tmp_path / "metrics.json"
    out.write_text("cũ")
    with pytest.raises(subprocess.CalledProcessError), nb["logged"](tmp_path / "e.log", "cli"):
        nb["evaluate_cli"](tmp_path / "missing.json", tmp_path / "pred.json", out)
    assert "Đánh giá thất bại" in (tmp_path / "e.log").read_text(encoding="utf-8")
    assert out.read_text() == "cũ"


def test_evaluate_cli_passes_locked_threshold(nb, tmp_path):
    from signa_ai.labels import load_label_map

    names = load_label_map().names
    gt = {
        "info": {"label_map_version": 1},
        "images": [{"id": 0, "file_name": "images/test/0.jpg", "width": 100, "height": 100}],
        "categories": [{"id": key, "name": value} for key, value in names.items()],
        "annotations": [{"id": 1, "image_id": 0, "category_id": 0, "bbox": [10, 10, 20, 20]}],
    }
    predictions = [
        {"image_id": 0, "category_id": 0, "bbox": [10, 10, 20, 20], "score": 0.9},
        {"image_id": 0, "category_id": 1, "bbox": [50, 50, 20, 20], "score": 0.3},
    ]
    (tmp_path / "gt.json").write_text(json.dumps(gt))
    (tmp_path / "pred.json").write_text(json.dumps(predictions))
    nb.update(MANIFEST=AI_ROOT / "data/manifests/v1.1.csv", LABELS=AI_ROOT / "data/labels.yaml")
    threshold = 0.390178382396698
    metrics = nb["evaluate_cli"](
        tmp_path / "gt.json", tmp_path / "pred.json", tmp_path / "m.json", threshold=threshold
    )
    assert metrics["operating_point"]["threshold"] == threshold
    assert metrics["operating_point"]["precision"] == 1.0 and metrics["max_f1"] is None
    assert not (tmp_path / ".m.json.tmp").exists()


@pytest.mark.parametrize("values", [[5.0], [3.0, 1.0], list(np.random.default_rng(0).random(200))])
def test_latency_summary_matches_numpy(nb, values):
    summary = nb["latency_summary"](values)
    assert summary["n"] == len(values)
    assert summary["p50_ms"] == pytest.approx(np.percentile(values, 50))
    assert summary["p95_ms"] == pytest.approx(np.percentile(values, 95))
    assert summary["mean_ms"] == pytest.approx(np.mean(values))
    assert (summary["min_ms"], summary["max_ms"]) == (min(values), max(values))
    with pytest.raises(ValueError):
        nb["latency_summary"]([])


def test_time_pipeline_excludes_warmup_and_syncs(nb):
    calls, syncs = [], []
    ticks = iter([0.0, 0.010, 1.0, 1.025])
    samples = nb["time_pipeline"](
        calls.append, [b"w"], [b"a", b"b"], sync=lambda: syncs.append(1), clock=lambda: next(ticks)
    )
    assert calls == [b"w", b"a", b"b"]
    assert samples == pytest.approx([10.0, 25.0])
    assert len(syncs) == 3


def test_logged_writes_header_traceback_and_footer(nb, tmp_path):
    path = tmp_path / "logs/predict.log"
    with nb["logged"](path, "yolov8"):
        nb["log"]("dòng 1")
    with pytest.raises(RuntimeError), nb["logged"](path, "yolov8"):
        raise RuntimeError("hỏng")
    text = path.read_text(encoding="utf-8")
    assert text.count("· yolov8 ---") == 2
    assert "dòng 1" in text and "· xong ---" in text
    assert "RuntimeError: hỏng" in text and text.rstrip().endswith("· lỗi ---")
    assert nb["LOG"] is None


def test_write_json_is_atomic_and_strict(nb, tmp_path):
    path = tmp_path / "out.json"
    nb["write_json"](path, {"mã": "P.102"})
    assert json.loads(path.read_text(encoding="utf-8")) == {"mã": "P.102"}
    with pytest.raises(ValueError):
        nb["write_json"](path, {"x": float("nan")})
    assert json.loads(path.read_text(encoding="utf-8")) == {"mã": "P.102"}


def test_package_versions_reports_missing_as_none(nb):
    versions = nb["package_versions"](("pytest", "signa-ai-không-có"))
    assert versions["pytest"] == version("pytest")
    assert versions["signa-ai-không-có"] is None


def test_notebook_has_no_outputs_and_accepts_any_gpu_type():
    notebook = json.loads((AI_ROOT / "notebooks" / NOTEBOOK).read_text(encoding="utf-8"))
    assert notebook["metadata"]["accelerator"] == "GPU"
    assert "gpuType" not in notebook["metadata"]["colab"]
    for cell in notebook["cells"]:
        if cell["cell_type"] == "code":
            assert cell["outputs"] == [] and cell["execution_count"] is None
