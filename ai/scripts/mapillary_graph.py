"""Truy vấn metadata Mapillary, không tải pixel khi kiểm kê."""

from __future__ import annotations

import hashlib
import json
import sqlite3
from collections import Counter
from collections.abc import Iterator
from concurrent.futures import ThreadPoolExecutor
from contextlib import closing
from datetime import UTC, datetime, timedelta, timezone
from pathlib import Path
from tempfile import TemporaryDirectory
from time import sleep
from urllib.error import HTTPError, URLError
from urllib.parse import urlencode, urlsplit
from urllib.request import HTTPRedirectHandler, Request, build_opener, urlopen

GRAPH = "https://graph.mapillary.com"
TOKEN_PATH = Path.home() / ".config/signa/mapillary-token"
IMAGE_FIELDS = "id,geometry,is_pano,captured_at,creator,sequence,compass_angle,width,height"
SIGN_PREFIXES = ("regulatory--", "warning--", "information--", "complementary--")
IMAGE_LIMIT = 2000
BOUNDARIES_URL = (
    "https://www.geoboundaries.org/data/snapshots/"
    "1c423398df24ddf6e730b116567d2181c9782778d0459c3f3b76ca2f9f12b6bc/"
    "gbOpen/VNM/ADM2/geoBoundaries-VNM-ADM2_simplified.geojson"
)
BOUNDARIES_SHA256 = "9d2638c81df5e1ee7a6dd82521bee75727fcdc8859b500cff8fa6dcdd94d8036"
CITY_BOUNDS = {
    "hanoi": (105.65, 20.85, 106.0, 21.15),
    "hcm": (106.50, 10.65, 106.95, 10.95),
}
DISTRICTS = {
    "hanoi": (
        "Ba Dinh",
        "Bac Tu Liem",
        "Cau Giay",
        "Dong Da",
        "Ha Dong",
        "Hai Ba Trung",
        "Hoan Kiem",
        "Hoang Mai",
        "Long Bien",
        "Nam Tu Liem",
        "Tay Ho",
        "Thanh Xuan",
    ),
    "hcm": (
        "Binh Tan",
        "Binh Thanh",
        "Go Vap",
        "Phu Nhuan",
        "Quan 1",
        "Quan 2",
        "Quan 3",
        "Quan 4",
        "Quan 5",
        "Quan 6",
        "Quan 7",
        "Quan 8",
        "Quan 9",
        "Quan 10",
        "Quan 11",
        "Quan 12",
        "Tan Binh",
        "Tan Phu",
        "Thu Duc",
    ),
}
BBox = tuple[float, float, float, float]


class MapillaryError(RuntimeError):
    """Lỗi có thể đưa vào log mà không chứa URL hoặc token."""


class PhotoUnavailable(MapillaryError):
    """Mapillary thiếu ảnh gốc có thể dùng."""


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


def image_id(value: object) -> str:
    value = str(value)
    if not value.isascii() or not value.isdecimal():
        raise ValueError("ID ảnh Mapillary phải là chuỗi chữ số ASCII")
    return value


class Graph:
    def __init__(self) -> None:
        try:
            self._token = TOKEN_PATH.read_text(encoding="utf-8").strip()
        except (OSError, UnicodeError):
            raise MapillaryError("Cần token đọc được ở ~/.config/signa/mapillary-token") from None
        if not self._token or any(not 33 <= ord(char) < 127 for char in self._token):
            raise MapillaryError("Tệp token rỗng hoặc có ký tự không hợp lệ")

    def get(self, endpoint: str, **params) -> dict:
        url = f"{GRAPH}/{endpoint}?{urlencode(params)}"
        request = Request(url, headers={"Authorization": f"OAuth {self._token}"})
        for attempt in range(4):
            try:
                with build_opener(NoRedirect).open(request, timeout=30) as response:
                    result = json.load(response)
            except HTTPError as error:
                status = error.code
                if status not in (429, 500, 502, 503, 504) or attempt == 3:
                    raise MapillaryError(f"Graph /{endpoint} trả HTTP {status}") from None
            except (URLError, OSError):
                if attempt == 3:
                    raise MapillaryError(f"Kết nối Graph /{endpoint} thất bại") from None
            except (ValueError, UnicodeError):
                raise MapillaryError(f"Graph /{endpoint} trả JSON không hợp lệ") from None
            else:
                if not isinstance(result, dict) or "error" in result:
                    raise MapillaryError(f"Graph /{endpoint} trả phản hồi lỗi")
                return result
            sleep(2**attempt)
        raise AssertionError("Số lần thử Graph phải dương")

    def signs(self, key: str) -> list[dict]:
        endpoint = f"{image_id(key)}/detections"
        cursor = {}
        seen_cursors = set()
        signs = []
        while True:
            page = self.get(endpoint, fields="id,value,geometry", limit=100, **cursor)
            signs.extend(
                {
                    "id": str(row.get("id", "")),
                    "value": row["value"],
                    "geometry": row.get("geometry"),
                }
                for row in page["data"]
                if str(row.get("value", "")).startswith(SIGN_PREFIXES)
            )
            paging = page.get("paging") or {}
            if not paging.get("next"):
                return signs
            after = (paging.get("cursors") or {}).get("after")
            if not after or after in seen_cursors:
                raise MapillaryError(f"Graph /{endpoint} thiếu cursor tiếp theo")
            seen_cursors.add(after)
            cursor = {"after": after}

    def photo_url(self, key: str) -> str:
        url = self.get(image_id(key), fields="thumb_original_url").get("thumb_original_url", "")
        try:
            parts = urlsplit(url)
            if parts.scheme == "https" and parts.hostname and not parts.username:
                return url
        except ValueError:
            pass
        raise PhotoUnavailable(f"Ảnh {key} thiếu URL HTTPS của ảnh gốc")


def quarters(bounds: BBox) -> tuple[BBox, ...]:
    west, south, east, north = bounds
    x_mid, y_mid = (west + east) / 2, (south + north) / 2
    return (
        (west, south, x_mid, y_mid),
        (x_mid, south, east, y_mid),
        (west, y_mid, x_mid, north),
        (x_mid, y_mid, east, north),
    )


def district_boundaries(city: str, cache: Path) -> dict:
    from shapely import box, make_valid, prepare
    from shapely.geometry import shape

    path = cache / "geoBoundaries-VNM-ADM2-2020.geojson"
    if not path.exists():
        try:
            with urlopen(BOUNDARIES_URL, timeout=60) as response:
                data = response.read()
        except (URLError, OSError):
            raise MapillaryError("Không tải được ranh giới quận geoBoundaries") from None
        if hashlib.sha256(data).hexdigest() != BOUNDARIES_SHA256:
            raise ValueError("SHA-256 của ranh giới quận khác bản đã chốt")
        with TemporaryDirectory(dir=cache) as temporary:
            staging = Path(temporary) / path.name
            staging.write_bytes(data)
            staging.replace(path)
    data = path.read_bytes()
    if hashlib.sha256(data).hexdigest() != BOUNDARIES_SHA256:
        raise ValueError("Cache ranh giới quận khác bản đã chốt")
    # Một số tên ADM2 trùng giữa các tỉnh, ví dụ Hoang Mai ở Hà Nội và Nghệ An.
    city_area = box(*CITY_BOUNDS[city])
    districts = {}
    for row in json.loads(data)["features"]:
        name = row["properties"]["shapeName"]
        if name in DISTRICTS[city]:
            geometry = make_valid(shape(row["geometry"]))
            if not city_area.covers(geometry):
                continue
            if name in districts:
                raise ValueError(f"Trùng tên quận trong vùng {city}: {name}")
            prepare(geometry)
            districts[name] = geometry
    if set(districts) != set(DISTRICTS[city]):
        raise ValueError("Ranh giới quận thiếu hoặc khác bản cấu hình")
    return {name: districts[name] for name in DISTRICTS[city]}


def image_rows(graph: Graph, bounds: BBox, district, depth: int = 0) -> Iterator[dict]:
    from shapely import box, intersects_xy

    if not district.intersects(box(*bounds)):
        return
    west, south, east, north = bounds
    if (east - west) * (north - south) < 0.009:
        result = graph.get(
            "images",
            bbox=",".join(map(str, bounds)),
            fields=IMAGE_FIELDS,
            is_pano="false",
            limit=IMAGE_LIMIT,
        )
        rows = result["data"]
        paging = result.get("paging") or {}
        if len(rows) < IMAGE_LIMIT and not paging.get("next"):
            for row in rows:
                if row.get("is_pano") is not False:
                    continue
                try:
                    lon, lat = row["geometry"]["coordinates"]
                    if intersects_xy(district, lon, lat):
                        yield row
                except (KeyError, TypeError, ValueError):
                    continue
            return
    if depth >= 15:
        raise MapillaryError("Ô Graph vẫn chạm giới hạn ảnh ở mức chia nhỏ nhất")
    for cell in quarters(bounds):
        yield from image_rows(graph, cell, district, depth + 1)


def capture_time(milliseconds: int) -> tuple[str, str]:
    captured = datetime.fromtimestamp(milliseconds / 1000, UTC)
    local = captured.astimezone(timezone(timedelta(hours=7)))
    return captured.isoformat(timespec="milliseconds"), "day" if 6 <= local.hour < 18 else "night"


def scan_detections(
    graph: Graph, keys: list[str], cache: Path, workers: int
) -> Iterator[tuple[str, list[dict]]]:
    # Ghi theo từng lô để tiếp tục kiểm kê sau lỗi mạng mà không gọi lại toàn bộ ảnh.
    with closing(sqlite3.connect(cache / "mapillary-detections.sqlite3")) as db:
        db.execute("CREATE TABLE IF NOT EXISTS detections (id TEXT PRIMARY KEY, payload TEXT)")
        with ThreadPoolExecutor(max_workers=workers) as pool:
            for i in range(0, len(keys), 256):
                batch = keys[i : i + 256]
                marks = ",".join("?" * len(batch))
                retained = dict(
                    db.execute(f"SELECT id, payload FROM detections WHERE id IN ({marks})", batch)
                )
                todo = [key for key in batch if key not in retained]
                new = [
                    (key, json.dumps(rows))
                    for key, rows in zip(todo, pool.map(graph.signs, todo), strict=True)
                ]
                db.executemany("INSERT OR IGNORE INTO detections VALUES (?, ?)", new)
                db.commit()
                for key, payload in [*retained.items(), *new]:
                    yield key, json.loads(payload)


def inspect_city(graph: Graph, city: str, cache: Path, workers: int) -> tuple[dict, list[dict]]:
    inventory = {}
    city_districts = district_boundaries(city, cache)
    for name, district in city_districts.items():
        for row in image_rows(graph, district.bounds, district):
            inventory.setdefault(image_id(row["id"]), (name, row))
    creators = set()
    sequences = set()
    conditions = Counter()
    photos = {}
    for key, (name, row) in inventory.items():
        creator = row.get("creator") or {}
        creator_key = creator.get("id") or creator.get("username")
        if creator_key:
            creators.add(str(creator_key))
        if sequence := row.get("sequence"):
            sequences.add(str(sequence))
        try:
            captured_at, condition = capture_time(row["captured_at"])
        except (KeyError, TypeError, ValueError, OverflowError, OSError):
            conditions["unknown"] += 1
            continue
        conditions[condition] += 1
        if not (
            sequence
            and creator.get("username")
            and int(row.get("width") or 0) > 0
            and int(row.get("height") or 0) > 0
        ):
            continue
        lon, lat = row["geometry"]["coordinates"]
        photos[key] = {
            "image_id": key,
            "sequence_id": str(sequence),
            "lat": lat,
            "lon": lon,
            "compass_angle": row.get("compass_angle"),
            "captured_at": captured_at,
            "creator": creator["username"],
            "width": row["width"],
            "height": row["height"],
            "city": city,
            "district": name,
            "condition": condition,
        }
    candidates = []
    sign_images = 0
    for key, detections in scan_detections(graph, list(inventory), cache, workers):
        if detections:
            sign_images += 1
            if key in photos:
                candidates.append({**photos[key], "detections": detections})
    return {
        "city": city,
        "images": len(inventory),
        "sequences": len(sequences),
        "creators": len(creators),
        "conditions": dict(conditions),
        "sign_images": sign_images,
    }, sorted(candidates, key=lambda row: row["image_id"])
