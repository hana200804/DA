# Nghiệm thu toàn hệ thống trên laptop · 03/12/2026

Kiểm thử tự động tại `origin/main` commit `5e263a5`. Kiểm thử tích hợp qua gateway
`127.0.0.1:8080` của stack local `signa-full-local` đang chạy, Mailpit cổng `8025`
và dịch vụ nhận diện trên cầu Docker `172.17.0.1:18000`. Laptop dùng Intel Core i5-11400H, 16 GB RAM và
nhận diện trên CPU. Swap và AVD đã tắt. Các bộ test chạy tuần tự. Ngưỡng 2 GiB tính theo cột `available`
của `free -m`.

## Bộ test tự động

| Bộ test | Kết quả | Số ca |
| --- | --- | --- |
| AI — pytest, PyTorch CPU | Đạt | 329 đạt, 0 lỗi, 2 cảnh báo từ Albumentations |
| Backend — Gradle `test` và `integrationTest` | Đạt | 710 unit và kiến trúc, 119 tích hợp qua Testcontainers, 0 lỗi, 0 bỏ qua |
| Web quản trị — `npm test` | Đạt | 58 đạt, 0 lỗi |
| Web quản trị — `npm run test:ct` | Đạt | 4 đạt, 0 lỗi |
| Web quản trị — Playwright `--workers=1` | Đạt | 6 đạt, 0 lỗi, dùng phản hồi API giả lập của bộ test |
| Mobile — unit và lint | Theo hồ sơ Android | Bỏ qua lượt chạy lại theo yêu cầu. [Hồ sơ spec N](2026-12-03-android-may-ao.md) |

Repo backend dùng Gradle, nên chạy `spotlessCheck test integrationTest
jacocoTestReport` theo lệnh CI thay cho Maven. RAM khả dụng trước backend là
2.819 MiB, trước Playwright tự động là 3.455 MiB và trước Playwright qua gateway
thật là 3.475 MiB.

## Luồng M6 qua gateway

| Bước | Kết quả | Quan sát |
| --- | --- | --- |
| Đăng ký và đăng nhập | Đạt | Tài khoản thử nhận HTTP `201` khi đăng ký và `200` khi đăng nhập |
| Nhận diện ảnh VN82 | Đạt | Cùng ảnh `vts_002712.png` chuyển JPEG, cả ba trả `200` và có phát hiện. YOLOv5 122 ms (`other_indication`, `P.130`), YOLOv8 135 ms (`R.303`), DETR 538 ms (`other_indication`). Thời gian lấy từ `inferenceMs` |
| Gửi đề xuất | Đạt | Ba tài khoản gửi `R.303` ở cùng vị trí thử, cả ba trả `201` |
| Redis Stream gom cụm | Đạt | Ba đề xuất `GROUPED` vào cùng hồ sơ `PENDING`, ba người gửi riêng, điểm 86,26%, gợi ý `APPROVE`. Nhóm `clustering` có một consumer, `pending=0`, `lag=0` |
| Moderator duyệt | Đạt | Playwright đăng nhập web thật, mở đúng hồ sơ, xác nhận duyệt và nhận `204` |
| Biển lên bản đồ | Đạt | `GET /api/v1/signs` nhận `200` cùng biển `APPROVED` trong bbox thử |
| Đánh giá không đúng | Đạt | Ba tài khoản khác gửi `DENY`, mỗi lượt `204`. Biển chuyển `UNDER_REVIEW` ở lượt 3, điểm còn 59,49% |
| Gửi và xử lý báo cáo | Đạt | Báo cáo đính ảnh trả `201`, moderator xử lý bằng `dismiss` trả `204`, người gửi thấy `DISMISSED` |
| Lịch sử xử lý | Đạt | Audit có `SIGN/CREATED`, `SIGN/APPROVED`, `SIGN/MARKED_UNDER_REVIEW`, `REPORT/DISMISSED`. Playwright thấy dòng phê duyệt trên web |

## FR-13 và bảo mật laptop

Lấy OTP của tài khoản thử từ Mailpit và đặt lại mật khẩu, nhận `204`. Hai phiên cũ
đều trả `401`, mật khẩu cũ trả `401` và mật khẩu mới đăng nhập được.

| Mục §7 | Kết quả | Quan sát |
| --- | --- | --- |
| Thiếu token, token sai, token thu hồi | Đạt | 93/93 phản hồi `401`, gồm ba trạng thái token trên 31 endpoint cần đăng nhập |
| Ma trận UT-B11 | Đạt | 22 endpoint quản trị trong OpenAPI × ba vai trò, 66/66 khớp. Ca ghi dùng payload sai để kiểm tra quyền tới lớp xác thực đầu vào |
| IDOR trên đề xuất và báo cáo | Đạt | Chủ sở hữu thấy dữ liệu thử. Tài khoản khác không đọc được khi truyền ID hoặc thử đường dẫn theo ID |
| Xác thực đầu vào và ảnh | Đạt | Sai kiểu, chuỗi quá dài và bbox ngoài miền đều trả `400`. Multipart JPEG giả trả `415` |
| Giới hạn tần suất | Đạt | Đăng nhập sai 10 lượt trước khi lượt 11 trả `429`. Gửi OTP lượt 4 trả `429`. Nhận diện có phiên lượt 11 và khách lượt 31 trả `429`. Phản hồi có `Retry-After` |
| OTP, phản hồi và thu hồi | Đạt | Email tồn tại và không tồn tại cùng `202`, thân phản hồi rỗng. Redis xoá khóa sau lần sai thứ 5 hoặc khi dùng thành công. OTP còn TTL 550 giây ở lần đọc đầu. Sau khoảng 10 phút khóa tự hết hạn, Redis báo `TTL=-2` và mã cũ trả `422` |
| BCrypt và log container | Đạt | 17/17 tài khoản thử lưu hash dạng BCrypt. Quét log 7 container trong thời gian thử bằng giá trị thông tin xác thực đã biết và mẫu Bearer hoặc trường JSON. Có 0 lần khớp |
| MinIO yêu cầu chữ ký | Đạt | Tệp kiểm thử trong cả `sign-crops` và `report-photos` đọc được với URL ký (`200`). Bỏ chữ ký trả `403` qua gateway và tại MinIO local |
| Cổng nội bộ | Đạt trên cấu hình laptop | Đối chiếu `ss -ltnp`, bind Compose và interface của laptop ở bảng dưới |
| CI quét bí mật trên mỗi PR | Đã sửa và merge | Workflow backend ban đầu chỉ nhận PR chạm backend hoặc infra. [PR #90](https://github.com/hana200804/DA/pull/90) |

| Dịch vụ | Bind quan sát | Mở ra mạng Wi-Fi của laptop |
| --- | --- | --- |
| MySQL | `127.0.0.1:3306` theo Compose | Không |
| Redis | `127.0.0.1:6379` theo Compose | Không |
| MinIO | `127.0.0.1:9000` và `:9001` theo Compose | Không |
| AI | `172.17.0.1:18000` trên `docker0` theo cấu hình host-AI local | Không bind Wi-Fi |

Gateway có bind Wi-Fi riêng ở cổng 8080 do cấu hình demo local. Kết luận về cổng
nội bộ dựa trên bind và phép kết nối tới địa chỉ Wi-Fi của laptop. Năm cổng nội bộ đều từ chối kết nối qua địa chỉ này.

## Số đo k6 trên laptop

k6 v2.4.0 từ bản nhị phân Linux chính thức, đã kiểm SHA-256, cài trong
`~/.local/bin`. Bản đồ và đề xuất gọi gateway. Nhận diện gọi thẳng API nội bộ
theo README của bộ tải. Các phép đo chỉ tham khảo, nghiệm thu hiệu năng server
vẫn **chờ Q7**.

| Kịch bản | p95 | Lỗi và quá tải | Đối chiếu chỉ tiêu |
| --- | ---: | --- | --- |
| Bản đồ, 50 VU, 500 biển | 132,32 ms | 0/35.906 lỗi | Dưới mốc NFR-03 (< 300 ms) |
| Đề xuất, tăng 5 → 20 → 50/giây | 13,45 ms | 0/4.424 lỗi, 0 lượt bị bỏ | 4.424/4.424 trả `201`, đạt tải đặt 50/giây ở chặng cuối theo NFR-04 |
| YOLOv5, 2 yêu cầu/giây | 417,75 ms | 0/121 lỗi, 0 `503` | Dưới mốc 1.000 ms của NFR-02 |
| YOLOv8, 2 yêu cầu/giây | 479,04 ms | 0/121 lỗi, 0 `503` | Dưới mốc 1.000 ms của NFR-02 |
| DETR, 2 yêu cầu/giây | 4.953,35 ms | 0 lỗi ngoài hợp đồng, 50/121 (`41,32%`) trả `503` kèm `Retry-After: 1` | Vượt mốc 3.000 ms của NFR-02 trên laptop. [Issue #91](https://github.com/hana200804/DA/issues/91) |

Đề xuất có trung bình 36,79 lượt/giây tính cả đoạn tăng tải. MySQL ghi
1.500 lượt trong một khoảng 30 giây ở chặng 50/giây. Sau tải, cả 4.424 đề xuất là
`GROUPED`, 0 `RECEIVED`, Redis `pending=0` và `lag=0`. p95 nhận diện chỉ tính
HTTP `200`. Ba mô hình có tổng cộng 50/363 phản hồi `503` đúng hợp đồng hàng chờ
(13,77%), tập trung ở DETR, và 0 lượt bị bỏ. RAM khả dụng lần lượt trước bản đồ,
đề xuất và nhận diện là 3.472, 2.993 và 3.038 MiB.

## Dữ liệu thử đã dọn ngày 03/12

Tiền tố của lượt chạy là `e2e-o-1203-110715-` cho email, tên hiển thị và nội dung
thử. Vùng thử M6 ở `20.84571, 105.77431` (vĩ độ, kinh độ). Kịch bản bản đồ dùng
500 biển thử ở `20.87950, 105.79000`, trong bbox `105.78,20.8695,105.80,20.8895`.
Đề xuất tải dùng điểm riêng `20.90111, 105.77921`. Chỉ thay toạ độ trong một bản
sao local của `submissions.js`.

Dữ liệu của lượt này đã được dọn trong đợt dọn dữ liệu thử ngày 03/12. Kiểm
tra sau đợt dọn xác nhận không còn tài khoản theo tiền tố của lượt và không
còn biển M6. Bản sao lưu local của đợt dọn nằm trong
`~/.local/state/signa-full-local/backup/`.

## Lỗi còn mở

- [Issue #91](https://github.com/hana200804/DA/issues/91) ghi nhận DETR vượt mốc
  p95 trên laptop và cần chạy lại trên cấu hình server Q7.
- Hiệu năng và nghiệm thu thiết bị thật tiếp tục chờ Q7. Kết quả riêng của AVD
  nằm trong [hồ sơ Android](2026-12-03-android-may-ao.md).
