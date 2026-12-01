import json
import subprocess
import sys
from pathlib import Path
from types import SimpleNamespace

import pytest

AI_ROOT = Path(__file__).resolve().parents[1]


def test_960_synthetic_package_changes_only_dataset(tmp_path):
    commit = subprocess.check_output(
        ["git", "rev-parse", "--verify", "HEAD"], cwd=AI_ROOT, text=True
    ).strip()

    def prepare(run, dataset, *options):
        output = tmp_path / run
        subprocess.run(
            [
                sys.executable,
                str(AI_ROOT / "scripts" / "prepare_kaggle_yolov8.py"),
                str(output),
                f"owner/{dataset}",
                "--run",
                run,
                "--commit",
                commit,
                *options,
            ],
            check=True,
        )
        metadata = json.loads((output / "kernel-metadata.json").read_text())
        notebook = json.loads((output / metadata["code_file"]).read_text())
        return metadata, notebook["cells"]

    baseline, baseline_cells = prepare("960", "signa-v1-1")
    checkpoint = "owner/signa-yolov8s-960-syn-checkpoint"
    synthetic, synthetic_cells = prepare(
        "960-syn", "signa-v1-1-syn", "--resume-dataset", checkpoint
    )
    assert synthetic == {
        **baseline,
        "id": "owner/yolov8s-960-v1-1-syn-main-s0",
        "title": "YOLOv8s 960 v1-1 syn main s0",
        "dataset_sources": ["owner/signa-v1-1-syn", checkpoint],
    }
    assert synthetic["is_private"] is True
    assert synthetic_cells[1:] == baseline_cells[1:]
    baseline_source = "".join(baseline_cells[0]["source"])
    assert "".join(synthetic_cells[0]["source"]) == (
        baseline_source.replace("'owner/signa-v1-1'", "'owner/signa-v1-1-syn'")
        .replace("'v1.1'", "'v1.1-syn'")
        + f"os.environ['SIGNA_KAGGLE_RESUME_DATASET'] = {checkpoint!r}\n"
    )


@pytest.mark.parametrize(("epoch_args", "epochs"), [([], "150"), (["--epochs", "75"], "75")])
def test_rtdetr_package_is_private_and_carries_resume_config(tmp_path, epoch_args, epochs):
    checkpoint = "owner/signa-rtdetr-l-checkpoint"
    subprocess.run(
        [
            sys.executable, str(AI_ROOT / "scripts" / "prepare_kaggle_yolov8.py"),
            str(tmp_path), "owner/signa-v1-1", "--run", "rtdetr-l",
            "--resume-dataset", checkpoint, *epoch_args,
        ],
        check=True,
    )
    metadata = json.loads((tmp_path / "kernel-metadata.json").read_text())
    assert metadata["id"] == "owner/rtdetr-l-640-v1-1-main-s0"
    assert metadata["is_private"] is True and metadata["enable_gpu"] is True
    assert metadata["dataset_sources"] == ["owner/signa-v1-1", checkpoint]
    notebook = json.loads((tmp_path / metadata["code_file"]).read_text())
    assert any("SignaRTDETR" in "".join(cell["source"]) for cell in notebook["cells"])
    namespace = {}
    # Dùng môi trường giả để chạy chính ô cấu hình do công cụ đóng gói.
    source = "".join(notebook["cells"][0]["source"][1:])
    exec(source, {"os": SimpleNamespace(environ=namespace)})
    assert namespace["SIGNA_MODEL_FAMILY"] == "rtdetr"
    assert namespace["SIGNA_BATCH"] == "4"
    assert namespace["SIGNA_RTDETR_EPOCHS"] == epochs
    assert namespace["SIGNA_DATASET_VERSION"] == "v1.1"
    assert namespace["SIGNA_IMGSZ"] == "640"
    assert namespace["SIGNA_KAGGLE_RESUME_DATASET"] == checkpoint
