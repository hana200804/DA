# Nghiệm thu web quản trị trên Windows với volume mới · 05/12/2026

Nghiệm thu tại commit `1e2a84e` trên Windows, chạy Docker Compose trực tiếp từ
`C:\DA`. Chromium mở web qua gateway `http://127.0.0.1:18081` của project
`signa-win-lf-check`, dùng backend, MySQL, Redis, MinIO và FastAPI thật. Các thao
tác ghi dùng tài khoản và hồ sơ thử riêng trong project này.
[Cách dựng lại stack](../../infra/windows-volume-moi.md).

## Khởi tạo và trạng thái ban đầu

- `backend/gradlew` và `infra/mysql/init/01-users.sh` dùng LF. Docker build
  backend thành công trực tiếp từ Windows. MySQL chạy `01-users.sh` trên volume
  mới và Flyway áp đủ 12 migration, đến `v112`.
- Gateway trả HTTP `200` cho readiness và danh sách mô hình. Danh mục công khai
  có 46 loại biển được nạp từ `ai/data/labels.yaml`. MySQL có một tài khoản quản
  trị ban đầu, 0 biển, 0 đề xuất và 0 báo cáo. Lịch sử đã có 52 bản ghi khởi tạo.
- Hàng đợi, báo cáo và bản đồ hiển thị trạng thái trống. Thống kê hiện 0 đề xuất,
  0 biển được duyệt và 0 biển bị từ chối. Khi chưa có quyết định, tỉ lệ và thời
  gian xử lý hiển thị `—`. Bản đồ mật độ báo chưa có dữ liệu.

## Kết quả FR-30 đến FR-38

| Yêu cầu | Kết quả trên stack mới |
| --- | --- |
| FR-30 · Đăng nhập và phân quyền | Đạt. `ADMIN` và `MODERATOR` đăng nhập web được. `USER` bị từ chối và nhận `403` từ API hàng đợi. API quản lý danh mục và tài khoản trả `403` với `MODERATOR`. |
| FR-31 · Phê duyệt | Đạt. Tạo đề xuất qua API, đợi worker gom vào hồ sơ, mở ảnh đại diện trên web và duyệt. Đề xuất chuyển `ACCEPTED`. Thử thêm sửa rồi duyệt, từ chối có lý do và sửa rồi giữ biển đang rà soát. Phiên xử lý thứ hai nhận `409` khi hồ sơ đã được duyệt. |
| FR-32 · Xử lý báo cáo | Đạt. Các báo cáo của cùng một biển xuất hiện chung, ảnh đính kèm mở được. Đã thử chấp nhận để sửa, chấp nhận để gỡ và từ chối có lý do. Lịch sử có sự kiện tương ứng. |
| FR-33 · Quản lý biển trên bản đồ | Đạt. Tạo ghim, đổi mã, tọa độ và hướng, rồi gỡ biển với lý do. API công khai trả `404` cho biển đã gỡ. Lịch sử ghi `CREATED`, `EDITED` và `REMOVED`. |
| FR-34 · Lịch sử xử lý | Đạt. Lọc theo biển, ID người thực hiện, hành động và khoảng ngày tìm được bản ghi phê duyệt vừa tạo. |
| FR-35 · Danh mục | Đạt. Thêm, sửa nhóm và loại chỉ nhập tay, đổi tốc độ từ 35 sang 40 km/h, tải ảnh và ngừng sử dụng. Ảnh trả HTTP `200`. Loại đã ngừng vẫn hiện trong danh mục quản trị và rời danh mục công khai. |
| FR-36 · Quản lý người dùng | Đạt. Tìm email viết hoa, đổi vai trò, khóa và mở khóa tài khoản thử. Phiên cũ bị thu hồi, tài khoản đăng nhập lại được sau khi mở khóa. API chặn tự hạ vai trò và tự khóa. |
| FR-37 · So sánh mô hình | Đạt. Cả ba mô hình nhận diện `P.130` trên hai ảnh JPEG dọc có EXIF Orientation 6. Web vẽ khung theo tọa độ API và hiển thị điểm đánh giá từ thẻ mô hình thật. |
| FR-38 · Thống kê | Đạt. Sau các ca thử, API trả 4 đề xuất, 1 biển duyệt, 1 biển từ chối, 2 mẫu tính thời gian và 1 biển trong độ phủ. Tổng theo nhóm bằng tổng theo ô mật độ. Đổi sang ngày không có đề xuất vẫn giữ nguyên độ phủ. |

## Đối chiếu khung FR-37

Dùng ảnh thử [vts_002564.png](../../mobile/app/src/test/resources/vision/vts_002564.png)
chứa biển `P.130` để tạo hai JPEG dọc có EXIF và hai PNG đối chứng đã xoay sẵn.
Đối chiếu tọa độ từ API và khung vẽ trong Chromium ở kích thước hiển thị gốc.

| Kích thước sau khi xoay | YOLOv5s v1.0 | YOLOv8s 960-syn v1.2 | DETR-R50 v1.0 |
| --- | ---: | ---: | ---: |
| 511 × 640 | 0 px | 0 px | 0 px |
| 1.278 × 1.600 | 0,037 px | 0,045 px | 0,073 px |

Bảng ghi sai khác lớn nhất giữa các giá trị `x`, `y`, `width`, `height` của khung
JPEG và khung PNG đối chứng. DETR vẽ khung lệch trái nhẹ so với YOLO trên cả hai
định dạng. Sai khác giữa mô hình có từ tọa độ dự đoán của API. Trong các ảnh đã
thử, EXIF không làm phát sinh lệch khung có thể quan sát được.

## Tách dữ liệu của hai stack

Stack đang dùng ở cổng `18080` giữ volume `signa-vm-cd65b15a_mysql-data`. Stack
`18081` dùng `signa-win-lf-check_mysql-data`. Số bản ghi của stack `18080` khớp
trước và sau nghiệm thu, gồm 11 biển, 9 đề xuất, 9 báo cáo, 19 tài khoản và
132 bản ghi lịch sử. Hồ sơ thử của lượt này chỉ nằm ở stack `18081`.
