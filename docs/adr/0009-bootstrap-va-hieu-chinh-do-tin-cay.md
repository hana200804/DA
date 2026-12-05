# ADR-0009 · Bootstrap và hiệu chỉnh độ tin cậy của phát hiện

**Status** `Accepted`

**Ngày chấp nhận** 2026-12-05

**Phạm vi** Mở rộng phân tích ngoài đề tài bắt buộc.

## Bối cảnh

Bảng kết quả VN82 v1.1 báo mAP của từng checkpoint trên một tập test. Điểm này có thể thay đổi nếu lấy một tập ảnh khác từ cùng nguồn. Trong luồng gom cụm, confidence của mô hình góp vào trọng số đề xuất của điểm Beta nên cần đo mức tương ứng giữa confidence và tỷ lệ phát hiện đúng. [Bảng test v1.1](../../ai/experiments/test-v1.1.md), [ADR-0004](0004-diem-tin-cay-ban-do.md)

## Quyết định

- Tái tạo cả hai chỉ số mAP gộp trên tập test đầy đủ trước khi tiếp tục. Dùng `pycocotools` với cùng quy tắc COCO AP của ADR-0003.
- Lấy 1.000 mẫu có hoàn lại ở cấp ảnh với seed cố định. Giữ toàn bộ nhãn và dự đoán của mỗi ảnh trong từng lần lấy. Dùng cùng mẫu cho mọi mô hình và lấy phân vị 2,5%, 97,5% của từng chỉ số và từng hiệu số cặp đã định trước.
- Ghép từng phát hiện theo confidence giảm dần với một box thật cùng lớp, IoU tối thiểu 0,5. Đo ECE với 15 bin đồng độ rộng. Khớp Platt trên điểm dự đoán của val, rồi đo ECE và vẽ biểu đồ trên test.
- Lưu hệ số theo từng checkpoint trong hồ sơ thí nghiệm. Việc áp dụng hệ số vào trọng số Beta cần một phép kiểm định riêng trên dữ liệu đề xuất thực địa. [Kết quả và lệnh tái tạo](../../ai/experiments/bootstrap-ece-v1.1/README.md)

## Các phương án đã xem xét

| Phương án | Đánh đổi |
| --- | --- |
| Báo mAP toàn tập | Dễ tái tạo. Thiếu khoảng bất định và biến động của hiệu số giữa hai mô hình trên cùng ảnh. |
| Bootstrap riêng từng mô hình | Có khoảng bất định từng mAP. Bỏ qua sự phụ thuộc của hai dự đoán trên cùng ảnh khi so sánh cặp. |
| Bootstrap ghép cặp và hiệu chỉnh ngoại tuyến | Dùng lại đúng tập ảnh cho mỗi hiệu số, đo trực tiếp độ tin cậy của từng mô hình. Cần dự đoán val và CPU cho mỗi lượt. |

## Hệ quả

- Khoảng tin cậy mô tả biến động giữa các mẫu ảnh của VN82 v1.1 với các checkpoint đã cố định. Dữ liệu có thể chứa nhiều khung hình cùng cảnh và mỗi checkpoint có một seed huấn luyện. Khoảng bootstrap theo ảnh có thể hẹp khi các khung hình tương quan.
- ECE mô tả xác suất một phát hiện đã xuất là đúng lớp và đủ IoU. Trọng số Beta cần đại diện cho độ tin cậy của đề xuất sau tracker và gom cụm. Dữ liệu cảnh thực địa cần có phiên bản mô hình, nguồn đề xuất và kết quả kiểm duyệt để kiểm tra giá trị của hiệu chỉnh trong luồng này.
- Nghiệm thu NFR-05 dùng mAP@0.5 toàn tập. NFR-06 dùng recall biển cấm trên điện thoại trước tracker và trên video thực địa có tracker. [Đặc tả mục 9](../02-dac-ta-yeu-cau.md#9-yêu-cầu-phi-chức-năng)
