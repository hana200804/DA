# Nghiệm thu Android với backend thật — 03/12/2026

APK debug từ `origin/main` tại `ad4f5c1`, với `USE_FAKE_BACKEND=false` và
`API_BASE_URL=http://10.0.2.2:8080/api/v1/`. Gateway local, ba mô hình nhận diện
ảnh trên server và hai AVD Android 13 x86_64. Các kết quả dưới đây áp dụng cho
những ca được mô tả. Ảnh gốc lưu cục bộ trong `.inbox/n-anh/` của lượt nghiệm thu.

## Bản đồ và định vị

- **Nền VietMap trống.** Style và sprite trả HTTP 200 bằng key đã cấu hình.
  Máy chủ tile từ chối yêu cầu ở cả Hà Nội và TP.HCM với HTTP 423
  (`Your request is limited`). Biểu tượng biển Signa vẫn vẽ được. Hướng dẫn
  bàn giao local đã ghi cách kiểm tra hạn mức và thay key có quyền tải tile.
- **Số biển khi mở app.** Viewport mặc định ở TP.HCM. Gateway trả HTTP 200
  với 0 biển tại bbox ban đầu, trong khi bbox Việt Nam trả 8 biển đã duyệt
  quanh Hà Nội trước khi tạo dữ liệu mới. Tìm Hoàn Kiếm rồi kéo tới vùng mẫu
  làm số biển tăng lên 2. Lọc nhóm Biển cấm làm số biển giảm còn 1.
  Trên AVD Google APIs, `Vị trí của tôi` đưa bản đồ về GPS Hà Nội và hiển thị 5 biển.
- **Định vị trên AOSP.** `adb emu geo fix 105.8113 21.019` nhận lệnh, nhưng
  `Signa_Local` dùng ảnh hệ thống AOSP thiếu Google Play services. Luồng
  Fused Location báo chưa lấy được vị trí. Dùng AVD bổ sung
  `Signa_Local_Google_APIs` để kiểm tra GPS.
- **Ảnh thực địa.** `SIGNA_MINIO_PUBLIC_ENDPOINT` local mặc định ký URL ảnh qua
  `localhost:8080`. Ảnh tải được trên laptop nhưng app báo lỗi. Chạy
  `adb reverse tcp:8080 tcp:8080` để chuyển tiếp cổng từ AVD, sau đó mở lại
  chi tiết và thấy ảnh cắt `P.130`. Cách cấu hình endpoint cho máy thật
  được ghi trong hướng dẫn bàn giao local.

## Kết quả

| Mã | Kết quả | Quan sát | Ảnh cục bộ |
| --- | --- | --- | --- |
| FR-01 | Đạt | Tạo tài khoản `e2e-*`, thấy xác nhận đăng ký rồi đăng nhập bằng tài khoản mới. | `fr01-*` |
| FR-02 | Đạt | Chọn cùng ảnh VN82 `vts_002712.png`. YOLOv8 trả `R.303`, YOLOv5 và DETR trả `other_indication`; cả ba có khung, độ tin cậy và thời gian xử lý. | `fr02-*` |
| FR-03 | Đạt với phát lại debug | Bật chế độ máy bay, xử lý 48 khung bằng LiteRT CPU, hiển thị `P.130` với độ tin cậy 89%. Số đo khoảng 4,9 FPS dùng để kiểm tra tích hợp trên AVD. | `fr03-*` |
| FR-04 | Đạt trên AVD Google APIs | Bật đóng góp, gửi `R.303` với GPS giả lập. Gateway trả HTTP 201. Web quản trị có hồ sơ **Chờ duyệt** tại `21.01900, 105.81130`. `Signa_Local` AOSP báo thiếu vị trí. | `fr04-*` |
| FR-05 | Đạt lớp biển, lỗi nền | Đổi viewport tải lại bbox qua gateway. Nền VietMap gặp HTTP 423. | `fr05-*` |
| FR-06 | Đạt | Lọc nhóm Biển cấm qua API, danh sách còn một biển `P.130` trong vùng. Bộ lọc được giữ khi mở lại app. | `fr06-*` |
| FR-07 | Đạt một phần | Mở chi tiết `P.130`, xem ảnh cắt sau khi chuyển tiếp cổng, mã, tên, nhóm, độ tin cậy và lượt đánh giá. Danh mục local thiếu mô tả cho mã thử. | `fr07-*` |
| FR-08 | Đạt tra cứu | Tắt mạng, tìm `P.123a`, lọc Biển cấm và mở chi tiết từ danh mục lưu trên máy. Mã thử chưa có mô tả. | `fr08-*` |
| FR-09 | Đạt | Trên biển thử `e2e-afe17b-speed`, đánh giá **Còn đúng** rồi đổi sang **Không đúng**. Lượt đánh giá được ghi đè, độ tin cậy lần lượt là 88% và 63%. | `fr09-*` |
| FR-10 | Đạt | Gửi báo cáo lý do **Khác** với mô tả `e2e-*` cho biển thử. Gateway trả HTTP 201 và mục Báo cáo của tôi hiện **Chờ xử lý**. | `fr10-*` |
| FR-11 | Đạt | Mục Đề xuất của tôi hiển thị `R.303` với trạng thái **Đang chờ duyệt**. | `fr11-*` |
| FR-12 | Đạt | Tắt Wi-Fi và bật chế độ máy bay trước khi gửi kết quả ảnh. Mục Đề xuất của tôi hiển thị **Đang chờ gửi**. Khi bật lại Wi-Fi, app tự gửi, gateway trả HTTP 201 và trạng thái chuyển sang **Đang chờ duyệt**. Web quản trị có hồ sơ tại `21.05100, 105.83000`. | `fr12-*` |
| FR-14 | Đạt | Tìm `Hoan Kiem`, chọn Phường Hoàn Kiếm và xác nhận gateway nhận bbox mới. Key bản đồ hiện có dùng được cho Autocomplete/Place. Phần tích hợp qua backend vẫn theo Q6. | `fr14-*` |

Hai hồ sơ `R.303` dùng tài khoản thử `e2e-*` và tiếp tục chờ duyệt. Lượt nghiệm
thu xác nhận luồng gửi đề xuất từ ảnh. Đọc GPS EXIF và ghim vị trí khi thiếu
GPS vẫn là việc mở của [M5](../09-hang-muc-cong-viec.md#m5--ứng-dụng-di-động).

## Còn chờ thiết bị thật

Chốt điện thoại tham chiếu theo Q7. Đo FPS camera (NFR-01), kiểm tra GPU
delegate và dự phòng CPU trên hai thiết bị khác phân khúc (NFR-12) và lấy
video thực địa để nghiệm thu recall với tracker (NFR-06).
