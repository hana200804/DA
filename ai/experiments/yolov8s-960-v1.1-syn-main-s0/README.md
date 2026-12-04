# yolov8s-960-v1.1-syn-main-s0

Thí nghiệm AI-07 đo ảnh hưởng của dữ liệu tổng hợp với YOLOv8s 960. Lượt này dừng sớm ở epoch 144 sau 30 epoch không cải thiện. `best.pt` được chọn ở epoch 114 theo mAP@0.5:0.95 của Ultralytics trên val. [Lựa chọn checkpoint](best-selection.json), [Lịch sử epoch](results.csv), [Mốc hoàn tất](done.json)

## Kết quả trên val

Bộ chấm chung `signa_ai.evaluate` dùng cùng GT val v1.1 gồm 1.599 ảnh và 2.685 box. Cả hai lượt xuất ở ảnh 960 px, confidence 0,001, NMS IoU 0,7 và `max_det=300`. Recall biển cấm tính ở ngưỡng F1 tối đa của từng lượt, lần lượt là `0.37945878505706787` và `0.31058818101882935`. [Chỉ số 960](../yolov8s-960-v1.1-main-s0/metrics.json), [Chỉ số 960-syn](metrics.json), [Cấu hình xuất val](evaluation/export-config.json)

| Chỉ số | 960 · v1.1 | 960-syn · v1.1-syn | Δ (điểm phần trăm) |
| --- | ---: | ---: | ---: |
| AP box nhỏ (< 32² px) | 56,15% | 53,72% | −2,42 |
| mAP@0.5 | 86,43% | 87,37% | +0,94 |
| mAP@0.5:0.95 | 71,17% | 72,02% | +0,84 |
| Recall biển cấm | 86,78% | 87,75% | +0,97 |

Giá trị Δ tính trước khi làm tròn từng cột. Trên 12 lớp hiếm (313 box GT), trung bình đều theo lớp của AP@0.5:0.95 tăng từ 70,74% lên 77,01% (+6,26 điểm), recall tăng từ 78,97% lên 89,20% (+10,23 điểm). [Bảng từng lớp từ `compare_synthetic.py`](compare-synthetic.md)

**Chọn 960-syn làm ứng viên server.** Quy tắc khóa trước phép so sánh yêu cầu mAP@0.5 cao hơn và recall biển cấm giảm tối đa 1 điểm phần trăm so với 960. Cả hai chỉ số đều tăng. AP box nhỏ giảm 2,42 điểm. So sánh dùng một seed và chỉ dùng val. Khác biệt GPU, phiên bản PyTorch và runtime làm hạn chế kết luận về tác động riêng của dữ liệu tổng hợp. [Quyết định và cấu hình test](../model-selection-v1.1.md#chốt-cấu-hình-trước-khi-đo-test), [Thẻ mô hình](model_card.json)

## Các phiên huấn luyện

| Epoch | Runtime | GPU | PyTorch | Giờ GPU |
| --- | --- | --- | --- | ---: |
| 1–110 | Kaggle | Tesla T4 | `2.11.0+cu130` | 11,17 |
| 111–127 | Kaggle | Tesla T4 | `2.11.0+cu130` | 1,83 |
| 128–144 | Colab | NVIDIA A100-SXM4-40GB | `2.14.1+cu130` | 1,16 |

Tổng 14,17 giờ GPU từ số chưa làm tròn. Lượt 960 gốc chạy 129 epoch (chọn epoch 99) trong hai phiên huấn luyện Kaggle T4 với PyTorch `2.11.0+cu130`, tổng 11,82 giờ. Cả hai lượt dùng seed 0, batch 16, Ultralytics 8.3.203, trần 200 epoch, patience 30 và cùng trọng số khởi tạo COCO. [Phiên 960](../yolov8s-960-v1.1-main-s0/meta.json), [Phiên 960-syn](meta.json), [Cấu hình 960-syn](config.yaml)

Hai phiên Kaggle chạy notebook ở `1431855`. Phiên Colab chạy bản `2ad0ea146775e3000d2fce4833adca3e83f526fc` để tiếp tục checkpoint Kaggle. `path_remap` ghi các khóa `data`, `project` và `save_dir` được chuyển sang đường dẫn Colab/Drive. [Notebook dùng cho phiên Colab](https://github.com/hana200804/DA/blob/2ad0ea146775e3000d2fce4833adca3e83f526fc/ai/notebooks/train_yolov8_main_v1.1.ipynb), [Tham số khi resume](args.yaml), [Trạng thái dừng sớm](early-stopping.json)

## Nguồn và chấm lại

Bản gốc nằm ở `MyDrive/Signa/experiments/yolov8s-960-v1.1-syn-main-s0/` trên Drive của tài khoản Colab. Cache `~/signa-cache/yolov8s-960-v1.1-syn-main-s0/` giữ `out960syn.zip` và `weights/best.pt`. SHA-256 trọng số đã đối chiếu với cấu hình xuất val. [Hash nguồn, GT và dự đoán](evaluation/provenance.json)

```text
0c112880f3ee2f90d645d129b9c80e53af93479f61f2ea57f77a1b8459b41f89
```

Chấm lại từ `ai/` với extra `eval` và trỏ `gt` đến thư mục v1.1 đã giải nén. [Dự đoán val nén](evaluation/predictions-val.json.gz)

```sh
gt=data/processed/v1.1
tmp=$(mktemp -d)
gzip -dc experiments/yolov8s-960-v1.1-syn-main-s0/evaluation/predictions-val.json.gz \
  > "$tmp/predictions-val.json"
python -m signa_ai.evaluate --gt "$gt/coco/val.json" --manifest "$gt/manifest.csv" \
  --labels data/labels.yaml --pred "$tmp/predictions-val.json" --out "$tmp/metrics-local.json"
```

Bản chấm CPU dùng Python 3.12.15, pycocotools 2.0.11 và NumPy 2.5.5. Tất cả giá trị do bộ chấm sinh ra khớp chính xác với `metrics.json` của Colab, gồm 4.924 dự đoán. Notebook thêm trường `dataset_version: "v1.1-syn"` sau khi chấm.

## Kết quả trên test

Notebook ở commit `ec5171e` chấm trên Colab Tesla T4 với `SIGNA_GROUP=yolov8` và `SIGNA_TEST_RUN=yolov8s-960-v1.1-syn-main-s0`. Notebook kiểm SHA-256 trọng số, tái tạo val trong sai số 0,2 điểm phần trăm rồi chấm test v1.1 (1.700 ảnh, 2.664 box) tại ngưỡng `0.31058818101882935` đã khóa trên val. [Notebook chấm test](../../notebooks/predict_test_v1.1.ipynb), [Cấu hình test](evaluation/test-config.json), [Cổng val](evaluation/reproduce-val.json)

| Chỉ số | 960 · test | 960-syn · test | Δ (điểm phần trăm) |
| --- | ---: | ---: | ---: |
| mAP@0.5 | 84,86% | 84,90% | +0,04 |
| mAP@0.5:0.95 | 69,93% | 70,50% | +0,57 |
| AP box nhỏ (< 32² px) | 56,63% | 56,55% | −0,08 |
| Precision | 90,08% | 87,78% | −2,30 |
| Recall | 86,56% | 87,61% | +1,05 |
| Recall biển cấm | 86,79% | 87,07% | +0,28 |

**960-syn chưa đạt NFR-05.** Test mAP@0.5 thiếu 0,10 điểm phần trăm so với mốc 85%. Cấu hình triển khai giữ theo quyết định trên val. Phiên chấm không đo thời gian nên **NFR-02 chưa đo**. Chấm lại trên CPU cho kết quả trùng từng giá trị với số liệu Colab trên test và val tái tạo. [Hồ sơ test v1.1](../test-v1.1.md#chấm-yolov8s-960-syn-trên-colab), [Số liệu test](evaluation/metrics-test.json), [Nguồn và SHA-256](evaluation/provenance.json)

Tệp `best.pt` đang chạy có kích thước 22.632.362 byte và SHA-256 khớp thẻ mô hình. Kích thước trong thẻ dùng MB thập phân. [Thẻ mô hình](model_card.json)
