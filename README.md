# Signa

Signa là đồ án nhận diện biển báo giao thông Việt Nam từ ảnh và camera Android. Người dùng có thể tra cứu biển và gửi kết quả nhận diện kèm vị trí. Kiểm duyệt viên xử lý đề xuất trước khi biển được công bố trên bản đồ.

Nhóm đã rà soát bảy ADR nền tảng. Phần AI đã chấm val và test cho sáu checkpoint, chấm test một ứng viên TFLite và đo HTTP dịch vụ nhận diện trên laptop.

- [Mục lục thiết kế](docs/README.md) dẫn tới yêu cầu, kiến trúc, AI, dữ liệu, API và kiểm thử.
- [Các câu hỏi cần chốt](docs/02-dac-ta-yeu-cau.md#11-vấn-đề-cần-làm-rõ) ghi rõ ai phụ trách và mốc cần câu trả lời.
- [Kế hoạch 16 tuần](docs/09-hang-muc-cong-viec.md) mô tả đầu ra theo thành viên và milestone.
- [Các quyết định kiến trúc](docs/adr/README.md) ghi trạng thái và bằng chứng của từng ADR.
- [Hồ sơ thí nghiệm AI](ai/experiments/README.md) dẫn tới [test PyTorch](ai/experiments/test-v1.1.md), [test TFLite](ai/experiments/yolov8n-640-v1.1-main-s0/tflite-640-fp16-evaluation/README.md), [phép đo HTTP](ai/experiments/service-v1.1/README.md) và [thí nghiệm 640/960](ai/experiments/yolov8s-960-v1.1-main-s0/README.md).
- [Ứng dụng Android](mobile/README.md) có tài khoản, tra cứu danh mục ngoại tuyến, bản đồ, nhận diện ảnh và camera, cùng luồng gửi đề xuất. Xem [tiến độ nghiệm thu Android](docs/09-hang-muc-cong-viec.md#m5--ứng-dụng-di-động).

## Chạy nhanh sau khi clone

Từ gốc repo, dùng Bash (Git Bash trên Windows) và Docker Compose 2.24.4 trở lên.

```sh
./ai/scripts/download_models.sh
cp infra/.env.example infra/.env
```

Đổi các mật khẩu và khoá truy cập mẫu trong `infra/.env`. Tạo bí mật bằng
`openssl rand -hex 32` và lưu vào `SIGNA_OTP_SECRET` trong tệp này trước khi chạy.

```sh
docker compose -f infra/compose.yaml --profile dev up -d --build
```

Mở `http://localhost:8080`. Xem [hướng dẫn triển khai](infra/README.md) để
cấu hình tài khoản quản trị và kiểm tra các dịch vụ.

## Đóng góp tài liệu

Viết tài liệu bằng tiếng Việt và dùng Mermaid cho sơ đồ. Khi đổi yêu cầu, cập nhật đặc tả cùng các tài liệu bị ảnh hưởng trong cùng pull request. ADR ở trạng thái `Accepted` cần ADR thay thế khi đổi quyết định.

Chạy kiểm tra Markdown với Node.js và npm từ thư mục gốc. GitHub Actions chạy cùng lệnh này trên pull request.

```sh
npx --yes markdownlint-cli2@0.18.1 '**/*.md'
```
