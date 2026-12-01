"""API nhận diện nội bộ cho backend Spring Boot (docs/07 §7)."""

import asyncio
import hashlib
import json
import logging
import os
from collections.abc import Callable
from contextlib import asynccontextmanager
from dataclasses import dataclass, field
from pathlib import Path
from time import perf_counter
from uuid import uuid4

from fastapi import FastAPI, HTTPException, Request
from fastapi.responses import JSONResponse
from pydantic import BaseModel, ConfigDict, Field, ValidationError
from starlette.concurrency import run_in_threadpool
from starlette.datastructures import UploadFile

from signa_ai.detection import Box, Detector
from signa_ai.labels import load_label_map

from .detr import DEFAULT_CONFIDENCE as DETR_CONFIDENCE
from .detr import DetrDetector
from .images import MAX_IMAGE_BYTES, decode_image, image_form
from .yolov5 import DEFAULT_CONFIDENCE as YOLOV5_CONFIDENCE
from .yolov5 import YoloV5Detector
from .yolov8 import DEFAULT_CONFIDENCE as YOLOV8_CONFIDENCE
from .yolov8 import YoloV8Detector

logger = logging.getLogger(__name__)
# Các adapter YOLO dùng chung predictor, mỗi họ chỉ suy luận một ảnh một lúc.
MODEL_SLOTS = {"yolov5": 1, "yolov8": 1, "detr": 1}
DEFAULT_MODEL = "yolov8"
QUEUE_SIZE = 8
DEFAULT_QUEUE_TIMEOUT_S = 4
ERROR_CODES = {
    400: "VALIDATION_ERROR",
    413: "PAYLOAD_TOO_LARGE",
    415: "UNSUPPORTED_MEDIA_TYPE",
    500: "INTERNAL_ERROR",
    503: "RECOGNITION_UNAVAILABLE",
}


class DetectForm(BaseModel):
    model_config = ConfigDict(extra="forbid")

    model: str | None = Field(
        default=None, description="yolov5, yolov8, detr hoặc modelVersion đã nạp"
    )
    conf: float | None = Field(default=None, ge=0, le=1)
    iou: float | None = Field(default=None, ge=0, le=1, description="Ngưỡng NMS, DETR bỏ qua")


class ModelInfo(BaseModel):
    modelName: str
    modelVersion: str
    labelMapVersion: int


class ModelEntry(ModelInfo):
    defaultConf: float = Field(ge=0, le=1)
    modelCard: dict


class ModelList(BaseModel):
    defaultModel: str = Field(description="Họ mô hình dùng khi request bỏ trường model")
    models: list[ModelEntry]


class Prediction(BaseModel):
    box: Box
    signTypeCode: str
    confidence: float


class DetectResponse(ModelInfo):
    inferenceMs: int
    detections: list[Prediction]


class CheckpointIntegrityError(ValueError):
    pass


@dataclass
class LoadedModel:
    detector: Detector
    card: dict
    default_conf: float
    pending: int = 0
    slots: asyncio.Semaphore = field(init=False)

    def __post_init__(self) -> None:
        self.slots = asyncio.Semaphore(MODEL_SLOTS[self.detector.name])

    @property
    def info(self) -> ModelInfo:
        return ModelInfo(
            modelName=self.detector.name,
            modelVersion=self.detector.version,
            labelMapVersion=self.detector.label_map_version,
        )

    def infer(self, upload: UploadFile, form: DetectForm) -> DetectResponse:
        image = decode_image(upload.file)
        start = perf_counter()
        try:
            conf = self.default_conf if form.conf is None else form.conf
            detections = self.detector.predict(image, conf=conf, iou=form.iou)
        except Exception as exc:
            logger.exception("Suy luận thất bại cho mô hình %s", self.detector.name)
            raise HTTPException(500, "Suy luận mô hình thất bại") from exc

        return DetectResponse(
            **self.info.model_dump(),
            inferenceMs=round((perf_counter() - start) * 1000),
            detections=[
                Prediction(
                    box=item.box, signTypeCode=item.sign_type_code, confidence=item.confidence
                )
                for item in detections
            ],
        )


def load_models() -> list[LoadedModel]:
    adapters = (
        (YoloV5Detector, YOLOV5_CONFIDENCE),
        (YoloV8Detector, YOLOV8_CONFIDENCE),
        (DetrDetector, DETR_CONFIDENCE),
    )
    loaded = []
    device = os.getenv("SIGNA_DEVICE")
    for adapter, fallback_conf in adapters:
        name = adapter.name
        env_prefix = f"SIGNA_{name.upper()}"
        weights_var = f"{env_prefix}_WEIGHTS"
        configured_path = os.getenv(weights_var)
        if not configured_path:
            logger.warning("Chưa cấu hình %s", weights_var)
            continue

        try:
            weights = Path(configured_path).resolve()
            if weights.suffix != ".pt" or not weights.is_file():
                raise ValueError(f"{weights_var} phải trỏ đến checkpoint .pt cục bộ")
            labels = load_label_map()
            card = json.loads(weights.with_name("model_card.json").read_text(encoding="utf-8"))
            expected_digest = card.get("weightsSha256")
            if expected_digest is None:
                raise CheckpointIntegrityError(
                    f"model_card.json của {weights_var} thiếu weightsSha256"
                )
            with weights.open("rb") as stream:
                digest = hashlib.file_digest(stream, "sha256").hexdigest()
            if digest != expected_digest:
                raise CheckpointIntegrityError(
                    f"SHA-256 của {weights_var} không khớp weightsSha256 trong model_card.json"
                )
            info = ModelInfo.model_validate(card, strict=True)
            if (
                info.modelName != name
                or not info.modelVersion.strip()
                or info.labelMapVersion != labels.version
            ):
                raise ValueError("Thông tin mô hình trong model_card.json không khớp cấu hình")

            operating_point = card.get("operating_point")
            if operating_point is not None and not isinstance(operating_point, dict):
                raise ValueError("operating_point trong model_card.json phải là một đối tượng")
            default_conf = (operating_point or {}).get("threshold")
            if default_conf is None:
                default_conf = float(os.getenv(f"{env_prefix}_CONF", str(fallback_conf)))
            if (
                isinstance(default_conf, bool)
                or not isinstance(default_conf, (float, int))
                or not 0 <= default_conf <= 1
            ):
                raise ValueError(f"Ngưỡng vận hành {name} phải là số trong khoảng [0, 1]")

            adapter_options = {}
            if name == "yolov8" and "inputSize" in card:
                size = card["inputSize"]
                if type(size) is not int or size <= 0:
                    raise ValueError("inputSize của YOLOv8 phải là số nguyên dương")
                adapter_options["imgsz"] = size
            detector = adapter(weights, labels, info.modelVersion, device, **adapter_options)
            loaded.append(LoadedModel(detector, card, default_conf))
        except CheckpointIntegrityError:
            raise
        except Exception:
            logger.exception("Không thể nạp mô hình %s", name)
    return loaded


def resolve_default_model(selector: str, models: dict[str, LoadedModel]) -> str:
    """Đổi SIGNA_DEFAULT_MODEL thành họ mô hình. Giá trị sai làm dịch vụ dừng khi khởi động."""
    if selector in MODEL_SLOTS:
        return selector
    matches = [name for name, item in models.items() if item.detector.version == selector]
    if len(matches) != 1:
        raise ValueError(
            f"SIGNA_DEFAULT_MODEL={selector!r} phải là yolov5, yolov8, detr "
            "hoặc modelVersion của một mô hình đã nạp"
        )
    return matches[0]


def create_app(loader: Callable[[], list[LoadedModel]] = load_models) -> FastAPI:
    @asynccontextmanager
    async def lifespan(app: FastAPI):
        queue_timeout_var = "SIGNA_QUEUE_TIMEOUT_S"
        try:
            queue_timeout = float(os.getenv(queue_timeout_var, str(DEFAULT_QUEUE_TIMEOUT_S)))
            if not 0 < queue_timeout < float("inf"):
                raise ValueError
        except ValueError as exc:
            raise ValueError(f"{queue_timeout_var} phải là số dương hữu hạn") from exc
        app.state.queue_timeout = queue_timeout
        app.state.models = {item.detector.name: item for item in loader()}
        app.state.default_model = resolve_default_model(
            os.getenv("SIGNA_DEFAULT_MODEL") or DEFAULT_MODEL, app.state.models
        )
        yield

    app = FastAPI(title="Signa Recognition", lifespan=lifespan)

    @app.middleware("http")
    async def trace_request(request: Request, call_next):
        request.state.request_id = request.headers.get("X-Request-Id") or str(uuid4())
        response = await call_next(request)
        response.headers["X-Request-Id"] = request.state.request_id
        return response

    @app.exception_handler(HTTPException)
    async def error_response(request: Request, exc: HTTPException) -> JSONResponse:
        return JSONResponse(
            {
                "code": ERROR_CODES[exc.status_code],
                "message": exc.detail,
                "requestId": request.state.request_id,
            },
            status_code=exc.status_code,
            headers=exc.headers,
        )

    @app.get("/healthz", responses={503: {"description": "Thiếu mô hình"}})
    async def healthz(request: Request) -> dict[str, str]:
        missing = MODEL_SLOTS.keys() - request.app.state.models.keys()
        if missing:
            raise HTTPException(503, f"Chưa nạp mô hình: {', '.join(sorted(missing))}")
        return {"status": "ok"}

    @app.get("/v1/models")
    async def models(request: Request) -> ModelList:
        loaded = request.app.state.models.values()
        return ModelList(
            defaultModel=request.app.state.default_model,
            models=[
                ModelEntry(
                    **item.info.model_dump(), defaultConf=item.default_conf, modelCard=item.card
                )
                for item in loaded
            ],
        )

    form_schema = DetectForm.model_json_schema()
    form_schema["properties"]["image"] = {"type": "string", "format": "binary"}
    form_schema["required"] = ["image"]

    @app.post(
        "/v1/detect",
        openapi_extra={
            "requestBody": {
                "required": True,
                "content": {
                    "multipart/form-data": {"schema": form_schema},
                },
            }
        },
        responses={status: {"description": code} for status, code in ERROR_CODES.items()},
    )
    async def detect(request: Request) -> DetectResponse:
        async with image_form(request) as form:
            image = form.get("image")
            if not isinstance(image, UploadFile):
                raise HTTPException(400, "Cần trường ảnh image")
            if image.size > MAX_IMAGE_BYTES:
                raise HTTPException(413, "Ảnh nhận diện tối đa 10 MB")

            try:
                params = DetectForm.model_validate(
                    {key: value for key, value in form.items() if key != "image"}
                )
            except ValidationError as exc:
                raise HTTPException(400, "Trường model, conf hoặc iou không hợp lệ") from exc

            selected = params.model if params.model is not None else request.app.state.default_model
            models = request.app.state.models
            loaded = models.get(selected)
            if loaded is None and selected not in MODEL_SLOTS:
                matches = [item for item in models.values() if item.detector.version == selected]
                if len(matches) == 1:
                    loaded = matches[0]
                elif params.model is not None:
                    raise HTTPException(400, "model phải là yolov5, yolov8, detr hoặc modelVersion")
            if loaded is None:
                raise HTTPException(503, f"Mô hình {selected} chưa được nạp")
            if loaded.pending >= MODEL_SLOTS[loaded.detector.name] + QUEUE_SIZE:
                raise HTTPException(503, "Hàng chờ nhận diện đã đầy", headers={"Retry-After": "1"})

            loaded.pending += 1
            try:
                try:
                    async with asyncio.timeout(request.app.state.queue_timeout):
                        await loaded.slots.acquire()
                except TimeoutError as exc:
                    raise HTTPException(
                        503, "Hết hạn chờ slot nhận diện", headers={"Retry-After": "1"}
                    ) from exc
                try:
                    return await run_in_threadpool(loaded.infer, image, params)
                finally:
                    loaded.slots.release()
            finally:
                loaded.pending -= 1

    return app


app = create_app()
