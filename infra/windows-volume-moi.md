# Dựng Signa với volume mới trên Windows

Quy trình này dựng backend, web quản trị, nhận diện, MySQL, Redis, MinIO,
Mailpit và gateway vào một project Compose riêng. Ví dụ dùng cổng `18081` và
giữ các cổng hạ tầng trong mạng Docker. Xem
[kết quả nghiệm thu FR-30 đến FR-38](../docs/nghiem-thu/2026-12-05-web-windows-volume-moi.md).

## 1. Chuẩn bị mã nguồn, trọng số và cấu hình

Khởi động Docker Desktop ở chế độ Linux containers. Cần Docker Compose 2.24.4
trở lên, Git Bash và mã nguồn `main` trong `C:\DA`. Các lệnh dưới đây chạy từ
gốc repo, trừ khi ghi rõ cách khác.

Trong Git Bash, kiểm tra xuống dòng của hai script Linux.

```bash
git status --short -- backend/gradlew infra/mysql/init/01-users.sh
git ls-files --eol -- backend/gradlew infra/mysql/init/01-users.sh
```

Cột thư mục làm việc cần là `w/lf`. Nếu hai tệp sạch và có `w/crlf`, đổi CRLF
cuối dòng về LF rồi kiểm tra lại. Quy tắc LF đã có trong
[`.gitattributes`](../.gitattributes).

```bash
sed -i 's/\r$//' backend/gradlew infra/mysql/init/01-users.sh
git ls-files --eol -- backend/gradlew infra/mysql/init/01-users.sh
git diff --exit-code -- backend/gradlew infra/mysql/init/01-users.sh
```

Trong Git Bash, tải gói `models-v1.1` chính thức. Script kiểm tra SHA-256 của
gói, ba trọng số và ba thẻ mô hình rồi đặt chúng trong `ai/models/`.

```bash
bash ./ai/scripts/download_models.sh
```

Chuyển sang PowerShell. Nếu chưa có `infra/.env`, sao chép từ mẫu.

```powershell
Set-Location C:\DA
if (-not (Test-Path -LiteralPath 'infra/.env')) {
  Copy-Item -LiteralPath 'infra/.env.example' -Destination 'infra/.env'
}
```

Điền mật khẩu MySQL, thông tin MinIO và `SIGNA_BOOTSTRAP_ADMIN_EMAIL`,
`SIGNA_BOOTSTRAP_ADMIN_PASSWORD` trong `infra/.env`. Trên MySQL mới, backend
tạo tài khoản quản trị ban đầu từ hai biến này. Giữ tệp ngoài Git. Dùng đường
dẫn mặc định `ai/models/` hoặc đặt `SIGNA_RECOGNITION_MODELS_DIR` trỏ đến thư
mục chứa đúng ba mô hình. [Cấu hình Compose](README.md#cấu-hình).

## 2. Dựng project Compose riêng

Chọn một tên chưa dùng và một cổng chưa có chương trình lắng nghe. Ví dụ sau
kiểm tra cả container và volume trước khi tạo `signa-win-lf-check`. Nếu tên
hoặc cổng đã có, đổi giá trị tương ứng và chạy lại đoạn lệnh. Mỗi tên project
tạo một bộ volume riêng cho MySQL, Redis và MinIO.

```powershell
$project = 'signa-win-lf-check'
$port = 18081
$existing = @(docker ps -aq --filter "label=com.docker.compose.project=$project")
$volumes = @(docker volume ls -q --filter "label=com.docker.compose.project=$project")
if ($existing.Count -or $volumes.Count) {
  throw 'Tên project đã được sử dụng. Hãy chọn tên khác.'
}
if (Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue) {
  throw 'Cổng đã được sử dụng. Hãy chọn cổng khác.'
}

$override = Join-Path $env:TEMP "$project-compose.yaml"
@"
services:
  mysql:
    ports: !reset []
  redis:
    ports: !reset []
  minio:
    ports: !reset []
  mailpit:
    ports: !reset []
  backend:
    environment:
      SIGNA_MINIO_PUBLIC_ENDPOINT: http://127.0.0.1:$port
  nginx:
    ports: !override ["127.0.0.1:${port}:80"]
"@ | Set-Content -LiteralPath $override -Encoding utf8

$composeArgs = @(
  '--env-file', 'infra/.env', '-p', $project,
  '-f', 'infra/compose.yaml', '-f', $override, '--profile', 'dev'
)
docker compose @composeArgs up -d --build
```

Profile `dev` dùng danh mục nạp từ `labels.yaml`. Các biển, đề xuất và báo cáo
sẽ có sau khi người dùng hoặc kiểm duyệt viên thực hiện nghiệp vụ. Project và
cổng riêng cho phép kiểm tra này chạy song song với stack đang dùng.

## 3. Kiểm tra trước khi trình diễn

Trong cùng phiên PowerShell, kiểm tra trạng thái và log của stack vừa dựng.

```powershell
docker compose @composeArgs ps -a
docker compose @composeArgs logs mysql migrate recognition --tail 80
Invoke-RestMethod "http://127.0.0.1:$port/actuator/health/readiness"
(Invoke-RestMethod "http://127.0.0.1:$port/api/v1/recognition/models").models |
  Select-Object modelName, modelVersion
```

- Log MySQL có dòng chạy `01-users.sh` và thông báo đã khởi tạo xong.
  Container `migrate` thoát với mã `0` sau khi Flyway áp migration.
- Readiness trả `UP`. API danh sách mô hình trả `yolov5`, `yolov8` và `detr`.
  Nếu API còn báo `503`, xem log `recognition` và kiểm tra thư mục trọng số,
  SHA-256 cùng thẻ mô hình.
- Mở <http://127.0.0.1:18081/> hoặc cổng đã chọn. Đăng nhập bằng tài khoản đã
  cấu hình. Kiểm tra danh mục có `P.130`, các hàng đợi trống và tổng đề xuất
  bằng 0. Để thử FR-37, tải một JPEG có biển nhìn rõ và xem đủ ba thẻ kết quả.

Để trình diễn luồng có dữ liệu, dùng tài khoản thử gửi đề xuất có ảnh cắt và tọa
độ, rồi duyệt trên web. Từ ghim đã duyệt, mở **Xem lịch sử biển** và đối chiếu
**Thống kê**. [Mô tả API gửi đề xuất](../docs/07-api.md#gửi-đề-xuất).

Sau buổi chạy, dùng `docker compose @composeArgs stop` để dừng project kiểm tra
và giữ dữ liệu đã tạo trong các volume riêng.
