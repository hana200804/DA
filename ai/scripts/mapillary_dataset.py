"""Dựng và khôi phục tập ảnh Mapillary chỉ dùng cho AI-03."""

from __future__ import annotations

import argparse
import base64
import csv
import hashlib
import json
import math
import random
import shutil
import subprocess
import tempfile
from collections import Counter, defaultdict, deque
from collections.abc import Iterable, Iterator
from concurrent.futures import ThreadPoolExecutor
from dataclasses import dataclass
from pathlib import Path
from threading import Lock
from urllib.error import HTTPError, URLError
from urllib.request import urlopen

from PIL import Image

from scripts.mapillary_graph import Graph, MapillaryError, PhotoUnavailable, image_id, inspect_city
from signa_ai.dataset import Box, coco_to_yolo, read_yolo, write_json
from signa_ai.labels import DEFAULT_PATH, LabelMap, load_label_map

AI_ROOT = Path(__file__).resolve().parents[1]
DEFAULT_CACHE = Path.home() / "signa-cache/mapillary-v1"
MANIFEST = AI_ROOT / "data/manifests/mapillary-v1.csv"
VN82_MANIFEST = AI_ROOT / "data/manifests/v1.1.csv"
MAPPING = AI_ROOT / "data/sources/mapillary-to-signa.csv"
LICENSE = "CC BY-SA 4.0"
TIME_WINDOW = "day 06:00–17:59, night 18:00–05:59 (UTC+07:00)"
MIN_IMAGES = 200
MAX_IMAGES = 500
MIN_SEQUENCES = 20
SEQUENCE_CAP = 25
SEED = 0
MIN_FREE = 3 * 10**9
DISK_WRITE_LOCK = Lock()
MANIFEST_FIELDS = (
    "image_id",
    "sequence_id",
    "lat",
    "lon",
    "compass_angle",
    "captured_at",
    "creator",
    "width",
    "height",
    "sha256",
    "condition",
    "license",
    "weather",
    "district",
    "city",
    "condition_window",
    "path",
    "split",
    "tags",
)


@dataclass(frozen=True)
class LabelRule:
    code: str | None
    needs_review: bool
    note: str


def load_rules(path: Path, labels: LabelMap) -> dict[str, LabelRule]:
    rules = {}
    with path.open(encoding="utf-8-sig", newline="") as handle:
        for row in csv.DictReader(handle):
            value = row["mapillary_value"]
            code = row["signa_code"] or None
            review = row["needs_review"]
            if value in rules or not value or review not in ("true", "false"):
                raise ValueError(f"Quy tắc ánh xạ không hợp lệ: {value}")
            if code:
                labels.by_code(code)
            elif review == "false":
                raise ValueError(f"Cần cờ rà khi chưa có lớp Signa: {value}")
            rules[value] = LabelRule(code, review == "true", row["note"])
    return rules


def map_label(value: str, rules: dict[str, LabelRule]) -> LabelRule:
    if value in rules:
        return rules[value]
    for cut in range(len(value), 0, -1):
        if (prefix := value[:cut] + "*") in rules:
            return rules[prefix]
    return LabelRule(None, True, "Nhãn Mapillary chưa có quy tắc")


def polygon_box(points: Iterable[tuple[float, float]], extent: int, class_id: int) -> Box:
    """Từ các đỉnh MVT gốc trên trái, cắt theo biên ảnh và chuẩn hóa."""
    vertices = list(points)
    if extent <= 0 or len(set(vertices)) < 3:
        raise ValueError("Polygon thiếu đỉnh hoặc extent không dương")
    if not all(math.isfinite(value) for point in vertices for value in point):
        raise ValueError("Polygon có tọa độ không hữu hạn")
    xs, ys = zip(*vertices, strict=True)
    edges = tuple(
        max(0.0, min(1.0, value / extent)) for value in (min(xs), min(ys), max(xs), max(ys))
    )
    return Box.from_edges(class_id, edges)


def detection_box(encoded: str | None, class_id: int) -> Box:
    import mapbox_vector_tile
    from google.protobuf.message import DecodeError
    from shapely.errors import GEOSException

    if not encoded:
        raise ValueError("Phát hiện thiếu polygon")
    try:
        tile = mapbox_vector_tile.decode(
            base64.b64decode("".join(encoded.split()), validate=True),
            default_options={"y_coord_down": True},
        )
        # Một phát hiện có đúng một feature, có thể gồm nhiều polygon.
        [(extent, geometry)] = [
            (layer["extent"], feature["geometry"])
            for layer in tile.values()
            for feature in layer["features"]
        ]
        polygons = geometry["coordinates"]
        if geometry["type"] == "Polygon":
            polygons = [polygons]
        elif geometry["type"] != "MultiPolygon":
            raise ValueError("Geometry không phải polygon")
        return polygon_box((tuple(p) for outer, *_ in polygons for p in outer), extent, class_id)
    except (AttributeError, GEOSException, IndexError, KeyError, TypeError, ValueError):
        raise ValueError("Polygon Mapillary không hợp lệ") from None
    except DecodeError:
        raise ValueError("Polygon MVT không giải mã được") from None


def select_sample(
    candidates: list[dict],
    *,
    seed: int = SEED,
    target: int = MAX_IMAGES,
    min_sequences: int = MIN_SEQUENCES,
    sequence_cap: int = SEQUENCE_CAP,
) -> list[dict]:
    """Ưu tiên chuỗi mới rồi cân bằng quận và số ảnh mỗi chuỗi."""
    ordered = sorted(candidates, key=lambda row: row["image_id"])
    if len({row["image_id"] for row in ordered}) != len(ordered):
        raise ValueError("Ảnh ứng viên trùng ID")
    random.Random(seed).shuffle(ordered)
    by_district = defaultdict(lambda: defaultdict(deque))
    for row in ordered:
        by_district[(row["city"], row["district"])][row["sequence_id"]].append(row)
    sequence_counts = Counter()
    district_counts = Counter()
    selected = []
    while len(selected) < target:
        eligible = []
        need_new_sequence = len(sequence_counts) < min_sequences
        for district, by_sequence in by_district.items():
            available = [
                key
                for key, queue in by_sequence.items()
                if queue
                and sequence_counts[key] < sequence_cap
                and (not need_new_sequence or sequence_counts[key] == 0)
            ]
            if available:
                eligible.append((district, min(available, key=sequence_counts.__getitem__)))
        if not eligible:
            break
        district, sequence = min(eligible, key=lambda pair: district_counts[pair[0]])
        selected.append(by_district[district][sequence].popleft())
        sequence_counts[sequence] += 1
        district_counts[district] += 1
    if len(sequence_counts) < min_sequences:
        return []
    return selected


def image_path(key: str) -> str:
    return f"images/{image_id(key)}.jpg"


def sha256(path: Path) -> str:
    with path.open("rb") as handle:
        return hashlib.file_digest(handle, "sha256").hexdigest()


def records(path: Path) -> list[dict]:
    with path.open(encoding="utf-8-sig", newline="") as handle:
        reader = csv.DictReader(handle)
        if not set(MANIFEST_FIELDS).issubset(reader.fieldnames or ()):
            raise ValueError("Manifest Mapillary thiếu cột")
        rows = list(reader)
    used = set()
    for row in rows:
        key = image_id(row["image_id"])
        digest = row["sha256"]
        if (
            key in used
            or row["path"] != image_path(key)
            or row["split"] != "test"
            or row["license"] != LICENSE
            or row["condition"] not in {"day", "night"}
            or not row["sequence_id"]
            or len(digest) != 64
            or any(char not in "0123456789abcdef" for char in digest)
            or min(int(row["width"]), int(row["height"])) < 1
        ):
            raise ValueError(f"Bản ghi manifest không hợp lệ: {key}")
        used.add(key)
    if not rows:
        raise ValueError("Manifest Mapillary chưa có ảnh")
    return rows


def photo_size(path: Path) -> tuple[int, int]:
    with Image.open(path) as image:
        if image.format != "JPEG" or image.getexif().get(274, 1) != 1:
            raise ValueError("Cần JPEG có hướng pixel trùng hướng hiển thị")
        size = image.size
        image.verify()
    return size


def fetch_photo(graph: Graph, cache: Path, row: dict) -> str:
    key = row["image_id"]
    path = cache / image_path(key)
    size = int(row["width"]), int(row["height"])
    expected = row.get("sha256")
    if path.is_file() and expected and sha256(path) == expected and photo_size(path) == size:
        return expected
    path.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=path.parent) as temporary:
        staging = Path(temporary) / "image.jpg"
        for attempt in range(2):
            url = graph.photo_url(key)
            try:
                download_jpeg(url, staging, cache)
            except HTTPError as error:
                if error.code not in (403, 404, 410):
                    raise MapillaryError(f"Máy chủ ảnh {key} trả HTTP {error.code}") from None
                if attempt == 1:
                    raise PhotoUnavailable(f"Ảnh gốc {key} trả HTTP {error.code}") from None
            except (URLError, OSError, ValueError):
                raise MapillaryError(f"Không tải được ảnh {key}") from None
            else:
                break
        result = sha256(staging)
        if expected and result != expected:
            raise ValueError(f"SHA-256 không khớp manifest cho ảnh {key}")
        try:
            if photo_size(staging) != size:
                raise ValueError("Kích thước khác metadata Mapillary")
        except (OSError, ValueError, Image.DecompressionBombError):
            raise PhotoUnavailable(f"JPEG {key} hỏng, bị xoay hoặc sai kích thước") from None
        staging.replace(path)
    return result


def download_jpeg(url: str, staging: Path, cache: Path) -> None:
    with urlopen(url, timeout=60) as response, staging.open("wb") as handle:
        while data := response.read(1 << 20):
            with DISK_WRITE_LOCK:
                if (
                    min(shutil.disk_usage("/").free, shutil.disk_usage(cache).free) - len(data)
                    < MIN_FREE
                ):
                    raise MapillaryError("Dừng tải: còn dưới 3 GB đĩa trống")
                handle.write(data)
                handle.flush()


def write_csv(path: Path, columns: Iterable[str], rows: Iterable[dict]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=path.parent) as temporary:
        staging = Path(temporary) / path.name
        with staging.open("w", encoding="utf-8", newline="") as handle:
            writer = csv.DictWriter(handle, fieldnames=columns, lineterminator="\n")
            writer.writeheader()
            writer.writerows(rows)
        staging.replace(path)


def annotation(image: dict, box: Box, ann_id: int) -> dict:
    coords = box.coco(int(image["width"]), int(image["height"]))
    return {
        "id": ann_id,
        "image_id": int(image["image_id"]),
        "category_id": box.class_id,
        "bbox": coords,
        "area": coords[2] * coords[3],
        "iscrowd": 0,
    }


def coco_bundle(rows: list[dict], labels: LabelMap, annotations: list[dict], source: str) -> dict:
    return {
        "info": {"label_map_version": labels.version, "source": source, "split": "test"},
        "images": [
            {
                "id": int(row["image_id"]),
                "file_name": row["path"],
                "width": int(row["width"]),
                "height": int(row["height"]),
                "tags": [row["condition"]],
                "weather": None,
            }
            for row in rows
        ],
        "categories": [{"id": key, "name": value} for key, value in labels.names.items()],
        "annotations": annotations,
    }


def usable_candidates(candidates: list[dict]) -> list[dict]:
    usable = []
    for row in candidates:
        for detection in row["detections"]:
            try:
                bounds = detection_box(detection["geometry"], 0)
            except ValueError:
                continue
            if bounds.coco(int(row["width"]), int(row["height"]))[3] >= 10:
                usable.append(row)
                break
    return usable


def export_prelabels(
    destination: Path,
    rows: list[dict],
    selected: list[dict],
    labels: LabelMap,
    rules: dict[str, LabelRule],
) -> dict:
    annotations = []
    audit = []
    by_class = Counter()
    for row in selected:
        audited_ids = set()
        for detection in row["detections"]:
            key = detection["id"]
            if key and key in audited_ids:
                continue
            audited_ids.add(key)
            rule = map_label(detection["value"], rules)
            ann = None
            coords = None
            review = rule.needs_review
            note = rule.note
            try:
                class_id = labels.by_code(rule.code).id if rule.code else 0
                bounds = detection_box(detection["geometry"], class_id)
            except ValueError as error:
                review, note = True, str(error)
            else:
                coords = bounds.coco(int(row["width"]), int(row["height"]))
                if coords[3] < 10:
                    review, note = True, "Box thấp hơn 10 px"
                elif rule.code:
                    ann = annotation(row, bounds, len(annotations) + 1)
                    annotations.append(ann)
                    by_class[rule.code] += 1
            audit.append(
                {
                    "image_id": row["image_id"],
                    "detection_id": key,
                    "mapillary_value": detection["value"],
                    "signa_code": rule.code,
                    "annotation_id": ann["id"] if ann else None,
                    "bbox_xywh": json.dumps(coords),
                    "needs_review": str(review).lower(),
                    "note": note,
                }
            )
    stats = {
        "images": len(rows),
        "sequences": len({row["sequence_id"] for row in rows}),
        "conditions": dict(Counter(row["condition"] for row in rows)),
        "creators": len({row["creator"] for row in rows}),
        "districts": dict(Counter(f"{row['city']}/{row['district']}" for row in rows)),
        "boxes_by_class": dict(sorted(by_class.items())),
        "detections": len(audit),
        "needs_review": sum(row["needs_review"] == "true" for row in audit),
    }
    stats["review_share"] = stats["needs_review"] / len(audit) if audit else None
    with tempfile.TemporaryDirectory(dir=destination.parent) as temporary:
        staging = Path(temporary) / "prelabels"
        staging.mkdir()
        coco_file = staging / "coco.json"
        write_json(coco_file, coco_bundle(rows, labels, annotations, "mapillary-prelabels"))
        coco_to_yolo(coco_file, staging / "labels", labels)
        class_names = "".join(f"{code}\n" for code in labels.names.values())
        (staging / "labels/classes.txt").write_text(class_names, encoding="utf-8")
        write_csv(
            staging / "review.csv",
            (
                "image_id",
                "detection_id",
                "mapillary_value",
                "signa_code",
                "annotation_id",
                "bbox_xywh",
                "needs_review",
                "note",
            ),
            audit,
        )
        write_json(staging / "stats.json", stats)
        write_csv(staging / "manifest.csv", MANIFEST_FIELDS, rows)
        staging.rename(destination)
    return stats


def coverage(graph: Graph, cache: Path, workers: int) -> None:
    def run(city: str) -> list[dict]:
        file = cache / f"coverage-{city}.json"
        if file.is_file():
            snapshot = json.loads(file.read_text(encoding="utf-8"))
            report, candidates = snapshot["report"], snapshot["candidates"]
        else:
            report, candidates = inspect_city(graph, city, cache, workers)
            candidates = usable_candidates(candidates)
            report["usable_images"] = len(candidates)
            report["usable_sequences"] = len({row["sequence_id"] for row in candidates})
            report["usable_creators"] = len({row["creator"] for row in candidates})
            report["usable_conditions"] = dict(Counter(row["condition"] for row in candidates))
            with tempfile.TemporaryDirectory(dir=cache) as temporary:
                staging = Path(temporary) / file.name
                write_json(staging, {"report": report, "candidates": candidates})
                staging.replace(file)
        print(json.dumps(report, ensure_ascii=False))
        return candidates

    candidates = run("hanoi")
    if len(candidates) < MIN_IMAGES:
        print(f"Dừng sau kiểm kê Hà Nội: {len(candidates)} ảnh dùng được (tối thiểu {MIN_IMAGES})")
        return
    if len(select_sample(candidates)) < MAX_IMAGES:
        candidates.extend(run("hcm"))


def snapshot_candidates(cache: Path) -> Iterator[dict]:
    paths = [cache / f"coverage-{city}.json" for city in ("hanoi", "hcm")]
    if not paths[0].is_file():
        raise ValueError("Cần hoàn thành lệnh coverage trước khi chọn mẫu")
    for path in paths:
        if path.is_file():
            data = json.loads(path.read_text(encoding="utf-8"))
            yield from data["candidates"]


def preflight(cache: Path) -> None:
    subprocess.run(["free", "-m"], check=True)
    subprocess.run(["df", "-h", "/"], check=True)
    if min(shutil.disk_usage("/").free, shutil.disk_usage(cache).free) < MIN_FREE:
        raise MapillaryError("Dừng tải: còn dưới 3 GB đĩa trống")


def download_sample(graph: Graph, cache: Path, rows: list[dict]) -> Iterator[tuple[str, str]]:
    def fetch(row: dict) -> str | None:
        try:
            return fetch_photo(graph, cache, row)
        except PhotoUnavailable as error:
            print(error)
            return None

    with ThreadPoolExecutor(max_workers=4) as pool:
        try:
            for row, digest in zip(rows, pool.map(fetch, rows), strict=True):
                if digest is not None:
                    yield row["image_id"], digest
        finally:
            pool.shutdown(wait=False, cancel_futures=True)


def build(cache: Path, labels: LabelMap, candidate_snapshot: Path | None = None) -> None:
    if MANIFEST.exists():
        raise ValueError("Manifest đã chốt. Dùng restore để tải lại các ảnh cùng SHA-256")
    destination = cache / "prelabels"
    if destination.exists():
        rows = records(destination / "manifest.csv")
        for row in rows:
            if sha256(cache / row["path"]) != row["sha256"]:
                raise ValueError(f"Ảnh khác SHA-256 trong gói đã dựng: {row['image_id']}")
        write_csv(MANIFEST, MANIFEST_FIELDS, rows)
        print((destination / "stats.json").read_text(encoding="utf-8"))
        return
    candidates = (
        json.loads(candidate_snapshot.read_text(encoding="utf-8"))["candidates"]
        if candidate_snapshot is not None
        else list(snapshot_candidates(cache))
    )
    selected = select_sample(candidates)
    if len(selected) < MIN_IMAGES:
        raise ValueError(
            f"Có {len(candidates)} ảnh dùng được và {len(selected)} ảnh chọn được. "
            "Cần ≥ 200 ảnh từ ≥ 20 chuỗi với giới hạn 25 ảnh/chuỗi"
        )
    preflight(cache)
    graph = Graph()
    rules = load_rules(MAPPING, labels)
    with VN82_MANIFEST.open(encoding="utf-8", newline="") as handle:
        vn82_hashes = {row["sha256"] for row in csv.DictReader(handle)}
    downloaded = {}
    while True:
        pending = [row for row in selected if row["image_id"] not in downloaded]
        downloaded.update(download_sample(graph, cache, pending))
        rejected = set()
        sample_hashes = set()
        for row in selected:
            key = row["image_id"]
            digest = downloaded.get(key)
            if digest is None:
                rejected.add(key)
                continue
            if digest in vn82_hashes or digest in sample_hashes:
                print(f"Bỏ ảnh {key} trùng SHA-256")
                rejected.add(key)
            else:
                sample_hashes.add(digest)
        if not rejected:
            break
        candidates = [row for row in candidates if row["image_id"] not in rejected]
        selected = select_sample(candidates)
        if len(selected) < MIN_IMAGES:
            raise ValueError(f"Chỉ chọn được {len(selected)} ảnh sau khi loại JPEG lỗi hoặc trùng")
    manifest = [
        {
            **{field: row[field] for field in MANIFEST_FIELDS if field in row},
            "sha256": downloaded[row["image_id"]],
            "license": LICENSE,
            "weather": "null",
            "condition_window": TIME_WINDOW,
            "path": image_path(row["image_id"]),
            "split": "test",
            "tags": row["condition"],
        }
        for row in selected
    ]
    stats = export_prelabels(destination, manifest, selected, labels, rules)
    write_csv(MANIFEST, MANIFEST_FIELDS, manifest)
    print(json.dumps(stats, ensure_ascii=False))


def prepare_labeling(cache: Path) -> None:
    rows = records(MANIFEST)
    prelabels = cache / "prelabels/labels"
    class_file = prelabels / "classes.txt"
    destination = cache / "labeling"
    if destination.exists():
        raise ValueError("Gói gán nhãn đã tồn tại")
    rng = random.Random(SEED)
    # Sắp theo ID trước khi lấy mẫu để tránh lệ thuộc thứ tự manifest.
    sample = rng.sample(sorted(rows, key=lambda row: row["image_id"]), math.ceil(len(rows) / 10))
    with tempfile.TemporaryDirectory(dir=cache) as temporary:
        staging = Path(temporary) / "labeling"
        staging.mkdir()
        for name in ("images", "qc-images", "primary", "qc-a", "qc-b"):
            (staging / name).mkdir()
        for name in ("primary", "qc-a", "qc-b"):
            shutil.copyfile(class_file, staging / name / "classes.txt")
        qc_ids = {row["image_id"] for row in sample}
        for row in rows:
            source = cache / row["path"]
            if not source.is_file():
                raise ValueError(f"Thiếu ảnh {row['image_id']}")
            if row["image_id"] in qc_ids:
                (staging / "qc-images" / source.name).symlink_to(source)
            else:
                (staging / "images" / source.name).symlink_to(source)
                filename = source.with_suffix(".txt").name
                shutil.copyfile(prelabels / filename, staging / "primary" / filename)
        staging.rename(destination)


def export_verified(destination: Path, label_dir: Path, labels: LabelMap) -> None:
    rows = records(MANIFEST)
    classes = (label_dir / "classes.txt").read_text(encoding="utf-8").splitlines()
    if classes != list(labels.names.values()):
        raise ValueError("classes.txt không khớp danh mục Signa v1")
    annotations = []
    for row in rows:
        key = row["image_id"]
        width, height = int(row["width"]), int(row["height"])
        for box in read_yolo(label_dir / f"{key}.txt", labels):
            # YOLO làm tròn chiều cao chuẩn hóa khi lưu nhãn.
            if box.coco(width, height)[3] < 10 - height * 1e-6:
                raise ValueError(f"Ảnh {key} có box thấp hơn 10 px")
            annotations.append(annotation(row, box, len(annotations) + 1))
    if destination.exists():
        raise ValueError("Tệp nhãn chuẩn đã tồn tại")
    destination.parent.mkdir(parents=True, exist_ok=True)
    write_json(destination, coco_bundle(rows, labels, annotations, "human-qc"))


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--cache", default=DEFAULT_CACHE, type=Path)
    commands = parser.add_subparsers(dest="command", required=True)
    scan = commands.add_parser("coverage")
    scan.add_argument("--workers", type=int, default=8, choices=range(1, 17))
    build_command = commands.add_parser("build")
    build_command.add_argument(
        "--candidate-snapshot", type=Path, help="Snapshot JSON ứng viên đã qua kiểm kê"
    )
    commands.add_parser("restore")
    commands.add_parser("prepare-labeling")
    verified = commands.add_parser("export-verified")
    verified.add_argument("--yolo", type=Path, required=True)
    verified.add_argument("--out", type=Path, required=True)
    args = parser.parse_args()
    cache = args.cache.expanduser().resolve()
    if cache.is_relative_to(AI_ROOT.parent):
        parser.error("Cache Mapillary phải ở ngoài repo")
    try:
        cache.mkdir(parents=True, exist_ok=True)
        if args.command == "coverage":
            coverage(Graph(), cache, args.workers)
        elif args.command == "restore":
            preflight(cache)
            graph = Graph()
            for row in records(MANIFEST):
                fetch_photo(graph, cache, row)
        elif args.command == "build":
            build(cache, load_label_map(DEFAULT_PATH), args.candidate_snapshot)
        elif args.command == "prepare-labeling":
            prepare_labeling(cache)
        else:
            destination = args.out.expanduser().resolve()
            if not destination.is_relative_to(cache):
                parser.error("Nhãn chuẩn phải lưu trong cache ngoài repo")
            export_verified(destination, args.yolo, load_label_map(DEFAULT_PATH))
    except (MapillaryError, OSError, ValueError) as error:
        parser.exit(1, f"Lỗi: {error}\n")


if __name__ == "__main__":
    main()
