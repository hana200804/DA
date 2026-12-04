# Đánh giá YOLOv8n 640 FP16 v1.1-syn trên Kaggle

Job val so sánh checkpoint v1.1-syn với bản TFLite v1.1 đóng gói trên Android tại thời điểm đo. Cả hai dùng cùng 1.599 ảnh val v1.1, 2 luồng CPU, 5 lần khởi động và cùng bộ chấm. Thời gian tính trung bình của `invoke()` theo ảnh. [Runner Kaggle](../../scripts/kaggle_tflite_yolov8n_syn.py), [Hồ sơ đối chứng](../yolov8n-640-v1.1-main-s0/tflite-640-fp16-evaluation/README.md)

## Cấu hình

- Nguồn `best.pt` là [lượt huấn luyện syn, phiên bản 2](https://www.kaggle.com/code/nguynvnhna/yolov8n-640-v1-1-syn-main-s0). Bản đính kèm job nằm trong [dataset checkpoint private](https://www.kaggle.com/datasets/nguynvnhna/signa-yolov8n-640-syn-export-weights). SHA-256 `622098385ecaff6b3e0018dcf68704abe9a543b573be7ec97a917cbc2d78d123` khớp [cấu hình xuất dự đoán PyTorch](evaluation/export-config.json).
- Mỗi mô hình dùng cấu hình 640 FP16, batch 1, I/O float32, confidence dự đoán 0,001, NMS IoU 0,7 và `max_det=300`.
- Trên val, hạ ngưỡng từ F1 tối đa tới ngưỡng cao nhất đạt recall biển cấm 85%. So mAP@0.5 và kiểm kích thước theo [quy tắc chọn mô hình điện thoại](../model-selection-v1.1.md#điện-thoại-fr-03). NFR-01 cần đo chuỗi nhận diện trên Android tham chiếu trước khi chốt triển khai.
- [Output val private, phiên bản 1](https://www.kaggle.com/code/nguynvnhna/signa-yolov8n-640-syn-tflite-val/versions/1) chứa `640-fp16/model.tflite`, SHA-256 `63738ac0f4e006c1e0ec3aab341a624c64cf5eaf9790cded56cc3d329ff31ad0`. [CSV tóm tắt](tflite-val/tflite-summary.csv), [hồ sơ syn](tflite-val/640-fp16/) và [hồ sơ đối chứng](tflite-val/baseline/) lưu số liệu, metadata và dự đoán nén.

## Số liệu val

| TFLite 640 FP16 | mAP@0.5 | mAP@0.5:0.95 | Ngưỡng điện thoại | Recall biển cấm | Precision | MB | ms/ảnh CPU |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| v1.1, hồ sơ đã công bố | 81,50% | 65,55% | 0,04258768633008003 | 85,04% | 71,95% | 6,20 | 223,16 (Colab) |
| v1.1, đo lại trên Kaggle | 81,50% | 65,55% | 0,04258768633008003 | 85,04% | 71,95% | 6,20 | 71,27 |
| v1.1-syn, Kaggle | 83,68% | 67,10% | 0,05004703998565674 | 85,04% | 69,52% | 6,20 | 69,77 |

Chấm lại dự đoán COCO của cả hai cấu hình bằng bộ đánh giá chung khớp trong sai số 1e-12. SHA-256 của runner, manifest, GT val, danh mục nhãn và tệp đầu ra đã được đối chiếu. Cùng tệp TFLite đối chứng cho mAP, ngưỡng, precision và recall biển cấm khớp hồ sơ đã công bố. Hai số thời gian Kaggle được đo trên AMD EPYC 7B12.

Chọn **v1.1-syn** làm ứng viên tạm trên val. mAP@0.5 tăng 2,18 điểm phần trăm, recall biển cấm đạt mốc 85% và tệp dưới 15 MB. Precision ở ngưỡng điện thoại giảm 2,44 điểm phần trăm. Job test riêng dùng ngưỡng đã khóa để kiểm tra NFR-05 (mAP@0.5 ≥ 80%).

## Số liệu test

Chấm 1.700 ảnh test v1.1 với tệp TFLite và ngưỡng 0,05004703998565674 đã khóa ở commit `bbdecf5`. SHA-256 trong cấu hình test khớp khóa cho mô hình và khớp các tệp runner, manifest, GT, danh mục nhãn, dự đoán nén và số liệu. Chấm lại 7.037 dự đoán trên CPU bằng `signa_ai.evaluate` cho sai khác tuyệt đối tối đa 1,11 × 10⁻¹⁶ ở mAP@0.5:0.95. [Output test private v1](https://www.kaggle.com/code/nguynvnhna/signa-yolov8n-640-syn-tflite-test/versions/1), [Cấu hình test](tflite-test/test-config.json), [Số liệu gốc](tflite-test/metrics-test.json), [Thẻ mô hình](model_card.json)

| mAP@0.5 | mAP@0.5:0.95 | Precision | Recall | Recall biển cấm | ms/ảnh CPU |
| ---: | ---: | ---: | ---: | ---: | ---: |
| **81,98%** | 65,25% | 71,62% | 85,74% | **84,82%** | 77,57 |

Theo NFR-05 cho điện thoại, mAP@0.5 vượt mốc 80% **1,98 điểm phần trăm**. Khi đối chiếu với mốc 85% của server, kết quả còn thiếu **3,02 điểm phần trăm**. Recall biển cấm trên ảnh test trước tracker thiếu **0,18 điểm phần trăm** so với mốc 85% của NFR-06. Giữ cấu hình đã khóa trên val. Số 77,57 ms/ảnh là trung bình `invoke()` trên Intel Xeon 2,20 GHz của Kaggle với hai luồng. NFR-01 cần đo trên Android tham chiếu và NFR-06 còn cần đo trên video thực địa có tracker. [Đặc tả NFR](../../../docs/02-dac-ta-yeu-cau.md#9-yêu-cầu-phi-chức-năng)

## Bàn giao cho thành viên 3

Dùng tệp `640-fp16/model.tflite` từ output val private v1 ở trên. Đối chiếu SHA-256 trước khi đo. Ngưỡng vận hành đã khóa là `0.05004703998565674`. Bản v1.1-syn hiện được đóng gói trong APK. Đo chuỗi nhận diện trên Android tham chiếu sau khi chốt Q7 để xác nhận NFR-01 (≥ 15 FPS). NFR-06 còn chờ video thực địa có tracker.
