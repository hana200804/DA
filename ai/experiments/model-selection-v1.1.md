# Đề xuất chọn mô hình triển khai v1.1 (AI-04)

## Server (FR-02)

Chọn **YOLOv8s 960-syn** làm ứng viên server dựa trên val v1.1. Quy tắc thay checkpoint 960 gốc yêu cầu mAP@0.5 cao hơn và recall biển cấm giảm tối đa 1 điểm phần trăm. 960-syn đạt mAP@0.5 **87,37%** (+0,94 điểm), mAP@0.5:0.95 **72,02%** (+0,84 điểm) và recall biển cấm **87,75%** (+0,97 điểm), với AP box nhỏ **53,72%** (−2,42 điểm). Mỗi lượt dùng một seed và môi trường huấn luyện khác nhau. Trên test, 960-syn đạt mAP@0.5 **84,90%** và recall biển cấm **87,07%**, nên **chưa đạt NFR-05**. Ứng viên giữ nguyên theo val, không chọn lại theo test. [Hồ sơ đối chiếu 960/960-syn](yolov8s-960-v1.1-syn-main-s0/README.md), [Thẻ ứng viên](yolov8s-960-v1.1-syn-main-s0/model_card.json)

Trên RTX 3050, phép đo val giữ nguyên checkpoint 640 ghi 46,64 giây ở ảnh 960 và 26,08 giây ở ảnh 640 cho vòng suy luận và gom dự đoán, chậm khoảng **1,8 lần**. Đây là số tham khảo cho chi phí đổi kích thước ảnh. Cần đo **NFR-02** qua backend với checkpoint 960-syn ở tải thiết kế trên server tham chiếu (p95 ≤ 1 giây cho YOLO). [Phép đo cùng checkpoint](yolov8s-960-v1.1-main-s0/README.md#kết-quả-suy-luận-trên-val-với-cùng-checkpoint-640), [NFR-02 và Q7](../../docs/02-dac-ta-yeu-cau.md#9-yêu-cầu-phi-chức-năng)

## Điện thoại (FR-03)

Chọn mAP@0.5 val cao nhất trong số cấu hình đạt NFR-01 (≥ 15 FPS), NFR-07 (< 15 MB) và mốc NFR-06 (recall biển cấm ≥ 0,85 trên val ở ngưỡng ưu tiên recall). Kiểm tra lại mốc này trên ảnh test trước tracker tại ngưỡng đã khóa, không chọn lại theo test. Nghiệm thu NFR-06 trên video thực địa có tracker. [Quy tắc AI-04](../../docs/04-thiet-ke-ai.md#chọn-mô-hình-triển-khai--ai-04), [NFR-06](../../docs/02-dac-ta-yeu-cau.md#9-yêu-cầu-phi-chức-năng)

Trạng thái từng bộ lọc:

- NFR-07: cả tám cấu hình đều dưới 15 MB.
- NFR-01: chưa đo FPS trên Android tham chiếu.
- Recall biển cấm ở ngưỡng điện thoại: đã chấm hai bản 640 FP16 trên val và YOLOv8n 640 FP16 trên test. Sáu cấu hình còn lại chưa có ngưỡng ưu tiên recall trên val. [Ngưỡng trên val](#ngưỡng-ưu-tiên-recall-biển-cấm), [Báo cáo test TFLite](yolov8n-640-v1.1-main-s0/tflite-640-fp16-evaluation/README.md)

Số ms/ảnh dưới đây đo trên CPU Colab, với hai luồng trên Intel Xeon 2,20 GHz. Nguồn là [CSV YOLOv5n](yolov5n-640-v1.1-main-s0/tflite-summary.csv) và [CSV YOLOv8n](yolov8n-640-v1.1-main-s0/tflite-summary.csv), giống `My Drive/Signa/exports/<lượt>/summary.csv`.

| Mô hình | Ảnh và lượng tử hoá | MB | ms/ảnh CPU Colab | mAP@0.5 val | mAP@0.5:0.95 val |
| --- | --- | --- | --- | --- | --- |
| YOLOv5n | 640-FP16 | 3,76 | 137,40 | 78,34% | 61,47% |
| YOLOv5n | 640-INT8 | 2,06 | 164,50 | 58,46% | 36,63% |
| YOLOv5n | 480-FP16 | 3,75 | 80,75 | 75,82% | 58,03% |
| YOLOv5n | 480-INT8 | 2,05 | 96,66 | 53,31% | 31,15% |
| YOLOv8n | 640-FP16 | 6,20 | 223,16 | 81,50% | 65,55% |
| YOLOv8n | 640-INT8 | 3,28 | 235,45 | 74,62% | 52,91% |
| YOLOv8n | 480-FP16 | 6,16 | 130,30 | 78,47% | 62,49% |
| YOLOv8n | 480-INT8 | 3,26 | 137,65 | 70,40% | 50,55% |

Đề xuất tạm **YOLOv8n TFLite 640 FP16** vì mAP@0.5 val cao nhất (81,50%) và đạt recall biển cấm 85,04% trên val ở ngưỡng ưu tiên recall. Kiểm tra trên ảnh test cho 85,80%. Để chốt, đo FPS của chuỗi nhận diện khi phát lại video val trên thiết bị tham chiếu, rồi áp quy tắc trên.

### Ngưỡng ưu tiên recall biển cấm

Tính recall nhóm từ các mã có `category: prohibitory` trong `labels.yaml`, dùng ghép cùng mã tại IoU ≥ 0,5. Từ ngưỡng F1 tối đa, hạ tới ngưỡng cao nhất đạt recall biển cấm ≥ 0,85 (NFR-06). Precision trong bảng tính trên toàn bộ mã. Phép đo dùng dự đoán từng ảnh trước tracker.

| Mô hình TFLite 640 FP16 | Ngưỡng F1 tối đa | Recall biển cấm tại F1 tối đa | Ngưỡng ưu tiên recall | Recall biển cấm tại ngưỡng chọn | Precision tại ngưỡng chọn |
| --- | --- | --- | --- | --- | --- |
| [YOLOv5n](yolov5n-640-v1.1-main-s0/model_card.json) | 0,398440 | 83,44% | 0,240847 | 85,04% | 78,76% |
| [YOLOv8n](yolov8n-640-v1.1-main-s0/model_card.json) | 0,429308 | 80,45% | 0,042588 | 85,04% | 71,95% |

Với YOLOv8n 640 FP16, precision toàn bộ mã giảm từ 86,67% xuống 71,95% khi hạ ngưỡng. YOLOv5n 640 FP16 đạt cùng recall biển cấm 85,04% với precision 78,76%. Đây là dữ kiện để so sánh khi đã đo FPS. Kết quả trên val đạt mức recall biển cấm yêu cầu. Chưa đo chuỗi xử lý có tracker. Nguồn dự đoán là `My Drive/Signa/exports/<lượt>/640-fp16/predictions-val.json`. Thẻ lưu điểm đo và SHA-256 của nguồn để đối chiếu.

## Đối chiếu NFR-05

| Vai trò | mAP@0.5 val | mAP@0.5 test | Mục tiêu trên test | Chênh lệch test so với mốc |
| --- | --- | --- | --- | --- |
| Server · YOLOv8s 960-syn | 87,37% | 84,90% | ≥ 85,00% | −0,10 điểm phần trăm |
| Điện thoại · YOLOv8n 640 FP16 | 81,50% | 78,91% | ≥ 80,00% | −1,09 điểm phần trăm |

**YOLOv8s 960-syn chưa đạt NFR-05.** Test mAP@0.5 đạt **84,90%**, thiếu **0,10 điểm phần trăm** so với mốc 85%. Recall biển cấm trên test là **87,07%** tại ngưỡng 0,31058818101882935 đã khóa trên val. Checkpoint 960 gốc có test mAP@0.5 **84,86%** và recall biển cấm **86,79%** tại ngưỡng của lượt đó. Trên test, 960-syn cao hơn 960 gốc 0,04 điểm mAP@0.5 và 0,28 điểm recall biển cấm. Mỗi lượt có một seed. Quyết định chọn ứng viên vẫn dựa trên val. [Hồ sơ test 960-syn](test-v1.1.md#chấm-yolov8s-960-syn-trên-colab), [Hồ sơ test 960 gốc](test-v1.1.md#chấm-yolov8s-960-trên-kaggle)

YOLOv8n TFLite 640 FP16 có test mAP@0.5 **78,91%**, thiếu **1,09 điểm phần trăm** so với NFR-05. Recall biển cấm là **85,80%** trên ảnh test trước tracker, đạt mốc NFR-06 khi kiểm tra trên ảnh test tại ngưỡng đã khóa. Còn chờ đo FPS để chốt cấu hình và đo với tracker trên video thực địa để nghiệm thu NFR-06. [Kết quả TFLite](yolov8n-640-v1.1-main-s0/tflite-640-fp16-evaluation/README.md), [Đặc tả NFR-05 và NFR-06](../../docs/02-dac-ta-yeu-cau.md#9-yêu-cầu-phi-chức-năng)

## Chốt cấu hình trước khi đo test

Các cấu hình dưới đây lưu quyết định trước khi đo test. Các lượt PyTorch dùng điểm F1 tối đa trên val. Bản điện thoại dùng điểm ưu tiên recall đã chọn trên val. Việc chọn cấu hình triển khai còn chờ các phép đo hiệu năng trên thiết bị tham chiếu.

| Mô hình | Cạnh ảnh (px) | Ngưỡng vận hành (đầy đủ) | SHA-256 trọng số nguồn |
| --- | --- | --- | --- |
| [YOLOv5n](yolov5n-640-v1.1-main-s0/model_card.json) | 640 | 0,390178382396698 | `1a41dfc18db0a00f2455b9159a902830de2b203d1b9c858a26a7d016be9a9936` |
| [YOLOv5s](yolov5s-640-v1.1-main-s0/model_card.json) | 640 | 0,4176335334777832 | `f47138cc1af5db74e912d0a86ca397eee69edf2f644d2f82383a68452c966a0f` |
| [YOLOv8n](yolov8n-640-v1.1-main-s0/model_card.json) | 640 | 0,43184080719947815 | `5cb3927b7e740ac944b09a569c4dc5547553cec8a5cdae635d8148a456f82a03` |
| [YOLOv8s](yolov8s-640-v1.1-main-s0/model_card.json) | 640 | 0,5279324054718018 | `49012dc0aa68865114f3a09545cab371978e5a52567cced52ebb050f49bf219d` |
| [YOLOv8s 960](yolov8s-960-v1.1-main-s0/model_card.json) | 960 | 0,37945878505706787 | `3cc5685495ac17a7c093771cf43726a277d5d2e04868e02f7478c88f87fc8f3d` |
| [YOLOv8s 960-syn](yolov8s-960-v1.1-syn-main-s0/model_card.json) | 960 | 0,31058818101882935 | `0c112880f3ee2f90d645d129b9c80e53af93479f61f2ea57f77a1b8459b41f89` |
| [DETR-R50](detr-r50-640-v1.1-main-s0/model_card.json) | 640 | 0,706530917812261 | `d0f90fc5d92fa406ea2e4d96003c4714e075ca30b41f48febd3f68e57a50a179` |
| YOLOv8n TFLite FP16 | 640 | 0,04258768633008003 | `5cb3927b7e740ac944b09a569c4dc5547553cec8a5cdae635d8148a456f82a03` |

SHA-256 trọng số nguồn lấy từ `evaluation/export-config.json` của từng lượt. File điện thoại là `model.tflite` có SHA-256 `0af0fcaef4eefd4899c2ec85bd833bec8aa3f586b04f18acb63728dc074df159`, theo `My Drive/Signa/exports/yolov8n-640-v1.1-main-s0/640-fp16/export-meta.json`. Dùng ngưỡng 0,001 khi xuất COCO để tính AP. Dùng ngưỡng vận hành trong bảng khi tính precision, recall và lỗi tại điểm vận hành.

## Việc còn mở

- Chốt thiết bị và server tham chiếu (Q7), đo FPS thiết bị (NFR-01) và p95 đầu cuối trên server demo (NFR-02).
- Ứng viên server YOLOv8s 960-syn thiếu 0,10 điểm phần trăm so với NFR-05 trên test. Cần quyết định hướng xử lý với GVHD và nhóm, không chọn lại theo test.
- Tập thực địa cho AI-03 còn thiếu video, GPS đồng bộ và nhãn chuẩn.
- Mỗi lượt chính chỉ dùng một seed. Chưa có độ lệch giữa các seed. [Hồ sơ huấn luyện](main-v1.1.md)
