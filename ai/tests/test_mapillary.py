import base64
import csv
import hashlib
import io
import json
from collections import Counter
from pathlib import Path

import mapbox_vector_tile
import pytest
from PIL import Image
from shapely.geometry import box, mapping

from scripts import mapillary_dataset as dataset
from scripts.evaluate_mapillary import evaluation_input
from scripts.mapillary_graph import (
    Graph,
    GraphHTTPError,
    capture_time,
    district_boundaries,
    image_rows,
)
from signa_ai.evaluate import evaluate
from signa_ai.labels import load_label_map


def test_mapping_prefers_exact_and_longest_prefix():
    rules = dataset.load_rules(dataset.MAPPING, load_label_map())
    assert dataset.map_label("regulatory--no-entry--g1", rules).code == "P.102"
    assert not dataset.map_label("regulatory--no-entry--g1", rules).needs_review
    assert dataset.map_label("regulatory--no-entry--g9", rules).code == "other_prohibitory"
    assert dataset.map_label("regulatory--unrecognized--g1", rules).code is None
    assert dataset.map_label("warning--unrecognized--g1", rules).code == "other_warning"
    assert dataset.map_label("complementary--unrecognized--g1", rules).needs_review
    assert dataset.map_label("complementary--unrecognized--g1", rules).code is None


def test_polygon_to_box_clips_and_preserves_top_left_coordinates():
    bounds = dataset.polygon_box([(-20, 100), (600, 120), (900, 480), (4, 420)], 1000, 7)
    assert bounds.coco(100, 200) == pytest.approx([0, 20, 90, 76])
    with pytest.raises(ValueError):
        dataset.polygon_box([(-20, 3), (-60, 5), (-90, 8)], 1000, 7)


def mvt(kind: str) -> str:
    tile = mapbox_vector_tile.encode(
        {
            "name": "mpy-or",
            "features": [{"geometry": kind}],
        },
        default_options={"y_coord_down": True, "extents": 1000},
    )
    return base64.b64encode(tile).decode()


def test_mvt_polygon_uses_layer_extent_and_y_down():
    shape = "MULTIPOLYGON (((200 100, 300 100, 300 200, 200 100)),"
    shape += " ((500 300, 700 300, 700 450, 500 300)))"
    bounds = dataset.detection_box(mvt(shape), 7)
    assert bounds.coco(100, 200) == pytest.approx([20, 20, 50, 70])
    assert bounds.class_id == 7
    with pytest.raises(ValueError, match="MVT"):
        dataset.detection_box("////", 7)


def test_sample_keeps_global_sequence_cap_balances_districts_and_is_reproducible():
    source = [
        {"image_id": str(i), "city": "hanoi", "district": f"d{i % 3}", "sequence_id": f"s{i % 21}"}
        for i in range(840)
    ]
    picked = dataset.select_sample(source)
    assert picked == dataset.select_sample(list(reversed(source)))
    assert picked != dataset.select_sample(source, seed=37)
    assert len(picked) == 500
    assert len({row["sequence_id"] for row in picked[:20]}) == 20
    assert max(Counter(row["sequence_id"] for row in picked).values()) <= 25
    assert sorted(Counter(row["district"] for row in picked).values()) == [166, 167, 167]
    assert dataset.select_sample([row for row in source if row["sequence_id"] == "s0"]) == []


@pytest.mark.parametrize(
    ("milliseconds", "condition"),
    [(1704063599999, "night"), (1704063600000, "day"), (1704106800000, "night")],
)
def test_local_day_night_cutoffs(milliseconds, condition):
    assert capture_time(milliseconds)[1] == condition


def test_graph_detection_paging_rebuilds_request_without_using_next_url():
    class FixtureGraph(Graph):
        def __init__(self):
            self.calls = []

        def get(self, endpoint, **params):
            self.calls.append((endpoint, params))
            if "after" in params:
                return {"data": [{"id": "2", "value": "warning--children--g1", "geometry": "mvt"}]}
            return {
                "data": [{"id": "1", "value": "object--vehicle--car"}],
                "paging": {"next": "https://example.org/ignored", "cursors": {"after": "c2"}},
            }

    graph = FixtureGraph()
    assert graph.signs("123") == [{"id": "2", "value": "warning--children--g1", "geometry": "mvt"}]
    assert [params.get("after") for _, params in graph.calls] == [None, "c2"]
    assert {endpoint for endpoint, _ in graph.calls} == {"123/detections"}


def test_graph_uses_batched_detections_and_falls_back_for_paged_image():
    class FixtureGraph(Graph):
        def __init__(self):
            self.direct = []

        def get(self, endpoint, **params):
            assert not endpoint
            assert params["ids"] == "123,456,789"
            return {
                "123": {"detections": {"data": [{"id": 1, "value": "warning--children--g1"}]}},
                "456": {"detections": {"data": []}},
                "789": {"detections": {"data": [], "paging": {"next": "ignored"}}},
            }

        def signs(self, key):
            self.direct.append(key)
            return [{"id": "3", "value": "regulatory--no-entry--g1", "geometry": None}]

    graph = FixtureGraph()
    assert graph.sign_batch(["123", "456", "789"]) == [
        ("123", [{"id": "1", "value": "warning--children--g1", "geometry": None}]),
        ("456", []),
        ("789", [{"id": "3", "value": "regulatory--no-entry--g1", "geometry": None}]),
    ]
    assert graph.direct == ["789"]


@pytest.mark.parametrize("server_error", [False, True])
def test_inventory_splits_saturated_bbox_and_filters_panorama_and_outside(
    monkeypatch, server_error
):
    monkeypatch.setattr("scripts.mapillary_graph.IMAGE_LIMIT", 3)
    calls = []

    class FixtureGraph:
        def get(self, endpoint, **params):
            calls.append(params["bbox"])
            if len(calls) == 1:
                if server_error:
                    raise GraphHTTPError(endpoint, 500)
                return {"data": [{}, {}, {}]}
            return (
                {
                    "data": [
                        {"id": "1", "is_pano": False, "geometry": {"coordinates": (0.011, 0.011)}},
                        {"id": "2", "is_pano": True, "geometry": {"coordinates": (0.011, 0.011)}},
                    ]
                }
                if len(calls) == 2
                else {
                    "data": [
                        {"id": "3", "is_pano": False, "geometry": {"coordinates": (0.080, 0.080)}},
                    ]
                }
            )

    district = box(0.01, 0.01, 0.04, 0.04)
    rows = list(image_rows(FixtureGraph(), district.bounds, district))
    assert len(calls) == 5
    assert [row["id"] for row in rows] == ["1"]


def test_coverage_stops_when_hanoi_is_below_minimum(tmp_path, monkeypatch, capsys):
    calls = []

    def inspect_city(graph, city, cache, workers):
        calls.append(city)
        return {"city": city}, []

    monkeypatch.setattr(dataset, "inspect_city", inspect_city)
    dataset.coverage(object(), tmp_path, 1)
    assert calls == ["hanoi"]
    assert "Dừng sau kiểm kê Hà Nội: 0 ảnh dùng được" in capsys.readouterr().out


def test_district_boundaries_ignore_homonyms_outside_city(tmp_path, monkeypatch):
    hanoi = box(105.80, 20.94, 105.91, 21.0)
    other = box(105.62, 19.18, 105.81, 19.35)
    features = [
        {"properties": {"shapeName": "Hoang Mai"}, "geometry": mapping(geometry)}
        for geometry in (hanoi, other)
    ]
    snapshot = json.dumps({"features": features}).encode()
    (tmp_path / "geoBoundaries-VNM-ADM2-2020.geojson").write_bytes(snapshot)
    monkeypatch.setattr(
        "scripts.mapillary_graph.BOUNDARIES_SHA256", hashlib.sha256(snapshot).hexdigest()
    )
    monkeypatch.setattr("scripts.mapillary_graph.DISTRICTS", {"hanoi": ("Hoang Mai",)})
    assert district_boundaries("hanoi", tmp_path) == {"Hoang Mai": hanoi}


def test_restore_checks_bytes_before_publishing(tmp_path, monkeypatch):
    jpg = io.BytesIO()
    Image.new("RGB", (32, 24)).save(jpg, format="JPEG")

    class FixtureGraph:
        def photo_url(self, key):
            return "https://example.org/test.jpg"

    monkeypatch.setattr(dataset, "urlopen", lambda *args, **kwargs: io.BytesIO(jpg.getvalue()))
    monkeypatch.setattr(dataset, "MIN_FREE", 0)
    row = {"image_id": "123", "width": 32, "height": 24}
    digest = dataset.fetch_photo(FixtureGraph(), tmp_path, row)
    path = tmp_path / dataset.image_path("123")
    content = path.read_bytes()
    with pytest.raises(ValueError, match="SHA-256"):
        dataset.fetch_photo(FixtureGraph(), tmp_path, {**row, "sha256": "a" * 64})
    assert path.read_bytes() == content
    path.unlink()
    assert dataset.fetch_photo(FixtureGraph(), tmp_path, {**row, "sha256": digest}) == digest


def fixture_rows(num=12):
    return [
        {
            **dict.fromkeys(dataset.MANIFEST_FIELDS, ""),
            "image_id": str(i + 1),
            "path": dataset.image_path(str(i + 1)),
            "condition": "day" if i % 2 == 0 else "night",
            "width": 200,
            "height": 100,
            "split": "test",
            "sha256": "f" * 64,
            "license": dataset.LICENSE,
            "city": "hanoi",
            "sequence_id": str(i + 100),
        }
        for i in range(num)
    ]


def test_fake_data_prelabels_coco_yolo_smoke_and_verified_export(tmp_path, monkeypatch):
    manifest_path = tmp_path / "manifest.csv"
    monkeypatch.setattr(dataset, "MANIFEST", manifest_path)
    labels = load_label_map()
    rows = fixture_rows()
    hit = {"geometry": mvt("POLYGON ((200 100, 500 100, 500 400, 200 100))")}
    input_rows = [
        {
            **row,
            "detections": [
                {**hit, "id": "one", "value": "regulatory--no-entry--g1"},
                {**hit, "id": "two", "value": "complementary--other--g1"},
                {"id": "three", "value": "warning--children--g1", "geometry": None},
            ],
        }
        for row in rows
    ]
    destination = tmp_path / "prelabels"
    stats = dataset.export_prelabels(
        destination,
        rows,
        input_rows,
        labels,
        dataset.load_rules(dataset.MAPPING, labels),
    )
    assert stats["boxes_by_class"] == {"P.102": 12}
    assert stats["review_share"] == pytest.approx(2 / 3)
    dataset.write_csv(manifest_path, dataset.MANIFEST_FIELDS, rows)
    assert len(dataset.records(destination / "manifest.csv")) == 12
    audit = list(csv.DictReader((destination / "review.csv").open(encoding="utf-8")))
    assert audit[0]["annotation_id"] == "1"
    assert audit[1]["annotation_id"] == ""
    prelabels = json.loads((destination / "coco.json").read_text())
    smoke = evaluation_input(prelabels, dataset.records(manifest_path), smoke=True)
    assert len(smoke["images"]) == len(smoke["annotations"]) == 10
    result = evaluate(smoke, [], labels, threshold=0.3)
    assert result["by_condition"]["day"]["images"] == result["by_condition"]["night"]["images"] == 5
    with pytest.raises(ValueError, match="human-qc"):
        evaluation_input(prelabels, dataset.records(manifest_path), smoke=False)
    verified = tmp_path / "verified.json"
    dataset.export_verified(verified, destination / "labels", labels)
    human = evaluation_input(json.loads(verified.read_text()), rows, smoke=False)
    assert len(human["annotations"]) == 12


def test_smoke_sample_includes_a_box_when_first_ten_images_have_none():
    rows = fixture_rows()
    truth = dataset.coco_bundle(rows, load_label_map(), [{"image_id": 12}], "mapillary-prelabels")
    smoke = evaluation_input(truth, rows, smoke=True)
    assert [image["id"] for image in smoke["images"]] == [*range(1, 10), 12]
    assert smoke["annotations"] == [{"image_id": 12}]


def test_build_replaces_exact_duplicates_before_writing_manifest(tmp_path, monkeypatch):
    manifest = tmp_path / "manifest.csv"
    vn82 = tmp_path / "vn82.csv"
    vn82.write_text(f"sha256\n{'1':0>64}\n", encoding="utf-8")
    monkeypatch.setattr(dataset, "MANIFEST", manifest)
    monkeypatch.setattr(dataset, "VN82_MANIFEST", vn82)
    monkeypatch.setattr(dataset, "MIN_IMAGES", 20)
    monkeypatch.setattr(dataset, "Graph", object)
    monkeypatch.setattr(dataset, "preflight", lambda cache: None)
    rows = fixture_rows(22)
    geometry = mvt("POLYGON ((200 100, 500 100, 500 400, 200 100))")
    for row in rows:
        row["detections"] = [{"id": "1", "value": "regulatory--no-entry--g1", "geometry": geometry}]
    monkeypatch.setattr(dataset, "snapshot_candidates", lambda cache: iter(rows))

    def fetch_photo(graph, cache, row):
        key = int(row["image_id"])
        return f"{2 if key == 3 else key:064x}"

    monkeypatch.setattr(dataset, "fetch_photo", fetch_photo)
    dataset.build(tmp_path, load_label_map())
    selected = dataset.records(manifest)
    hashes = {row["sha256"] for row in selected}
    assert len(selected) == len(hashes) == 20
    assert f"{1:064x}" not in hashes
    assert json.loads((tmp_path / "prelabels/stats.json").read_text())["boxes_by_class"] == {
        "P.102": 20
    }


def test_prepare_labeling_keeps_qc_images_apart_from_prelabels(tmp_path, monkeypatch):
    rows = fixture_rows()
    manifest_path = tmp_path / "manifest.csv"
    dataset.write_csv(manifest_path, dataset.MANIFEST_FIELDS, rows)
    monkeypatch.setattr(dataset, "MANIFEST", manifest_path)
    prelabels = tmp_path / "prelabels/labels"
    prelabels.mkdir(parents=True)
    (prelabels / "classes.txt").write_text("P.102\n")
    for row in rows:
        source = tmp_path / row["path"]
        source.parent.mkdir(exist_ok=True)
        source.touch()
        (prelabels / f"{source.stem}.txt").write_text("0 0.5 0.5 0.3 0.3\n")
    dataset.prepare_labeling(tmp_path)
    work = tmp_path / "labeling"
    assert len(list((work / "images").glob("*.jpg"))) == 10
    assert len(list((work / "qc-images").glob("*.jpg"))) == 2
    for path in Path(work / "qc-images").glob("*.jpg"):
        assert path.is_symlink()
        assert not (work / "images" / path.name).exists()
        assert not (work / "primary" / path.with_suffix(".txt").name).exists()
    assert len(list((work / "primary").glob("*.txt"))) == 11
    assert [path.name for path in (work / "qc-a").iterdir()] == ["classes.txt"]
    assert [path.name for path in (work / "qc-b").iterdir()] == ["classes.txt"]
