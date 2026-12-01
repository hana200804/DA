"""Tạo gói kernel Kaggle private từ bản notebook đã commit."""

import argparse
import json
import re
import subprocess
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
NOTEBOOK = Path("ai/notebooks/train_yolov8_main_v1.1.ipynb")
RUNS = {
    "syn": ("n", 640, "v1.1-syn"),
    "960": ("s", 960, "v1.1"),
    "960-syn": ("s", 960, "v1.1-syn"),
    "rtdetr-l": ("l", 640, "v1.1"),
}


def dataset_ref(value):
    if not re.fullmatch(r"[a-z0-9_-]+/[a-z0-9_-]+", value):
        raise argparse.ArgumentTypeError("Dùng slug dạng owner/dataset.")
    return value


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", type=Path, help="Thư mục gửi bằng kaggle kernels push")
    parser.add_argument("dataset", type=dataset_ref, help="Slug dataset huấn luyện private")
    parser.add_argument("--run", choices=RUNS, default="syn", help="Cấu hình AI-07 hoặc RT-DETR-L")
    parser.add_argument("--batch", type=int, help="Batch (mặc định RT-DETR-L 4, YOLOv8 16)")
    parser.add_argument("--epochs", type=int, help="Trần epoch RT-DETR-L (mặc định 150)")
    parser.add_argument(
        "--resume-dataset", type=dataset_ref, help="Slug dataset checkpoint private"
    )
    parser.add_argument("--commit", default="HEAD", help="Commit có notebook, mặc định HEAD")
    parser.add_argument("--allow-batch-change", action="store_true", help="Đổi batch khi resume")
    parser.add_argument("--timeout", type=int, default=43200, help="Số giây phiên Kaggle")
    args = parser.parse_args()
    size, imgsz, dataset_version = RUNS[args.run]
    is_rtdetr = args.run == "rtdetr-l"
    max_batch = 4 if is_rtdetr else 16
    batch = args.batch if args.batch is not None else max_batch
    if args.epochs is not None and (not is_rtdetr or not 1 <= args.epochs <= 150):
        parser.error("--epochs chỉ dùng với rtdetr-l và phải từ 1 đến 150.")
    if not 3600 <= args.timeout <= 43200:
        parser.error("--timeout phải từ 3600 đến 43200 giây.")
    if dataset_version == "v1.1-syn" and batch != 16:
        parser.error("Lượt dùng v1.1-syn giữ batch 16.")
    if not 1 <= batch <= max_batch:
        parser.error(f"--batch phải từ 1 đến {max_batch}.")
    if args.allow_batch_change and (args.run != "960" or not args.resume_dataset):
        parser.error("--allow-batch-change chỉ dùng khi gắn checkpoint cho lượt 960.")

    git = ["git", "-C", str(REPO)]
    commit = subprocess.check_output(
        [*git, "rev-parse", "--verify", "--end-of-options", f"{args.commit}^{{commit}}"],
        text=True,
    ).strip()
    notebook = json.loads(subprocess.check_output([*git, "show", f"{commit}:{NOTEBOOK}"]))
    settings = {
        "SIGNA_NOTEBOOK_COMMIT": commit,
        "SIGNA_KAGGLE_DATASET": args.dataset,
        "SIGNA_DATASET_VERSION": dataset_version,
        "SIGNA_SIZES": size,
        "SIGNA_IMGSZ": str(imgsz),
        "SIGNA_BATCH": str(batch),
        "SIGNA_ALLOW_BATCH_CHANGE": str(int(args.allow_batch_change)),
        "SIGNA_KAGGLE_TIMEOUT": str(args.timeout),
    }
    if is_rtdetr:
        settings.update(SIGNA_MODEL_FAMILY="rtdetr", SIGNA_RTDETR_EPOCHS=str(args.epochs or 150))
    if args.resume_dataset:
        settings["SIGNA_KAGGLE_RESUME_DATASET"] = args.resume_dataset
    source = ["import os\n"]
    source.extend(f"os.environ[{key!r}] = {value!r}\n" for key, value in settings.items())
    notebook["cells"].insert(0, {
        "cell_type": "code",
        "execution_count": None,
        "metadata": {},
        "outputs": [],
        "source": source,
    })
    owner = args.dataset.split("/")[0]
    dataset_label = dataset_version.replace(".", "-")
    model = "rtdetr-l" if is_rtdetr else f"yolov8{size}"
    title = "RT-DETR-L" if is_rtdetr else f"YOLOv8{size}"
    kernel = f"{model}-{imgsz}-{dataset_label}-main-s0"
    metadata = {
        "id": f"{owner}/{kernel}",
        "title": f"{title} {imgsz} {dataset_label.replace('-syn', ' syn')} main s0",
        "code_file": NOTEBOOK.name,
        "language": "python",
        "kernel_type": "notebook",
        "is_private": True,
        "enable_gpu": True,
        "enable_internet": True,
        "dataset_sources": [args.dataset],
    }
    if args.resume_dataset:
        metadata["dataset_sources"].append(args.resume_dataset)

    args.output.mkdir(parents=True, exist_ok=True)
    for name, content in ((NOTEBOOK.name, notebook), ("kernel-metadata.json", metadata)):
        (args.output / name).write_text(json.dumps(content, ensure_ascii=False, indent=2) + "\n")


if __name__ == "__main__":
    main()
