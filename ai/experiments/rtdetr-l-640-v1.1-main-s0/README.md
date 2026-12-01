# RT-DETR-L 640 · Signa v1.1 · seed 0

Lượt bổ sung theo Q2, đang chuẩn bị chạy trên Kaggle. Mô hình bắt buộc của đề tài là DETR-R50.
[Đặc tả · Q2](../../../docs/02-dac-ta-yeu-cau.md#11-vấn-đề-cần-làm-rõ)

## Cấu hình

- `rtdetr-l.pt` khởi tạo COCO, Ultralytics 8.3.203, seed 0, 6.679 ảnh train và 1.599 ảnh val từ v1.1.
- Letterbox 640 × 640 khi train, val và xuất dự đoán. Dùng thiết lập hình học và Albumentations chung.
  Chọn `best.pt` và dừng theo mAP@0.5:0.95 nội bộ trên val, patience 30, trần 150 epoch theo giao thức.
  [Thiết kế AI §3](../../../docs/04-thiet-ke-ai.md#3-giao-thức-huấn-luyện), [Tăng cường](../../configs/augment.md)
- Batch train 4 để chừa VRAM cho decoder, gradient và optimizer trên một T4 16 GB. Dùng FP32 vì mã
  RT-DETR của Ultralytics cảnh báo AMP có thể sinh NaN trong ghép cặp. Đặt `deterministic=False` vì
  CUDA backward của `grid_sample`. Optimizer AdamW với LR đầu 0,0002 được ghim để thay đổi trần epoch
  không đổi optimizer do chế độ `auto`. Batch 4 thay vì 16 và chế độ số học là giới hạn khi so sánh.
  [RTDETRTrainer 8.3.203](https://github.com/ultralytics/ultralytics/blob/v8.3.203/ultralytics/models/rtdetr/train.py),
  [NVIDIA T4](https://www.nvidia.com/en-us/data-center/tesla-t4/)
- Xuất `evaluation/predictions-val.json` theo COCO, conf 0,001, tối đa 300 dự đoán mỗi ảnh.
  RT-DETR dùng đầu ra tập đối tượng không NMS. `signa_ai.evaluate` ghi `metrics.json` từ val.

## Ngân sách GPU

YOLOv8s 960, cùng dữ liệu và một T4, đã đo khoảng 5,2 phút/epoch. Số FLOPs suy luận tham chiếu là
28,6 GFLOPs cho YOLOv8s 640, suy ra khoảng 64 GFLOPs ở 960, và khoảng 110 GFLOPs cho RT-DETR-L 640
HGNetv2. Dùng tỷ lệ khoảng 1,7× và hệ số giả định 1,4–2,5× cho FP32, batch nhỏ và phần train của
decoder. Dự trù **12–22 phút/epoch** gồm train và val, khoảng **31–57 giờ GPU** nếu chạy đủ 150 epoch,
kể cả 1–2 giờ dự phòng khởi động, chuyển phiên và xuất val. Đây là dự toán, VRAM và tốc độ thực tế
cần lấy từ phiên Kaggle đầu tiên. [Số đo YOLOv8s trên T4](../yolov8s-960-v1.1-main-s0/meta.json),
[YOLOv8](https://docs.ultralytics.com/models/yolov8/), [RT-DETR](https://github.com/lyuwenyu/RT-DETR/blob/main/rtdetr_paddle/README.md)

Nếu nhóm ưu tiên gói trong khoảng 30 giờ, đề xuất **75 epoch** trước phiên đầu, dự trù khoảng
**16–29,5 giờ GPU**. Giữ v1.1, 640 px, seed 0, tăng cường và patience 30, ghi trần thấp hơn vào báo cáo.
Cấu hình mặc định vẫn là 150 epoch. Thời gian của một lượt chạy đủ trần có thể trải qua nhiều lần làm mới quota.

## Đóng gói Kaggle

Từ thư mục gốc repo, dùng commit đã đẩy lên GitHub và dataset v1.1 private. Kernel do script sinh là private.

```sh
python3 ai/scripts/prepare_kaggle_yolov8.py /tmp/signa-rtdetr-kernel nguynvnhna/signa-v1-1 \
  --run rtdetr-l --commit HEAD
```

Khi chạy tiếp từ Kaggle, gắn dataset checkpoint private bằng `--resume-dataset` và giữ commit,
batch và trần epoch từ phiên đầu. Bộ checkpoint gồm `weights/last.pt`, `weights/best.pt`,
`config.yaml`, `meta.json`, `results.csv` và `early-stopping.json`. Khi chuyển sang Colab, ZIP cùng
bộ tệp với thư mục thí nghiệm ở gốc và đặt `SIGNA_MODEL_FAMILY=rtdetr`, `SIGNA_NOTEBOOK_COMMIT`
cùng các giá trị đã dùng nếu có đặt `SIGNA_RTDETR_EPOCHS` hoặc `SIGNA_BATCH`.
