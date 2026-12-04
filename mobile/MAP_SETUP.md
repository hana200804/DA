# Bản đồ và xem trước tuyến đường

## Phần đã triển khai

- VietMap Android SDK 4.1.1 trong Compose qua AndroidView, quản lý lifecycle và giữ logo/attribution.
- Bản đồ nền thật. Khi camera bản đồ dừng, `SignViewport` trong `MapViewModel` gọi backend lấy biển hoặc cụm biển trong vùng nhìn và vẽ bằng GeoJSON + SymbolLayer. Mỗi biển vẽ bằng ảnh loại biển trong danh mục, nhỏ dần khi thu nhỏ bản đồ.
- Vào tab Bản đồ thì app tự định vị một lần và bay camera tới vị trí của bạn; không còn thẻ "Vị trí hiện tại".
- Phía trên có logo Signa, ô tìm kiếm, và hàng dưới gồm nút lọc tròn tách riêng cùng các chip Địa chỉ/Biển báo.
- Bảng **Lọc Biển Báo** cho tìm, lọc theo nhóm và chọn từng loại biển trên lưới 2 cột. Thay đổi chỉ có hiệu lực khi bấm **Áp dụng**. Nhóm và các loại bị ẩn lưu trong DataStore, giữ khi mở lại app.
- Chạm biển mở hộp thoại chi tiết (mã, tên, mô tả, ảnh lấy từ danh mục), có nút mở trang đánh giá, báo cáo. Trang tra cứu dùng chung hộp thoại này; nút **Xem trên bản đồ** đưa camera tới vùng có loại biển đó.
- Hai chế độ tìm kiếm: **Địa chỉ** gọi Autocomplete v4/Place v4; **Biển báo** tìm không dấu theo tên, mã, vị trí trong các biển đang tải. Chạm ra ngoài ô nhập thì đóng bàn phím và gợi ý.
- Màn bản đồ có ba trạng thái (`MapPanel`):
  - **Khám phá**: logo, thanh tìm kiếm, nút lọc, hàng chip và số biển.
  - **Thông tin địa điểm**: chọn gợi ý, chạm địa danh (nhãn điểm có `name` trong style VietMap) hoặc nhấn giữ bản đồ thì hiện thẻ với tên, địa chỉ, khoảng cách tới bạn, số biển trong bán kính 500 m và các nút **Đường đi**, Chia sẻ, Sao chép tọa độ. Chưa tính tuyến ở bước này.
  - **Xem tuyến**: bấm **Đường đi** thì hiện khung hai ô điểm đầu (mặc định vị trí của bạn) và điểm đến, nút đảo chiều, menu chọn điểm đầu trên bản đồ hoặc dùng vị trí của bạn. App gọi Route v4 (hồ sơ ô tô), vẽ đường, thu phóng theo tuyến. Thẻ dưới chỉ có tên và địa chỉ điểm đến, điểm đầu, khoảng cách và thời gian. Không có chọn loại xe, xem toàn tuyến, tính lại tuyến hay dẫn đường.
  - Back đi lần lượt Xem tuyến → Thông tin → Khám phá.
- Bản đồ chỉ mở sau khi đăng nhập. Từ chối quyền/GPS tắt/timeout được báo riêng; không dùng tọa độ biển làm điểm xuất phát.
- Hủy truy vấn cũ khi nhập hoặc chọn điểm khác; debounce tìm kiếm 450 ms, tối thiểu 3 ký tự. Thay đổi điểm đầu hoặc điểm đến sẽ xóa kết quả tuyến cũ.
- Lỗi mạng, thiếu key, quyền dịch vụ, hạn mức, không tìm thấy đường và dữ liệu không hợp lệ có thông báo riêng. Không tự tạo đường thẳng hoặc số liệu giả khi API thất bại.

## Cấu hình key

Trong `mobile/local.properties`, giữ dòng `sdk.dir` và thêm key của bạn:

```properties
VIETMAP_API_KEY=key_ban_do
VIETMAP_SEARCH_API_KEY=key_tim_kiem_va_chi_duong
```

Nếu dịch vụ chỉ đường dùng key riêng, thêm `VIETMAP_ROUTE_API_KEY`. Khi không có dòng này, app dùng key search cho Route. Khi không có key search, app dùng key bản đồ cho tìm kiếm. Có thể dùng biến môi trường cùng tên; key phải được cấp quyền cho đúng dịch vụ.

Build lại sau khi đổi key:

```powershell
.\gradlew.bat :app:assembleDebug :app:installDebug
```

`local.properties` không được commit. Không đưa key/URL chứa key vào log hoặc chat. Client VietMap tách khỏi client tài khoản, không gửi Bearer token và không theo redirect. **Key đọc qua BuildConfig vẫn nằm trong APK**; cách này không biến key thành bí mật trên Android. Khi phát hành, cấu hình giới hạn key theo khả năng nhà cung cấp và cân nhắc proxy backend cho Web API.

## Trách nhiệm mã nguồn

| Phần | Vị trí trong `app/src/main/java/com/signa/app/` |
| --- | --- |
| Tọa độ, điểm đến, tuyến, lỗi | `domain/model/map/GeoPoint.kt`, `domain/model/map/Directions.kt` |
| Vùng nhìn, cụm biển, kết quả theo vùng | `domain/model/map/MapViewport.kt`, `MapCluster.kt`, `VisibleSigns.kt` |
| Hợp đồng tìm kiếm/chỉ đường | `domain/repository/DirectionsRepository.kt` |
| Retrofit, DTO, key interceptor, giải mã polyline | `data/remote/vietmap/` |
| Gọi dịch vụ, kiểm tra phản hồi, ánh xạ lỗi | `data/repository/DirectionsRepositoryImpl.kt` |
| Cấp dependency | `di/NetworkModule.kt` (DirectionsApi), `di/RepositoryModule.kt` |
| Lấy vị trí thiết bị | `data/repository/LocationRepositoryImpl.kt` |
| Biển theo vùng, bộ lọc nhóm và loại bị ẩn | `data/repository/SignRepositoryImpl.kt`, `MapFilterRepositoryImpl.kt`, `data/local/datastore/MapFilterDataStore.kt` |
| Tải biển theo vùng nhìn, lọc nhóm/loại, tìm vùng có một loại biển, chọn biển | `ui/map/MapViewModel.kt` (lớp `SignViewport`) |
| State tìm/lọc biển theo tốc độ và định vị | `ui/map/MapViewModel.kt` |
| State tìm địa chỉ/chọn điểm/tính tuyến, hủy tác vụ cũ | `ui/map/directions/DirectionsViewModel.kt` |
| Xin quyền và nối state với UI | `ui/map/MapRoute.kt` |
| Compose và thẻ kết quả | `ui/map/MapScreen.kt`, `ui/map/directions/components/DirectionsPanel.kt` |
| Render SDK, line/marker, camera và lifecycle | `ui/map/components/VietMapView.kt`, `SignMarker.kt` |
| Bảng Lọc Biển Báo | `ui/map/components/SignFilterSheet.kt` |
| Hộp thoại chi tiết biển trên bản đồ | `ui/map/MapScreen.kt` (`SignDetailDialog`) |
| Hộp thoại chi tiết loại biển và ảnh biển dùng chung | `ui/components/SignTypeDetailDialog.kt`, `ui/components/SignTypeIcon.kt` |

Không gọi Retrofit/GPS bên trong Composable. Bản đồ không lưu biển vào Room; biển luôn lấy từ backend theo vùng nhìn.

## Kiểm chứng

- 50 unit test: gồm lỗi HTTP, key riêng/dùng chung, không gửi token tài khoản, ref ID, tọa độ, polyline, thời gian milliseconds, trọng lượng xe tải, redirect và chống kết quả cũ ghi đè state.
- Build debug thành công; lint 0 lỗi, 54 cảnh báo. 13 kiểm thử Android Room/Keystore/DataStore đã qua ở mốc trước; chưa chạy lại trong phần này vì không sửa schema/lưu trữ.
- Đã gọi Autocomplete, Place và Route thành công với key cấu hình trên máy; không lưu giá trị key trong báo cáo.
- Ở mốc trước khi đổi giao diện: tuyến thu phóng thấy cả hai đầu phía trên thẻ; nhấn giữ chọn điểm và xóa điểm hoạt động. Chọn loại xe đã bỏ khỏi màn bản đồ.
- Lần đổi giao diện này: unit test `DirectionsViewModelTest` và `SignViewportViewModelTest` qua, gồm chọn điểm đầu, ẩn gợi ý, chỉ gửi các loại đang hiện, không gọi API khi ẩn hết loại, lưu nhóm và loại bị ẩn cùng lúc. Ảnh Paparazzi của `MapScreenSnapshotTest` đã ghi vào `app/src/test/snapshots/images/`, bản sao xem nhanh ở `screenshots-preview/ban-do/`. Bộ lọc thêm khóa DataStore `map_hidden_sign_types`; chưa chạy lại kiểm thử Android trên thiết bị.
- Trên emulator (kết quả trước khi bỏ chế độ khách): tìm “Hoan Kiem”, chọn Phường Hoàn Kiếm, cấp quyền vị trí và GPS giả lập tại Hà Nội; API trả tuyến 995 m, khoảng 3–4 phút. Đây là kết quả một lần thử, có thể thay đổi theo thời điểm/điểm xuất phát.

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

## Phạm vi còn lại

Hiện là **xem trước tuyến đường**, chưa có dẫn đường từng chặng, đọc rẽ bằng giọng nói, bám vị trí liên tục, tự tính lại khi đi lệch tuyến hoặc nhận diện tự động khi dẫn đường. Chưa đo GPS/độ trễ/pin trên điện thoại thật.

Biển trên bản đồ đến từ backend, cần mạng; chưa có tải trước vùng (FR-15) và cảnh báo biển phía trước. Danh mục loại biển ngoại tuyến không đồng nghĩa đã tải bản đồ nền hoặc tuyến để dùng offline.

## Tài liệu dịch vụ

- [Autocomplete v4](https://maps.vietmap.vn/docs/map-api/autocomplete-version/autocomplete-v4/)
- [Place v4](https://maps.vietmap.vn/docs/map-api/place-v4/)
- [Route v4](https://maps.vietmap.vn/docs/map-api/route-version/route-v4/)
