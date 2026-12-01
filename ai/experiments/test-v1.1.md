# Đánh giá test v1.1 của các mô hình nhận diện

Tập test VN82 v1.1 có **1.700 ảnh và 2.664 box**. Bảng đối chiếu năm checkpoint lượt chính 640 với hai lượt YOLOv8s 960, gồm 960 gốc và ứng viên server 960-syn. Cả bảy lượt dùng seed 0. COCO AP dùng dự đoán xuất từ confidence 0,001. Precision, recall và recall nhóm biển cấm dùng IoU ghép box ≥ 0,5 và ngưỡng vận hành đã chốt trên val. Recall biển cấm gồm biển tốc độ theo danh mục v1. [Cấu hình khóa trước khi chấm](model-selection-v1.1.md#chốt-cấu-hình-trước-khi-đo-test)

| Mô hình | mAP@0.5 | mAP@0.5:0.95 | AP nhỏ | Precision | Recall | Recall biển cấm |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| [YOLOv5n 640](yolov5n-640-v1.1-main-s0/evaluation/) | 77,75% | 60,27% | 51,58% | 83,52% | 80,44% | 84,26% |
| [YOLOv5s 640](yolov5s-640-v1.1-main-s0/evaluation/) | 82,19% | 66,49% | 53,54% | 88,78% | 82,28% | 83,98% |
| [YOLOv8n 640](yolov8n-640-v1.1-main-s0/evaluation/) | 78,93% | 63,86% | 50,68% | 86,14% | 79,54% | 81,66% |
| [YOLOv8s 640](yolov8s-640-v1.1-main-s0/evaluation/) | 81,11% | 66,50% | 52,37% | 89,99% | 81,01% | 80,53% |
| [DETR-R50 640](detr-r50-640-v1.1-main-s0/evaluation/) | 73,65% | 55,81% | 39,63% | 83,97% | 72,97% | 73,86% |
| [YOLOv8s 960](yolov8s-960-v1.1-main-s0/evaluation/) | 84,86% | 69,93% | **56,63%** | 90,08% | 86,56% | 86,79% |
| [YOLOv8s 960-syn](yolov8s-960-v1.1-syn-main-s0/evaluation/) | **84,90%** | **70,50%** | 56,55% | 87,78% | 87,61% | **87,07%** |

**Ứng viên server YOLOv8s 960-syn chưa đạt NFR-05.** Test mAP@0.5 đạt 84,90%, thiếu 0,10 điểm phần trăm so với mốc 85%. Recall biển cấm trên test đạt 87,07% ở ngưỡng đã khóa trên val. 960 gốc cũng chưa đạt, với mAP@0.5 84,86% và recall biển cấm 86,79%. So với 960 gốc trên test, 960-syn tăng mAP@0.5 0,04 điểm, mAP@0.5:0.95 0,57 điểm, recall 1,05 điểm và recall biển cấm 0,28 điểm. Precision giảm 2,30 điểm và AP nhỏ giảm 0,08 điểm. Mỗi lượt chỉ có một seed nên chưa biết các chênh lệch này có vượt độ dao động giữa các seed hay không. Ứng viên server giữ nguyên theo quyết định trên val, không chọn lại theo test. [Bảng số liệu CSV](test-v1.1.csv), [NFR-05](../../docs/02-dac-ta-yeu-cau.md#9-yêu-cầu-phi-chức-năng), [Quyết định chọn 960-syn](model-selection-v1.1.md#server-fr-02)

`metrics-test.json` của mỗi lượt có AP theo kích thước, theo lớp và ma trận nhầm lẫn. Manifest VN82 v1.1 thiếu thẻ ngày, đêm và mưa nên các trường AP theo điều kiện là `null`. Bộ thực địa còn thiếu video, GPS đồng bộ và nhãn chuẩn theo tuyến. TFLite và chuỗi camera trên điện thoại có phép đo riêng.

Hai lớp có ít hơn 20 box thật trên test. `P.124c` có 9 box và `W.220` có 19 box. Một vài phát hiện đúng hoặc bỏ sót có thể làm chỉ số theo lớp thay đổi nhiều. [Số box theo lớp trong hồ sơ test](yolov8s-640-v1.1-main-s0/evaluation/metrics-test.json), [Quy tắc báo cáo dữ liệu](../../docs/05-du-lieu.md#5-phân-chia-tập-dữ-liệu)

Số tham số, GFLOPs và dung lượng của năm checkpoint nằm trong hồ sơ `evaluation/cost.json` của từng lượt. Kết quả đo thời gian CPU và GPU có trong bảng thời gian pipeline. [Chi phí checkpoint](main-v1.1.md#chi-phí-checkpoint), [Thời gian pipeline](#thời-gian-pipeline-trên-các-máy-sẵn-có)

## Chấm YOLOv8s 960 trên Kaggle

Điểm vận hành được khóa trên val ở **0,37945878505706787** với ảnh **960 px**. Notebook kiểm SHA-256 của checkpoint, manifest, ảnh và GT v1.1, tái tạo val trong sai số tối đa 0,2 điểm phần trăm, rồi xuất test một lần. COCO AP dùng confidence xuất 0,001, NMS IoU 0,7 và `max_det=300`. Kernel dùng GPU 0 trong gói T4 ×2. [Thẻ mô hình](yolov8s-960-v1.1-main-s0/model_card.json), [Notebook](../notebooks/predict_test_v1.1.ipynb), [Cấu hình T4 của Kaggle](https://github.com/Kaggle/kaggle-cli/blob/main/docs/kernels.md#kaggle-kernels-push)

Kaggle đã ghi xong 5.172 dự đoán tái tạo val và 5.108 dự đoán test trước khi ô tóm tắt báo `FileNotFoundError` vì thiếu `latency.json`. Hồ sơ dùng output phiên bản 1 của kernel, với trọng số khớp SHA-256 `3cc56854…` và Δ bằng 0 cho cả hai chỉ số mAP trên val. **NFR-02 chưa đo** qua HTTP trên server tham chiếu cho checkpoint 960. [Cấu hình test](yolov8s-960-v1.1-main-s0/evaluation/test-config.json), [Cổng val](yolov8s-960-v1.1-main-s0/evaluation/reproduce-val.json)

Lấy output của phiên bản 1 sau khi Kaggle hoàn tất rồi chấm lại trên CPU. Chạy từ thư mục gốc repo với Kaggle CLI 2.2.5 đã đăng nhập. Thay `dataset` bằng đường dẫn đến bản v1.1 đã giải nén nếu bản cục bộ nằm ngoài `ai/data/processed`.

```sh
kaggle_oauth() {
  KAGGLE_API_TOKEN="$(uvx --from 'kaggle==2.2.5' --with six kaggle auth print-access-token)" \
    uvx --from 'kaggle==2.2.5' --with six kaggle "$@"
}
stage=$(mktemp -d)
run=yolov8s-960-v1.1-main-s0
kaggle_oauth kernels output nguynvnhna/signa-yolov8s-960-test-v1-1/1 \
  -p "$stage" --page-size 200 \
  --file-pattern '(^|/)(predictions-(test|val-repro)|metrics-(test|val-repro)|reproduce-val|test-config)\.json$'
output="$stage/$run/evaluation"
cd ai
dataset=data/processed/v1.1
uv run --no-sync python -m signa_ai.evaluate \
  --gt "$dataset/coco/test.json" --manifest "$dataset/manifest.csv" \
  --labels data/labels.yaml --pred "$output/predictions-test.json" \
  --threshold 0.37945878505706787 --out "$stage/metrics-test-local.json"
```

SHA-256 của dự đoán test và số liệu Kaggle khớp `test-config.json`. Bản chấm CPU khớp toàn bộ JSON test và val trong sai số tuyệt đối `1e-12`. Trên test, `ap_by_size.medium` là 0,7557785302994632 trên Kaggle và 0,7557785302994634 trên máy cục bộ. Hai bản `ap_by_size.large` lần lượt là 0,7436362706226943 và 0,7436362706226944. Sai khác lớn nhất của cả hai split là `2,22 × 10⁻¹⁶`. Hồ sơ giữ số liệu gốc Kaggle và ghi các sai khác trong provenance. [Số liệu test](yolov8s-960-v1.1-main-s0/evaluation/metrics-test.json), [Nguồn và SHA-256](yolov8s-960-v1.1-main-s0/evaluation/provenance.json)

## Chấm YOLOv8s 960-syn trên Colab

Notebook ở commit `ec5171e` chạy trên Colab Tesla T4 với `SIGNA_GROUP=yolov8` và `SIGNA_TEST_RUN=yolov8s-960-v1.1-syn-main-s0`. Trọng số `My Drive/Signa/experiments/yolov8s-960-v1.1-syn-main-s0/weights/best.pt` khớp SHA-256 `0c112880…` trong bảng chốt. Ảnh 960 px, confidence xuất 0,001, NMS IoU 0,7, `max_det=300` và ngưỡng vận hành **0,31058818101882935** đã khóa trên val. [Cấu hình test](yolov8s-960-v1.1-syn-main-s0/evaluation/test-config.json), [Nhật ký Colab](yolov8s-960-v1.1-syn-main-s0/evaluation/predict-test-v1.1-yolov8.log.gz)

Tái tạo val qua cổng sai số 0,2 điểm phần trăm. Δ mAP@0.5:0.95 là −0,0045 điểm, Δ mAP@0.5 là +0,0037 điểm, với 4.922 dự đoán so với 4.924 của lượt gốc. Notebook sau đó ghi 4.927 dự đoán test. Phiên chấm không đo thời gian xử lý, nên **NFR-02 chưa đo** cho checkpoint này. [Cổng val](yolov8s-960-v1.1-syn-main-s0/evaluation/reproduce-val.json)

SHA-256 của dự đoán test, số liệu test và GT khớp `test-config.json`. Chấm lại trên CPU bằng `signa_ai.evaluate` ở commit `ec5171e`, Python 3.11.18, pycocotools 2.0.11 và NumPy 2.4.6. Kết quả trùng từng giá trị với `metrics-test.json` và `metrics-val-repro.json` của Colab. Val dùng ngưỡng F1 tối đa, test dùng `--threshold 0.31058818101882935`. [Nguồn và SHA-256](yolov8s-960-v1.1-syn-main-s0/evaluation/provenance.json), [Số liệu test](yolov8s-960-v1.1-syn-main-s0/evaluation/metrics-test.json)

## Chấm YOLOv8n TFLite 640 FP16 cho điện thoại

Cả hai bản dùng cùng 1.700 ảnh test và ngưỡng riêng đã khóa trên val. Recall biển cấm đo trên ảnh trước tracker. [Cấu hình khóa](model-selection-v1.1.md#chốt-cấu-hình-trước-khi-đo-test)

| TFLite 640 FP16 | mAP@0.5 | mAP@0.5:0.95 | Recall biển cấm | NFR-05 (≥ 80%) | Recall trước tracker (≥ 85%) |
| --- | ---: | ---: | ---: | --- | --- |
| [v1.1](yolov8n-640-v1.1-main-s0/tflite-640-fp16-evaluation/README.md) | 78,91% | 63,88% | 85,80% | Chưa đạt | Đạt |
| [v1.1-syn](yolov8n-640-v1.1-syn-main-s0/tflite-kaggle.md#số-liệu-test) | **81,98%** | 65,25% | **84,82%** | Đạt | Chưa đạt |

Bản syn tăng **3,07 điểm phần trăm** mAP@0.5 và giảm **0,98 điểm phần trăm** recall biển cấm so với bản đang đóng gói. Bản syn vượt mốc NFR-05 của điện thoại **1,98 điểm phần trăm** và còn thiếu **3,02 điểm phần trăm** so với mốc mAP@0.5 85% của server. Recall trước tracker còn thiếu **0,18 điểm phần trăm** để đạt 85%. NFR-01 cần đo FPS trên Android tham chiếu. NFR-06 còn cần đo recall trên video thực địa có tracker. [Đặc tả NFR](../../docs/02-dac-ta-yeu-cau.md#9-yêu-cầu-phi-chức-năng)

CSV lưu đủ các chỉ số test và SHA-256 của JSON dự đoán sau giải nén cho cả hai bản TFLite. Thời gian `invoke()` ghi trong hồ sơ TFLite. Các cột thời gian pipeline trong CSV để trống cho hai bản này. [Bảng số liệu CSV](test-v1.1.csv)

## Thời gian pipeline trên các máy sẵn có

Đo từng ảnh ở ngưỡng vận hành, từ bytes JPEG đã nạp trong bộ nhớ tới box theo pixel ảnh gốc. Dùng cùng 200 ảnh đầu của COCO val theo thứ tự trong tệp, khởi động bằng 10 ảnh đầu. Các tệp `latency.json` lưu cấu hình, p50, p95, trung bình và danh sách ID ảnh.

| Mô hình | Nơi đo | p95 CPU (ms) | p95 GPU (ms) |
| --- | --- | ---: | ---: |
| [YOLOv5n](yolov5n-640-v1.1-main-s0/evaluation/latency.json) | Laptop, Core i5-11400H (4 luồng PyTorch), RTX 3050 | 135,4 | 25,9 |
| [YOLOv5s](yolov5s-640-v1.1-main-s0/evaluation/latency.json) | Laptop, Core i5-11400H (4 luồng PyTorch), RTX 3050 | 234,8 | 16,9 |
| [YOLOv8n](yolov8n-640-v1.1-main-s0/evaluation/latency.json) | Colab, Xeon 2,00 GHz (1 luồng PyTorch), T4 | 270,5 | 19,7 |
| [YOLOv8s](yolov8s-640-v1.1-main-s0/evaluation/latency.json) | Colab, Xeon 2,00 GHz (1 luồng PyTorch), T4 | 555,9 | 16,2 |
| [DETR-R50](detr-r50-640-v1.1-main-s0/evaluation/latency.json) | Colab, Xeon 2,00 GHz (2 luồng PyTorch), T4 | 2.712,6 | 54,1 |

Log Colab in cấu hình ban đầu của YOLOv8 là 2 luồng. Khi chọn CPU, Ultralytics 8.3.203 đặt lại số luồng PyTorch theo `NUM_THREADS = min(8, max(1, os.cpu_count() - 1))`. Colab có 2 CPU logic nên hai lượt YOLOv8 đo bằng 1 luồng PyTorch, đúng với số hiệu dụng trong `latency.json`. DETR-R50 giữ 2 luồng PyTorch. [Hàm chọn thiết bị](https://github.com/ultralytics/ultralytics/blob/v8.3.203/ultralytics/utils/torch_utils.py#L219-L226), [Công thức số luồng](https://github.com/ultralytics/ultralytics/blob/v8.3.203/ultralytics/utils/__init__.py#L39-L41)

Các số đo phục vụ tham khảo vì khác máy, số luồng và tải nền. Laptop chạy thêm phép chấm TFLite trong lúc đo YOLOv5. Phép đo pipeline chạy trong tiến trình Python. NFR-02 cần đo đường dẫn HTTP trên server demo 4 vCPU, 8 GB RAM theo Q7. [Giao thức hiệu năng](../../docs/08-kiem-thu.md#3-đánh-giá-và-so-sánh-mô-hình)

## Nguồn và tái tạo

- YOLOv8n, YOLOv8s và DETR-R50 lấy từ `My Drive/Signa/experiments/<lượt>/evaluation/`. Giữ nguyên các tệp chấm, cấu hình, tái tạo val và thời gian của phiên Colab. Đánh giá lại JSON dự đoán gốc trên máy cục bộ cho kết quả trùng toàn bộ `metrics-test.json` của từng lượt.
- Hai lượt YOLOv5 dùng `best.pt` từ `My Drive/Signa/experiments/<lượt>/weights/`, khớp SHA-256 trong thẻ. Huấn luyện trên Colab L4 với Torch 2.14.1+cu130. Chấm test và tái tạo val trên RTX 3050 với Torch 2.15.0 và CUDA 13.2. Phiên bản `ultralytics==8.4.215` lấy từ `requirements.txt` của cả hai lượt huấn luyện. Notebook nhóm `yolov5` chạy với đường dẫn cục bộ và giữ nguyên hàm xuất dự đoán cùng bộ chấm. Trên runtime này, hai chỉ số AP gộp khi tái tạo val đều lệch dưới 0,02 điểm phần trăm. [Notebook đã qua review](https://github.com/hana200804/DA/blob/9c5ef17369992c9c934d6757598c25c0dd62c986/ai/notebooks/predict_test_v1.1.ipynb), [Nhật ký YOLOv5](predict-test-v1.1-yolov5.log.gz)
- `provenance.json` lưu SHA-256 của dự đoán test, danh mục nhãn và các tệp đi kèm. Mục `archives_sha256` ghi hash của bản nén và bản giải nén theo đường dẫn tương đối từ tệp provenance. `test-config.json` lưu SHA-256 checkpoint, GT, manifest, phiên bản runtime và ngưỡng.
- Notebook cập nhật ghi thêm hash đầu ra trong `test-config.json` và định danh hồ sơ test trong `latency.json` nếu có đo. Kiểm tra mở lại theo định dạng này áp dụng cho lần chạy mới. Hồ sơ lịch sử vẫn dùng để chấm lại trên CPU theo hướng dẫn dưới đây.
- Dữ liệu từ `signa-v1.1.zip`. SHA-256 của `coco/test.json` là `38cad06f9b0c2960d4c4049f0ebd0de71f8bcefbef472022af10acc0031a9950`. SHA-256 của `coco/val.json` là `e3ccd276014eadd148030941675efeaf06db1c1ad8deddcd80747d40ec8b08e2`. Bản giải nén cục bộ có manifest giống Git và tất cả 9.978 ảnh khớp hash trong manifest. [Bộ dữ liệu v1.1](../data/README.md#bộ-dữ-liệu-v11)

### Tệp đầu vào chấm lại

| Lượt | Dự đoán test | Dự đoán tái tạo val |
| --- | --- | --- |
| YOLOv5n | [`predictions-test.json.gz`](yolov5n-640-v1.1-main-s0/evaluation/predictions-test.json.gz) | [`predictions-val-repro.json.gz`](yolov5n-640-v1.1-main-s0/evaluation/predictions-val-repro.json.gz) |
| YOLOv5s | [`predictions-test.json.gz`](yolov5s-640-v1.1-main-s0/evaluation/predictions-test.json.gz) | [`predictions-val-repro.json.gz`](yolov5s-640-v1.1-main-s0/evaluation/predictions-val-repro.json.gz) |
| YOLOv8n | [`predictions-test.json.gz`](yolov8n-640-v1.1-main-s0/evaluation/predictions-test.json.gz) | [`predictions-val-repro.json.gz`](yolov8n-640-v1.1-main-s0/evaluation/predictions-val-repro.json.gz) |
| YOLOv8s | [`predictions-test.json.gz`](yolov8s-640-v1.1-main-s0/evaluation/predictions-test.json.gz) | [`predictions-val-repro.json.gz`](yolov8s-640-v1.1-main-s0/evaluation/predictions-val-repro.json.gz) |
| DETR-R50 | [`predictions-test.json.gz`](detr-r50-640-v1.1-main-s0/evaluation/predictions-test.json.gz) | [`predictions-val-repro.json.gz`](detr-r50-640-v1.1-main-s0/evaluation/predictions-val-repro.json.gz) |
| YOLOv8s 960 | [`predictions-test.json.gz`](yolov8s-960-v1.1-main-s0/evaluation/predictions-test.json.gz) | [`predictions-val-repro.json.gz`](yolov8s-960-v1.1-main-s0/evaluation/predictions-val-repro.json.gz) |
| YOLOv8s 960-syn | [`predictions-test.json.gz`](yolov8s-960-v1.1-syn-main-s0/evaluation/predictions-test.json.gz) | [`predictions-val-repro.json.gz`](yolov8s-960-v1.1-syn-main-s0/evaluation/predictions-val-repro.json.gz) |

Bảy tệp dự đoán test khớp SHA-256 đã ghi trước khi nén. Hồ sơ cũ của các tệp tái tạo val chưa có hash. Ba tệp của YOLOv8n, YOLOv8s 640 và DETR-R50 tải từ `evaluation/` của từng lượt trên Drive, `provenance.json` ghi hash sau khi tải. Chấm lại trên CPU cho cùng số dự đoán và hai chỉ số AP trong `reproduce-val.json`. Bản tải về thiếu nhật ký đo của các lượt Colab. `latency.json` của năm lượt 640 lưu thống kê gộp. Các lượt đo chưa lưu mẫu thời gian từng ảnh.

Để chấm lại dự đoán đã có, chạy từ `ai/` với extra `eval`. Lấy ngưỡng đầy đủ từ `test-config.json` của đúng lượt.

```sh
dataset=data/processed/v1.1
run=yolov5s-640-v1.1-main-s0
threshold=0.4176335334777832
scratch=$(mktemp -d)
pred="$scratch/predictions-test.json"
cp "experiments/$run/evaluation/predictions-test.json.gz" "$pred.gz"
gunzip -k "$pred.gz"
uv run --no-sync python -m signa_ai.evaluate \
  --gt "$dataset/coco/test.json" --manifest "$dataset/manifest.csv" \
  --labels data/labels.yaml --pred "$pred" \
  --threshold "$threshold" --out /tmp/signa-metrics-test.json
```
