# Bootstrap và hiệu chỉnh độ tin cậy trên VN82 v1.1

Đây là phần mở rộng phân tích ngoại tuyến theo ADR-0009. Chín bộ dự đoán đã lưu dùng chung 1.700 ảnh và 2.664 box test. Cả hai mAP toàn tập của từng mô hình khớp bảng công bố với sai số tuyệt đối tối đa `1e-12`. SHA-256 nhãn val, test và chín tệp dự đoán test sau giải nén khớp hồ sơ đã công bố. [ADR-0009](../../../docs/adr/0009-bootstrap-va-hieu-chinh-do-tin-cay.md), [Bảng test v1.1](../test-v1.1.md), [Số liệu và nguồn từng tệp](results.json)

## Khoảng tin cậy bootstrap 95%

Mỗi lượt lấy 1.700 ảnh có hoàn lại, giữ mọi nhãn và dự đoán của từng ảnh được lấy. Cả chín mô hình dùng chung 1.000 mẫu với seed `20261205`. Kết quả ghép theo ảnh của `pycocotools` được tái sử dụng, còn AP được tổng hợp lại cho từng mẫu bằng `COCOeval.accumulate` với 100 phát hiện tối đa theo thiết lập COCO. Hai đầu khoảng là phân vị 2,5% và 97,5% của các mẫu. Các khoảng mô tả dao động theo ảnh trên nguồn VN82 với checkpoint cố định. Các ảnh cùng cảnh có thể tương quan và mỗi checkpoint chỉ dùng một seed huấn luyện.

| Mô hình | mAP@0.5 toàn tập | Khoảng 95% | mAP@0.5:0.95 toàn tập | Khoảng 95% | Bootstrap (giây) |
| --- | ---: | ---: | ---: | ---: | ---: |
| YOLOv5n 640 | 77,75% | 75,48–80,02% | 60,27% | 58,70–62,44% | 42,5 |
| YOLOv5s 640 | 82,19% | 80,18–84,10% | 66,49% | 65,04–68,37% | 37,9 |
| YOLOv8n 640 | 78,93% | 76,70–81,07% | 63,86% | 62,21–65,93% | 38,1 |
| YOLOv8s 640 | 81,11% | 79,07–83,17% | 66,50% | 64,88–68,46% | 35,8 |
| DETR-R50 640 | 73,65% | 71,43–75,89% | 55,81% | 54,23–57,89% | 57,9 |
| YOLOv8s 960 | 84,86% | 82,93–86,63% | 69,93% | 68,53–71,77% | 35,6 |
| YOLOv8s 960-syn | 84,90% | 82,95–86,75% | 70,50% | 69,09–72,39% | 35,2 |
| YOLOv8n TFLite 640 FP16 | 78,91% | 76,65–81,03% | 63,88% | 62,22–65,95% | 36,4 |
| YOLOv8n-syn TFLite 640 FP16 | 81,98% | 80,12–83,81% | 65,25% | 63,85–67,20% | 38,0 |

### Hiệu số ghép cặp

Các số dưới đây tính bằng điểm phần trăm. Trong mỗi mẫu, lấy AP của mô hình đứng trước trừ AP của mô hình đứng sau, rồi tính khoảng phân vị trên các hiệu số.

| Cặp | Δ mAP@0.5 | Khoảng 95% | Δ mAP@0.5:0.95 | Khoảng 95% |
| --- | ---: | ---: | ---: | ---: |
| YOLOv5s 640 − YOLOv8s 640 | +1,081 | −0,176 đến +2,177 | −0,005 | −1,088 đến +0,974 |
| YOLOv8s 960-syn − YOLOv8s 640 | +3,790 | +2,520 đến +4,908 | +4,007 | +2,995 đến +4,966 |
| YOLOv8s 640 − DETR-R50 640 | +7,459 | +5,865 đến +9,035 | +10,682 | +9,427 đến +11,951 |

Mốc mAP@0.5 **85%** nằm trong khoảng **82,95–86,75%** của YOLOv8s 960-syn. Điểm toàn tập **84,90%** còn thiếu **0,10 điểm phần trăm** để đạt NFR-05 cho server. NFR-06 áp dụng mốc 85% cho recall biển cấm trên điện thoại, gồm phép đo ảnh trước tracker và phép đo video thực địa có tracker. [Đặc tả mục 9](../../../docs/02-dac-ta-yeu-cau.md#9-yêu-cầu-phi-chức-năng)

Cả hai khoảng hiệu số 95% giữa YOLOv5s và YOLOv8s ở 640 đều chứa 0. Phép so sánh ghép cặp chưa cho thấy khác biệt có ý nghĩa ở mức 95% trên VN82 v1.1. Các khoảng của hai cặp còn lại đều nằm trên 0 cho cả hai mAP.

## Hiệu chỉnh độ tin cậy

Một phát hiện đúng khi ghép được với một box thật cùng lớp và IoU ≥ 0,5. Xét theo confidence gốc giảm dần và mỗi box thật được ghép tối đa một lần. Mỗi phát hiện chưa ghép được tính là sai. ECE là trung bình có trọng số theo số phát hiện của độ lệch tuyệt đối giữa confidence trung bình và tỷ lệ đúng trong 15 bin đều trên `[0, 1]`. Biểu đồ nối các bin có phát hiện.

Khớp Platt riêng cho từng mô hình trên val bằng cực tiểu hóa log-loss với hệ số dốc dương. Biến đổi có dạng `sigmoid(a × logit(p) + b)`, với `p` chặn trong `[1e-6, 1 − 1e-6]` trước khi tính logit. Sau khi khóa hệ số, đo trên test. Cả chín mô hình đều có dự đoán val. Bảy lượt PyTorch dùng `predictions-val-repro.json.gz`. Hai bản điện thoại dùng dự đoán val của đúng lượt TFLite 640 FP16. JSON lưu đường dẫn val, hash, hệ số và số phát hiện trong từng bin. [Dữ liệu chi tiết](results.json)

| Mô hình | Số phát hiện test | ECE gốc | ECE Platt | ECE gốc tại ngưỡng vận hành | ECE Platt trên cùng tập con |
| --- | ---: | ---: | ---: | ---: | ---: |
| YOLOv5n 640 | 10.363 | 1,72% | 1,67% | 3,94% | 3,81% |
| YOLOv5s 640 | 6.923 | 3,00% | 3,23% | 5,84% | 6,55% |
| YOLOv8n 640 | 5.902 | 2,42% | 2,50% | 3,11% | 4,13% |
| YOLOv8s 640 | 4.425 | 4,37% | 4,24% | 4,56% | 4,66% |
| DETR-R50 640 | 27.077 | 2,36% | 0,47% | 12,07% | 3,05% |
| YOLOv8s 960 | 5.108 | 4,84% | 4,13% | 7,86% | 6,27% |
| YOLOv8s 960-syn | 4.927 | 4,68% | 4,07% | 7,23% | 5,88% |
| YOLOv8n TFLite 640 FP16 | 5.909 | 2,41% | 2,53% | 3,73% | 4,54% |
| YOLOv8n-syn TFLite 640 FP16 | 7.037 | 2,42% | 2,13% | 4,24% | 4,07% |

Hai cột cuối dùng cùng các phát hiện vượt ngưỡng confidence gốc đã chốt trong báo cáo test. ECE giảm ở 6/9 mô hình khi tính toàn bộ dự đoán, và giảm ở 5/9 mô hình trên tập con tại ngưỡng vận hành.

![Biểu đồ độ tin cậy trước và sau Platt trên test cho chín mô hình](reliability.png)

### Đề xuất cho điểm Beta

Chưa đưa các hệ số Platt vào dịch vụ AI. Điểm Beta dùng confidence ở thành phần `p` của trọng số đề xuất `w = p × k × f`. Với DETR-R50, ECE tại ngưỡng vận hành giảm từ 12,07% xuống 3,05%. Một số mô hình khác có ECE tăng sau hiệu chỉnh. Có thể đánh giá DETR trước bằng đề xuất thực địa có nhãn đã xác minh, đo ECE sau tracker và tác động lên hàng đợi duyệt, rồi mới quyết định có dùng hệ số theo phiên bản mô hình. [ADR-0004](../../../docs/adr/0004-diem-tin-cay-ban-do.md), [Công thức trọng số](../../../docs/04-thiet-ke-ai.md#trọng-số)

## Tái tạo trên CPU

Cần `coco/val.json` và `coco/test.json` từ bộ VN82 v1.1, cùng các tệp dự đoán nén đã có trong repo. Script kiểm SHA-256 nhãn và đối chiếu mAP đầy đủ trước khi chạy bootstrap. Thời gian đo là **88,9 giây** từ lúc chạy script đến lúc bắt đầu ghi hình, trên Intel Core i5-11400H với 5 tiến trình bootstrap. Cột thời gian từng mô hình ghi thời gian tính 1.000 lượt của tiến trình tương ứng.

Chạy từ thư mục `ai/` với Python 3.11. Thay `data/processed/v1.1` bằng vị trí dữ liệu đã giải nén.

```sh
uv venv --python 3.11
uv pip install -e '.[eval]' numpy==2.4.6 pycocotools==2.0.11 scipy==1.17.1 matplotlib==3.11.2
OPENBLAS_NUM_THREADS=1 OMP_NUM_THREADS=1 uv run --no-sync python -m signa_ai.bootstrap_ece \
  --dataset data/processed/v1.1 --out experiments/bootstrap-ece-v1.1 --workers 5
```
