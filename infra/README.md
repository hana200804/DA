# Triển khai Signa với Docker Compose

Dùng Docker Compose 2.24.4 trở lên và BuildKit. Chạy các lệnh sau từ gốc repo.

## Chạy nhanh sau khi clone

Từ gốc repo, dùng Bash (Git Bash trên Windows) để tải ba mô hình về `ai/models/`
và tạo cấu hình local.

```sh
./ai/scripts/download_models.sh
cp infra/.env.example infra/.env
```

Đổi các mật khẩu và khoá truy cập mẫu trong `infra/.env`. Tạo bí mật bằng
`openssl rand -hex 32` và lưu vào `SIGNA_OTP_SECRET` để backend khởi động. Đặt
`SIGNA_BOOTSTRAP_ADMIN_EMAIL` và `SIGNA_BOOTSTRAP_ADMIN_PASSWORD` nếu cần tạo
quản trị viên đầu tiên. Giữ `infra/.env` ngoài Git.

```sh
docker compose -f infra/compose.yaml --profile dev up -d --build
```

Mở `http://localhost:8080`. Xem [HTTP local](#http-local) để kiểm tra gateway
và các dịch vụ.

## Nạp biển Hà Nội

Sau khi backend và danh mục đã chạy, dùng [bộ nhập 44 biển Hà Nội](../data/map/hanoi/README.md)
để kiểm tra CSV rồi nạp qua API của VPS. Chạy từ máy cá nhân bằng PowerShell;
script hỏi tài khoản quản trị của backend đích và giữ nhật ký riêng theo URL API.

## Cấu hình

Máy chạy Compose, kể cả demo, cần có `ai/data/labels.yaml` từ repo. Compose
mount tệp ở chế độ chỉ đọc và yêu cầu tệp đã tồn tại. Mặc định khi khởi
động, backend đồng bộ khi MySQL chưa có phiên bản nhãn hoặc tệp mới hơn.
Cùng phiên bản, backend thêm nhóm và loại còn thiếu, giữ các chỉnh sửa
của quản trị viên. Tệp cũ hơn được bỏ qua với một cảnh báo. Đặt
`SIGNA_CATALOG_IMPORT_ON_STARTUP=false` để tắt. Khi triển khai nhiều
bản sao backend, chỉ bật nạp trên một bản sao.

Compose mặc định bật worker gom cụm cho backend ở các profile `app`, `dev`
và `demo`. Đặt `SIGNA_CLUSTERING_WORKER_ENABLED=false` trong `infra/.env`
để tắt. Chỉ bật worker trên một bản sao backend trong mỗi môi trường theo
[ADR-0007](../docs/adr/0007-gom-cum-tuan-tu-qua-redis-stream.md). Tự duyệt
vẫn mặc định tắt. Đặt `SIGNA_CLUSTERING_AUTO_APPROVE=true` trong
`infra/.env` để bật rồi tạo lại container backend.

Khi khởi tạo volume MySQL, script dùng `SIGNA_DB_MIGRATOR_USER` và
`SIGNA_DB_APP_USER` cùng với các mật khẩu tương ứng. Hai tên phải khác nhau,
khác `root` và có 1–32 ký tự trong tập `A–Z`, `a–z`, `0–9`, `_`, `.`, `-`.
Với volume đã tạo, cần đổi tài khoản trong MySQL trước khi đổi cấu hình kết nối.

Mặc định Compose dùng checkpoint và thẻ mô hình trong `ai/models/`. Script
tải từng thẻ mô hình cập nhật từ Release `models-v1.1` và kiểm SHA-256 theo
manifest trong repo. Nếu trọng số đã khớp, script chỉ tải thẻ mô hình. Để dùng
thư mục khác, truyền đường dẫn cho `./ai/scripts/download_models.sh` và đặt
`SIGNA_RECOGNITION_MODELS_DIR` trong `infra/.env` trỏ tới thư mục đó.
Đường dẫn tương đối tính từ `infra/`. Compose mount thư mục ở chế độ chỉ
đọc. Checkpoint chỉ lưu ngoài Git và ngoài image.

| Thư mục con | Tệp bắt buộc |
| --- | --- |
| `yolov5s/` | `best.pt`, `model_card.json` |
| `yolov8s-960-syn/` | `best.pt`, `model_card.json` |
| `detr-r50/` | `best.pt`, `model_card.json` |

Ảnh nhận diện dùng PyTorch CPU và chạy một tiến trình Uvicorn. Backend
khởi động khi container nhận diện đã chạy. Healthcheck `/healthz` đạt khi
cả ba mô hình đã nạp xong. Dùng `docker compose -f infra/compose.yaml logs recognition`
để xem lỗi nạp và `docker compose -f infra/compose.yaml ps` để xem trạng thái.

## HTTP local

```sh
docker compose -f infra/compose.yaml --profile dev up -d --build
```

Mở `http://localhost:8080`. Gateway chuyển `/api/v1/`, `/actuator/health` và
`/actuator/health/readiness` tới backend. Các đường dẫn Actuator còn lại
trả `404`. Gateway chuyển
`/icons/` tới bucket công khai `sign-icons`, các URL ký của
`sign-crops` và `report-photos` tới MinIO, và các đường dẫn còn lại tới web quản trị.
MinIO xác thực chữ ký và thời hạn của ảnh riêng tư.

Nếu cần MySQL, Redis hoặc MinIO trên host khi chạy các thành phần riêng,
có thể chỉ dựng ba dịch vụ này. Các cổng của chúng chỉ bind `127.0.0.1`.

```sh
docker compose -f infra/compose.yaml up -d mysql redis minio
```

| Dịch vụ | Cổng trên host ở môi trường dev |
| --- | --- |
| MySQL | 3306 |
| Redis | 6379 |
| MinIO | 9000, console 9001 |

Có thể dùng profile `app` như tên tương đương với `dev` để chạy cả hệ thống.
Profile `migrate` dành cho lệnh Flyway chạy một lần. Dịch vụ nhận diện
nằm trong mạng Docker riêng cùng backend và chỉ nghe cổng 8000 trong mạng đó.

### Kiểm tra nhanh backend

Đặt `SIGNA_BOOTSTRAP_ADMIN_EMAIL` và `SIGNA_BOOTSTRAP_ADMIN_PASSWORD` trong
`infra/.env` trước khi dựng stack dev để có tài khoản quản trị cho smoke test.

Khi thiếu checkpoint, lưu cấu hình sau vào một tệp tạm ngoài repo để chạy
dev mà không build dịch vụ nhận diện.

```yaml
services:
  backend:
    depends_on:
      recognition:
        required: false
  recognition:
    profiles: !override [recognition]
```

```sh
docker compose -f infra/compose.yaml -f /tmp/signa-no-recognition.yaml --profile dev up -d --build
docker compose -f infra/compose.yaml -f /tmp/signa-no-recognition.yaml --profile dev ps -a migrate
```

Chờ `migrate` thoát mã 0 và backend báo `UP` tại
`http://localhost:8080/actuator/health/readiness`. Script cần Bash, curl, jq,
Python 3 và dùng gateway `http://localhost:8080` theo mặc định. Truyền đúng
hai biến bootstrap đã có giá trị cuối qua môi trường của script. Có thể nhập
chúng trong Bash để mật khẩu không xuất hiện khi gõ hoặc trong lịch sử lệnh.

```bash
(
  IFS= read -r -p 'Email quản trị: ' SIGNA_BOOTSTRAP_ADMIN_EMAIL
  IFS= read -rs -p 'Mật khẩu quản trị: ' SIGNA_BOOTSTRAP_ADMIN_PASSWORD
  printf '\n'
  export SIGNA_BOOTSTRAP_ADMIN_EMAIL SIGNA_BOOTSTRAP_ADMIN_PASSWORD
  ./infra/smoke-test.sh
)
```

Script tạo hai tài khoản và một biển đã duyệt trong dữ liệu dev. Nếu cặp
đề xuất không được gom cụm, script có thể gửi cặp mới ở vị trí khác.
Nếu chạy cùng dịch vụ nhận diện, đặt `SIGNA_SMOKE_EXPECT_RECOGNITION_UNAVAILABLE=false`
để bỏ qua phép thử phản hồi `503`.

## Demo HTTPS

Đặt `fullchain.pem` và `privkey.pem` trong `infra/certs/`. Tên miền hoặc
địa chỉ IP trên chứng chỉ phải khớp origin HTTPS mà điện thoại và trình
duyệt dùng. Đặt `SIGNA_DEMO_PUBLIC_ORIGIN` trong `infra/.env` thành
origin đó để backend ký URL ảnh. Giữ khoá TLS ngoài Git.

```sh
docker compose -f infra/compose.yaml -f infra/compose.demo.yaml --profile demo up -d --build
```

Override demo gỡ các cổng hạ tầng trên host và thay cổng HTTP bằng HTTPS
trên cổng 443. Bản demo cấp tối đa 6,5 GiB RAM cho các dịch vụ chạy lâu
dài trên máy tham chiếu 4 vCPU, 8 GB RAM. Các dịch vụ này tự khởi động lại
theo `unless-stopped`. Flyway chạy một lần và thoát trước khi backend chạy.

Xem [kịch bản k6](../backend/src/test/k6/README.md) để kiểm thử sau khi
nạp dữ liệu mẫu và khi nhận diện đã sẵn sàng.

## HTTPS tạm thời qua Cloudflare Tunnel

Quick Tunnel cấp origin HTTPS tạm và chuyển tiếp tới gateway
`http://127.0.0.1:8080`. Ghép `infra/compose.tunnel.yaml` sau các cấu hình
Compose local. Override này chỉ publish listener tunnel qua loopback host.
Đặt `SIGNA_PUBLIC_BASE_URL` thành origin HTTPS hiện tại, bỏ dấu `/` ở cuối.
Web gọi API cùng origin. Backend dùng origin này cho CORS và để ký URL ảnh
MinIO qua gateway. Các dịch vụ nội bộ chỉ nghe trong Docker hoặc trên host
local.

Đặt `SIGNA_TUNNEL_NGINX_DIR` thành thư mục chứa hai tệp cấu hình nginx.
`peer.conf` chứa `set_real_ip_from <IP peer Docker>;` và `peer.map` chứa
`<IP peer Docker> 1;`. Dùng đúng IP gateway của mạng Compose chuyển tiếp
kết nối từ cổng loopback vào container, ví dụ `172.18.0.1`.
Nginx đọc `CF-Connecting-IP` trên listener này từ đúng peer đã cấu hình.
HTTPS tại Cloudflare được nhận biết qua `X-Forwarded-Proto` trên cùng kết
nối tin cậy. Chế độ HTTPS trực tiếp dựa vào TLS của nginx.

Mỗi lần tạo tunnel mới, cập nhật origin và build lại APK bằng
`-Psigna.apiBaseUrl=https://<host>/api/v1/ -Psigna.useFakeBackend=false`.
Khi dừng tunnel, chạy lại bộ cấu hình Compose local gốc để phục hồi listener
và địa chỉ ảnh local.

## Email OTP

Đăng ký tạo tài khoản hoạt động ngay. Email chỉ dùng cho quên mật khẩu và
gửi lại OTP. Mailpit là mặc định local và chỉ nhận thư trong máy chạy
Signa.

Để gửi thư qua Gmail, đặt các biến sau trong `infra/.env`. Dùng địa chỉ
Gmail của người vận hành cho cả `SIGNA_SMTP_USERNAME` và `SIGNA_SMTP_FROM`.
Tạo Gmail App Password trong Google Account sau khi bật xác minh hai bước,
rồi lưu vào `SIGNA_SMTP_PASSWORD`. Giữ `infra/.env` ở quyền `600` và
tạo lại container backend sau khi sửa.

```dotenv
SIGNA_SMTP_HOST=smtp.gmail.com
SIGNA_SMTP_PORT=587
SIGNA_SMTP_STARTTLS=true
SIGNA_SMTP_USERNAME=
SIGNA_SMTP_FROM=
SIGNA_SMTP_PASSWORD=
```

## Chạy tài khoản Android qua USB trên Windows

Dùng override local để thử tài khoản thật mà không cần nạp checkpoint AI hay build web quản trị. Các container dùng project riêng `signa-android-local`; không dùng chung volume với project mặc định. Backend nghe tại `127.0.0.1:18080`.

```powershell
docker compose -p signa-android-local -f infra/compose.yaml -f infra/compose.android.yaml --profile app build backend
docker compose -p signa-android-local -f infra/compose.yaml -f infra/compose.android.yaml --profile app up -d --no-build backend
adb reverse tcp:18080 tcp:18080
```

Cần có `infra/.env` với mật khẩu riêng và `SIGNA_OTP_SECRET`. Không commit file này. Override dùng các cổng local: MySQL 13306, Redis 16379, MinIO 19000/19001, SMTP Mailpit 11025 và hộp thư 18025. Đăng ký không cần gửi email; quên mật khẩu dùng Mailpit tại `http://127.0.0.1:18025`.

Trong `mobile/local.properties`, giữ nguyên sdk.dir và các key bản đồ, thêm:

```properties
API_BASE_URL=http://127.0.0.1:18080/api/v1/
```

Build lại debug. Ứng dụng luôn gọi backend thật; không còn chế độ giả lập. Cần chạy lại adb reverse sau khi ngắt/cắm USB hoặc đổi thiết bị; thêm `adb -s SERIAL` khi có nhiều thiết bị.

Tài khoản giả lập ở các bản cài cũ không chuyển vào MySQL; khi nâng cấp, phiên giả lập bị xóa và người dùng đăng nhập lại. Tạo tài khoản qua API/app thật. Việc cài APK dùng install -r, không xóa dữ liệu ứng dụng. Luồng hiện tại chỉ nghiệm thu tài khoản; nhận diện AI và đường dẫn ảnh/gateway cần cấu hình, kiểm tra riêng trước khi dùng.

Dừng riêng bộ container local, giữ dữ liệu:

```powershell
docker compose -p signa-android-local -f infra/compose.yaml -f infra/compose.android.yaml --profile app stop
```

### Nghiệm thu tài khoản Android local

- API: health 200, đăng ký 201, đăng nhập 200, lấy hồ sơ 200, đăng xuất 204; dùng lại token đã thu hồi nhận 401. Phiên MOBILE có TTL Redis 2.592.000 giây.
- Trên điện thoại Android 14 kết nối USB: đăng ký và đăng nhập bằng app, hiển thị đúng hồ sơ, mở lại ứng dụng khôi phục phiên, đăng xuất về màn xác thực. Đã đối chiếu tài khoản tồn tại trong MySQL và phiên Redis bị xóa khi app đăng xuất.
- APK dùng USE_FAKE_BACKEND=false; build debug, 54 unit test và lint không có lỗi. Đây là kết quả cho tài khoản; bản đồ, nhận diện AI và đồng bộ đề xuất chưa được nghiệm thu trong lượt này.
- Sau nghiệm thu, app được để ở màn đăng nhập để người dùng tạo tài khoản riêng. Mật khẩu/token kiểm thử không được ghi vào tài liệu hoặc Git.
