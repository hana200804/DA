import numpy as np
import pytest

from signa_ai.bootstrap_ece import ImageBootstrap, bootstrap_draws, correctness, reliability
from signa_ai.evaluate import coco_ap, coco_inputs
from signa_ai.labels import load_label_map


@pytest.fixture
def detections():
    labels = load_label_map()
    gt = {
        "images": [{"id": image} for image in (2, 5, 9)],
        "categories": [{"id": i, "name": labels.by_id(i).code} for i in (0, 1)],
        "annotations": [
            {"id": i, "image_id": image, "category_id": 0, "bbox": [0, 0, 20, 20]}
            for i, image in enumerate((2, 5, 9), 1)
        ],
    }
    predictions = [
        {"image_id": 2, "category_id": 0, "bbox": [0, 0, 10, 20], "score": 0.8},
        {"image_id": 2, "category_id": 0, "bbox": [0, 0, 20, 20], "score": 0.7},
        {"image_id": 5, "category_id": 0, "bbox": [40, 40, 20, 20], "score": 0.8},
        {"image_id": 9, "category_id": 1, "bbox": [0, 0, 20, 20], "score": 0.8},
    ]
    return gt, predictions, labels


def test_bootstrap_repeats_with_fixed_seed(detections):
    evaluator = ImageBootstrap(*coco_inputs(*detections))
    first, second = (bootstrap_draws(3, 12, seed=32) for _ in range(2))
    assert np.array_equal(first, second)
    assert np.any(np.diff(first, axis=1) == 0)
    assert [evaluator.score(draw) for draw in first] == [evaluator.score(draw) for draw in second]


def test_repeated_images_match_explicit_coco_copies(detections):
    gt, predictions, labels = detections
    evaluator = ImageBootstrap(*coco_inputs(*detections))
    draw = [0, 0, 1]

    copied_images, copied_annotations, copied_predictions = [], [], []
    for new_id, index in enumerate(draw, 1):
        original_id = gt["images"][index]["id"]
        copied_images.append({"id": new_id})
        for annotation in gt["annotations"]:
            if annotation["image_id"] == original_id:
                copied_annotations.append(
                    {**annotation, "image_id": new_id, "id": len(copied_annotations) + 1}
                )
        copied_predictions.extend(
            {**prediction, "image_id": new_id}
            for prediction in predictions
            if prediction["image_id"] == original_id
        )
    copied_gt = {**gt, "images": copied_images, "annotations": copied_annotations}
    truth, results = coco_inputs(copied_gt, copied_predictions, labels)
    expected, _ = coco_ap(truth, results, list(truth.imgs))
    assert evaluator.score(np.asarray(draw)) == (expected["map_50"], expected["map_50_95"])


def test_correctness_requires_iou_and_same_class_with_one_match(detections):
    scores, hits = correctness(*coco_inputs(*detections))
    assert scores.tolist() == [0.8, 0.7, 0.8, 0.8]
    assert hits.tolist() == [1, 0, 0, 0]


def test_ece_weights_occupied_bins_and_includes_endpoints():
    stats = reliability(np.array([0.0, 0.2, 0.21, 0.8, 1.0]), np.array([0, 0, 1, 1, 1]))
    assert stats["ece"] == pytest.approx((2 * abs(0.205 - 0.5) + 0.2) / 5)
    assert stats["detections"] == 5
    assert len(stats["bins"]) == 15
    assert stats["bins"][0]["count"] == 1
    assert stats["bins"][3]["count"] == 2
    assert stats["bins"][3]["confidence"] == pytest.approx(0.205)
    assert stats["bins"][14]["confidence"] == 1
