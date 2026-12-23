---
name: signa-android
description: Quy ước viết code Android cho ứng dụng Signa trong thư mục mobile/ (Kotlin, Jetpack Compose, MVVM + Clean Architecture, Hilt, Room, Retrofit, CameraX/LiteRT). Dùng skill này mỗi khi thêm, sửa, refactor hoặc review bất kỳ code nào trong mobile/: màn hình mới, ViewModel, UiState, repository, API/DTO, mapper, Room entity/DAO/migration, DataStore, Hilt module, phần vision trên máy, test hoặc fake — kể cả khi người dùng chỉ nói "thêm nút", "sửa màn bản đồ", "gọi API mới", "viết test cho màn X" mà không nhắc tới kiến trúc.
---

# Viết code Android cho Signa

Ứng dụng nằm ở `mobile/app/src/main/java/com/signa/app/`. Kiến trúc là MVVM + Clean Architecture một module, chia theo tầng: `ui` → `domain` ← `data`, `vision` cài đặt interface của `domain`, `di` nối tất cả.

Skill này tồn tại vì lần rà soát trước tìm thấy những lỗi lặp lại: logic lọc nằm trong Composable, màn không có ViewModel, Screen tự lấy ViewModel, chuỗi tiếng Việt viết cứng trong ViewModel, xử lý lỗi API viết lại ở từng repository, màn này import gói của màn khác. Mục tiêu: code mới không thêm lỗi kiểu đó, và code sửa thì để lại tốt hơn.

Trước khi viết, đọc:

- `references/cau-truc.md` — cây thư mục đích và chỗ đặt từng loại file.
- `references/mau-code.md` — mẫu code cho màn hình, repository, API, mapper, test, fake.

## Quy tắc phụ thuộc

| Tầng | Được import | Không được import |
|---|---|---|
| `ui` | `domain`, `ui/components`, `ui/theme`, `ui/navigation` (chỉ ở Route/NavHost) | `data.*`, DTO, Entity, `*RepositoryImpl`, gói của màn khác |
| `domain` | Kotlin, `kotlinx.coroutines`, `java.time` | `android.*`, `androidx.*`, Retrofit, OkHttp, Room, `kotlinx.serialization`, `data`, `vision`, `ui` |
| `data` | `domain` | `ui`, `vision` |
| `vision` | `domain` | `ui`, `data` |
| `di` | tất cả | — |

Ngoại lệ duy nhất đã chấp nhận: `ui/drive/components/CameraPreview` dùng `vision/camera` và `vision/analyzer`, vì bề mặt camera gắn với vòng đời giao diện.

Lý do: `domain` là phần mô tả nghiệp vụ, phải test được bằng JVM thuần và không đổi khi đổi thư viện mạng hay CSDL. ViewModel chỉ thấy interface nên test thay bằng `Fake*` được.

## Mỗi màn hình: 4 file, mỗi file một việc

| File | Làm | Không làm |
|---|---|---|
| `XxxRoute.kt` | `hiltViewModel()`, `collectAsStateWithLifecycle()`, xin quyền, launcher chọn ảnh, thu `events`, gọi callback điều hướng | Lọc, sắp xếp, tính toán dữ liệu; gọi repository; `LaunchedEffect` chạy nghiệp vụ |
| `XxxScreen.kt` | Nhận `state` + lambda `onXxx`, vẽ giao diện, trạng thái thuần UI (`rememberSaveable` mở/đóng dialog) | `hiltViewModel()`, truy cập repository, `vision`, `Context` cho nghiệp vụ |
| `XxxUiState.kt` | `data class` dữ liệu thuần + enum lỗi | `Bitmap`, `Context`, `Uri` của Android, `Flow`, chuỗi hiển thị |
| `XxxViewModel.kt` | `@HiltViewModel`, `MutableStateFlow` private + `state` public, gọi repository, bắt lỗi, cập nhật state | `Context`, `R.string` dạng câu chữ cứng, `Dispatchers.IO` viết cứng, import `data`/`vision` |

Thêm `XxxEvent.kt` khi có sự kiện một lần (điều hướng, snackbar): `Channel<XxxEvent>(Channel.BUFFERED)` trong ViewModel, `receiveAsFlow()` ra ngoài, Route thu trong `LaunchedEffect`. Đây là mẫu `ui/auth` đang dùng.

**Một thư mục màn hình — một ViewModel.** Nếu thấy cần ViewModel thứ hai, đó là dấu hiệu khối đó nên có thư mục con riêng (như `map/directions/`). Không bao giờ gom 3 ViewModel vào một Route.

**Logic dẫn xuất (lọc, sắp xếp, nhóm, ghép danh mục với biển) nằm trong ViewModel**, đưa ra UiState đã sẵn để vẽ. Lý do: Composable chạy lại liên tục và không test được bằng unit test; MapRoute từng lọc biển trong `remember` và đó là chỗ lệch MVVM rõ nhất.

**Xoay màn hình không được chạy lại việc nặng.** Việc dài (chạy pipeline video, tải ảnh) đặt trong `viewModelScope`, không đặt trong `LaunchedEffect` của Composable.

## Chuỗi và lỗi

- Mọi chữ người dùng thấy nằm trong `res/values/strings.xml` (hoặc `sign_map_strings.xml` cho bản đồ). Không viết câu tiếng Việt trong file `.kt` ngoài comment và log.
- ViewModel báo lỗi bằng enum (`SettingsError.Read`) hoặc `@StringRes Int`; Screen gọi `stringResource(...)`. Test kiểm tra bằng `R.string.xxx` như `SignDetailViewModelTest`.
- Lỗi từ backend: repository bọc mọi lời gọi Retrofit bằng `apiCall(json) { ... }` (`data/remote/signa/error/ApiCall.kt`), rồi đổi `ApiException` sang lỗi domain (`SignError`, `RecognitionError`, `AuthError`). Không tự `catch (HttpException)` và tự parse body — `RecognitionRepositoryImpl` đang làm vậy và là nợ cần trả.
- Bắt `CancellationException` thì ném lại.

## Repository và dữ liệu

- Interface ở `domain/repository/<ChủĐề>Repository.kt`, cài đặt ở `data/repository/<ChủĐề>RepositoryImpl.kt`, bind trong `di/RepositoryModule.kt`. `RepositoryModule` chỉ chứa repository; session, cipher, client đặt ở module riêng.
- Repository có trạng thái hoặc cache (Flow, mutex, bộ nhớ đệm) phải `@Singleton`. Không chắc thì để `@Singleton` — nhiều instance của repository có trạng thái là lỗi khó thấy.
- Đổi DTO/Entity ↔ domain chỉ trong `data/mapper/<ChủĐề>Mapper.kt` bằng `toDomain()` / `toDto()` / `toEntity()`. DTO và Entity không đi ra khỏi `data`.
- Không có tầng use case. Logic dùng chung nhiều ViewModel đặt trong repository (ví dụ `SubmissionRepository.enqueueSighting`). Không tạo lớp chỉ chuyển tiếp lời gọi.
- Room: một database `SignaDatabase`. Thêm bảng/cột thì tăng `version`, viết `Migration` trong `DatabaseMigration.kt`, commit file schema mới trong `app/schemas/`, thêm ca vào `DatabaseMigrationTest`. Không tạo database mới, không dùng `fallbackToDestructiveMigration`, không gọi `deleteDatabase` lúc khởi động.
- Đọc file/asset, giải mã ảnh, I/O: trong hàm `suspend` của repository hoặc `vision`, chạy trên dispatcher được inject (`@IoDispatcher` / `@DefaultDispatcher` từ `di/CoroutineModule`; nếu qualifier chưa có thì thêm vào đó). Không đọc file trong `@Provides` của Hilt.
- Việc phải sống sót khi rời màn (gửi đề xuất) dùng `@ApplicationScope` hoặc WorkManager, không dùng `GlobalScope`.

## Model domain lấy từ đâu

Đi theo chuỗi: yêu cầu `FR-xx` trong `docs/02-dac-ta-yeu-cau.md` → bảng trong `docs/06-co-so-du-lieu.md` → endpoint trong `docs/07-api.md` → DTO khớp JSON → domain model.

- Tên trường theo hợp đồng API (`signTypeCode`, `headingDeg`).
- Nullable theo cột CSDL (`NULL` → `?`).
- Thay cấu trúc JSON bằng kiểu chung của app (`location {lat,lng}` → `GeoPoint`; trạng thái cần rẽ nhánh → `enum`).
- Đặt trong `domain/model/<chủ đề>/`, mỗi khái niệm một file, tên là danh từ không hậu tố.
Nếu API trong `docs/07-api.md` chưa có thứ cần dùng, dừng lại và nói với người dùng — đừng tự bịa endpoint.

## Quy trình thêm một tính năng

1. Model trong `domain/model/<chủ đề>/`.
2. Hàm trong interface `domain/repository/<ChủĐề>Repository`.
3. Nếu gọi backend: `data/remote/signa/api/<ChủĐề>Api`, `dto/<ChủĐề>Dto`, hàm trong `data/mapper/<ChủĐề>Mapper`.
4. Cài đặt trong `<ChủĐề>RepositoryImpl` (bọc `apiCall`). Repository mới → bind trong `RepositoryModule`.
5. Màn hình: `ui/<tab>/<màn>/` đủ Route, Screen, UiState, ViewModel (+ `components/`, `Event` nếu cần). Chuỗi vào `strings.xml`.
6. Điều hướng: hằng số/hàm trong `ui/navigation/AppRoutes.kt`, `composable(...)` trong `MainNavHost.kt` hoặc `AuthNavHost.kt`. Màn không tự gọi `navController`.
7. Test: `Fake<Repository>` trong `src/test/.../fake/` (dùng lại nếu đã có), `XxxViewModelTest` trong `src/test/` đúng cây thư mục của màn. `@Preview` với dữ liệu trong `src/debug/.../preview/PreviewSample.kt`.

Mẫu cụ thể cho từng bước ở `references/mau-code.md`.

## Đang chuyển cấu trúc

Mã hiện tại còn theo cấu trúc cũ (`ui/signcatalog`, `ui/recognition`, `ui/directions`, `domain/usecase`, 3 database). Cấu trúc đích ở `references/cau-truc.md`.

- File **mới** đặt theo cấu trúc đích.
- Khi sửa một file cũ, không tự di chuyển nó trong cùng thay đổi — di chuyển file là một commit riêng, vì nó làm đổi package, tên ảnh snapshot và gây xung đột với nhánh của người khác. Nếu việc chuyển là cần thiết, nói với người dùng.
- Đừng làm nợ cũ tệ thêm: sửa một màn đang vi phạm (MapRoute lọc trong UI, VideoReplayRoute không có ViewModel, SignCatalogScreen/SignDetailScreen gọi `hiltViewModel()`) thì ít nhất không thêm logic mới vào chỗ sai.

## Kiểm tra trước khi báo xong

1. Chạy script kiểm tra kiến trúc, đọc kết quả, sửa vi phạm do thay đổi của mình gây ra:

   ```bash
   python -I .claude/skills/signa-android/scripts/check_architecture.py mobile/app/src
   ```

   Script in ra `file:dòng` cho từng vi phạm. Để chỉ xem file mình vừa sửa, thêm `--only` kèm danh sách file (ví dụ lấy từ `git diff --name-only -- mobile/`). Lần chạy toàn bộ đầu tiên có khoảng 5 lỗi và 110 cảnh báo, đều là nợ cũ đã biết. Mục tiêu là thay đổi của mình không thêm vi phạm mới. Vi phạm trong file mình không đụng tới là nợ cũ — nhắc tới nếu liên quan, đừng tự sửa lan ra. `ui/settings` đạt 0 vi phạm, dùng làm mẫu đối chiếu.
2. Build và test giống CI (`.github/workflows/mobile.yml`), chạy trong `mobile/`:

   ```bash
   ./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lint
   ```

   Đổi giao diện màn có snapshot thì chạy `./gradlew :app:recordPaparazziDebug` và nói rõ ảnh nào đã đổi.
3. Báo cáo thật: test nào chạy, test nào không chạy được và vì sao.

## Danh sách tự soát

- [ ] Không import ngược tầng (bảng phụ thuộc ở trên).
- [ ] Mỗi màn có Route/Screen/UiState/ViewModel; Screen không gọi `hiltViewModel()`.
- [ ] Route không lọc/tính toán; mọi logic trong ViewModel.
- [ ] UiState không có `Bitmap`/`Context`/`Flow`.
- [ ] Không có câu tiếng Việt trong `.kt` (trừ comment, log).
- [ ] Gọi backend qua `apiCall`; lỗi đổi sang enum domain.
- [ ] Không gọi thẳng `Dispatchers.IO/Default` trong `ui`/`data`; dùng dispatcher inject.
- [ ] Màn không import gói của màn khác; thứ dùng chung đặt ở `ui/components`.
- [ ] Repository có trạng thái là `@Singleton`; `RepositoryModule` chỉ có repository.
- [ ] Đổi Room → version + migration + schema + test.
- [ ] Có `XxxViewModelTest` dùng `Fake*`; fake chỉ nằm trong `src/test`.
- [ ] Không thêm thư viện trùng chức năng (JSON dùng kotlinx.serialization, không viết code mới bằng Gson/Moshi; riêng dependency `gson` phải giữ vì VietMap nạp nó lúc chạy, gỡ là app crash khi mở); phiên bản thư viện mới phải là bản stable.
