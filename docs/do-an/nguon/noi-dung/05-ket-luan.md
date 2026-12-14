#! KẾT LUẬN VÀ HƯỚNG PHÁT TRIỂN

## 1. Kết quả đạt được

Đồ án đã xây dựng hệ thống Signa hỗ trợ nhận diện và hiển thị biển báo giao thông trên bản đồ số, đáp ứng các yêu cầu bắt buộc của đề tài. Các kết quả chính gồm:

- **Về nghiên cứu mô hình (C1):** xây dựng bộ dữ liệu 46 lớp theo QCVN 41:2024 từ VN82 với cách chia chống rò rỉ theo nhóm cảnh; so sánh YOLOv5, YOLOv8 và DETR trên cùng dữ liệu, cùng bảng tăng cường và cùng một bộ chấm `pycocotools`. Kết quả cho thấy họ YOLO phù hợp hơn DETR gốc cho biển báo, nhất là biển nhỏ; tăng độ phân giải lên 960 và bổ sung dữ liệu tổng hợp cho lớp hiếm đưa mAP@0.5 trên test lên 84,90%. Khoảng tin cậy bootstrap theo ảnh cho thấy khoảng cách giữa YOLO và DETR-R50 là rõ rệt, còn YOLOv5s và YOLOv8s ở ảnh 640 chưa khác nhau có ý nghĩa trên test; phép đo ECE cho thấy hiệu chỉnh Platt giảm mạnh sai số độ tin cậy của DETR-R50.
- **Về nhận diện trên điện thoại (C2):** mô hình YOLOv8n TFLite FP16 6,2 MB đạt mAP@0.5 81,98% trên test, chạy không cần mạng cùng tracker bỏ phiếu đa khung sinh đúng một đề xuất cho mỗi biển.
- **Về phê duyệt có trợ giúp (C3):** thiết kế và cài đặt thuật toán gom cụm đề xuất tuần tự qua Redis Stream, điểm tin cậy dựa trên kỳ vọng hậu nghiệm Beta với tiên nghiệm Jeffreys, quy tắc gợi ý và rà soát lại. Thuật toán chỉ gợi ý; kiểm duyệt viên quyết định và mọi thay đổi được ghi lịch sử trong cùng giao dịch.
- **Về hệ thống (C4):** hoàn thiện ứng dụng Android, backend Spring Boot chia năm module, dịch vụ nhận diện phục vụ ba mô hình và web quản trị 11 trang, triển khai bằng Docker Compose. Hệ thống đạt 1.226 ca kiểm thử tự động, luồng nghiệp vụ đầu–cuối và các ca kiểm thử bảo mật.

Dữ liệu được lưu đúng các nhóm đề tài yêu cầu: MySQL lưu người dùng, phân quyền, loại biển, thông tin biển, biển báo thời gian thực, đánh giá, báo cáo và lịch sử xử lý; Redis lưu dữ liệu tạm; MinIO lưu ảnh biển báo.

## 2. Hạn chế

- Mô hình server đạt mAP@0.5 84,90% trên test, **thiếu 0,10 điểm phần trăm** so với mốc 85%, dù mốc này nằm trong khoảng tin cậy 95% (82,95–86,75%).
- Các chỉ tiêu cần thiết bị và server tham chiếu (FPS trên điện thoại, thời gian nhận diện qua HTTP) mới đo tham khảo trên laptop và máy ảo. DETR chạy trên CPU chưa đáp ứng mốc 3 giây ở tải 2 yêu cầu/giây.
- Mapillary v1 gồm 500 ảnh đường phố tại 12 quận Hà Nội, khoảng 82% ban ngày, theo CC BY-SA 4.0; tập đang chờ gán nhãn chuẩn (ước tính 22–34 giờ-người), chưa có kết quả chấm. Tập ảnh tĩnh không thay thế video thực địa cho NFR-01 và NFR-06.
- Chưa có tập thực địa (video có GPS và nhãn chuẩn), nên chưa đo được recall sau tracker, độ chính xác của bản đồ và mức giảm công kiểm duyệt (mục tiêu G4).
- Mỗi cấu hình mô hình chỉ chạy một seed, nên khoảng tin cậy mới phản ánh dao động theo ảnh, chưa phản ánh dao động giữa các lần huấn luyện; tập test cùng nguồn với tập train; dữ liệu chưa có thẻ điều kiện ngày, đêm, mưa.
- Gửi đề xuất từ ảnh thư viện chưa đọc được GPS trong EXIF và chưa cho ghim vị trí; giấy phép của bộ dữ liệu nguồn cần được xác nhận trước khi phát hành dữ liệu.

## 3. Hướng phát triển

- **Hoàn tất nghiệm thu:** chốt thiết bị và server tham chiếu để đo NFR-01, NFR-02, NFR-12; thu video thực địa để đánh giá chuỗi camera có tracker và hiệu quả phê duyệt có trợ giúp.
- **Dùng độ tin cậy đã hiệu chỉnh:** kiểm định hệ số Platt (mục 3.8.5) trên đề xuất thực địa có nhãn đã xác minh, trước hết với DETR-R50, rồi mới đưa vào thành phần p của trọng số đề xuất.
- **Cập nhật thời gian thực:** bản đồ và hàng đợi phê duyệt nhận thay đổi qua Server-Sent Events thay vì tải lại.
- **Mô hình điện thoại tốt hơn:** chưng cất tri thức từ mô hình server sang YOLO cỡ n, hoặc lượng tử hoá có huấn luyện để dùng được INT8.
- **Phát hiện biển bị gỡ:** dùng các lượt đi qua mà không thấy biển như bằng chứng phản đối trong mô hình Beta.
- **Mở rộng chức năng:** thông báo biển và cảnh báo vượt tốc độ bằng giọng nói, tải trước dữ liệu theo vùng, ứng dụng iOS, đọc chữ trên biển phụ.
