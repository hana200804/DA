"""Tải mẫu cố định từ ảnh train đã có nhãn Zalo; không dùng để huấn luyện."""

import argparse
import concurrent.futures
import hashlib
import json
import random
import time
from pathlib import Path
from urllib.request import urlopen

REVISION = "d7f74bd49d9077722c0ad72c1a98f6d307ea352f"
BASE = f"https://huggingface.co/datasets/vtdung23/zalo-traffic-2020/resolve/{REVISION}/"

parser = argparse.ArgumentParser()
parser.add_argument("--metadata", type=Path, required=True)
parser.add_argument("--output", type=Path, required=True)
args = parser.parse_args()
metadata = json.loads(args.metadata.read_text())
if metadata["sha"] != REVISION:
    raise ValueError("Revision không khớp")
names = sorted(
    item["rfilename"]
    for item in metadata["siblings"]
    if item["rfilename"].startswith("traffic_train/images/")
)
if len(names) != 4500:
    raise ValueError(f"Số ảnh nguồn khác dự kiến: {len(names)}")
selected = sorted(random.Random(1729).sample(names, 1000))
selected.append("traffic_train/train_traffic_sign_dataset.json")


def download(name):
    path = args.output / name
    path.parent.mkdir(parents=True, exist_ok=True)
    if path.exists() and path.stat().st_size:
        return name, hashlib.sha256(path.read_bytes()).hexdigest()
    for attempt in range(3):
        try:
            with urlopen(BASE + name, timeout=60) as response:
                data = response.read()
            if not data:
                raise ValueError("Tệp rỗng")
            path.write_bytes(data)
            return name, hashlib.sha256(data).hexdigest()
        except Exception:
            if attempt == 2:
                raise
            time.sleep(2)


with concurrent.futures.ThreadPoolExecutor(max_workers=12) as executor:
    results = list(executor.map(download, selected))
(args.output / "download-sha256.json").write_text(json.dumps(dict(results), indent=2))
print("Đã tải:", len(results), flush=True)
