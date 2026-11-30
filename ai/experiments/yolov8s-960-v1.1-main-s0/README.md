# yolov8s-960-v1.1-main-s0

Thí nghiệm AI-07 về biển nhỏ ([Thiết kế AI §3](../../../docs/04-thiet-ke-ai.md#3-giao-thức-huấn-luyện), rủi ro "Biển nhỏ, ở xa" ở §9).

**Trạng thái** — Lượt huấn luyện chính 960 đã hoàn tất trên Kaggle. Lượt dừng sớm ở epoch 129 và chọn `best.pt` tại epoch 99. Kết quả dưới đây dùng val v1.1. Trên test v1.1, checkpoint đạt mAP@0.5 84,86% và recall biển cấm 86,79%. NFR-05 cho server còn thiếu 0,14 điểm phần trăm và NFR-02 chưa đo. [Kết quả test](../test-v1.1.md#chấm-yolov8s-960-trên-kaggle)

## Mục tiêu

Đo kết quả nhận diện biển nhỏ khi tăng kích thước ảnh huấn luyện và xuất dự đoán từ 640 lên 960. Hai lượt dùng cùng giao thức, với các khác biệt về môi trường và cách tiếp tục huấn luyện ghi bên dưới.

## Tiêu chí so sánh khi hoàn tất lượt huấn luyện 960

Cả hai lượt dùng bộ chấm chung `signa_ai.evaluate` trên cùng val v1.1 (1.599 ảnh, 2.685 box). Recall biển cấm dùng ngưỡng F1 tối đa riêng của mỗi lượt, lần lượt là 0,5279324054718018 và 0,37945878505706787. [Chỉ số lượt 640](../yolov8s-640-v1.1-main-s0/metrics.json), [Chỉ số lượt 960](metrics.json)

| Chỉ số | Lượt 640 | Lượt 960 | Thay đổi |
| --- | ---: | ---: | ---: |
| AP box nhỏ (< 32² px) | 51,15% | 56,15% | +5,00 điểm phần trăm |
| mAP@0.5 | 84,03% | 86,43% | +2,40 điểm phần trăm |
| mAP@0.5:0.95 | 69,56% | 71,17% | +1,61 điểm phần trăm |
| Recall biển cấm | 79,75% | 86,78% | +7,03 điểm phần trăm |
| Epoch chạy / chọn | 196 / 166 | 129 / 99 | |
| GPU · giờ huấn luyện | L4 · 6,06 | T4 · 11,82 | |

Lượt 960 đạt AP box nhỏ cao hơn 5,00 điểm phần trăm và tăng cả hai chỉ số mAP trên val. Đây là kết quả của một seed trong hai môi trường huấn luyện khác nhau. Cần thêm seed trên cùng môi trường để ước lượng phần cải thiện do kích thước ảnh.

## Phiên Kaggle và khác biệt so với lượt 640

| Phiên bản kernel | Kết quả | Giờ GPU |
| --- | --- | ---: |
| 1 | Hủy khi chờ cấp T4, 0 giây thực thi | 0 |
| 2 | Huấn luyện epoch 1–124, lưu checkpoint rồi tạm dừng vì giới hạn thời gian | 11,24 |
| 3 | Tiếp tục epoch 125–129 bằng `--resume-dataset nguynvnhna/signa-yolov8s-960-checkpoint`, dừng sớm sau 30 epoch không cải thiện | 0,57 |

Ba phiên bản kernel gồm hai phiên có huấn luyện. Tổng giờ GPU 11,82 lấy từ số chưa làm tròn của hai phiên trong `meta.json`. Cấu hình Kaggle cấp T4 ×2 và dùng GPU 0. [Output Kaggle](https://www.kaggle.com/code/nguynvnhna/yolov8s-960-v1-1-main-s0/output), [Thông tin phiên 960](meta.json), [Mốc hoàn tất](done.json)

| Hạng mục | Lượt 640 | Lượt 960 |
| --- | --- | --- |
| Kích thước ảnh train và xuất val | 640 | 960 |
| GPU và runtime | NVIDIA L4, Colab, một phiên liên tục | Tesla T4, Kaggle, hai phiên có huấn luyện |
| PyTorch | `2.14.1+cu130` | `2.11.0+cu130` |
| Commit huấn luyện | `f4ad6ed` | `13072f6` |
| Trạng thái dừng sớm | Giữ trong phiên | Lưu theo epoch và khôi phục từ dataset checkpoint |

Cùng v1.1, phiên bản nhãn 1, [tăng cường chung](../../configs/augment.md), khởi tạo COCO `yolov8s.pt`, Ultralytics 8.3.203, batch 16, seed 0, trần 200 epoch và patience 30 theo mAP@0.5:0.95 của validator trên val. Cả hai xuất dự đoán ở confidence 0,001, NMS IoU 0,7, `max_det=300`. Đường dẫn dữ liệu và đầu ra trong cấu hình thay đổi theo runtime. [Cấu hình 640](../yolov8s-640-v1.1-main-s0/config.yaml), [Phiên 640](../yolov8s-640-v1.1-main-s0/meta.json), [Cấu hình 960](config.yaml), [Tham số khi resume](args.yaml), [Phụ thuộc Kaggle](requirements.txt), [Cấu hình xuất val](evaluation/export-config.json)

## Hồ sơ và chấm lại val

Hồ sơ lấy từ phiên bản 3. Phiên này giữ checkpoint tốt nhất từ phiên trước và thiếu `best-selection.json`. Bản lưu lấy nguyên gốc từ phiên bản 2. Epoch 99 và fitness 0,7428 khớp với `results.csv` và `early-stopping.json` của phiên bản 3. [Lựa chọn checkpoint](best-selection.json), [Lịch sử epoch](results.csv), [Trạng thái dừng sớm](early-stopping.json)

Trọng số nằm tại `yolov8s-960-v1.1-main-s0/weights/best.pt` trong output Kaggle `nguynvnhna/yolov8s-960-v1-1-main-s0/3`. Bản cache cục bộ ở `~/signa-cache/yolov8s-960-v1.1-main-s0/best.pt`. SHA-256 của hai bản khớp với cấu hình xuất val.

```text
3cc5685495ac17a7c093771cf43726a277d5d2e04868e02f7478c88f87fc8f3d
```

Chấm lại từ `ai/` với extra `eval` và `gt` trỏ đến thư mục dữ liệu đã giải nén. [Dự đoán val nén](evaluation/predictions-val.json.gz), [SHA-256 của đầu vào](evaluation/provenance.json)

```sh
gt=data/processed/v1.1
tmp=$(mktemp -d)
gzip -dc experiments/yolov8s-960-v1.1-main-s0/evaluation/predictions-val.json.gz > "$tmp/predictions-val.json"
python -m signa_ai.evaluate --gt "$gt/coco/val.json" --manifest "$gt/manifest.csv" \
  --labels data/labels.yaml --pred "$tmp/predictions-val.json" --out "$tmp/metrics-local.json"
```

Bản chấm cục bộ dùng Python 3.12.15, pycocotools 2.0.11 và NumPy 2.5.5. Bốn chỉ số trong bảng khớp chính xác với Kaggle. Hai giá trị dưới đây lệch 2,22×10⁻¹⁶ khi đọc dưới dạng số thực. `dataset_version: "v1.1"` là trường notebook thêm vào `metrics.json` sau khi chấm. Các trường còn lại khớp.

| Trường JSON | Kaggle | Máy cục bộ |
| --- | ---: | ---: |
| `ap_by_size.medium` | 0.7509255569474548 | 0.750925556947455 |
| `ap_by_size.large` | 0.7364908259565239 | 0.736490825956524 |

## Kết quả suy luận trên val với cùng checkpoint 640

Hai phép đo dùng toàn bộ 1.599 ảnh val v1.1 và cùng `best.pt` của YOLOv8s 640, với confidence xuất COCO 0,001, NMS IoU 0,7 và ngưỡng vận hành khóa 0,5279324054718018. Chỉ thay kích thước đầu vào khi suy luận. [Cấu hình và hash](inference-val/comparison-config.json)

`base_commit` là commit nền của PR #22. `script_sha256` khớp từng byte với bản `compare_val_sizes.executed.py` lưu dưới đây. Bản tại head ban đầu `8b39640` có cách tìm tệp nhãn và định dạng mã khác. [Bản đã chạy](inference-val/compare_val_sizes.executed.py), [Script tại head ban đầu](https://github.com/hana200804/DA/blob/8b39640d8e37ae005fec03747de39ecc1e0424eb/ai/scripts/compare_yolov8s_val_sizes.py)

| Chỉ số | 640 px | 960 px | Thay đổi |
| --- | ---: | ---: | ---: |
| AP box nhỏ | 51,14% | 53,75% | +2,61 điểm phần trăm |
| mAP@0.5 | 84,03% | 81,68% | −2,35 điểm phần trăm |
| mAP@0.5:0.95 | 69,54% | 67,01% | −2,53 điểm phần trăm |
| Recall biển cấm | 79,68% | 80,65% | +0,97 điểm phần trăm |
| Thời gian vòng suy luận và gom dự đoán trên val (RTX 3050) | 26,08 s | 46,64 s | +20,56 s |

Mỗi cỡ được đo một lần trên cùng đối tượng YOLO theo thứ tự 640 rồi 960. Lượt 640 tính cả phần khởi tạo ở lần gọi `predict` đầu tiên. Bộ đếm dừng trước khi ghi JSON.

Ảnh 960 cải thiện AP box nhỏ khi dùng lại checkpoint 640, đồng thời giảm cả hai chỉ số AP tổng thể. Đây là phép đo đổi riêng kích thước suy luận của checkpoint 640. Quyết định cho checkpoint huấn luyện ở 960 dùng bảng đối chiếu của lượt chính. [Quyết định cho ứng viên server](../model-selection-v1.1.md#server-fr-02) [Chỉ số 640](inference-val/metrics-val-640.json), [Chỉ số 960](inference-val/metrics-val-960.json)

Từ thư mục này, giải nén hai tệp dự đoán để chấm lại bằng `signa_ai.evaluate` với GT val v1.1. [Dự đoán 640](inference-val/predictions-val-640.json.gz), [Dự đoán 960](inference-val/predictions-val-960.json.gz)

```sh
gunzip -k inference-val/predictions-val-640.json.gz inference-val/predictions-val-960.json.gz
```

Chạy các lệnh sau từ `ai/` với extra `train,eval`, PyTorch CUDA và đúng `best.pt` của lượt chính 640. Lệnh này dùng [script hiện hành](../../scripts/compare_yolov8s_val_sizes.py).

```sh
uv run --no-sync python scripts/compare_yolov8s_val_sizes.py \
  --dataset data/processed/v1.1 \
  --weights /đường/dẫn/yolov8s-640-v1.1-main-s0/weights/best.pt \
  --out /tmp/signa-yolov8s-val-sizes
```

Lệnh sau chạy đúng bản mã đã lưu theo SHA-256. Đặt bản sao trong thư mục tạm có liên kết tới `data/` để giữ cách script tìm danh mục nhãn.

```sh
replay_dir=$(mktemp -d)
mkdir "$replay_dir/scripts"
ln -s "$PWD/data" "$replay_dir/data"
cp experiments/yolov8s-960-v1.1-main-s0/inference-val/compare_val_sizes.executed.py \
  "$replay_dir/scripts/compare_val_sizes.py"
sha256sum "$replay_dir/scripts/compare_val_sizes.py"
uv run --no-sync python "$replay_dir/scripts/compare_val_sizes.py" \
  --dataset data/processed/v1.1 \
  --weights /đường/dẫn/yolov8s-640-v1.1-main-s0/weights/best.pt \
  --out "$replay_dir/results"
```

## Kiểm tra tài nguyên trước lượt chính

Thư mục Drive `Signa/experiments/yolov8s-960-v1.1-main-s0/` đã có cấu hình của phiên T4 ngày 22/11/2026, batch 16. `meta.json` ghi 0 giờ GPU. Khi kiểm tra, thư mục `weights/` trống và thiếu `results.csv` cùng tệp chấm val, nên chưa có checkpoint để tiếp tục phiên đó.

Thử trên RTX 3050 laptop 4 GB với cùng khởi tạo COCO, ảnh 960 và tăng cường chung. Batch 16 hết VRAM trong lượt đầu. Batch 2 chạy xong một epoch trên 134 ảnh train và chạy val. Vòng cập nhật 67 batch mất khoảng 8,2 s, mức cao nhất bộ nhớ do PyTorch giữ là 1.580 MiB tính đến khi quá trình huấn luyện trả về. Dựa vào 8,2 s cho 2% train và khoảng 1 phút chấm val trong epoch thử, dự tính khoảng 8 phút mỗi epoch và **khoảng 26 giờ** nếu chạm trần 200 epoch ở batch 2. Đây là ngoại suy theo tốc độ smoke. Những con số smoke chỉ kiểm tra tài nguyên, dữ liệu train 2% không dùng để so độ chính xác. [Chi tiết phép thử tài nguyên](train-probe.json)

Các log đã bỏ đường dẫn máy riêng. `original_log_sha256` ghi hash trước khi làm sạch. Tệp `results.csv` ghi thời gian epoch của batch 2. [Log batch 16](train-probe/train960-b16.log.gz), [Log batch 2](train-probe/train960-b2.log.gz), [CSV batch 2](train-probe/results.csv.gz)

```sh
gunzip -k train-probe/train960-b16.log.gz train-probe/train960-b2.log.gz train-probe/results.csv.gz
```

## Cách chạy

Với Kaggle, dùng hướng dẫn gửi kernel private và tiếp tục từ checkpoint theo từng phiên.
[Chạy YOLOv8s 960 trên Kaggle](../../README.md#chạy-yolov8s-960-trên-kaggle)

Mở [`train_yolov8_main_v1.1.ipynb`](../../notebooks/train_yolov8_main_v1.1.ipynb) trên Colab và chọn GPU L4 (hoặc A100). Thêm một ô mã ở đầu notebook, không sửa ô mã nào khác:

```text
%env SIGNA_NOTEBOOK_COMMIT=<SHA>
%env SIGNA_IMGSZ=960
%env SIGNA_SIZES=s
```

Thay `<SHA>` bằng SHA trên liên kết cố định GitHub của notebook, rồi **Run all**. Mất phiên thì giữ ô này và **Run all** lại. Notebook đối chiếu với cấu hình checkpoint và khôi phục patience từ `early-stopping.json` cùng epoch. Giữ tệp này cạnh `config.yaml`.

Nếu hết bộ nhớ GPU, đặt `%env SIGNA_BATCH=<số nhỏ hơn>`. Khi đổi batch sau khi đã có checkpoint, thêm `%env SIGNA_ALLOW_BATCH_CHANGE=1` cho phiên đổi batch. `meta.json` ghi batch trong checkpoint, batch của phiên vừa mở và tệp phiên bản phụ thuộc tương ứng. Giữ giá trị `SIGNA_BATCH` cho các phiên sau và báo cáo các mốc đổi batch khi so sánh với lượt 640.

Sau khi chạy, chép `config.yaml`, `meta.json`, `results.csv`, `best-selection.json`, `metrics.json` từ Drive `Signa/experiments/yolov8s-960-v1.1-main-s0/` vào thư mục này.
