#! PHỤ LỤC {PL}

## Phụ lục A. Danh mục nhãn v1

@tab:pl-nhan liệt kê 46 lớp của danh mục nhãn v1, sinh từ tệp `ai/data/labels.yaml`. Các lớp `other_<nhóm>` gộp những mã có dưới 100 box trong tập train.

!tab pl-nhan | Danh mục 46 lớp biển báo của danh mục nhãn v1 | 1.2,3.2,8,3.6
| ID | Mã | Tên biển | Nhóm |
| --- | --- | --- | --- |
| 0 | `P.102` | Cấm đi ngược chiều | Biển cấm |
| 1 | `P.103a` | Cấm xe ô tô | Biển cấm |
| 2 | `P.103c` | Cấm xe ô tô rẽ trái | Biển cấm |
| 3 | `P.104` | Cấm xe máy | Biển cấm |
| 4 | `P.105` | Cấm xe ô tô và xe máy | Biển cấm |
| 5 | `P.106a` | Cấm xe ô tô tải | Biển cấm |
| 6 | `P.117` | Hạn chế chiều cao | Biển cấm |
| 7 | `P.123a` | Cấm rẽ trái | Biển cấm |
| 8 | `P.123b` | Cấm rẽ phải | Biển cấm |
| 9 | `P.124a` | Cấm quay đầu xe | Biển cấm |
| 10 | `P.124c` | Cấm rẽ trái và quay đầu xe | Biển cấm |
| 11 | `P.124d` | Cấm rẽ phải và quay đầu xe | Biển cấm |
| 12 | `P.127_40` | Tốc độ tối đa cho phép 40 km/h | Biển cấm |
| 13 | `P.127_50` | Tốc độ tối đa cho phép 50 km/h | Biển cấm |
| 14 | `P.127_60` | Tốc độ tối đa cho phép 60 km/h | Biển cấm |
| 15 | `P.127_80` | Tốc độ tối đa cho phép 80 km/h | Biển cấm |
| 16 | `P.130` | Cấm dừng xe và đỗ xe | Biển cấm |
| 17 | `P.131a` | Cấm đỗ xe | Biển cấm |
| 18 | `P.135` | Hết tất cả các lệnh cấm | Biển cấm |
| 19 | `P.137` | Cấm rẽ trái, rẽ phải | Biển cấm |
| 20 | `other_prohibitory` | Biển cấm khác | Biển cấm |
| 21 | `R.302a` | Hướng phải đi vòng chướng ngại vật sang phải | Biển hiệu lệnh |
| 22 | `R.303` | Nơi giao nhau chạy theo vòng xuyến | Biển hiệu lệnh |
| 23 | `R.415a` | Biển gộp làn đường theo phương tiện | Biển hiệu lệnh |
| 24 | `R.420` | Bắt đầu khu đông dân cư | Biển hiệu lệnh |
| 25 | `other_mandatory` | Biển hiệu lệnh khác | Biển hiệu lệnh |
| 26 | `W.201a` | Chỗ ngoặt nguy hiểm vòng bên trái | Biển nguy hiểm và cảnh báo |
| 27 | `W.201b` | Chỗ ngoặt nguy hiểm vòng bên phải | Biển nguy hiểm và cảnh báo |
| 28 | `W.202` | Nhiều chỗ ngoặt nguy hiểm liên tiếp | Biển nguy hiểm và cảnh báo |
| 29 | `W.203a` | Đường bị thu hẹp cả hai bên | Biển nguy hiểm và cảnh báo |
| 30 | `W.203c` | Đường bị thu hẹp về phía phải | Biển nguy hiểm và cảnh báo |
| 31 | `W.205` | Đường giao nhau | Biển nguy hiểm và cảnh báo |
| 32 | `W.207` | Giao nhau với đường không ưu tiên | Biển nguy hiểm và cảnh báo |
| 33 | `W.208` | Giao nhau với đường ưu tiên | Biển nguy hiểm và cảnh báo |
| 34 | `W.210` | Giao nhau với đường sắt có rào chắn | Biển nguy hiểm và cảnh báo |
| 35 | `W.220` | Dốc lên nguy hiểm | Biển nguy hiểm và cảnh báo |
| 36 | `W.224` | Đường người đi bộ cắt ngang | Biển nguy hiểm và cảnh báo |
| 37 | `W.225` | Trẻ em | Biển nguy hiểm và cảnh báo |
| 38 | `W.239b` | Chiều cao tĩnh không thực tế | Biển nguy hiểm và cảnh báo |
| 39 | `W.245a` | Đi chậm | Biển nguy hiểm và cảnh báo |
| 40 | `other_warning` | Biển cảnh báo khác | Biển nguy hiểm và cảnh báo |
| 41 | `I.407a` | Đường một chiều | Biển chỉ dẫn và biển khác |
| 42 | `I.409` | Chỗ quay xe | Biển chỉ dẫn và biển khác |
| 43 | `I.423` | Vị trí người đi bộ sang ngang | Biển chỉ dẫn và biển khác |
| 44 | `I.434a` | Bến xe buýt | Biển chỉ dẫn và biển khác |
| 45 | `other_indication` | Biển chỉ dẫn khác | Biển chỉ dẫn và biển khác |

## Phụ lục B. Ma trận truy vết yêu cầu

@tab:pl-truy-vet ánh xạ các yêu cầu bắt buộc của đề tài tới yêu cầu, thành phần hiện thực và bằng chứng kiểm thử.

!tab pl-truy-vet | Truy vết yêu cầu của đề tài tới hiện thực và kiểm thử | 4.4,2.8,4.4,4.4
| Yêu cầu của đề tài | Mã yêu cầu | Hiện thực | Bằng chứng |
| --- | --- | --- | --- |
| Nhận diện bằng YOLOv5, YOLOv8, DETR | AI-02, AI-03, FR-02, FR-24 | Dịch vụ nhận diện, Chương 3 | @tab:ket-qua-val, @tab:ket-qua-test; luồng M6 |
| Nhận diện trên điện thoại | FR-03, AI-05, NFR-07, NFR-08 | `vision` Android, TFLite | @tab:tflite; nghiệm thu Android |
| Tra cứu biển | FR-07, FR-08 | Màn hình Tra cứu, Room, `catalog` | Nghiệm thu Android FR-08 |
| Hiển thị biển trên bản đồ số | FR-05, FR-06, NFR-03 | Màn hình Bản đồ, `sign` (truy vấn không gian) | Nghiệm thu Android FR-05; k6 bản đồ |
| Đóng góp dữ liệu biển | FR-04, FR-12, FR-20, NFR-04 | Hàng đợi WorkManager, `POST /submissions`, clustering worker | Luồng M6; k6 đề xuất |
| Phê duyệt dữ liệu biển | FR-21, FR-25, FR-31 | `sign`, trang Phê duyệt | Nghiệm thu web FR-31, FR-25 |
| Quản lý dữ liệu biển | FR-32, FR-33, FR-35 | Trang Báo cáo, Bản đồ biển, Danh mục | Nghiệm thu web |
| Người dùng, tài khoản, phân quyền | FR-01, FR-13, FR-30, FR-36, NFR-10 | `identity` | Kiểm thử bảo mật mục 4.7.4 |
| Đánh giá, báo cáo | FR-09, FR-10, FR-22 | `sign`, màn hình chi tiết biển | Luồng M6 |
| Lịch sử cập nhật, xử lý | FR-23, FR-34, NFR-11 | `audit` | Kiểm thử tích hợp; luồng M6 |
| MySQL, Redis, MinIO | NFR-09 | Mục 2.7 | Kiểm thử tích hợp Testcontainers; kiểm tra bucket |

## Phụ lục C. Hướng dẫn cài đặt và chạy thử

Yêu cầu: Docker với Docker Compose 2.24.4 trở lên, Git, Bash; cấu hình đã nghiệm thu là laptop 16 GB RAM, nhận diện trên CPU. Các bước chạy từ thư mục gốc của kho mã nguồn:

1. Tải ba mô hình đã huấn luyện về `ai/models/` bằng `./ai/scripts/download_models.sh`. Script kiểm tra SHA-256 của từng tệp trọng số.
2. Tạo tệp cấu hình bằng `cp infra/.env.example infra/.env`, sau đó đổi các mật khẩu và khoá truy cập mẫu. Tạo bí mật OTP bằng `openssl rand -hex 32` và ghi vào `SIGNA_OTP_SECRET`. Đặt `SIGNA_BOOTSTRAP_ADMIN_EMAIL`, `SIGNA_BOOTSTRAP_ADMIN_PASSWORD` để tạo quản trị viên đầu tiên.
3. Khởi động toàn bộ hệ thống bằng `docker compose -f infra/compose.yaml --profile dev up -d --build`.
4. Kiểm tra trạng thái bằng `docker compose -f infra/compose.yaml ps`; dịch vụ nhận diện sẵn sàng khi `/healthz` trả 200.
5. Mở web quản trị tại `http://localhost:8080` và đăng nhập bằng tài khoản quản trị vừa tạo.
6. Với ứng dụng Android, mở thư mục `mobile/` bằng Android Studio, đặt `API_BASE_URL` trỏ tới gateway (máy ảo dùng `http://10.0.2.2:8080/api/v1/`) và khoá VietMap, rồi chạy trên thiết bị Android 8.0 trở lên.

Cờ `SIGNA_CLUSTERING_AUTO_APPROVE=true` trong `infra/.env` bật tự duyệt (mặc định tắt). Mã nguồn, tài liệu thiết kế, chín ADR và hồ sơ thí nghiệm đầy đủ nằm trong kho mã nguồn của dự án.
