# Kiến trúc Android Signa

Ứng dụng dùng một module `app`, MVVM + Clean Architecture, Hilt và Coroutines/Flow.
Ứng dụng chỉ dùng backend thật; chế độ giả lập đã bỏ và repository giả chỉ còn trong `app/src/test`. Tài khoản đã được kiểm chứng với MySQL/Redis qua backend. Camera chạy nhận diện YOLOv8n trên thiết bị; đề xuất camera và ảnh dùng chung hàng đợi đồng bộ.

## Cấu trúc hiện tại

```text
app/src/main/java/com/signa/app/
├── MainActivity.kt
├── SignaApplication.kt
├── ui/                                   # ===== PRESENTATION =====
│   ├── navigation/                       # SignaApp, SignaAppViewModel, SignaAppUiState,
│   │                                     # AuthNavHost, MainNavHost, AppRoutes, MainBottomBar
│   ├── auth/                             # AuthRoute/Screen/UiState/Event/ViewModel
│   │   └── components/                   # AuthInputField, OtpInput, RecoveryIllustration
│   ├── account/                          # AccountRoute/Screen/UiState/ViewModel
│   │   ├── components/                   # AccountHeader
│   │   ├── report/                       # ReportRoute/Screen/UiState/ViewModel: báo cáo của tôi
│   │   └── submission/                   # SubmissionRoute/Screen/UiState/ViewModel: đề xuất của tôi
│   ├── map/                              # MapRoute/Screen/UiState/ViewModel (MapViewModel giữ SignViewport,
│   │   │                                 # MapScreen chứa hộp thoại SignDetailDialog)
│   │   ├── components/                   # VietMapView, SignMarker, SignFilterSheet, MapIllustration
│   │   └── directions/                   # DirectionsUiState/ViewModel
│   │       └── components/               # DirectionsPanel
│   ├── sign/
│   │   ├── catalog/                      # SignCatalogRoute/Screen/UiState/ViewModel: tra cứu loại biển
│   │   ├── detail/                       # SignDetailRoute/Screen/UiState/ViewModel
│   │   │   └── components/               # SignPhotoGallery, SignaStatusLabel
│   │   └── recognition/                  # RecognitionRoute/Screen/UiState/ViewModel: ảnh qua server
│   ├── drive/                            # DriveRoute/Screen/UiState/ViewModel
│   │   ├── components/                   # CameraPreview, DetectionOverlay, CameraIllustration
│   │   └── replay/                       # VideoReplayRoute/Screen/UiState/ViewModel, VideoReplayRunner
│   ├── settings/                         # SettingsRoute/Screen/UiState/ViewModel
│   ├── components/                       # Widget và hàm hiển thị dùng chung (SignaPage, SignaPrimaryButton,
│   │                                     # SignTypeIcon, SignTypeDetailDialog, SignRemoteImage,
│   │                                     # SignText, AuthErrorText...)
│   └── theme/                            # Color, Type, Shape, Theme
├── domain/                               # ===== DOMAIN (Kotlin thuần) =====
│   ├── model/                            # auth/ sign/ map/ report/ recognition/
│   │                                     # submission/ location/ settings/
│   ├── repository/                       # Chỉ interface: Auth, SignCatalog, Sign, Report,
│   │                                     # Recognition, Submission, Directions, Location,
│   │                                     # Settings, MapFilter
│   └── vision/                           # PhotoProcessor (interface)
├── data/                                 # ===== DATA =====
│   ├── remote/
│   │   ├── signa/                        # Backend Spring Boot
│   │   │   ├── api/                      # AuthApi, SignCatalogApi, SignApi, ReportApi,
│   │   │   │                             # RecognitionApi, SubmissionApi
│   │   │   ├── dto/                      # AuthDto, SignCatalogDto, SignDto, ReportDto,
│   │   │   │                             # RecognitionDto, SubmissionDto
│   │   │   ├── client/                   # ApiClientFactory, ApiConfig
│   │   │   ├── interceptor/              # SessionInterceptor
│   │   │   └── error/                    # ApiCall (apiCall + ApiException)
│   │   └── vietmap/                      # api/DirectionsApi, dto/DirectionsDto,
│   │                                     # client/VietMapClientFactory, PolylineDecoder
│   ├── local/
│   │   ├── database/                     # SignaDatabase, DatabaseMigration
│   │   │   ├── dao/                      # SessionDao, SignCatalogDao, SubmissionDao
│   │   │   └── entity/                   # SessionEntity, SignCatalogEntity, SubmissionEntity
│   │   ├── datastore/                    # SettingsDataStore, MapFilterDataStore
│   │   ├── security/                     # SessionCipher, KeystoreSessionCipher
│   │   └── session/                      # SessionManager, SessionRecord, SessionStore, SessionStoreImpl
│   ├── mapper/                           # Auth, SignCatalog, Sign, Report, Recognition,
│   │                                     # Submission, Directions
│   ├── repository/                       # Chỉ <X>RepositoryImpl
│   └── worker/                           # SubmissionSyncWorker
├── vision/                               # ===== AI TRÊN MÁY =====
│   ├── camera/                           # CameraController
│   ├── analyzer/                         # FrameAnalyzer, FrameNormalizer, FramePreprocessor, VisionPipeline
│   ├── detector/                         # SignDetector (LiteRT), DetectionDecoder
│   ├── tracker/                          # SignTracker
│   ├── geo/                              # ObservationLocator
│   ├── photo/                            # PhotoProcessorImpl, PhotoFileProvider
│   └── replay/                           # VideoReplay
└── di/                                   # NetworkModule, DatabaseModule, DataStoreModule,
                                          # SessionModule, RepositoryModule, VisionModule,
                                          # WorkerModule, CoroutineModule

app/src/debug/java/com/signa/app/preview/
├── PreviewSample.kt                      # UiState mẫu cho @Preview, chỉ có trong bản debug
└── ScreenPreview.kt                      # Compose @Preview của các màn

app/src/test/java/com/signa/app/          # Cùng cây với main: data/ ui/ vision/
└── fake/                                 # FakeAuthRepository, FakeSignRepository... (fake chỉ ở đây)
app/src/androidTest/java/com/signa/app/   # Room, DataStore, Keystore, camera, LiteRT
```

### Vai trò các thư mục

Cây trên liệt kê tệp; các bảng dưới nói mỗi thư mục chịu trách nhiệm gì.

#### Gốc package

| Thư mục/tệp | Vai trò |
| --- | --- |
| `MainActivity.kt` | Activity duy nhất, mở `SignaApp` |
| `SignaApplication.kt` | Điểm khởi tạo Hilt (`@HiltAndroidApp`) |

#### `ui/` — giao diện

Mỗi tính năng gồm `Route` (thu thập state theo lifecycle, xin quyền, điều hướng), `Screen` (Compose, chỉ nhận state và callback), `UiState` (dữ liệu màn đang hiển thị) và `ViewModel` (gọi repository, xử lý tải/lỗi). `components/` trong một tính năng chứa widget chỉ màn đó dùng.

| Thư mục | Vai trò |
| --- | --- |
| `navigation/` | Khung ứng dụng: chọn khung xác thực hay khung chính theo phiên, khai báo route, bottom bar |
| `auth/` | Đăng nhập, đăng ký, quên mật khẩu, nhập OTP, đặt mật khẩu mới |
| `account/` | Hồ sơ, đổi mật khẩu, đăng xuất; các màn mở từ tài khoản nằm trong thư mục con |
| `account/report/` | Danh sách báo cáo của người dùng |
| `account/submission/` | Danh sách đề xuất đang chờ gửi, đã gửi hoặc lỗi |
| `map/` | Bản đồ VietMap, marker và cluster biển theo vùng nhìn, bảng lọc theo nhóm và loại biển, hộp thoại chi tiết biển, định vị |
| `map/directions/` | Tìm địa chỉ, thông tin địa điểm, chọn điểm đầu và điểm đến, vẽ tuyến |
| `sign/catalog/` | Tra cứu danh mục loại biển, dùng được khi không có mạng; chạm một loại mở hộp thoại chi tiết có nút xem trên bản đồ |
| `sign/detail/` | Chi tiết một biển: thông tin, ảnh, đánh giá, gửi báo cáo |
| `sign/recognition/` | Chọn hoặc chụp ảnh, chọn mô hình, gửi server nhận diện, xem kết quả |
| `drive/` | Chế độ lái xe: camera nhận diện trên máy, lớp phủ khung biển |
| `drive/replay/` | Bản debug phát lại video qua pipeline nhận diện; `VideoReplayRunner` là interface, bản cài đặt nằm trong `di/VisionModule` |
| `settings/` | Loại xe, giọng nói, bật đóng góp, chỉ gửi qua Wi-Fi |
| `components/` | Widget và hàm hiển thị dùng chung nhiều màn: ảnh biển từ URL, chuỗi lý do báo cáo/ngày, thông báo lỗi tài khoản |
| `theme/` | Màu, kiểu chữ, hình dạng, theme sáng/tối |

#### `domain/` — nghiệp vụ

Kotlin thuần, không phụ thuộc Android, Room, Retrofit hay Hilt.

| Thư mục | Vai trò |
| --- | --- |
| `model/` | Đối tượng nghiệp vụ, chia theo mảng: `auth/`, `sign/`, `map/`, `report/`, `recognition/`, `submission/`, `location/`, `settings/` |
| `repository/` | Interface mô tả dữ liệu cần lấy hoặc gửi; `data/repository` triển khai |
| `vision/` | Interface xử lý ảnh (`PhotoProcessor`) để ViewModel không gọi thẳng `vision/` |

#### `data/` — nguồn dữ liệu

| Thư mục | Vai trò |
| --- | --- |
| `remote/signa/api/` | Khai báo endpoint backend bằng Retrofit, mỗi đối tượng một tệp |
| `remote/signa/dto/` | Dạng JSON gửi và nhận với backend |
| `remote/signa/client/` | Tạo OkHttp/Retrofit, địa chỉ server, timeout |
| `remote/signa/interceptor/` | Gắn Bearer token; gặp 401 thì hủy phiên |
| `remote/signa/error/` | `apiCall` đổi lỗi HTTP thành `ApiException` (mã HTTP, mã lỗi backend, `Retry-After`) |
| `remote/vietmap/` | Client VietMap riêng: tìm địa chỉ, tính tuyến, giải mã polyline |
| `local/database/` | Một Room database `signa.db` gồm phiên, danh mục ngoại tuyến, hàng đợi đề xuất, cùng migration; `dao/` chứa truy vấn, `entity/` là bảng |
| `local/datastore/` | Lưu dạng khóa–giá trị: cài đặt và bộ lọc bản đồ |
| `local/security/` | Mã hóa nội dung phiên bằng khóa Android Keystore |
| `local/session/` | Lưu, khôi phục và hủy phiên khi hết hạn |
| `mapper/` | Đổi DTO/entity sang model domain và ngược lại |
| `repository/` | `<X>RepositoryImpl`: phối hợp API, Room, DataStore để triển khai interface domain |
| `worker/` | `SubmissionSyncWorker` chạy nền, gửi dần hàng đợi đề xuất khi có mạng phù hợp |

#### `vision/` — nhận diện trên máy

Luồng camera: `camera` → `analyzer` → `detector` → `tracker` → `geo`.

| Thư mục | Vai trò |
| --- | --- |
| `camera/` | Mở/đóng CameraX theo vòng đời màn hình, xử lý xoay, nhả tài nguyên |
| `analyzer/` | Nhận từng khung hình, tiền xử lý, chạy cả chuỗi và đo FPS |
| `detector/` | Chạy YOLOv8n trong `assets/models` bằng LiteRT, giải mã đầu ra thành khung biển |
| `tracker/` | Nối cùng một biển qua nhiều khung hình, tránh báo hoặc đề xuất trùng |
| `geo/` | Gắn vị trí GPS cho biển đã theo dõi xong |
| `photo/` | Đọc ảnh chụp, xoay theo EXIF, nén, cắt; cấp URI cho camera hệ thống |
| `replay/` | Phát lại video để thử nhận diện, chỉ dùng ở bản debug |

#### `di/` — lắp ghép

Các module Hilt chỉ định bản triển khai cho từng interface và tạo client, database, DataStore, detector, worker, coroutine scope.
`SessionModule` gắn `SessionCipher`/`SessionStore`; `RepositoryModule` gắn mọi repository, kể cả `LocationRepository`;
`VisionModule` gắn `PhotoProcessor`. `DiagnosticsModule` chỉ có trong `src/debug`, nối `VideoReplayRunner` với `vision/replay` và cấp repository đo theo vòng đời ViewModel (`@ViewModelScoped`) để các phiên đo không dùng chung trạng thái. Màn hình, runner và tài nguyên replay nằm trong `src/debug`. Điểm nối điều hướng của `src/release` không đăng ký công cụ kiểm thử. Xem [hướng dẫn kiểm thử](TESTING.md).
`CoroutineModule` cấp `@ApplicationScope`, `@IoDispatcher`, `@DefaultDispatcher` và `Clock` để test thay được.

#### Ngoài `main/`

Build `standard` tạo **Signa Main** với application ID gốc và điểm nối rỗng ở `src/standard/java`. Debug và release có application ID suffix `.debug` và `.release`; nhãn riêng trong source set từng bản. FileProvider dùng `${applicationId}` nên không trùng authority khi cài song song. Dữ liệu cục bộ và Keystore được Android cách ly theo ứng dụng. Cờ `signa.localRelease=true` chỉ phục vụ cài release nội bộ bằng debug key và backend local; release phát hành giữ kiểm tra HTTPS. Xem [quy ước ba bản cài](TESTING.md#cài-đặt-và-mở).

Release giữ nguyên các lớp `kotlin.sequences` bằng `src/release/keepRules/kotlin-sequences.keep`: lượt cài trên SM-X110 phát hiện `IllegalAccessError` khi scoped R8 chuyển lớp con ra khỏi package của lớp cha không public lúc Compose khởi động. Quy tắc giữ lại nhóm lớp này, không tắt tối ưu toàn bộ ứng dụng. Vị trí file `.keep` theo [hướng dẫn R8 cho AGP 9.3 trở lên](https://developer.android.com/topic/performance/app-optimization/enable-app-optimization).

| Thư mục | Vai trò |
| --- | --- |
| `src/debug/.../preview/` | Dữ liệu mẫu và `@Preview`, không đóng gói vào bản release |
| `src/test/` | Unit test chạy trên JVM; repository giả nằm trong `fake/` |
| `src/testDebug/`, `src/test/snapshots/` | Chụp ảnh màn hình bằng Paparazzi và ảnh kết quả |
| `src/androidTest/` | Test trên thiết bị: Room, migration, DataStore, Keystore, camera, LiteRT |
| `app/schemas/` | Schema Room xuất theo từng phiên bản, dùng để kiểm thử migration |
| `src/main/assets/models/` | Mô hình TFLite và nhãn cho nhận diện trên máy |

Hiện không có use case: chỉ tạo `domain/usecase/` khi có nghiệp vụ phối hợp nhiều nguồn, không tạo lớp chỉ để chuyển tiếp một lời gọi repository.
Biển camera đã theo dõi xong đi thẳng vào hàng đợi qua `SubmissionRepository.enqueueSighting`.

## Quy tắc đặt tên

Tên lớp là `<Đối tượng><Vai trò>`. Mỗi đối tượng nghiệp vụ dùng cùng một tên ở mọi tầng, ví dụ
`Sign` → `SignRepository` → `SignRepositoryImpl` → `SignApi` → `SignDto` → `SignMapper.kt`.
Không dùng tiền tố nguồn (`Remote`, `Cached`, `Fake`) trong mã chạy thật.

| Tầng | Vai trò | Ví dụ |
| --- | --- | --- |
| ui | `Route`, `Screen`, `UiState`, `Event`, `ViewModel` | `RecognitionViewModel`, `AuthEvent` |
| ui | `NavHost`, `BottomBar` | `MainNavHost`, `MainBottomBar` |
| ui | tên widget trong `components/` | `SignMarker`, `OtpInput` |
| domain | không hậu tố | `Sign`, `SignDetail`, `Report` |
| domain | `Error`/`Exception` | `SignError`, `SignException` |
| domain | `Repository`, `UseCase` | `ReportRepository` |
| data | `Api`, `Dto` | `ReportApi`, `ReportDto` |
| data | `Database`, `Dao`, `Entity` | `SignaDatabase`, `SubmissionDao` |
| data | `DataStore` | `MapFilterDataStore` |
| data | tệp `<X>Mapper.kt`, hàm `toDomain()`/`toDto()` | `DirectionsMapper.kt` |
| data | `RepositoryImpl` | `SignRepositoryImpl` |
| data | `Worker` | `SubmissionSyncWorker` |
| data | `Cipher`, `Interceptor`, `Factory`, `Config`, `Exception` | `KeystoreSessionCipher` |
| vision | `Controller`, `Analyzer`, `Preprocessor`, `Pipeline`, `Detector`, `Decoder`, `Tracker`, `Locator` | `CameraController`, `ObservationLocator` |
| vision | `<X>Impl` khi triển khai interface của domain | `PhotoProcessorImpl` |
| di | `Module` | `DatabaseModule` |
| test | `Fake<X>` trong `src/test/.../fake` | `FakeAuthRepository` |

Tiền tố `Signa` chỉ dùng cho thành phần giao diện dùng chung và tên ứng dụng (`SignaTheme`, `SignaPage`, `SignaDatabase`).
Tên `Keystore` trong `KeystoreSessionCipher` nói cách mã hoá, không phải nguồn dữ liệu.

## Luồng phụ thuộc

```text
ui  ──►  domain  ◄──  data
 │                     │
 └──►  vision  ◄───────┘    (vision chỉ trả về domain model)
```

- Screen nhận state và callback; Route thu thập Flow theo lifecycle, nối điều hướng và quyền Android.
- ViewModel gọi interface trong domain, xử lý tải/lỗi và sự kiện kết quả; không gọi DAO, Retrofit hoặc vision.
- Domain không phụ thuộc Android, Compose, Room, Retrofit hoặc Hilt.
- DTO/entity và ánh xạ thuộc `data`; Hilt lắp ghép các dependency tại `di`.
- Component riêng đặt trong `components/` của tính năng; component dùng chung đặt trong `ui/components`.
- `src/debug/java/com/signa/app/preview/PreviewSample.kt` chứa dữ liệu mẫu cho Preview và snapshot test.
  Dữ liệu này chỉ có trong bản debug, không chạy trong app.

## Khung xác thực và khung chính

`SignaAppViewModel` quan sát phiên và cung cấp `Loading`, `SignedOut`,
`Authenticated`. Khi đang đọc phiên lưu, app hiển thị tải thay vì mở tab tạm thời.

- `AuthNavHost`: Đăng nhập, Đăng ký, Quên mật khẩu → nhập OTP → đặt mật khẩu mới; không có bottom bar.
- `MainNavHost`: các tab chính, chi tiết và Đổi mật khẩu trong tài khoản.
- Hai graph có NavController riêng. Khi đổi quyền truy cập, graph cũ bị gỡ bỏ,
  bao gồm back stack và ViewModel của các màn trong graph đó.
- Đăng ký thành công trở về Đăng nhập; chỉ phiên hợp lệ mới mở các tab. Ứng dụng không còn chế độ khách.

## Nguồn dữ liệu

| Hợp đồng | Bản triển khai đang được cung cấp | Hành vi |
| --- | --- | --- |
| SettingsRepository | SettingsRepositoryImpl | DataStore: loại xe, giọng nói, đóng góp, chỉ Wi-Fi |
| AuthRepository | AuthRepositoryImpl | Đăng ký, đăng nhập, đăng xuất, OTP, đặt lại/đổi mật khẩu qua backend |
| SignCatalogRepository | SignCatalogRepositoryImpl | Nhóm/loại biển, ETag/304, cache bảng `sign_catalog` |
| SignRepository | SignRepositoryImpl | Biển/cluster theo vùng, chi tiết, đánh giá |
| ReportRepository | ReportRepositoryImpl | Gửi báo cáo về một biển, danh sách báo cáo của tôi |
| MapFilterRepository | MapFilterRepositoryImpl | Nhóm biển đang lọc và loại biển bị ẩn, lưu qua MapFilterDataStore |
| RecognitionRepository | RecognitionRepositoryImpl | Danh sách mô hình và nhận diện ảnh qua server |
| SubmissionRepository | SubmissionRepositoryImpl | Hàng đợi bảng `submission_queue` (ảnh và biển camera), lên lịch SubmissionSyncWorker, danh sách đề xuất đã gửi |
| DirectionsRepository | DirectionsRepositoryImpl | Tìm địa chỉ và tuyến qua VietMap |
| LocationRepository | LocationRepositoryImpl | Vị trí từ Fused Location Provider |
| PhotoProcessor | PhotoProcessorImpl | Đọc, xoay EXIF, nén và cắt ảnh |

Chi tiết loại biển là hộp thoại `SignTypeDetailDialog` dùng chung cho bản đồ và trang tra cứu, không mở trang riêng.
Từ tra cứu, nút **Xem trên bản đồ** điều hướng tới `catalog-map/{mã}`; bản đồ chỉ hiện loại đó và bay tới vùng có biển.
Trang chi tiết đầy đủ của một biển (ảnh, đánh giá, báo cáo) mở từ nút **Đánh giá, báo cáo** trong hộp thoại trên bản đồ.

Tra cứu, chi tiết biển và đề xuất mỗi màn một luồng: `SignCatalogRoute` → `SignCatalogScreen`,
`SignDetailRoute` → danh mục hoặc `SignDetailScreen`, `ReportRoute` → `ReportScreen`,
`SubmissionRoute` → `SubmissionScreen`.

Room dùng `signa.db` phiên bản 5 với các bảng `current_session`, `sign_catalog`, `submission_queue` và `imported_queue`.
Schema 1–5 được xuất tại `app/schemas/com.signa.app.data.local.database.SignaDatabase/`.

| Migration | Thay đổi |
| --- | --- |
| 1 → 2 | Thêm tọa độ nullable cho `traffic_signs` |
| 2 → 3 | Xóa `traffic_signs`, `fake_accounts`, `password_resets` và phiên giả lập cũ |
| 3 → 4 | Tạo `sign_catalog` và `submission_queue` |
| 4 → 5 | Tạo `imported_queue` để ghi nhận các hàng đợi đã nhập |

Khi Room mở `signa.db`, `LegacyQueueImport` chép hàng đợi từ `signa-photo-queue.db/photo_queue`
và `submission.db/submission_queue`. Mỗi nguồn được ghi nhận cùng giao dịch chép và chỉ được xóa
sau khi commit thành công. Nếu lỗi, tệp nguồn còn nguyên để thử lại ở lần mở DB kế tiếp.
Danh mục dùng bộ nhớ đệm mới hoặc dữ liệu đóng gói. `SubmissionRepositoryImpl` hủy hai công việc WorkManager cũ
(`signa-photo-submissions`, `signa-photo-submissions-recovery`) trước khi lên lịch công việc mới.

Camera dùng CameraX thật ở màn lái xe đang hoạt động; hình minh họa chỉ ở trang chuẩn bị. Bản đồ dùng VietMap SDK, GeoJSON, tìm địa chỉ/tuyến và định vị một lần qua LocationRepository; khi thiếu key chỉ có nền trống, chưa có đường phố.
Biển trên bản đồ lấy từ backend theo vùng nhìn qua `SignViewport` do `MapViewModel` giữ.
Khi lọc theo loại, repository chia `signTypeCodes` thành các nhóm tối đa 50 mã và gộp số đếm của từng ô.
Tìm kiếm lọc các biển đang tải theo tên và mã. Chi tiết nhận `signId`.

## Tài khoản và phiên

1. Khi chưa có phiên, ứng dụng mở Đăng nhập. Từ đó, người dùng có thể đăng ký hoặc khôi phục mật khẩu. Các tab chính chỉ xuất hiện khi có phiên hợp lệ.
2. Đăng ký thành công trở về đăng nhập; email trùng và sai mật khẩu có lỗi riêng.
3. Sau khi đăng nhập, ứng dụng lưu phiên trong Room. Khi mở lại, ứng dụng khôi phục phiên còn hạn.
4. Quên mật khẩu → Gửi OTP → nhận mã qua email từ backend → nhập mã và mật khẩu mới.
5. Đổi mật khẩu cần mật khẩu hiện tại. Backend giữ phiên hiện tại khi đổi thành công
   và thu hồi các phiên khác.
6. Đăng xuất, hết hạn hoặc thu hồi phiên đóng khung chính và mở Đăng nhập. Lần đăng nhập tiếp theo mở Bản đồ với lịch sử điều hướng mới.

Phiên dùng `expiresAt` từ server. Nội dung phiên được
mã hóa AES-GCM bằng khóa Android Keystore, dùng IV mới mỗi lần ghi. Database bị loại
khỏi Android backup vì khóa không chuyển sang thiết bị khác. Không lưu mật khẩu thô.
Hết hạn, dữ liệu mã hóa hỏng, phiên giả lập cũ hoặc 401 của request đã xác thực đều hủy phiên.
Xóa phiên theo token cũ bảo toàn lần đăng nhập mới.
Ứng dụng kiểm tra hết hạn cả khi đang mở và khi trở lại foreground.

Cài đặt mặc định: ô tô con, giọng nói bật, đóng góp tắt, chỉ Wi-Fi bật. DataStore
cập nhật từng trường và có trạng thái tải/lỗi/thử lại; enum lạ trở về ô tô con.

## Giao diện tài khoản theo mẫu

`AuthScreen` bố trí form riêng theo từng mode. `AuthInputField` dùng nhãn ngoài,
placeholder, icon và ẩn/hiện mật khẩu. `OtpInput` hiển thị 6 ô nhưng dùng một
BasicTextField để hỗ trợ dán mã, xóa và đọc bằng trợ năng. Gửi lại mã gọi
AuthViewModel → AuthRepository; chỉ xóa mã đang nhập khi gửi lại thành công.

`AccountViewModel` kết hợp phiên với SettingsRepository để hiển thị loại xe đã lưu.
`AccountScreen` nhận dữ liệu/callback và quản lý hộp thoại thông tin cá nhân
và trợ giúp. Với backend thật, mở thông tin cá nhân tải hồ sơ qua `GET /me`
và lưu tên hiển thị qua `PATCH /me`. Loại xe lấy từ cài đặt cục bộ.

## Cấu hình API

Ứng dụng cần backend đang chạy. Để build với một URL cụ thể:

```powershell
.\gradlew.bat :app:assembleDebug -Psigna.apiBaseUrl=http://10.0.2.2:8080/api/v1/
```

Bản debug lấy URL theo thứ tự `-Psigna.apiBaseUrl`, biến môi trường `SIGNA_API_BASE_URL`,
`API_BASE_URL` trong `local.properties`, rồi mặc định emulator ở trên.
URL chỉ có host được bổ sung `/api/v1/`; URL đã có path được chuẩn hóa dấu `/` cuối.
Debug cho phép HTTP để kiểm thử nội bộ. Khi build release, truyền URL HTTPS qua
`-Psigna.apiBaseUrl` hoặc biến môi trường `SIGNA_API_BASE_URL`.

AuthApi gọi các endpoint tài khoản theo `docs/07-api.md`. Đăng nhập gửi
`client: "MOBILE"` và đọc `token`, `expiresAt`, `user`. Hồ sơ đọc và cập nhật qua
`/me`. Đặt lại mật khẩu gửi `email/code/newPassword`; đổi qua `/me/password`
gửi `currentPassword/newPassword`.
OkHttp chỉ gắn Bearer cho API cùng origin/path và phiên REMOTE hợp lệ, không gắn cho
endpoint công khai hoặc upload ngoài origin. Lỗi API được ánh xạ theo `code`
và ngữ cảnh thao tác, với mã HTTP dự phòng. Khi bị giới hạn tần suất, giao diện
hiển thị số giây từ `Retry-After` nếu có. Không ghi log token, mật khẩu hoặc OTP.

API tài khoản được kiểm thử với MockWebServer bằng mẫu phản hồi từ backend Signa.
`AuthRepositoryImplE2eTest` chạy luồng tài khoản JVM với backend dev khi đặt
`SIGNA_E2E_BASE_URL` (ví dụ `http://localhost:8080/api/v1/`) trước khi chạy
`testDebugUnitTest --rerun-tasks`. Test tạo một tài khoản riêng cho mỗi lần chạy.

## Kiểm tra

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
.\gradlew.bat :app:connectedDebugAndroidTest
```

Unit test kiểm tra validation, ViewModel, vòng đời phiên và HTTP giả lập
(serialize DTO, lỗi, timeout, header, 401 và chống xóa phiên mới).
Instrumented test kiểm tra Room trên file thật và migration 1 → 5, gồm chép hàng đợi cũ
và giữ nguồn nếu chép lỗi. Các ca khác kiểm Android Keystore, vòng đời phiên và DataStore.
Kiểm thử lưu trữ chạy trên Android để sử dụng đúng hành vi filesystem của nền tảng.

Bản đồ, key VietMap và xem trước tuyến được ghi riêng tại [MAP_SETUP.md](MAP_SETUP.md).

## Camera thật

`vision/camera/CameraController` sở hữu CameraX Preview và nhả tài nguyên theo
vòng đời màn hình. `ui/drive/DriveRoute` xin quyền và điều khiển tạm dừng;
`DriveScreen` hiển thị trạng thái và lớp phủ `DetectionOverlay` từ ImageAnalysis.
Thiết kế và hướng dẫn kiểm tra nằm trong [CAMERA_SETUP.md](CAMERA_SETUP.md).

## Quy tắc tổ chức và nguồn dữ liệu

- Screen chỉ hiển thị và phát callback. Route nối state, điều hướng và quyền Android. ViewModel gọi hợp đồng domain, không giữ Activity/View/camera session.
- UI chỉ import `domain`, không import `data`. ViewModel cũng không import `vision`: camera trả về `SignSighting`, ảnh chọn từ máy đi qua `PhotoProcessor`, ViewModel chỉ đưa `CaptureSource` (phiên + vị trí mới nhất), còn `vision/geo/ObservationLocator` quyết định vị trí có đủ chính xác để gắn cho khung hình. `ui/drive/components/CameraPreview.kt` và adapter debug `ui/testing/components/TestCameraPreview.kt` gọi thẳng `vision` để giữ PreviewView và CameraX, giống `VietMapView` gọi SDK bản đồ. Phát lại video đi qua interface `ui/drive/replay/VideoReplayRunner`, bản cài đặt nằm trong `src/debug/.../di/DiagnosticsModule`.
- Domain không import Compose, Android framework, Retrofit hoặc Room. Data chịu trách nhiệm API, lưu trữ và mapper. Không đưa DTO backend hoặc Room entity thành state trực tiếp của Screen.
- Backend và VietMap dùng client riêng; không gắn token tài khoản vào request VietMap.
- Các màn thiết kế nằm trong src/debug, không được tham chiếu từ navigation hoặc main. Hồ sơ đăng nhập lấy từ phiên, giữ các thao tác làm mới/sửa tên/đổi mật khẩu thật.

Cấu hình và kiểm chứng tài khoản thật xem [hướng dẫn Android local](../infra/README.md#chạy-tài-khoản-android-qua-usb-trên-windows).

## Nhận diện trên thiết bị

Preview và ImageAnalysis cùng ViewPort. Analyzer nhận khung mới nhất và chạy tiền xử lý, TFLite, NMS và tracker trên cùng luồng. Lớp phủ chiếu box sang PreviewView. Chế độ phát lại debug dùng chung pipeline.

Hai nguồn dùng chung `FrameNormalizer` giữ tỉ lệ và thêm viền về 640 × 480 trước pipeline; ảnh đã đúng kích thước được dùng lại. Pipeline dùng CPU để tạo tensor và lọc kết quả, GPU chạy model nếu hỗ trợ. Box camera được đổi về tọa độ ảnh đã xoay trước khi áp dụng phép chiếu CameraX. Shader GPU tiền xử lý chỉ giữ trong kiểm thử, không còn lớp chọn backend tiền xử lý ở runtime.

```mermaid
flowchart LR
    C[Camera đã xoay] --> N[FrameNormalizer: 640 × 480]
    V[Khung video] --> N
    N --> P[FramePreprocessor: CPU]
    P --> M[SignDetector: GPU, dự phòng CPU]
    M --> D[Lọc kết quả: CPU]
    D --> T[Theo dõi biển: CPU]
```

`DriveViewModel` lấy vị trí từ LocationRepository và cung cấp `CaptureSource` cho camera. Analyzer dùng `ObservationLocator` gắn GPS cho khung giữ ảnh cắt; khi track kết thúc, analyzer trả `SignSighting` và ViewModel gọi `SubmissionRepository.enqueueSighting` để đưa đề xuất vào hàng đợi. [Cấu trúc vision](app/src/main/java/com/signa/app/vision/README.md)

Nguồn đóng gói `assets/sign-catalog-v1.json` phục vụ danh mục tra cứu ban đầu, không phải bộ biển tọa độ
đã được server công nhận. Offline danh mục không đồng nghĩa tải bản đồ nền offline.
