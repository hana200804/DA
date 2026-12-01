# Đánh giá YOLOv8n 640 FP16 v1.1-syn trên Kaggle

Job val so sánh checkpoint v1.1-syn với bản TFLite đang đóng gói trên Android. Cả hai dùng cùng 1.599 ảnh val v1.1, 2 luồng CPU, 5 lần khởi động và cùng bộ chấm. Thời gian tính trung bình của `invoke()` theo ảnh. [Runner Kaggle](../../scripts/kaggle_tflite_yolov8n_syn.py), [Hồ sơ đối chứng](../yolov8n-640-v1.1-main-s0/tflite-640-fp16-evaluation/README.md)

## Cấu hình

- Nguồn `best.pt` là [lượt huấn luyện syn, phiên bản 2](https://www.kaggle.com/code/nguynvnhna/yolov8n-640-v1-1-syn-main-s0). Bản đính kèm job nằm trong [dataset checkpoint private](https://www.kaggle.com/datasets/nguynvnhna/signa-yolov8n-640-syn-export-weights). SHA-256 `622098385ecaff6b3e0018dcf68704abe9a543b573be7ec97a917cbc2d78d123` khớp [cấu hình xuất dự đoán PyTorch](evaluation/export-config.json).
- Mỗi mô hình dùng cấu hình 640 FP16, batch 1, I/O float32, confidence dự đoán 0,001, NMS IoU 0,7 và `max_det=300`.
- Trên val, hạ ngưỡng từ F1 tối đa tới ngưỡng cao nhất đạt recall biển cấm 85%. So mAP@0.5 và kiểm kích thước theo [quy tắc chọn mô hình điện thoại](../model-selection-v1.1.md#điện-thoại-fr-03). NFR-01 cần đo chuỗi nhận diện trên Android tham chiếu trước khi chốt triển khai.
- Phiên val ghi `tflite-summary.csv`, `export-meta.json`, số liệu và dự đoán nén của cả hai cấu hình. Tệp `640-fp16/model.tflite` ở output Kaggle private. Luồng test cần SHA-256 tệp này và ngưỡng val đã khóa trong tài liệu chọn mô hình.

## Số liệu val

| TFLite 640 FP16 | mAP@0.5 | mAP@0.5:0.95 | Recall biển cấm ở ngưỡng điện thoại | MB | ms/ảnh CPU |
| --- | ---: | ---: | ---: | ---: | ---: |
| v1.1, hồ sơ đã công bố | 81,50% | 65,55% | 85,04% | 6,20 | 223,16 (Colab) |
| v1.1, đo lại trên Kaggle | Chờ job | Chờ job | Chờ job | 6,20 | Chờ job |
| v1.1-syn, Kaggle | Chờ job | Chờ job | Chờ job | Chờ job | Chờ job |

Chờ kết quả của [job val CPU private](https://www.kaggle.com/code/nguynvnhna/signa-yolov8n-640-syn-tflite-val) để áp dụng quy tắc trên val. Nếu chọn bản syn, chấm test riêng ở ngưỡng đã khóa theo NFR-05 (mAP@0.5 ≥ 80% cho điện thoại).
