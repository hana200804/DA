# yolov8n-640-v1.1-syn-main-s0

Thí nghiệm AI-07 so sánh YOLOv8n 640 trên v1.1 và v1.1-syn với batch 16 và seed 0. Lượt syn dừng sớm ở epoch 113 theo chỉ số epoch bắt đầu từ 0 trong `results.csv`. Checkpoint được chọn ở epoch 84. [Cấu hình](config.yaml), [lịch sử epoch](results.csv), [checkpoint được chọn](best-selection.json)

- [Kết quả gốc](../yolov8n-640-v1.1-main-s0/metrics.json), [kết quả v1.1-syn](metrics.json).
- Danh mục nhãn v1, 1.599 ảnh val, 2.685 box GT.
- Recall tính tại ngưỡng F1 cao nhất trên val của từng lượt (gốc 0,4318, v1.1-syn 0,4577).
- Δ tính bằng điểm phần trăm, bằng v1.1-syn trừ gốc.

## Lớp hiếm

| Mã lớp | Box GT val | AP@0.5:0.95 gốc | AP@0.5:0.95 v1.1-syn | Δ AP | Recall gốc | Recall v1.1-syn | Δ recall | Box thật chép thêm |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| `I.409` | 33 | 68,51% | 70,90% | +2,38 | 57,58% | 100,00% | +42,42 | 25 |
| `P.104` | 25 | 88,48% | 84,69% | −3,79 | 100,00% | 100,00% | ±0,00 | 6 |
| `P.123a` | 30 | 39,05% | 51,24% | +12,19 | 43,33% | 53,33% | +10,00 | 18 |
| `P.124a` | 34 | 28,11% | 55,32% | +27,21 | 29,41% | 52,94% | +23,53 | 0 |
| `P.124d` | 22 | 63,73% | 66,33% | +2,60 | 68,18% | 68,18% | ±0,00 | 0 |
| `P.135` | 29 | 81,60% | 85,20% | +3,60 | 82,76% | 100,00% | +17,24 | 4 |
| `R.420` | 25 | 88,40% | 87,06% | −1,35 | 100,00% | 100,00% | ±0,00 | 17 |
| `W.203a` | 22 | 72,51% | 73,91% | +1,40 | 77,27% | 63,64% | −13,64 | 8 |
| `W.203c` | 26 | 48,65% | 66,88% | +18,23 | 69,23% | 80,77% | +11,54 | 9 |
| `W.208` | 23 | 58,52% | 57,59% | −0,93 | 60,87% | 78,26% | +17,39 | 2 |
| `W.220` | 19 | 86,99% | 86,32% | −0,67 | 100,00% | 100,00% | ±0,00 | 15 |
| `W.239b` | 25 | 76,96% | 76,66% | −0,30 | 100,00% | 100,00% | ±0,00 | 1 |
| **Trung bình 12 lớp hiếm** | 313 | 66,79% | 71,84% | +5,05 | 74,05% | 83,09% | +9,04 | |

Trung bình là trung bình cộng các lớp có giá trị, mỗi lớp cùng trọng số.

## Toàn bộ val

| Chỉ số | Gốc | v1.1-syn | Δ |
| --- | ---: | ---: | ---: |
| mAP@0.5 | 81,46% | 83,67% | +2,20 |
| mAP@0.5:0.95 | 65,57% | 67,13% | +1,56 |

## Ghi chú

- Mỗi cấu hình chỉ có một lượt huấn luyện với seed 0, nên chưa đo được độ dao động giữa các seed.
- Val có ít box cho mỗi lớp hiếm, lớp ít nhất có 19 box, nên chênh lệch nhỏ có thể là nhiễu.
- v1.1-syn chép thêm 422 box thật từ ảnh nền, ngoài 618 box dán. Một phần chênh lệch có thể do lặp lại nhãn thật. Cột cuối của bảng ghi số box thật chép thêm cho từng lớp hiếm. [Số box chép của tất cả các lớp](../../data/README.md#kết-quả-seed-0)
- So sánh dùng val. Không dùng test để quyết định có dùng dữ liệu tổng hợp hay không.

## Kết luận

Trên val, v1.1-syn tăng 2,20 điểm phần trăm mAP@0.5 và 1,56 điểm mAP@0.5:0.95. Recall trung bình của 12 lớp hiếm tăng 9,04 điểm, với 6 lớp tăng, 5 lớp giữ nguyên và `W.203a` giảm 13,64 điểm. Kết quả mô tả lượt seed 0. Cần các lượt lặp trên cùng môi trường để ước lượng phần thay đổi do dữ liệu bổ sung.

## Lượt chạy qua 2 nền tảng

| Phiên | GPU | Python | PyTorch | Giờ GPU |
| --- | --- | --- | --- | ---: |
| Colab | Tesla T4 | 3.13 | `2.14.1+cu130` | 3,96 |
| Kaggle v2 | Tesla T4 | 3.13.16 | `2.11.0+cu130` | 2,43 |

Tổng thời gian là 6,38 giờ GPU theo số chưa làm tròn. Phiên Kaggle tiếp tục sau 58 epoch trên Colab và ánh xạ lại các đường dẫn `data`, `project` và `save_dir`. Lượt đối chứng chạy Colab L4. Sự khác biệt về runtime, phiên bản phần mềm và cách tiếp tục huấn luyện là giới hạn của phép so sánh. [Thông tin hai phiên](meta.json), [thông tin lượt đối chứng](../yolov8n-640-v1.1-main-s0/meta.json)

## Chấm lại val

Chạy từ `ai/` với gói `v1.1` đã giải nén và extra `eval`. GT val của v1.1 và v1.1-syn trùng từng byte. [Hash đối chiếu](evaluation/provenance.json), [cấu hình xuất dự đoán](evaluation/export-config.json)

```sh
gt=data/processed/v1.1
run=experiments/yolov8n-640-v1.1-syn-main-s0
tmp=$(mktemp -d)
gzip -dc "$run/evaluation/predictions-val.json.gz" > "$tmp/predictions-val.json"
python -m signa_ai.evaluate --gt "$gt/coco/val.json" --manifest "$gt/manifest.csv" \
  --pred "$tmp/predictions-val.json" --out "$tmp/metrics-local.json"
python scripts/compare_synthetic.py experiments/yolov8n-640-v1.1-main-s0/metrics.json \
  "$tmp/metrics-local.json" --out "$tmp/compare-synthetic-val.md"
```

Kết quả chấm lại khớp mAP, recall, ngưỡng vận hành và kết quả từng lớp của Kaggle. AP hộp vừa và lớn chênh khoảng 1,11×10⁻¹⁶ do số thực. Notebook thêm trường `dataset_version` vào `metrics.json` sau khi chấm.

Bản cache của `best.pt` nằm ở `~/signa-cache/yolov8n-640-v1.1-syn-main-s0/best.pt`. SHA-256 khớp cấu hình xuất val.

```text
622098385ecaff6b3e0018dcf68704abe9a543b573be7ec97a917cbc2d78d123
```

## Ứng viên điện thoại

[Đánh giá val và test của TFLite 640 FP16 trên Kaggle CPU](tflite-kaggle.md) và [thẻ mô hình](model_card.json).
