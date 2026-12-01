import json
import subprocess
import sys
from pathlib import Path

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
