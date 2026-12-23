# Công cụ kiểm thử Android dành cho nhóm

## Cài đặt và mở

Ba bản có thể cài song song, dùng chung chức năng từ `src/main`:

| Tên trên điện thoại | Build type | Package | Công cụ kiểm thử |
| --- | --- | --- | --- |
| Signa Main | `standard` | `com.signa.app` | Không |
| Signa Debug | `debug` | `com.signa.app.debug` | Có |
| Signa Release | `release` | `com.signa.app.release` | Không |

Main ở đây là bản cài thường dùng của nhóm, không phải bản sao cố định của nhánh Git `main`. Sửa code trong `src/main`, build và cài lại thì cả ba bản nhận thay đổi chung. Dữ liệu Room, cài đặt và phiên đăng nhập trên điện thoại tách theo package; dữ liệu backend vẫn dùng chung nếu cùng kết nối một server.

Build cả ba APK cài nội bộ:

```powershell
cd mobile
.\gradlew.bat :app:assembleStandard :app:assembleDebug :app:assembleRelease '-Psigna.localRelease=true'
```

APK nằm trong `app/build/outputs/apk/standard/`, `debug/`, `release/`. Cài bằng `:app:installStandard`, `:app:installDebug` và `:app:installRelease -Psigna.localRelease=true`. Bản release nội bộ ký bằng debug key để nhóm cài thử, không bật debugger hoặc công cụ kiểm thử; cho phép backend HTTP theo cấu hình local. Đây không phải chữ ký để phát hành. Release thông thường không có cờ này vẫn yêu cầu API HTTPS và quy trình ký phát hành riêng.

Build và cài bản debug:

```powershell
cd mobile
.\gradlew.bat :app:installDebug
```

Đăng nhập, mở **Cài đặt → Công cụ kiểm thử**. Bốn mục gồm **Kiểm thử video**, **Đo camera trực tiếp**, **Thông tin GPS**, **Thông tin phiên bản**. Replay yêu cầu Android 9 trở lên; các mục khác hỗ trợ từ Android 8. Bản release không chứa các màn, runner, repository đo hoặc đích điều hướng này. Không còn nút replay trong tab Lái xe.

Mã giao diện và điều phối replay nằm trong `src/debug`, giữ nguyên package Kotlin. Các source set `debug`, `standard` và `release` cung cấp điểm nối điều hướng cùng tên; Main và Release dùng điểm nối rỗng. Pipeline camera, detector, Tracker vẫn dùng chung trong `src/main`. Namespace Kotlin giữ `com.signa.app`; application ID cài đặt khác nhau theo bảng trên.

## Kiểm thử video

1. Chép video MP4 thực tế vào máy, giữ một bản gốc và mã định danh video trong hồ sơ thử nghiệm.
2. Chọn bật hoặc tắt Tracker. Giữ nguyên model và ngưỡng detector giữa các lượt so sánh.
3. Mặc định loại 60 giây khởi động khỏi số liệu hiệu năng. Với video ngắn có thể tắt để kiểm tra chức năng; lượt đó không thay thế nghiệm thu sau khởi động.
4. Chọn video để chạy. Xem tiến độ, box và mã biển. Có thể dừng giữa chừng.
5. Xem số khung đo, FPS, p50/p95 từng bước và tổng pipeline. Chọn **Lưu báo cáo JSON…**, lưu vào thư mục dùng chung của nhóm qua trình chọn nơi lưu Android.

FPS replay dùng thời gian thực từ mẫu đủ điều kiện đầu tiên đến mẫu cuối, có thời gian giải mã các khung tiếp theo và điều phối. Độ trễ từng bước đo pipeline, không phải độ trễ từ phơi sáng camera tới hiển thị. Lượt bị dừng được ghi `metadata.completed=false`; vẫn có thể xuất phần kết quả đã chạy.

Phát hiện trong thời gian khởi động vẫn được lưu để đánh giá chất lượng. Khi tắt Tracker, mỗi box detector sau NMS là một phát hiện của một khung; không coi tổng số box là số biển vật lý. Khi bật Tracker, `confirmedTrackIds` là số ID đã xác nhận và từng hiển thị, không phải số đề xuất đã gửi. Đối chiếu `samples` với nhãn thật theo chỉ số khung bắt đầu từ 1 để đếm đúng, sai, bỏ sót và trùng. Không tự suy ra precision/recall nếu chưa có nhãn chuẩn và quy tắc ghép.

## Đo camera trực tiếp

1. Cấp quyền camera; cấp quyền vị trí nếu cần ghi thông tin GPS.
2. Nhấn **Bắt đầu đo**. Công cụ dùng CameraX và pipeline của app, bật Tracker; không tạo hoặc gửi đề xuất.
3. Chạy liên tục ít nhất 20 phút, sau đó nhấn **Dừng** và lưu JSON.
4. Đối chiếu tốc độ đầu phiên sau khởi động với các khoảng cuối phiên dựa vào `samples.elapsedMs` và `samples.thermal`.

Mỗi khung được ghi ở worker phân tích, trước khi kết quả UI được gộp. Do CameraX có thể bỏ khung và bộ phân tích giảm tải khi nóng, số khung đo là số khung thực sự xử lý, không phải FPS cảm biến. Công cụ ghi toàn bộ mẫu trong bộ nhớ đến khi kết thúc; cần đo thêm ảnh hưởng của việc thu log khi đánh giá hiệu năng. Rời màn, xoay màn hình hoặc đưa app vào nền sẽ kết thúc phiên camera; cần xuất báo cáo trước khi rời màn để giữ kết quả. Replay tiếp tục trong ViewModel khi xoay màn hình.

## GPS và phiên bản

- GPS hiển thị tọa độ **điện thoại**, độ chính xác do hệ thống báo, tuổi mẫu và cờ vị trí gần đúng. Tuổi mẫu ưu tiên đồng hồ đơn điệu, dự phòng thời gian hệ thống nếu thiếu timestamp đơn điệu. Chỉ cấp vị trí gần đúng có thể cần nhấn **Cập nhật vị trí**; luồng vị trí liên tục hiện yêu cầu quyền chính xác.
- GPS ghi trong báo cáo camera là mẫu gần nhất lúc phân tích, không phải đo đạc vị trí biển hoặc đồng bộ phần cứng với lúc phơi sáng. Cần xét tuổi mẫu và đối chiếu vị trí biển được xác minh độc lập để đánh giá sai lệch.
- Phiên bản hiển thị thiết bị, RAM, Android, commit, manifest model và tham số Tracker hiện hành. `+dirty` chỉ bản build từ workspace có thay đổi chưa commit; chưa được coi là mã nguồn nghiệm thu cuối. GPU/CPU thực sự sử dụng nằm ở trường `runtime` trong báo cáo lượt đo.

## Định dạng báo cáo

JSON `schemaVersion=1` gồm:

| Trường | Ý nghĩa |
| --- | --- |
| `device` | Thiết bị, Android, RAM, commit, cấu hình model và Tracker |
| `metadata` | Chế độ camera/video, bật Tracker, nguồn video, trạng thái hoàn tất nếu là video |
| `warmupSeconds`, `receivedFrames`, `measuredFrames` | Thời gian loại đầu phiên, tổng khung và khung dùng đo hiệu năng |
| `fps`, `elapsedSeconds` | Tốc độ khung đã xử lý và khoảng thời gian dùng tính |
| `latencyMs` | p50/p95 theo thứ tự tiền xử lý, suy luận, hậu xử lý, Tracker, tổng pipeline; nearest-rank |
| `thermalStart`, `thermalEnd` | Trạng thái nhiệt Android; có từ API 29, không phải nhiệt độ °C |
| `samples` | Từng khung: thời gian tương đối, cờ dùng đo, độ trễ, box/mã/điểm detector và kết quả hiển thị sau Tracker |
| `samples.deviceObservationLocation` | GPS điện thoại nếu có; không phải tọa độ biển được xác minh |

Box thô luôn thuộc khung chuẩn hóa 640 × 480. Box hiển thị của video cũng thuộc khung chuẩn hóa; camera chuyển box hiển thị về ảnh nguồn đã xoay. Báo cáo camera chưa lưu kích thước ảnh nguồn để ánh xạ box hiển thị; dùng box thô cho đối chiếu cần tọa độ chuẩn hóa. Tọa độ GPS không có trong replay. Trình xuất dùng Storage Access Framework, không cần quyền truy cập toàn bộ bộ nhớ và không tự gửi dữ liệu lên server.

## Nghiệm thu

Các công cụ hỗ trợ [kế hoạch kiểm thử](../docs/08-kiem-thu.md), không thay thế kiểm thử ngoại tuyến, hàng đợi gửi hoặc luồng với backend thật. Lưu video gốc, nhãn chuẩn, báo cáo JSON và biên bản trong cùng hồ sơ. Phân biệt FIELD với OSM_DEMO; không dùng dữ liệu minh họa để kết luận chất lượng thực địa.

`TestCameraPreview` trong debug là adapter vòng đời CameraX tương tự `ui/drive/components/CameraPreview`: đây là ranh giới UI–vision cho bề mặt camera. Nghiệp vụ và số liệu nằm ở ViewModel/repository; không thêm logic gửi đóng góp vào công cụ.
