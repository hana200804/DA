# Cấu trúc đích của mobile/

Gốc mã nguồn: `mobile/app/src/main/java/com/signa/app/`. File mới đặt theo cây này. Chú thích `[cũ: ...]` cho biết code hiện tại còn nằm ở đâu.

## Mục lục

1. Mã nguồn `main`
2. Thư mục test
3. Đặt tên
4. Nguồn dữ liệu theo thư mục

## 1. Mã nguồn `main`

```text
com/signa/app/
├── MainActivity.kt                    Activity duy nhất
├── SignaApplication.kt                @HiltAndroidApp
│
├── ui/                                PRESENTATION (MVVM)
│   ├── auth/                          Đăng nhập, đăng ký, quên mật khẩu, OTP
│   │   ├── AuthRoute.kt  AuthScreen.kt  AuthUiState.kt  AuthEvent.kt  AuthViewModel.kt
│   │   └── components/                AuthInputField, OtpInput, RecoveryIllustration
│   ├── map/                           Tab Bản đồ
│   │   ├── MapRoute.kt  MapScreen.kt  MapUiState.kt  MapViewModel.kt
│   │   ├── components/                VietMapView, SignMarker, SignFilterSheet, MapIllustration
│   │   └── directions/                Chỉ đường  [cũ: ui/directions]
│   │       ├── DirectionsUiState.kt  DirectionsViewModel.kt
│   │       └── components/            DirectionsPanel
│   ├── drive/                         Tab Lái xe (camera nhận diện trên máy)
│   │   ├── DriveRoute.kt  DriveScreen.kt  DriveUiState.kt  DriveViewModel.kt
│   │   ├── components/                CameraPreview, DetectionOverlay, CameraIllustration
│   │   └── replay/                    Phát lại video  [cũ: ui/drive/VideoReplayRoute.kt, chưa có ViewModel]
│   │       └── VideoReplayRoute.kt  VideoReplayScreen.kt  VideoReplayUiState.kt  VideoReplayViewModel.kt
│   ├── sign/                          Tab Biển báo
│   │   ├── catalog/                   Tra cứu loại biển  [cũ: ui/signcatalog]
│   │   ├── recognition/               Chụp ảnh gửi server nhận diện  [cũ: ui/recognition]
│   │   └── detail/                    Chi tiết, đánh giá, báo cáo biển  [cũ: ui/signdetail]
│   │       └── components/            SignPhotoGallery
│   ├── settings/                      Tab Cài đặt (mẫu chuẩn nhất để bắt chước)
│   ├── account/                       Tab Tài khoản
│   │   ├── AccountRoute.kt  AccountScreen.kt  AccountUiState.kt  AccountViewModel.kt
│   │   ├── components/                AccountHeader
│   │   ├── submission/                Đề xuất của tôi  [cũ: ui/submission]
│   │   └── report/                    Báo cáo của tôi  [cũ: ui/report]
│   ├── navigation/                    SignaApp, SignaAppViewModel, SignaAppUiState,
│   │                                  AuthNavHost, MainNavHost, MainBottomBar, AppRoutes
│   ├── components/                    Composable/tiện ích UI dùng ở ≥ 2 màn
│   │                                  (SignaPage, SignaPrimaryButton, SignTypeIcon, SpeedLimitBadge…)
│   └── theme/                         Color, Type, Shape, Theme
│
├── domain/                            DOMAIN (Kotlin thuần)
│   ├── model/
│   │   ├── auth/                      User, Session, PasswordResetChallenge, AuthError
│   │   ├── location/                  DeviceLocation
│   │   ├── map/                       GeoPoint, MapViewport, MapCluster, VisibleSigns, Directions
│   │   ├── recognition/               RecognitionModel, RecognitionResult, Detection, RecognitionError,
│   │   │                              PreparedPhoto, ImageBox, ImageSize, VisionDetection, VisionFrame,
│   │   │                              SignSighting, CameraStatus
│   │   ├── report/                    Report, ReportDraft, ReportReason, ReportPhoto, ReportReceipt,
│   │   │                              ReportStatus, ReportResolution, ReportPage
│   │   ├── settings/                  AppSettings, VehicleType
│   │   ├── sign/                      Sign, SignDetail, SignRating, SignError, SignCatalog,
│   │   │                              SignCategory, SignType
│   │   └── submission/                Submission, QueuedSubmission, SubmissionSource,
│   │                                  SubmissionStatus, SubmissionPage
│   ├── repository/                    Interface: Auth, SignCatalog, Sign, Report, Recognition,
│   │                                  Submission, Directions, Location, Settings, MapFilter (…Repository)
│   └── vision/                        PhotoProcessor (interface)
│   (không có usecase/  [cũ: domain/usecase/SubmitDetectionUseCase → SubmissionRepository.enqueueSighting])
│
├── data/                              DATA
│   ├── remote/
│   │   ├── signa/                     Backend Spring Boot
│   │   │   ├── api/                   <ChủĐề>Api (Retrofit)
│   │   │   ├── dto/                   <ChủĐề>Dto.kt (@Serializable, khớp docs/07-api.md)
│   │   │   ├── client/                ApiClientFactory, ApiConfig
│   │   │   ├── interceptor/           SessionInterceptor
│   │   │   └── error/                 ApiCall (apiCall), ApiException
│   │   └── vietmap/                   api/DirectionsApi, dto/DirectionsDto, client/VietMapClientFactory,
│   │                                  PolylineDecoder
│   ├── local/
│   │   ├── database/                  SignaDatabase (một DB), DatabaseMigration
│   │   │   ├── dao/                   SessionDao, SignCatalogDao, SubmissionDao
│   │   │   └── entity/                SessionEntity, SignCatalogEntity, SubmissionEntity
│   │   │   [cũ: còn SignCatalogDatabase, SubmissionDatabase riêng]
│   │   ├── datastore/                 SettingsDataStore, MapFilterDataStore
│   │   ├── security/                  SessionCipher, KeystoreSessionCipher
│   │   └── session/                   SessionManager, SessionRecord, SessionStore, SessionStoreImpl
│   ├── mapper/                        <ChủĐề>Mapper.kt
│   ├── repository/                    <ChủĐề>RepositoryImpl.kt
│   └── worker/                        SubmissionSyncWorker
│
├── vision/                            AI TRÊN MÁY (không cần mạng)
│   ├── camera/                        CameraController (CameraX)
│   ├── analyzer/                      FrameAnalyzer, FramePreprocessor, VisionPipeline
│   ├── detector/                      SignDetector (LiteRT, kiểm SHA-256), DetectionDecoder (NMS)
│   ├── tracker/                       SignTracker (bỏ phiếu nhãn)
│   ├── geo/                           ObservationLocator
│   ├── photo/                         PhotoProcessorImpl, PhotoFileProvider
│   └── replay/                        VideoReplay
│
└── di/                                NetworkModule, DatabaseModule, DataStoreModule,
                                       SessionModule (SessionCipher, SessionStore),
                                       RepositoryModule (chỉ repository), VisionModule,
                                       WorkerModule,
                                       CoroutineModule (ApplicationScope, dispatcher qualifier, Clock)
```

Tài nguyên:

```text
app/src/main/
├── AndroidManifest.xml
├── assets/   sign-catalog-v1.json, models/{yolov8n-640-fp16.tflite, model.json, labels.json}
└── res/      drawable/ic_*.xml, mipmap-*/, values/{strings, sign_map_strings, colors, themes}.xml,
              xml/{backup_rules, data_extraction_rules, photo_file_paths}.xml
app/schemas/com.signa.app.data.local.database.SignaDatabase/<version>.json
```

## 2. Thư mục test

```text
app/src/
├── debug/java/com/signa/app/preview/      PreviewSample.kt (UiState mẫu), ScreenPreview.kt (@Preview)
├── testDebug/java/com/signa/app/preview/  ScreenSnapshotTest.kt (Paparazzi)
├── test/
│   ├── java/com/signa/app/                Cùng cây với main
│   │   ├── fake/                          Fake<Interface>, MemorySessionStore, TestSigns
│   │   ├── data/                          mapper/, remote/, repository/ (MockWebServer)
│   │   ├── ui/<tab>/<màn>/                <Màn>ViewModelTest, <Màn>SnapshotTest
│   │   └── vision/                        tracker/, geo/, photo/, PythonVisionParityTest
│   ├── resources/                         signa-auth/*.json (phản hồi API mẫu), vision/ (ảnh + tensor)
│   └── snapshots/images/                  Ảnh Paparazzi tự sinh
└── androidTest/                           Room/migration, DataStore, Keystore, camera, LiteRT, replay
```

Không có `ExampleUnitTest` / `ExampleInstrumentedTest`. Fake không bao giờ nằm trong `main`.

## 3. Đặt tên

| Loại | Mẫu | Ví dụ |
|---|---|---|
| Domain model | Danh từ | `Sign`, `Submission` |
| Lỗi domain | `<ChủĐề>Error` (enum/sealed) | `SignError`, `RecognitionError` |
| Interface repository | `<ChủĐề>Repository` | `SignRepository` |
| Cài đặt | `<ChủĐề>RepositoryImpl` | `SignRepositoryImpl` |
| Retrofit | `<ChủĐề>Api` | `SignApi` |
| DTO | `<Tên>Dto` | `SignDto` |
| Room | `<Tên>Entity`, `<Tên>Dao` | `SubmissionEntity` |
| Mapper | `<ChủĐề>Mapper.kt`, hàm `toDomain()` / `toDto()` / `toEntity()` | `SignMapper.kt` |
| Màn hình | `<Màn>Route/Screen/UiState/ViewModel/Event` | `DriveViewModel` |
| Lỗi UI | `<Màn>Error` enum trong UiState | `SettingsError` |
| Test | `<Lớp>Test`, snapshot `<Màn>SnapshotTest` | `DriveViewModelTest` |
| Fake | `Fake<Interface>` | `FakeSignRepository` |
| Chuỗi | `<màn>_<ý nghĩa>` trong `strings.xml` | `sign_report_description_required` |

## 4. Nguồn dữ liệu theo thư mục

| Thư mục | Nguồn |
|---|---|
| `data/remote/signa/` | Backend Signa (auth, danh mục, biển, báo cáo, nhận diện YOLOv5/v8/DETR, đề xuất) |
| `data/remote/vietmap/` | VietMap (tìm địa điểm, chỉ đường) |
| `data/local/` | Trên máy: Room, DataStore, Keystore |
| `vision/` | YOLOv8n TFLite trên máy, tracker, gắn GPS |
| `data/repository/` | Chọn nguồn. Chỉ `Api` → backend; chỉ `DataStore`/`Context` → trên máy; `Api` + `Dao` → lưu máy và đồng bộ |

Gom cụm đề xuất, điểm tin cậy và phê duyệt biển là việc của backend (ADR-0004, ADR-0007). App chỉ gửi đề xuất và hiển thị kết quả, không tự quyết biển nào là thật.
