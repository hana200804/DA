# Kiểm chứng công cụ kiểm thử Android — 14/12/2026

## Phạm vi và phiên bản

Kiểm chứng công cụ nội bộ trong bản debug: phát lại video có/không Tracker, đo camera trực tiếp, xem GPS và thông tin phiên bản, hiển thị số liệu và xuất JSON. Hướng dẫn thao tác ở [mobile/TESTING.md](../../mobile/TESTING.md).

Mã nguồn là workspace trên commit `b3bf2922ecb1`, có thay đổi chưa commit. APK và báo cáo ghi hậu tố `+dirty`; đây chưa phải phiên bản mã nguồn nghiệm thu cuối. Giữ nguyên các thay đổi có sẵn trong workspace.

Thiết bị thực hiện kiểm thử: **Samsung SM-X110, Android 14**. Đây là máy tính bảng, không thay thế yêu cầu nghiệm thu trên hai điện thoại khác phân khúc hoặc việc chốt điện thoại tham chiếu Q7.

## Kết quả kiểm chứng

| Kiểm tra | Kết quả | Bằng chứng cục bộ |
| --- | --- | --- |
| Build debug | Đạt; APK cuối dùng cấu hình backend thông thường của dự án | `mobile/app/build/outputs/apk/debug/app-debug.apk` |
| Build release | Đạt; bản unsigned dùng URL giả HTTPS chỉ để kiểm tra build, không phải bản phát hành kết nối dịch vụ thật | `mobile/app/build/outputs/apk/release/app-release-unsigned.apk` |
| Cách ly công cụ khỏi release | APK release không chứa package màn kiểm thử/replay, route `debug-tools/video` hoặc tài nguyên `testing_title`; đối chiếu APK debug có các dấu hiệu này | Kiểm tra DEX và `resources.arsc` bằng Python `zipfile` |
| Unit test đầy đủ | 132 ca: 131 đạt, 1 bỏ qua theo điều kiện; 0 lỗi | Bản sao XML trước lượt record snapshot: `mobile/build/ci/debug-tools/unit-full/` |
| Lint Android | Đạt cả `:app:lint` và lượt `:app:lintDebug` trên bố cục cuối | `mobile/app/build/reports/lint-results-debug.html` |
| Snapshot | Ghi thành công hai ảnh GPS/video và cập nhật hai ảnh màn chuẩn bị Lái xe trên điện thoại/máy tính bảng sau khi bỏ nút replay | `mobile/app/src/test/snapshots/images/`, các test `DiagnosticsSnapshotTest` và `DriveDesignSnapshotTest.chuanBiThat*` |
| Màn công cụ trên thiết bị | Đạt; hiển thị bốn mục video, camera, GPS, phiên bản | `DiagnosticsTest.debugHubShowsAllFourTools`; ảnh `mobile/build/ci/debug-tools/hub.png` |
| Camera thật | Đạt kiểm tra tích hợp; nhận ít nhất 10 khung phân tích và có backend thực thi; không có luồng gửi đóng góp | `DiagnosticsTest.cameraToolRecordsAnalyzedFramesWithoutContributing` |
| Báo cáo và khởi động | Đạt; phát hiện trong warmup vẫn được giữ, khung đó không vào số liệu hiệu năng; giữ GPS dưới tên `deviceObservationLocation`, reset phiên và đếm track | `DiagnosticsTest.reportsRetainWarmupDetectionsAndDistinguishObservationGps` |
| Replay thật qua LiteRT | Đạt; xử lý 48 khung fixture, xác nhận và hiển thị `P.130`, có FPS trên overlay | `VideoReplayTest.replaysFileAndDrawsConfirmedSign`; ảnh `mobile/build/ci/debug-tools/replay.png` |
| Tổng kiểm thử thiết bị của lượt này | **4/4 đạt**, không bỏ qua | `mobile/build/ci/debug-tools/device.xml` |
| Kiểm tra kiến trúc | Toàn bộ: 0 lỗi, 43 cảnh báo ở mã hiện có; nhóm file được rà riêng: 0 lỗi, 0 cảnh báo | `.agents/skills/signa-android/scripts/check_architecture.py` |

Quan sát trên ảnh replay: 48 khung, khoảng 6,2 giây, 7,74 FPS; backend GPU; 48 phát hiện detector và 1 ID track xác nhận. Lượt này **tắt loại thời gian khởi động** và dùng fixture tích hợp, chưa phải video thực địa có nhãn chuẩn. Các số này chỉ minh họa công cụ hoạt động; không dùng để kết luận đạt NFR-01, recall NFR-06 hoặc hiệu quả Tracker trên thực địa.

Kiểm thử dừng giữa chừng ở ViewModel xác nhận báo cáo được đánh dấu `completed=false`; cấu hình bị khóa khi chạy và file xuất dùng đúng kết quả của lượt đó. Phép kiểm tra file JSON trên thiết bị dùng repository thật; việc chọn thư mục qua trình chọn tài liệu Android vẫn cần thử thủ công trong demo.

## Môi trường và giới hạn

- Lượt UI test đầu không thấy cây Compose do thiết bị ở màn hình khóa. Đã thêm bước đánh thức thiết bị thử nghiệm, yêu cầu đóng keyguard không bảo mật và giữ màn hình sáng trong test; không thay đổi mật khẩu hoặc cấu hình khóa của người dùng.
- Trình chạy kiểm thử gỡ APK thử nghiệm khi kết thúc. Đã cài lại APK debug cuối lên SM-X110; nhóm mở Signa, đăng nhập rồi vào Cài đặt để sử dụng.
- Khi ổ C hết dung lượng, đã chuyển nguyên vẹn log ADB cũ từ thư mục tạm sang `mobile/build/host-log-archive/adb-before-debug-tools.log` trên ổ D; không xóa log. Đây là tệp cục bộ trong thư mục build, không đưa vào Git.
- Lệnh Markdown toàn kho theo README báo 52 lỗi ở các file skill và giấy phép thư viện dữ liệu có sẵn ngoài phạm vi sửa. Những tài liệu Android được sửa được kiểm tra riêng để không thêm lỗi mới.
- Chưa chạy phiên đo nhiệt 20 phút, chưa đo trên hai điện thoại, chưa kiểm chứng ngoại tuyến/đồng bộ với backend trong lượt này, chưa đánh giá sai lệch vị trí bằng tọa độ biển được xác minh và chưa tính precision/recall từ video thực địa có nhãn.
- Không có dữ liệu quan sát thử nghiệm nào từ công cụ được gửi vào FIELD. Các kết quả kiểm chứng này không thay thế hồ sơ khảo sát thực địa hoặc đánh giá dữ liệu OSM_DEMO.
