"""Kiểm tra tiền xử lý trên fixture nhỏ, không nạp trọng số hoặc chạy mô hình."""

from types import SimpleNamespace

import numpy as np
import pytest
from PIL import Image


@pytest.fixture
def runtime():
    ultra = pytest.importorskip("ultralytics")
    if ultra.__version__ != "8.3.203":
        pytest.skip("Kiểm tra API với Ultralytics 8.3.203")
    from signa_ai import rtdetr_training

    return rtdetr_training


def test_rtdetr_selects_letterbox_components(runtime):
    model = object.__new__(runtime.SignaRTDETR)

    task = model.task_map["detect"]
    assert task["trainer"] is runtime.SignaRTDETRTrainer
    assert task["validator"] is runtime.SignaRTDETRValidator
    assert task["predictor"] is runtime.SignaRTDETRPredictor


def test_trainer_val_letterboxes_image_and_labels(runtime, tmp_path):
    from ultralytics.cfg import get_cfg

    images = tmp_path / "images/val"
    labels = tmp_path / "labels/val"
    images.mkdir(parents=True)
    labels.mkdir(parents=True)
    Image.new("RGB", (320, 160), (42, 42, 42)).save(images / "example.png")
    (labels / "example.txt").write_text("0 0.5 0.5 0.5 0.5\n")
    trainer = object.__new__(runtime.SignaRTDETRTrainer)
    trainer.args = get_cfg(overrides={"imgsz": 640, "rect": False})
    trainer.data = {"names": {0: "P.101"}, "nc": 1, "channels": 3}

    sample = trainer.build_dataset(str(images), mode="val", batch=1)[0]

    assert sample["img"].shape == (3, 640, 640)
    assert sample["img"][0, 0, 0] == 114
    assert sample["img"][0, 320, 320] == 42
    assert sample["bboxes"].tolist()[0] == pytest.approx([0.5, 0.5, 0.5, 0.25])


def test_predictor_unpads_wide_image_and_drops_boxes_in_padding(runtime):
    import torch

    predictor = object.__new__(runtime.SignaRTDETRPredictor)
    predictor.args = SimpleNamespace(conf=0.001, max_det=300, classes=None)
    predictor.model = SimpleNamespace(names={0: "P.101"})
    predictor.imgsz = (640, 640)
    predictor.batch = (["wide.png"],)
    original = np.full((320, 640, 3), 42, dtype=np.uint8)

    (padded,) = predictor.pre_transform([original])
    assert padded.shape == (640, 640, 3)
    assert (padded[0] == 114).all() and (padded[320] == 42).all()
    raw = torch.tensor([[[0.5, 0.5, 0.5, 0.25, 0.8], [0.5, 0.1, 0.5, 0.1, 0.9]]])

    (result,) = predictor.postprocess(raw, torch.empty(1, 3, 640, 640), [original])

    assert result.orig_shape == (320, 640)
    assert result.boxes.conf.tolist() == pytest.approx([0.8])
    assert result.boxes.xyxy.tolist() == [[160, 80, 480, 240]]


def test_validator_filters_sorted_confidences(runtime):
    import torch

    validator = object.__new__(runtime.SignaRTDETRValidator)
    validator.args = SimpleNamespace(imgsz=640, conf=0.001, max_det=300)
    raw = torch.tensor([[[0.5, 0.5, 0.5, 0.5, 0.0001], [0.5, 0.5, 0.5, 0.5, 0.7]]])

    (predictions,) = validator.postprocess((raw, None))

    assert predictions["conf"].tolist() == pytest.approx([0.7])
    assert predictions["bboxes"].tolist() == [[160, 160, 480, 480]]
