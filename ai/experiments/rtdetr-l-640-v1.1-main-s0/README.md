# RT-DETR-L 640 · Signa v1.1 · seed 0

Lượt bổ sung theo Q2, đang chuẩn bị chạy trên Colab A100. Mô hình bắt buộc của đề tài là DETR-R50.
[Đặc tả · Q2](../../../docs/02-dac-ta-yeu-cau.md#11-vấn-đề-cần-làm-rõ)

## Cấu hình

- `rtdetr-l.pt` khởi tạo COCO, Ultralytics 8.3.203, seed 0, 6.679 ảnh train và 1.599 ảnh val từ v1.1.
- Letterbox 640 × 640 khi train, val và xuất dự đoán. Dùng thiết lập hình học và Albumentations chung.
  Chọn `best.pt` và dừng theo mAP@0.5:0.95 nội bộ trên val, patience 30, trần 150 epoch theo giao thức.
  [Thiết kế AI §3](../../../docs/04-thiet-ke-ai.md#3-giao-thức-huấn-luyện), [Tăng cường](../../configs/augment.md)
- Batch train 8 để chừa VRAM cho decoder, gradient và optimizer trên A100 40 GB. Dùng FP32 vì mã
  RT-DETR của Ultralytics cảnh báo AMP có thể sinh NaN trong ghép cặp. Đặt `deterministic=False` vì
  CUDA backward của `grid_sample`. Optimizer AdamW với LR đầu 0,0002 được ghim để thay đổi trần epoch
  không đổi optimizer do chế độ `auto`. Batch 8 thay vì 16 và chế độ số học là giới hạn khi so sánh.
  [RTDETRTrainer 8.3.203](https://github.com/ultralytics/ultralytics/blob/v8.3.203/ultralytics/models/rtdetr/train.py)
- Xuất `evaluation/predictions-val.json` theo COCO, conf 0,001, tối đa 300 dự đoán mỗi ảnh.
  RT-DETR dùng đầu ra tập đối tượng không NMS. `signa_ai.evaluate` ghi `metrics.json` từ val.

## Ngân sách Colab A100

Lượt YOLOv8s 960 dùng batch 16 trên Colab A100 có tốc độ tham chiếu ổn định khoảng 3 phút/epoch,
3,2 iteration/s. Phiên 17 epoch ghi 1,16 giờ GPU gồm cả chi phí ngoài epoch. Dùng khoảng 64 GFLOPs
cho YOLOv8s 960 suy từ 28,6 GFLOPs ở 640, khoảng 110 GFLOPs cho RT-DETR-L 640 HGNetv2 và hệ số giả
định 1,4–2,5× cho FP32, batch nhỏ và phần train của decoder. Dự trù **7–13 phút/epoch** gồm train và
val. [Phiên A100](../yolov8s-960-v1.1-syn-main-s0/meta.json),
[YOLOv8](https://docs.ultralytics.com/models/yolov8/), [RT-DETR](https://github.com/lyuwenyu/RT-DETR/blob/main/rtdetr_paddle/README.md)

| Trần epoch | Giờ A100, có 1–2 giờ dự phòng | Compute unit nếu A100 dùng khoảng 5 CU/giờ |
| --- | ---: | ---: |
| 150, mặc định | 19–35 | 95–175 |
| 75, phương án để nhóm duyệt | 10–18 | 50–90 |

Dự toán dùng giả định A100 tiêu thụ khoảng 3 lần CU/giờ của L4. Nhân số giờ với tốc độ tính CU của
A100 hiển thị trong Colab trước khi bấm chạy. Chọn trần 75 trước phiên đầu nếu nhóm cần giới hạn
compute unit. Khi đó vẫn giữ v1.1, 640 px, seed 0, tăng cường và patience 30.
`meta.json` ghi số giờ từng phiên, tốc độ epoch gần nhất và đỉnh VRAM PyTorch giữ.
[Giới hạn tài nguyên Colab](https://research.google.com/colaboratory/faq.html)

## Chạy và resume từ Drive

Mở [notebook chung](../../notebooks/train_yolov8_main_v1.1.ipynb) ở commit đã chốt, chọn A100 trên
Colab và thêm ô cấu hình trước ô cài đặt. Thay `<SHA>` bằng SHA đầy đủ của bản notebook.

```text
%env SIGNA_NOTEBOOK_COMMIT=<SHA>
%env SIGNA_MODEL_FAMILY=rtdetr
%env SIGNA_BATCH=8
%env SIGNA_RTDETR_EPOCHS=150
```

Đặt `signa-v1.1.zip` ở gốc My Drive. Run all lưu `last.pt`, `best.pt`, trạng thái dừng sớm và
hồ sơ trong `MyDrive/Signa/experiments/rtdetr-l-640-v1.1-main-s0/`. Khi phiên kết thúc, chọn lại
A100 và Run all với cùng commit, dữ liệu, batch và trần epoch. Notebook tiếp tục từ bộ checkpoint
cùng epoch hoặc bỏ qua lượt nếu đã có `done.json`.
