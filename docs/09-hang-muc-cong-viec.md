# 09 · Hạng mục công việc

Kế hoạch 16 tuần cho nhóm 3 người. Mỗi chủ đề là một **milestone** trên GitHub; mỗi đầu ra tương ứng một hoặc nhiều **issue**. Phân kỳ tổng thể: [Đặc tả §12](02-dac-ta-yeu-cau.md#12-thời-gian-và-phân-kỳ).

## Sơ đồ phụ thuộc

```mermaid
flowchart LR
    M1[M1 · Thiết kế và nền tảng<br/>tuần 1–3]
    M2[M2 · Dữ liệu<br/>tuần 1–6]
    M3[M3 · Ba mô hình<br/>tuần 4–10]
    M4[M4 · Bản đồ và phê duyệt<br/>tuần 4–10]
    M5[M5 · Ứng dụng di động<br/>tuần 4–11]
    M6[M6 · Tích hợp và đánh giá<br/>tuần 11–16]

    M1 --> M4
    M1 --> M5
    M2 --> M3
    M3 -->|mô hình server| M4
    M3 -->|mô hình TFLite| M5
    M4 --> M5
    M3 --> M6
    M4 --> M6
    M5 --> M6
```

**Đường găng:** M2 → M3 → M6. Dữ liệu chậm thì mọi thứ phía sau chậm theo, nên tuần 1–6 thành viên 1 chỉ làm dữ liệu và mô hình; mô hình tạm (YOLOv8n huấn luyện trên bộ dữ liệu công khai) được giao cho thành viên 2 và 3 từ tuần 4 để không ai phải chờ.

## Phân công theo tuần

| Tuần | Thành viên 1 · AI và dữ liệu | Thành viên 2 · Backend, web | Thành viên 3 · Di động |
| --- | --- | --- | --- |
| 1–2 | Danh mục nhãn nháp; khảo sát và kiểm tra giấy phép dữ liệu | Rà soát tài liệu; hợp đồng API; khung backend một khối | Rà soát tài liệu; khung ứng dụng; màn hình mẫu |
| 3 | Gán nhãn dữ liệu công khai; quay video đợt 1 | Tài khoản, phân quyền, danh mục | Tài khoản, tra cứu offline |
| 4 | Gán nhãn; mô hình tạm YOLOv8n **đã huấn luyện** ([hồ sơ](../ai/experiments/yolov8n-640-v1.1-temp-s0/)) | Dịch vụ nhận diện (mô hình tạm), API nhận diện | Nhận diện ảnh qua server |
| 5 | **Dữ liệu v1.0**; bắt đầu huấn luyện DETR | API biển theo vùng, bản đồ trên web | Màn hình bản đồ, chi tiết biển |
| 6 | Huấn luyện YOLOv5, YOLOv8 | Đề xuất, worker gom cụm, điểm tin cậy | Tích hợp TFLite, FrameAnalyzer |
| 7 | Bộ đánh giá chung; **baseline cả 3 mô hình** | Hàng đợi phê duyệt, lịch sử xử lý | Tracker, đề xuất từ camera |
| 8 | Video đợt 2 (đêm, mưa); tách video val và tập thực địa theo tuyến | Trang phê duyệt trên web | Gửi đề xuất, hàng đợi offline; **đo FPS lần đầu trên video val** |
| 9 | Thí nghiệm AI-07; xuất TFLite các ứng viên | Đánh giá, báo cáo, xử lý báo cáo | Đánh giá, báo cáo trên ứng dụng |
| 10 | Chọn mô hình triển khai (AI-04); thẻ mô hình | Danh mục, người dùng trên web; đưa mô hình cuối vào dịch vụ | Đưa mô hình cuối vào ứng dụng; đo trên 2 thiết bị |
| 11 | Đánh giá cấu hình đã chốt trên tập test | **Luồng đầu–cuối**; P1: tự duyệt, so sánh mô hình, thống kê | **Luồng đầu–cuối**; P1: đề xuất của tôi, Wi-Fi |
| 12 | Thử nghiệm thực địa | Kiểm thử hiệu năng, bảo mật; triển khai demo | Sửa lỗi; P2 nếu kịp |
| 13–14 | Đánh giá thực địa, phê duyệt có trợ giúp (§5–6) | Mô phỏng §6; sửa lỗi | Đánh giá trên thiết bị §4; sửa lỗi |
| 15–16 | Báo cáo chương AI | Báo cáo chương hệ thống | Báo cáo chương ứng dụng; slide; video demo |

Cuối tuần 12 **đóng băng tính năng**.

## M1 · Thiết kế và nền tảng

**Mục tiêu:** cả nhóm thống nhất thiết kế; mọi thành phần có khung chạy được, kiểm thử được, triển khai được.

- [x] Chấp nhận ADR-0001 đến ADR-0007 sau rà soát theo ủy quyền của trưởng nhóm. [Mục lục ADR và bằng chứng](adr/README.md)
- [ ] Duyệt toàn bộ bộ thiết kế với nhóm và GVHD. [Issue #1](https://github.com/hana200804/DA/issues/1)
- [x] Chốt Q1, Q2 và Q4. [Đặc tả §11](02-dac-ta-yeu-cau.md#11-vấn-đề-cần-làm-rõ)
- [ ] Chốt Q3 với GVHD về giấy phép dữ liệu. [Issue #4](https://github.com/hana200804/DA/issues/4)
- [x] Backend một khối với các module `identity`, `catalog`, `sign`, `recognition`, `audit`; test ArchUnit cho ranh giới. [Thiết kế triển khai](backend/thiet-ke-trien-khai.md), PR #38–#50
- [x] Migration Flyway cho toàn bộ lược đồ [CSDL](06-co-so-du-lieu.md)
- [x] Tài khoản, phiên, phân quyền (FR-01, FR-30) phía backend. Android đã tích hợp tài khoản ở lát 1. [PR #40](https://github.com/hana200804/DA/pull/40), [PR #57](https://github.com/hana200804/DA/pull/57)
- [x] Chạy Docker Compose trên máy thật với profile `dev` và nhận diện tạm tắt. Đã kiểm tra migration, tài khoản, danh mục, gom cụm, duyệt, bản đồ, lịch sử và URL ảnh ký qua gateway. [PR #54](https://github.com/hana200804/DA/pull/54)
- [x] Chạy đủ ba checkpoint qua gateway Compose trên laptop. Backend và web chạy trong Compose, FastAPI nhận diện chạy trên host. [Hồ sơ nhận diện](nghiem-thu/2026-12-01-web-p1-local.md#nhận-diện-qua-gateway)
- [ ] Nghiệm thu cấu hình demo và đo trên server tham chiếu sau khi chốt Q7.
- [x] CI cho backend, AI, tài liệu và web quản trị trên `main`. Web chạy build, kiểm thử đơn vị, component và E2E. [PR #52](https://github.com/hana200804/DA/pull/52), [PR #66](https://github.com/hana200804/DA/pull/66)
- [x] CI Android trong `mobile.yml` ở lát 4 đã qua build, unit test, lint, kiểm thử máy ảo và phát lại video. Workflow trên `main` từ [PR #70](https://github.com/hana200804/DA/pull/70). [PR #64](https://github.com/hana200804/DA/pull/64)

**Hoàn thành khi:** `docker compose up` chạy đủ hệ thống; đăng ký, đăng nhập được từ ứng dụng và web; CI xanh.

## M2 · Dữ liệu

**Mục tiêu:** dữ liệu đủ và đúng để huấn luyện và so sánh công bằng. Thiết kế: [Dữ liệu và gán nhãn](05-du-lieu.md).

- [x] [`labels.yaml` v1 đối chiếu QCVN 41](../ai/data/labels.yaml) (AI-01)
- [x] Ánh xạ nhãn VN82, sửa 48 box và xuất manifest v1.1. [Nhật ký dữ liệu](../ai/data/CHANGELOG.md)
- [ ] Xác nhận điều khoản giấy phép VN82 (Q3). [Hồ sơ nguồn](../ai/data/sources/vn82.md#rà-và-gán-nhãn-signa)
- [ ] Kiểm soát chất lượng nhãn bằng hai người gán độc lập. [Quy tắc QC](05-du-lieu.md#kiểm-soát-chất-lượng)
- [ ] Video thực địa ngày, đêm, mưa kèm GPS và nhãn chuẩn của tuyến. Cần thu video và đồng bộ GPS.
- [ ] Tập thực địa đã gán nhãn. Chờ video, GPS và xác minh nhãn chuẩn theo tuyến.
- [ ] Tập ảnh Mapillary v1 chỉ để đánh giá. Đã chốt 500 ảnh Hà Nội thuộc 322 chuỗi, lưu SHA-256 và xuất 729 box nhãn trước. Chờ gán nhãn chuẩn và QC. [Quy trình Mapillary](../ai/data/sources/mapillary.md)
- [x] Hoàn tất dữ liệu tổng hợp v1.1-syn cho lớp hiếm và đối chứng trên val/test. YOLOv8s 960-syn đạt mAP@0.5 87,37% trên val và 84,90% trên test. YOLOv8n 640 FP16 syn đạt mAP@0.5 83,68% trên val, 81,98% trên test và recall biển cấm 84,82% trên test trước tracker. [Cách dựng v1.1-syn](../ai/data/README.md#bộ-dữ-liệu-tổng-hợp-v11-syn), [PR #72](https://github.com/hana200804/DA/pull/72), [PR #73](https://github.com/hana200804/DA/pull/73), [PR #75](https://github.com/hana200804/DA/pull/75)
- [x] [Script kiểm tra dữ liệu, chuyển YOLO ↔ COCO, sinh manifest có hash](../ai/data/README.md)

**Hoàn thành khi:** dữ liệu có manifest và chia tập cố định. Xác nhận giấy phép, hoàn tất QC và lập thống kê dữ liệu.

## M3 · Ba mô hình

**Mục tiêu:** YOLOv5, YOLOv8, DETR được huấn luyện và so sánh theo cùng giao thức; chọn được mô hình triển khai. Thiết kế: [Thiết kế AI §2–4, §8](04-thiet-ke-ai.md#2-ba-mô-hình).

- [x] [Huấn luyện năm lượt chính 640 px](../ai/experiments/main-v1.1.md) gồm YOLOv5 n/s, YOLOv8 n/s và DETR-R50 (AI-02).
- [ ] Huấn luyện RT-DETR-L bổ sung. **Đã bỏ ngày 01/12/2026** để dành compute unit Colab. [Đặc tả · Q2](02-dac-ta-yeu-cau.md#11-vấn-đề-cần-làm-rõ), [PR #74 đã đóng](https://github.com/hana200804/DA/pull/74)
- [x] Bộ đánh giá chung bằng `pycocotools` (AI-03)
- [x] Bảng so sánh và phân tích lỗi trên val ([Kết quả v1.1](../ai/experiments/error-analysis-v1.1-val.md), [Kiểm thử §3](08-kiem-thu.md#3-đánh-giá-và-so-sánh-mô-hình)). Tập VN82 thiếu thẻ ngày/đêm/mưa nên chưa có AP theo điều kiện.
- [x] [Chấm test năm checkpoint 640 và YOLOv8s 960 gốc](../ai/experiments/test-v1.1.md). Lượt 960 gốc còn thiếu 0,14 điểm phần trăm so với NFR-05. Đã có [thời gian pipeline của năm checkpoint 640](../ai/experiments/test-v1.1.md#thời-gian-pipeline-trên-các-máy-sẵn-có).
- [x] [Chấm test ứng viên server YOLOv8s 960-syn](../ai/experiments/test-v1.1.md#chấm-yolov8s-960-syn-trên-colab) tại ngưỡng khóa trên val. Test mAP@0.5 đạt 84,90%, thiếu 0,10 điểm phần trăm so với NFR-05. Recall biển cấm đạt 87,07%.
- [ ] Chấm ba họ mô hình trên tập thực địa (AI-03). Chờ tập có video, GPS và nhãn chuẩn ở M2. [Giao thức thực địa](08-kiem-thu.md#5-thử-nghiệm-thực-địa)
- [ ] Chấm bổ sung trên Mapillary v1 (AI-03). Đã chạy thử luồng CPU trên 10 ảnh với ngưỡng khóa trên val cho ba mô hình server và bản TFLite. Chờ nhãn chuẩn để chấm chính thức. [Cách chạy](../ai/data/sources/mapillary.md#chấm-cpu-với-ngưỡng-khóa-trên-val)
- [x] Đo số tham số, GFLOPs và kích thước của năm checkpoint. [Chi phí checkpoint](../ai/experiments/main-v1.1.md#chi-phí-checkpoint)
- [ ] Đo độ trễ HTTP qua backend trên server tham chiếu theo NFR-02 sau khi chốt Q7. [Hồ sơ HTTP tham khảo](../ai/experiments/service-v1.1/README.md)
- [x] Xuất [bản TFLite INT8/FP16 của các ứng viên điện thoại](../ai/README.md#so-sánh-ứng-viên-điện-thoại-ai-04) (AI-05)
- [x] [Chấm test hai bản YOLOv8n TFLite 640 FP16](../ai/experiments/test-v1.1.md#chấm-yolov8n-tflite-640-fp16-cho-điện-thoại). Bản syn đạt mAP@0.5 **81,98%** so với **78,91%** của bản v1.1. Bản syn đạt NFR-05 cho điện thoại (≥ 80%) và còn thiếu 3,02 điểm phần trăm so với mốc mAP@0.5 85% của server. Recall biển cấm trước tracker là **84,82%** so với **85,80%** của bản v1.1, thiếu 0,18 điểm phần trăm so với mốc NFR-06.
- [ ] Đo TFLite trên thiết bị Android tham chiếu (AI-05). Thành viên 3 phụ trách sau khi chốt Q7. Nghiệm thu NFR-06 trên video thực địa có tracker.
- [x] [So sánh suy luận 640/960 px trên val và thử huấn luyện với 2% tập train](../ai/experiments/yolov8s-960-v1.1-main-s0/README.md) (AI-07).
- [x] Huấn luyện YOLOv8s 960 px trên Kaggle T4 và chấm val v1.1 (AI-07). mAP@0.5 đạt 86,43%, mAP@0.5:0.95 đạt 71,17%. Hai lượt 640/960 dùng GPU và runtime khác nhau, mỗi cấu hình có một seed. [PR #65](https://github.com/hana200804/DA/pull/65)
- [x] [Đối chứng YOLOv8s 960 có và không có dữ liệu tổng hợp](../ai/experiments/yolov8s-960-v1.1-syn-main-s0/README.md) trên cùng val. Chọn 960-syn làm ứng viên server.
- [x] Chọn mô hình triển khai (AI-04). Server mặc định YOLOv8s 960-syn. Android đóng gói YOLOv8n TFLite 640 FP16 v1.1-syn. Phép đo FPS và độ trễ trên điện thoại thật, cùng phép đo HTTP trên server tham chiếu, còn chờ Q7. [Căn cứ lựa chọn](../ai/experiments/model-selection-v1.1.md)
- [x] Thẻ mô hình (AI-06). Đã đối chiếu cấu hình, SHA-256, chỉ số val/test và giới hạn của [YOLOv5s](../ai/experiments/yolov5s-640-v1.1-main-s0/model_card.json), [YOLOv8s 960-syn](../ai/experiments/yolov8s-960-v1.1-syn-main-s0/model_card.json), [DETR-R50](../ai/experiments/detr-r50-640-v1.1-main-s0/model_card.json) và [YOLOv8n TFLite](../ai/experiments/yolov8n-640-v1.1-syn-main-s0/model_card.json). Số liệu điện thoại nằm trong mục `tflite`. Các chỉ số thực địa và hiệu năng trên thiết bị tham chiếu còn chờ đo.

**Hoàn thành khi:** đạt NFR-05, NFR-06; bảng kết quả đủ cả ba mô hình.

## M4 · Bản đồ và phê duyệt

**Mục tiêu:** đề xuất từ người dùng trở thành biển trên bản đồ qua phê duyệt có trợ giúp, mọi thay đổi có lịch sử. Thiết kế: [Kiến trúc §6](03-kien-truc.md#6-luồng-xử-lý-chính), [Thiết kế AI §6–7](04-thiet-ke-ai.md#6-gom-cụm-và-điểm-tin-cậy).

- [x] Dịch vụ nhận diện phục vụ ba mô hình qua backend trong Compose trên laptop (FR-02, FR-24). Backend có proxy và giới hạn tần suất bằng Redis. Đo HTTP trên server vẫn chờ Q7 ở M3. [PR #21](https://github.com/hana200804/DA/pull/21), [PR #42](https://github.com/hana200804/DA/pull/42), [Hồ sơ nhận diện](nghiem-thu/2026-12-01-web-p1-local.md#nhận-diện-qua-gateway)
- [x] API danh mục, biển theo vùng có điểm gộp (FR-05, FR-06, FR-08)
- [x] Đã triển khai API đề xuất, worker Redis Stream, tính điểm tin cậy và gợi ý (FR-04, FR-20, FR-21). Sau quyết định, công thức điểm chỉ tính bằng chứng phản đối mới và vẫn lưu bằng chứng cũ. [ADR-0004](adr/0004-diem-tin-cay-ban-do.md)
- [x] Đánh giá, rà soát lại, báo cáo (FR-09, FR-10, FR-22)
- [x] Lịch sử xử lý bất biến (FR-23)
- [x] Web: hàng đợi phê duyệt, chi tiết biển, ảnh đề xuất và cảnh báo (FR-31). [PR #61](https://github.com/hana200804/DA/pull/61), [PR #63](https://github.com/hana200804/DA/pull/63)
- [x] Web: kiểm thử component và E2E trên Chromium với API giả lập, gồm luồng duyệt và phân quyền. [PR #66](https://github.com/hana200804/DA/pull/66)
- [x] Web: nghiệm thu phê duyệt, báo cáo, sửa biển và lịch sử với backend thật trên laptop (FR-31 → FR-34). [Hồ sơ nghiệm thu](nghiem-thu/2026-12-01-web-p1-local.md#web-quản-trị-và-p1)
- [x] Web: nghiệm thu danh mục và quản lý người dùng với backend thật trên laptop (FR-35, FR-36). [Hồ sơ nghiệm thu](nghiem-thu/2026-12-01-web-p1-local.md#web-quản-trị-và-p1)
- [x] Web: đồng bộ thống kê FR-38 với API, dùng ngày UTC và tính độ phủ trên toàn bộ biển đã duyệt. [PR #60](https://github.com/hana200804/DA/pull/60), [PR #61](https://github.com/hana200804/DA/pull/61)
- [x] P1: nghiệm thu tự duyệt, so sánh mô hình và thống kê trên laptop (FR-25, FR-37, FR-38). Cờ tự duyệt đã trả về mặc định tắt sau ca thử. [Hồ sơ nghiệm thu và PR sửa lỗi](nghiem-thu/2026-12-01-web-p1-local.md#web-quản-trị-và-p1)

CI web kiểm tra các cập nhật trên, gồm lần cập nhật công cụ Vite. [PR #62](https://github.com/hana200804/DA/pull/62), [PR #66](https://github.com/hana200804/DA/pull/66)

**Hoàn thành khi:** các ca kiểm thử P0 của backend và web trong [kế hoạch kiểm thử](08-kiem-thu.md) đạt. Nếu triển khai FR-25, chạy thêm UT-B09 và UT-B10.

## M5 · Ứng dụng di động

**Mục tiêu:** người dùng nhận diện, tra cứu, xem bản đồ và đóng góp từ điện thoại. Thiết kế: [Thiết kế AI §5](04-thiet-ke-ai.md#5-nhận-diện-trên-thiết-bị).

- [x] Lát 1: tài khoản và quên mật khẩu qua OTP (FR-01, FR-13). [PR #57](https://github.com/hana200804/DA/pull/57)
- [x] Lát 2: tra cứu danh mục offline (FR-08); bản đồ, lọc, chi tiết biển (FR-05 → FR-07); đánh giá và báo cáo (FR-09, FR-10). Đã ghép vào nhánh Android. [PR #59](https://github.com/hana200804/DA/pull/59)
- [x] Lát 3: nhận diện ảnh qua server, chọn mô hình (FR-02), gửi đề xuất từ ảnh có vị trí (FR-04). P1 gồm đề xuất của tôi, hàng đợi offline và chỉ Wi-Fi (FR-11, FR-12). Đã ghép qua nhánh lát 2. [PR #58](https://github.com/hana200804/DA/pull/58), [PR #59](https://github.com/hana200804/DA/pull/59)
- [x] Lát 4: nhận diện camera ngoại tuyến, tracker (FR-03), gửi đề xuất camera có ảnh cắt và GPS (FR-04), phát lại video để đo hiệu năng trên bản debug. Đã ghép vào `main`. [PR #64](https://github.com/hana200804/DA/pull/64), [PR #70](https://github.com/hana200804/DA/pull/70)
- [x] Đóng gói YOLOv8n 640 FP16 từ lượt `yolov8n-640-v1.1-syn-main-s0` cho camera ngoại tuyến. Recall biển cấm trước tracker trên test đạt 84,82%. [Hồ sơ đánh giá](https://github.com/hana200804/DA/pull/73)
- [ ] Hoàn tất vị trí đề xuất từ ảnh (FR-04). Android hiện cần vị trí từ thiết bị để gửi. Bổ sung đọc vị trí GPS trong EXIF cho ảnh thư viện và ghim vị trí trên bản đồ khi thiếu GPS theo [Thiết kế AI §5](04-thiet-ke-ai.md#đề-xuất-từ-ảnh-chụp).
- [x] Chạy các ca Android với gateway thật trên máy ảo. Đã kiểm tra tài khoản, ba mô hình nhận diện ảnh, biển theo vùng, đóng góp và gửi lại khi có mạng. Đã phát lại video và tra cứu danh mục khi mất mạng (NFR-08). Kết quả từng FR, lỗi tile VietMap và cấu hình local được ghi trong [hồ sơ nghiệm thu](nghiem-thu/2026-12-03-android-may-ao.md).
- [ ] Nghiệm thu trên điện thoại sau khi chốt Q7. Đo FPS camera (NFR-01), thử GPU delegate và dự phòng CPU trên hai phân khúc (NFR-12), đo chuỗi camera, tracker và GPS trên tuyến thực địa (NFR-06).
- [x] P1: Android gọi trực tiếp VietMap Search, chọn kết quả và di chuyển bản đồ (FR-14). Đã kiểm chứng trên máy ảo. Backend giữ khung `PlacesController` và `NoopPlaceSearch` cho `GET /places/search`. [Hồ sơ nghiệm thu](nghiem-thu/2026-12-03-android-may-ao.md)
- [ ] P2: tải trước vùng, thông báo biển và cảnh báo vượt tốc độ bằng giọng nói (FR-15, FR-16)
- Công tắc cảnh báo giọng nói và hồ sơ loại xe (gồm tải trọng) là phần mở rộng
  chưa hoạt động. Bản hiện tại lưu tuỳ chọn trên thiết bị. Luồng lái xe chưa
  phát giọng nói hoặc áp dụng quy tắc theo hồ sơ loại xe.

[PR #70](https://github.com/hana200804/DA/pull/70) đã tích hợp cả bốn lát trên cùng nhánh Android. Lượt CI Android đã qua build, kiểm thử đơn vị, lint và kiểm thử trên emulator, gồm phát lại đủ 48 khung. Nghiệm thu hiệu năng vẫn chờ thiết bị tham chiếu Q7 và dữ liệu thực địa. [Workflow Android](../.github/workflows/mobile.yml)

**Hoàn thành khi:** đạt NFR-01, NFR-07, NFR-08 trên thiết bị tham chiếu; ca UT-M01 → UT-M07, IT-M01 → IT-M03, UI-M01, UI-M02 đạt.

## M6 · Tích hợp và đánh giá

**Mục tiêu:** có số liệu chứng minh hệ thống đạt mục tiêu G1–G5 và một bản demo hoàn chỉnh. Phương pháp: [Kiểm thử](08-kiem-thu.md).

- [x] Luồng đầu–cuối trên laptop: ảnh → đề xuất → phê duyệt trên web → bản đồ → đánh giá → rà soát. [Hồ sơ luồng M6](nghiem-thu/2026-12-01-web-p1-local.md#luồng-m6)
- [ ] Đánh giá trên thiết bị (§4) và thực địa (§5). Chờ Q7 và tập thực địa ở M2.
- [ ] Đánh giá phê duyệt có trợ giúp so với phê duyệt từng đề xuất (§6). Cần dữ liệu nhiều lượt đi có nhãn chuẩn.
- [ ] Kiểm thử bảo mật và hiệu năng server (§7, §8). Chờ server Q7, gồm kiểm tra đệm ảnh nhận diện tại gateway theo ADR-0006.
- [ ] Triển khai bản demo lên máy chủ bằng Docker Compose, có HTTPS
- [ ] Báo cáo đồ án, slide, video demo dự phòng

**Hoàn thành khi:** tiêu chí ở [Kiểm thử §10](08-kiem-thu.md#10-tiêu-chí-hoàn-thành-và-phân-loại-lỗi) đạt; bản `v1.0.0` được gắn tag trên `main`.

## Rủi ro tiến độ

| Rủi ro | Dấu hiệu sớm | Cách xử lý |
| --- | --- | --- |
| Dữ liệu chưa đủ ở tuần 5 | Số box theo lớp dưới ngưỡng ở tuần 4 | Thu hẹp danh mục, gộp lớp hiếm; thành viên 2, 3 hỗ trợ gán nhãn 2 ngày |
| DETR chưa hội tụ ở tuần 8 | mAP val tăng chậm sau 50 epoch | Ưu tiên thời gian GPU cho biến thể đã duyệt và báo cáo đường học. Trao đổi với GVHD nếu cần đổi biến thể |
| Không đạt 15 FPS | Lần đo tuần 8 dưới 12 FPS | Ảnh 480 px, INT8, xử lý cách khung |
| Tích hợp muộn | Tuần 10 chưa gọi được API thật từ ứng dụng | Kiểm thử hợp đồng API từ tuần 4; demo nội bộ cuối mỗi tuần |
| Trễ chung | Hai tuần liền không xong đầu ra | Cắt theo thứ tự ở [Đặc tả §12](02-dac-ta-yeu-cau.md#12-thời-gian-và-phân-kỳ) |
