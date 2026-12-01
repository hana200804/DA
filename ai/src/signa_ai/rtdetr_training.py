"""Tiền xử lý letterbox 640 cho lượt RT-DETR-L với Ultralytics 8.3.203."""

from copy import copy

from ultralytics import RTDETR
from ultralytics.data import build_yolo_dataset
from ultralytics.data.augment import LetterBox
from ultralytics.models.rtdetr.predict import RTDETRPredictor
from ultralytics.models.rtdetr.train import RTDETRTrainer
from ultralytics.models.rtdetr.val import RTDETRValidator
from ultralytics.utils import ops


def build_letterbox_dataset(runtime, img_path, mode, batch):
    # RT-DETR cần đầu vào vuông. rect=False giữ cùng kích thước cả khi validation.
    return build_yolo_dataset(runtime.args, img_path, batch, runtime.data, mode=mode, rect=False)


class SignaRTDETRValidator(RTDETRValidator):
    def build_dataset(self, img_path, mode="val", batch=None):
        return build_letterbox_dataset(self, img_path, mode, batch)

    def postprocess(self, preds):
        # Bản 8.3.203 lọc sau khi sắp xếp bằng mask của thứ tự cũ.
        raw = preds[0] if isinstance(preds, (tuple, list)) else preds
        boxes = ops.xywh2xyxy(raw[..., :4]) * self.args.imgsz
        scores, classes = raw[..., 4:].max(-1)
        outputs = []
        for box, score, cls in zip(boxes, scores, classes, strict=True):
            keep = score.argsort(descending=True)
            keep = keep[score[keep] > self.args.conf][: self.args.max_det]
            outputs.append({"bboxes": box[keep], "conf": score[keep], "cls": cls[keep]})
        return outputs


class SignaRTDETRTrainer(RTDETRTrainer):
    def build_dataset(self, img_path, mode="val", batch=None):
        return build_letterbox_dataset(self, img_path, mode, batch)

    def get_validator(self):
        self.loss_names = "giou_loss", "cls_loss", "l1_loss"
        return SignaRTDETRValidator(self.test_loader, save_dir=self.save_dir, args=copy(self.args))


class SignaRTDETRPredictor(RTDETRPredictor):
    def pre_transform(self, images):
        letterbox = LetterBox(self.imgsz)
        return [letterbox(image=image) for image in images]

    def postprocess(self, preds, img, orig_imgs):
        results = super().postprocess(preds, img, orig_imgs)
        height, width = img.shape[-2:]
        for result in results:
            # Predictor gốc nhân tọa độ chuẩn hoá với kích thước ảnh gốc.
            # Đổi sang hệ pixel trên ảnh vuông, rồi bỏ padding và clip về ảnh gốc.
            orig_height, orig_width = result.orig_shape
            boxes = result.boxes.data.clone()
            boxes[:, [0, 2]] *= width / orig_width
            boxes[:, [1, 3]] *= height / orig_height
            gain = min(height / orig_height, width / orig_width)
            left = (width - round(orig_width * gain)) // 2
            top = (height - round(orig_height * gain)) // 2
            ops.scale_boxes(
                (height, width), boxes[:, :4], result.orig_shape, ((gain, gain), (left, top))
            )
            valid = (boxes[:, 2] > boxes[:, 0]) & (boxes[:, 3] > boxes[:, 1])
            result.update(boxes=boxes[valid])
        return results


class SignaRTDETR(RTDETR):
    @property
    def task_map(self):
        tasks = super().task_map
        tasks["detect"].update(
            trainer=SignaRTDETRTrainer,
            validator=SignaRTDETRValidator,
            predictor=SignaRTDETRPredictor,
        )
        return tasks
