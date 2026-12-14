# Signa — Ứng dụng di động

Ứng dụng Android cho người lái: nhận diện biển báo bằng camera ngay trên điện thoại, nhận diện ảnh qua server, xem biển trên bản đồ, tra cứu danh mục và gửi đề xuất, đánh giá, báo cáo biển.

> **Trạng thái:** ứng dụng dùng backend thật. Camera YOLOv8n TFLite và danh mục biển đóng gói chạy ngoại tuyến trong thời gian phiên đã lưu còn hiệu lực. Nghiệm thu với backend thật và thiết bị tham chiếu theo dõi tại [M5](../docs/09-hang-muc-cong-viec.md#m5--ứng-dụng-di-động).

## Mục lục

- [Tài liệu trong thư mục này](#tài-liệu-trong-thư-mục-này)
- [Phạm vi](#phạm-vi)
- [Công nghệ](#công-nghệ)
- [Kiến trúc tóm tắt](#kiến-trúc-tóm-tắt)
- [Cấu trúc thư mục](#cấu-trúc-thư-mục)
- [Màn hình](#màn-hình)
- [Yêu cầu hiệu năng](#yêu-cầu-hiệu-năng)
- [Cài đặt và chạy](#cài-đặt-và-chạy)
- [Cấu hình](#cấu-hình)
- [Kiểm thử](#kiểm-thử)
- [Tài liệu liên quan](#tài-liệu-liên-quan)

## Tài liệu trong thư mục này

| Tài liệu | Nội dung |
| --- | --- |
| [ARCHITECTURE.md](ARCHITECTURE.md) | Cấu trúc package, vai trò từng thư mục, quy tắc đặt tên, nguồn dữ liệu, Room, phiên đăng nhập, cấu hình API |
| [MAP_SETUP.md](MAP_SETUP.md) | Bản đồ VietMap, key, tìm địa chỉ và xem trước tuyến |
| [CAMERA_SETUP.md](CAMERA_SETUP.md) | Camera lái xe, kiểm thử vòng đời, phát lại video và đối chiếu với Python |
| [vision/README.md](app/src/main/java/com/signa/app/vision/README.md) | Chuỗi xử lý nhận diện trên máy |

## Phạm vi

| Trong phạm vi | Ngoài phạm vi |
| --- | --- |
| Nhận diện biển qua camera trên thiết bị (TFLite), không cần mạng | Huấn luyện mô hình (thuộc [`ai/`](../ai/)) |
| Nhận diện ảnh qua server, chọn YOLOv5, YOLOv8 hoặc DETR | iOS |
| Theo dõi biển qua nhiều khung, bỏ phiếu nhãn | Dẫn đường từng chặng |
| Bản đồ biển theo vùng, lọc theo nhóm và loại, chi tiết, đánh giá, báo cáo | OCR biển phụ |
| Tra cứu danh mục loại biển ngoại tuyến | Cập nhật mô hình qua mạng (OTA) |
| Gửi đề xuất (mã biển, ảnh cắt, GPS) qua hàng đợi khi có mạng | Gửi toàn bộ khung hình hoặc lộ trình |
| Tìm địa chỉ và xem trước tuyến bằng VietMap | |

Cảnh báo tốc độ bằng giọng nói là P2 (FR-16); hiện mới có lựa chọn bật/tắt trong Cài đặt.

## Công nghệ

| Hạng mục | Lựa chọn |
| --- | --- |
| Ngôn ngữ | Kotlin |
| Giao diện | Jetpack Compose, Material 3, Navigation Compose |
| Camera | CameraX (`Preview` + `ImageAnalysis`) |
| Suy luận AI | LiteRT ưu tiên GPU, dự phòng CPU XNNPACK 2 luồng; YOLOv8n 640 FP16 ([cấu hình](CAMERA_SETUP.md#gpu-và-cpu)) |
| Bản đồ | VietMap SDK 4.1.1, Autocomplete/Place/Route v4 |
| Mạng | Retrofit + OkHttp, Kotlinx Serialization |
| Lưu trữ cục bộ | Room — một database `signa.db` (phiên, danh mục ngoại tuyến, hàng đợi đề xuất), DataStore (cài đặt, bộ lọc bản đồ) |
| Chạy nền | WorkManager (`SubmissionSyncWorker`) |
| Bảo mật | Android Keystore AES-GCM cho phiên đăng nhập |
| Kiến trúc | MVVM + Clean Architecture, Hilt, Coroutines/Flow |
| Định vị | Fused Location Provider |
| Kiểm thử | JUnit, MockWebServer, Paparazzi, AndroidX Test |
| SDK | `minSdk 26`, `targetSdk 37` |

Lý do chia nhận diện giữa server và thiết bị: [ADR-0002](../docs/adr/0002-nhan-dien-tren-server-va-thiet-bi.md).

APK đóng gói YOLOv8n 640 FP16 từ lượt `yolov8n-640-v1.1-syn-main-s0`, dùng danh mục v1 và ngưỡng val `0.05004703998565674`. Recall biển cấm trước tracker trên test đạt 84,82%. [Hồ sơ đánh giá](https://github.com/hana200804/DA/pull/73)

## Kiến trúc tóm tắt

```mermaid
flowchart TB
    subgraph UI["ui/ (Compose + ViewModel)"]
        Map[Bản đồ]
        Drive[Lái xe]
        Lookup[Tra cứu · Nhận diện ảnh]
        Account[Tài khoản · Cài đặt]
    end
    subgraph Domain["domain/"]
        Repos[Interface repository]
    end
    subgraph Data["data/"]
        Impl[RepositoryImpl]
        Room[(Room)]
        Store[(DataStore)]
        Api[Retrofit · backend]
        VietMap[Retrofit · VietMap]
        Worker[SubmissionSyncWorker]
    end
    subgraph Vision["vision/"]
        Camera[CameraX] --> Pipeline[Tiền xử lý · YOLOv8n · Tracker]
    end

    Map & Lookup & Account --> Repos
    Drive --> Pipeline
    Pipeline -->|SignSighting| Drive
    Drive -->|enqueueSighting| Repos
    Repos -.triển khai.- Impl
    Impl --> Room & Store & Api & VietMap
    Impl --> Worker --> Api
```

UI chỉ gọi interface trong `domain`; `data` và `vision` triển khai và được Hilt lắp ghép trong `di`. Chi tiết xem [ARCHITECTURE.md](ARCHITECTURE.md).

## Cấu trúc thư mục

```text
mobile/
├── app/
│   ├── schemas/                 # Schema Room xuất theo phiên bản, dùng kiểm thử migration
│   └── src/
│       ├── main/
│       │   ├── java/com/signa/app/
│       │   │   ├── ui/          # Màn hình Compose và ViewModel theo tính năng
│       │   │   ├── domain/      # Model, interface repository
│       │   │   ├── data/        # API backend/VietMap, Room, DataStore, repository, worker
│       │   │   ├── vision/      # Camera, nhận diện, tracker, định vị, xử lý ảnh
│       │   │   └── di/          # Module Hilt
│       │   ├── assets/          # models/ (TFLite, nhãn), sign-catalog-v1.json
│       │   └── res/
│       ├── debug/               # Preview và dữ liệu mẫu, chỉ có ở bản debug
│       ├── test/                # Unit test JVM; repository giả trong fake/; snapshots/
│       ├── testDebug/           # Test chụp ảnh màn hình Paparazzi
│       └── androidTest/         # Test trên thiết bị
├── ci/                          # Script chạy instrumented test
├── gradle/libs.versions.toml    # Version catalog
├── build.gradle.kts
└── settings.gradle.kts
```

Vai trò từng package trong `app/src/main/java/com/signa/app/` xem [ARCHITECTURE.md › Vai trò các thư mục](ARCHITECTURE.md#vai-trò-các-thư-mục).

## Màn hình

Khung chính có năm tab Bản đồ, Lái xe, Tra cứu, Cài đặt và Tài khoản. Ứng dụng mở Đăng nhập khi chưa có phiên và chỉ mở các tab sau khi khôi phục hoặc tạo được phiên hợp lệ. Đăng xuất hoặc hết phiên đưa người dùng về Đăng nhập.

| Màn hình | Thư mục | Chức năng chính | Yêu cầu |
| --- | --- | --- | --- |
| Đăng nhập, đăng ký, quên mật khẩu | `ui/auth` | Tài khoản, OTP qua email, đặt mật khẩu mới | FR-01, FR-13 |
| Bản đồ | `ui/map`, `ui/map/directions` | Tự định vị khi mở; biển và cụm biển theo vùng nhìn; bảng lọc theo nhóm và loại; hộp thoại chi tiết biển; tìm biển hoặc địa chỉ; chọn điểm đầu; xem trước tuyến (khoảng cách, thời gian) | FR-05, FR-06, FR-07, FR-14 |
| Chi tiết biển | `ui/sign/detail` | Thông tin, ảnh, điểm tin cậy, đánh giá, báo cáo biển sai | FR-07, FR-09, FR-10 |
| Lái xe | `ui/drive` | Camera nhận diện trên máy, lớp phủ khung biển, FPS, gửi đề xuất khi bật đóng góp | FR-03, FR-04 |
| Tra cứu | `ui/sign/catalog`, `ui/sign/recognition` | Danh mục loại biển ngoại tuyến, chạm một loại mở hộp thoại chi tiết và xem loại đó trên bản đồ; chụp hoặc chọn ảnh để nhận diện qua server | FR-08, FR-02 |
| Đề xuất của tôi | `ui/account/submission` | Hàng đợi và trạng thái đề xuất đã gửi | FR-11, FR-12 |
| Báo cáo của tôi | `ui/account/report` | Danh sách báo cáo và kết quả xử lý | FR-10 |
| Cài đặt | `ui/settings` | Loại xe, giọng nói, bật đóng góp theo tài khoản, chỉ gửi qua Wi-Fi | FR-04, FR-12 |
| Tài khoản | `ui/account` | Hồ sơ, sửa tên, đổi mật khẩu, đăng xuất | FR-01 |

Mã yêu cầu tham chiếu [Đặc tả yêu cầu](../docs/02-dac-ta-yeu-cau.md).

Backend giữ `PlacesController` và `NoopPlaceSearch` làm khung tích hợp cho `GET /api/v1/places/search`.
Chức năng chỉ đường sau khi chọn địa điểm là phần mở rộng ngoài đề tài.

## Yêu cầu hiệu năng

| Chỉ số | Mục tiêu | Cách đo |
| --- | --- | --- |
| Tốc độ nhận diện camera (NFR-01) | ≥ 15 FPS trên thiết bị tham chiếu | Phát lại video, ghi FPS và p50/p95 theo giai đoạn ([CAMERA_SETUP.md](CAMERA_SETUP.md#phát-lại-và-đối-chiếu)) |
| Recall biển cấm (NFR-06) | ≥ 0,85 | Ảnh test trước tracker và video thực địa |
| Kích thước mô hình (NFR-07) | < 15 MB | Kích thước file `.tflite` |
| Ngoại tuyến (NFR-08) | Camera và tra cứu danh mục chạy khi mất mạng trong thời gian phiên còn hiệu lực | Đăng nhập rồi tắt mạng, thử FR-03 và FR-08, sau đó kiểm tra ứng dụng trở về Đăng nhập khi phiên hết hạn |

Thiết bị tham chiếu chưa chốt (Q7), nên NFR-01 chưa được nghiệm thu.

## Cài đặt và chạy

Toolchain hiện tại: Android SDK 37, JDK 25 đầy đủ (có `jlink`), thiết bị Android 8.0+ hoặc emulator. Gradle daemon được ghim JDK 25 trong `gradle/gradle-daemon-jvm.properties`; không dùng JRE đi kèm extension Java của VS Code.

```powershell
cd mobile
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:installDebug
```

Các tính năng trực tuyến cần backend đang chạy. Chạy backend trên máy tính và nối điện thoại qua USB theo [hướng dẫn hạ tầng Android local](../infra/README.md#chạy-tài-khoản-android-qua-usb-trên-windows).

## Cấu hình

Ba bản cài song song: **Signa Main** (`standard`, `com.signa.app`), **Signa Debug** (`debug`, `com.signa.app.debug`) và **Signa Release** (`release`, `com.signa.app.release`). Chỉ Debug chứa Công cụ kiểm thử. Cả ba nhận code chung khi build lại; dữ liệu trên máy tách riêng. Xem [cách build và cài ba bản](TESTING.md#cài-đặt-và-mở), gồm tùy chọn release nội bộ có chữ ký để cài trên máy nhóm.

Sao chép `local.properties.example` thành `local.properties`. File này không được commit; không đưa key, mật khẩu hoặc token vào Git.

| Khoá (`local.properties`) | Ý nghĩa |
| --- | --- |
| `VIETMAP_API_KEY` | Key bản đồ nền; đọc từ file này hoặc biến môi trường cùng tên |
| `VIETMAP_SEARCH_API_KEY` | Key Autocomplete/Place; mặc định dùng key bản đồ khi bỏ trống |
| `VIETMAP_ROUTE_API_KEY` | Key Route tùy chọn; mặc định dùng key search |
| `API_BASE_URL` | Địa chỉ backend qua nginx: `http://10.0.2.2:8080/api/v1/` trên emulator, `http://127.0.0.1:18080/api/v1/` khi dùng `adb reverse` |

Bản debug lấy URL backend theo thứ tự `-Psigna.apiBaseUrl`, biến môi trường `SIGNA_API_BASE_URL`, rồi `API_BASE_URL`. Bản release yêu cầu truyền URL HTTPS qua một trong hai cấu hình đầu khi build. Cần build lại sau khi đổi key hoặc URL. Chi tiết xem [ARCHITECTURE.md › Cấu hình API](ARCHITECTURE.md#cấu-hình-api) và [MAP_SETUP.md](MAP_SETUP.md#cấu-hình-key).

## Kiểm thử

Bản debug có **Cài đặt → Công cụ kiểm thử** để phát lại video có/không Tracker, đo camera trực tiếp, xem GPS và thông tin phiên bản. Kết quả xem trên điện thoại và xuất JSON. Xem [hướng dẫn cho nhóm](TESTING.md); bản release không chứa các màn này.

| Loại | Phạm vi | Lệnh |
| --- | --- | --- |
| Unit | ViewModel, phiên, repository, Retrofit/OkHttp qua MockWebServer, tracker, đối chiếu kết quả với Python | `.\gradlew.bat :app:testDebugUnitTest` |
| Instrumented | Room và migration 1 → 5, DataStore, Keystore, camera, LiteRT, điều hướng khi chưa có phiên và khi hết phiên | `.\gradlew.bat :app:connectedDebugAndroidTest` |
| Build/lint | APK debug và kiểm tra Android | `.\gradlew.bat :app:assembleDebug :app:lintDebug` |
| Ảnh màn hình | Render preview trong `ScreenPreview.kt` ra PNG bằng Paparazzi, không cần máy ảo | `.\gradlew.bat :app:recordPaparazziDebug --tests "com.signa.app.preview.ScreenSnapshotTest"` |
| Thực địa | Video gắn trên xe, đo FPS và cảnh báo sai | Xem [kế hoạch kiểm thử](../docs/08-kiem-thu.md) |

Ảnh màn hình nằm ở `app/src/test/snapshots/images/`, cỡ Pixel 5, gồm bản sáng, tối và chữ lớn. Thêm màn hình mới bằng cách viết preview trong [ScreenPreview.kt](app/src/debug/java/com/signa/app/preview/ScreenPreview.kt) rồi thêm một dòng vào [ScreenSnapshotTest.kt](app/src/testDebug/java/com/signa/app/preview/ScreenSnapshotTest.kt).

Các trạng thái màn bản đồ (ban đầu, thông tin địa điểm, đường đi, bảng lọc, chi tiết biển) có test riêng [MapScreenSnapshotTest.kt](app/src/test/java/com/signa/app/ui/map/MapScreenSnapshotTest.kt), ghi bằng `.\gradlew.bat :app:recordPaparazziDebug --tests "com.signa.app.ui.map.MapScreenSnapshotTest"`.

`AuthRepositoryImplE2eTest` chạy luồng tài khoản với backend thật khi đặt `SIGNA_E2E_BASE_URL`; xem [ARCHITECTURE.md › Cấu hình API](ARCHITECTURE.md#cấu-hình-api).

## Tài liệu liên quan

- [Thiết kế AI — chuỗi xử lý trên thiết bị](../docs/04-thiet-ke-ai.md)
- [Đặc tả API](../docs/07-api.md)
- [Kế hoạch kiểm thử](../docs/08-kiem-thu.md)
- [ADR-0002: Nhận diện trên server và thiết bị](../docs/adr/0002-nhan-dien-tren-server-va-thiet-bi.md)
- [Biên bản nghiệm thu Android trên máy ảo](../docs/nghiem-thu/2026-12-03-android-may-ao.md)
