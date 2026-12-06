"""So SHA-256 và dHash với toàn bộ ảnh VN82 và VNTS đang có."""

import argparse
import csv
import hashlib
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "scripts"))
from prepare_vn82_v1 import describe  # noqa: E402

parser = argparse.ArgumentParser()
parser.add_argument("--vn82", type=Path, required=True)
parser.add_argument("--vnts", type=Path, required=True)
parser.add_argument("--cache", type=Path, required=True)
parser.add_argument("--images", type=Path)
parser.add_argument("--output", type=Path)
args = parser.parse_args()
if not args.cache.exists():
    refs = sorted((args.vn82 / "images").rglob("*.jpg")) + sorted(
        (args.vnts / "train_data/images").rglob("*.png")
    )
    if len(refs) != 11148:
        raise ValueError(f"Phải có 9978 ảnh VN82 và 1170 ảnh VNTS; nhận {len(refs)}")
    hashes, thumbs, sha, names = [], [], [], []
    for index, path in enumerate(refs):
        h, t = describe(path)
        hashes.append(h)
        thumbs.append(t)
        sha.append(hashlib.sha256(path.read_bytes()).hexdigest())
        names.append(
            ("VN82/" if index < 9978 else "VNTS/")
            + str(
                path.relative_to(
                    args.vn82 / "images" if index < 9978 else args.vnts / "train_data/images"
                )
            )
        )
        if index % 1000 == 0:
            print("reference", index, flush=True)
    np.savez_compressed(
        args.cache,
        hashes=np.array(hashes, dtype=np.uint8),
        thumbs=np.array(thumbs, dtype=np.float32),
        sha=np.array(sha),
        names=np.array(names),
    )
if args.images:
    if not args.output:
        raise ValueError("Thiếu --output")
    with np.load(args.cache) as cache:
        hashes = cache["hashes"].astype(np.float32)
        thumbs = cache["thumbs"]
        sha = cache["sha"]
        names = cache["names"]
    ones = hashes.sum(axis=1)
    records = []
    for index, path in enumerate(sorted(args.images.glob("*.png"))):
        digest = hashlib.sha256(path.read_bytes()).hexdigest()
        h, thumb = describe(path)
        distances = ones + h.sum() - 2 * (hashes @ h.astype(np.float32))
        correlations = thumbs @ thumb
        hit = (distances <= 60) | ((distances <= 80) & (correlations >= 0.88))
        exact = digest in sha
        near = bool(hit.any()) or exact
        closest = int(np.argmin(distances))
        records.append(
            [
                path.name,
                digest,
                int(exact),
                int(near),
                names[closest],
                int(distances[closest]),
                float(correlations[closest]),
            ]
        )
        if index % 100 == 0:
            print("candidate", index, flush=True)
    with args.output.open("w", encoding="utf-8", newline="") as stream:
        writer = csv.writer(stream, lineterminator="\n")
        writer.writerow(
            [
                "image",
                "sha256",
                "exact",
                "near",
                "nearest_reference",
                "dhash_distance",
                "correlation",
            ]
        )
        writer.writerows(records)
    print("kept", sum(row[3] == 0 for row in records), "/", len(records), flush=True)
