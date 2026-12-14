# Camera lái xe

## Phạm vi

- CameraX 1.6.1 dùng camera sau cho Preview và ImageAnalysis. Mô hình YOLOv8n 640 FP16 chạy trong ứng dụng kể cả khi mất mạng.
- Chỉ xin quyền CAMERA sau khi người dùng bấm **Lái xe → Bắt đầu lái xe**. Từ chối vẫn có thể kết thúc và dùng các phần còn lại.
- Có cấp lại quyền, mở cài đặt, tạm dừng, bật lại và thử lại khi lỗi. Khi quay lại từ cài đặt, app kiểm tra lại quyền.
- Không mở camera ở tab Lái xe trước khi bắt đầu. Nhả Preview khi tạm dừng, màn hình mất RESUMED, kết thúc hoặc Composable bị hủy. Quay lại foreground thì mở lại nếu người dùng chưa tạm dừng.
- Dùng trạng thái STREAMING của PreviewView để báo có hình; không báo thành công ngay khi bind. Nếu không nhận được hình trong 15 giây, hiện lỗi để thử lại.
- Preview ưu tiên 1280 × 720 và dùng FILL_CENTER, có thể cắt mép ảnh để lấp khung. ImageAnalysis ưu tiên 640 × 480 để giảm lượng pixel phải sao chép và xử lý. CameraX có thể chọn kích thước khác tùy thiết bị.
- Theo dõi xoay display; Activity tái tạo sẽ tạo lại session. Giữ màn hình sáng chỉ khi Preview đang stream.
- Track xác nhận hiển thị khung, mã, tên và độ tin cậy. Màn hình có FPS phân tích và báo lỗi khi không nạp được mô hình hoặc sai SHA-256.
- Tài khoản bật đóng góp có thể cấp quyền vị trí chính xác. Mỗi tài khoản tự bật lựa chọn này trong Cài đặt, kể cả sau khi nâng cấp từ bản lưu lựa chọn chung trên thiết bị. Track kết thúc có ảnh cắt và GPS hợp lệ được lưu vào hàng đợi đề xuất, theo cài đặt chỉ gửi qua Wi-Fi. Vị trí và hướng lấy tại khung giữ ảnh cắt.
- Các giá trị tốc độ và giới hạn chưa biết hiển thị `--`.

## Cấu trúc

```text
ui/drive/
├── DriveRoute.kt                     # Xin quyền, trạng thái thao tác, mở Settings
├── DriveScreen.kt                    # Trang chuẩn bị (DriveIntroScreen) và màn camera
├── DriveUiState.kt                   # Trạng thái camera và thao tác
├── DriveViewModel.kt                 # GPS, CaptureSource và gửi đề xuất
└── components/                       # CameraPreview, DetectionOverlay, CameraIllustration

domain/model/recognition/CameraStatus.kt  # Trạng thái thiết bị
vision/camera/
└── CameraController.kt               # CameraX, lifecycle, rotation, nhả tài nguyên

src/debug/java/com/signa/app/
├── ui/drive/replay/                  # Chọn video, chạy và hiển thị kết quả
├── ui/testing/                       # Đo camera, GPS và thông tin phiên bản
└── vision/replay/                    # Đưa khung video vào pipeline dùng chung
```

Session không nằm trong ViewModel hoặc singleton Hilt vì giữ View và LifecycleOwner của màn hình. Session unbind Preview và ImageAnalysis do nó sở hữu. Callback bất đồng bộ đến sau khi đóng session không được mở lại camera.

CameraX chỉ giữ khung chờ mới nhất. Pipeline trong `vision/` xử lý trên luồng phân tích và chuyển kết quả về UI.

## Chạy và kiểm tra

```sh
cd mobile
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lint
./gradlew :app:connectedDebugAndroidTest
```

Kiểm thử thiết bị `CameraControllerTest` cần thiết bị/emulator có camera sau. Test kiểm tra frame STREAMING và CameraManager availability khi tạm dừng, bật lại, background, foreground và rời preview. Thiết bị không có camera sau sẽ bỏ qua test này.

Chạy riêng test sau khi build (chọn đúng thiết bị bằng `adb -s ...` nếu có nhiều thiết bị):

```powershell
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -e class com.signa.app.vision.camera.CameraControllerTest com.signa.app.test/androidx.test.runner.AndroidJUnitRunner
```

### Kết quả tại mốc camera

- Assemble debug và APK androidTest thành công; 50 unit test đạt; lint 0 lỗi, 58 cảnh báo.
- `CameraControllerTest` (khi còn tên `CameraPreviewLifecycleTest`): 1 test đạt trên emulator API 36.1 với camera sau emulated. Đã xác nhận tài nguyên camera mở/đóng qua CameraManager, không chỉ kiểm tra nhãn UI.
- Luồng UI (khi còn chế độ khách): từ chối rồi cấp lại quyền; có hình camera; tạm dừng/bật lại; xoay ngang/dọc; Kết thúc/Back rồi bắt đầu phiên mới đều qua. Từ chối hai lần → mở Settings → cho phép khi dùng app → trở lại có hình.
- Không có lỗi AndroidRuntime trong phiên thử. Chưa thử camera vật lý hoặc đo hiệu năng trên điện thoại thật. Hình màu trên ảnh nghiệm thu là feed camera của emulator, không phải kết quả nhận diện AI.

Kịch bản kiểm tra thủ công:

1. Đăng nhập, mở tab Lái xe: chưa xin quyền, chưa mở camera.
2. Bắt đầu → từ chối quyền: có hướng dẫn, nút cấp quyền/cài đặt và kết thúc; không crash.
3. Cấp quyền khi dùng ứng dụng: có hình camera và FPS. Khi biển được xác nhận, kiểm tra khung, mã, tên và độ tin cậy.
4. Tạm dừng: hình được che, camera được nhả. Bật lại: có hình mới.
5. Home → mở lại app; xoay màn hình; bấm Back hoặc Kết thúc; mở lại phiên mới. Kiểm tra tài nguyên camera và không lỗi vòng đời.
6. Từ chối nhiều lần → mở Settings, cấp quyền rồi trở lại. Các tab khác vẫn dùng được.
7. Trên điện thoại thật: thử camera đang bị ứng dụng khác chiếm, chính sách thiết bị chặn camera, màn hình khóa, chất lượng ảnh, xoay 180° và nhiệt/pin. Các trường hợp này không được coi là đã nghiệm thu chỉ qua emulator.

Trong bản debug, `adb logcat -s SignaVision:D` hiển thị độ phân giải ImageAnalysis thực tế, FPS trượt và thời gian tiền xử lý, suy luận trung bình sau mỗi 60 khung camera đã xử lý. Đối chiếu các bản trên cùng thiết bị và cảnh quay. Chế độ phát lại bên dưới đọc khung từ tệp video, nên thay đổi độ phân giải ImageAnalysis chỉ có hiệu lực trên camera trực tiếp.

## Phát lại và đối chiếu

### GPU và CPU

`SignDetector` mặc định dùng `AUTO`: kiểm tra danh sách thiết bị GPU của LiteRT, ưu tiên GPU nếu hỗ trợ; nếu không hỗ trợ hoặc khởi tạo/chạy GPU báo lỗi thì chuyển về CPU XNNPACK với 2 luồng. Vẫn dùng đúng YOLOv8n 640 FP16, SHA-256, danh mục nhãn, ngưỡng và NMS trong `assets/models/`; không xuất lại model.

GPU delegate thực hiện các phép toán được hỗ trợ trong model. Camera và video đều đi qua `FrameNormalizer` để chuẩn hóa khung thành 640 × 480 trước pipeline. `FramePreprocessor` tạo tensor bằng CPU; NMS và tracker cũng chạy CPU. Pipeline không còn nhánh chọn GPU tiền xử lý. Chưa coi toàn bộ model chạy trên GPU chỉ dựa vào việc tạo delegate thành công. Thiết bị, driver và các toán tử được delegate quyết định tốc độ thực tế.

Tạo, suy luận và đóng GPU trên cùng luồng. Camera dùng worker riêng của `FrameAnalyzer`; phát lại giữ vòng xử lý đồng bộ trong một lần `withContext`, không chuyển luồng giữa các khung. Nhả interpreter trước rồi nhả GPU delegate khi đóng pipeline.

Đọc `adb logcat -s SignaRuntime:I SignaVision:D` để biết backend model hoặc lý do chuyển về CPU và kích thước camera thực tế. JSON `SignaReplay` ghi backend model ở cuối lượt và `preprocessRuntime=CPU`. Khi cần đo đối chứng trong code kiểm thử, truyền `DetectorAcceleration.CPU` hoặc `DetectorAcceleration.GPU` vào `SignDetector.load`; chế độ GPU bắt buộc sẽ báo lỗi thay vì âm thầm dùng CPU.

`GpuTrialTest` đo cùng model theo thứ tự CPU → GPU → GPU → CPU, 4 lần làm nóng và 10 mẫu mỗi lượt, có partial wake lock. Test đối chiếu bốn ảnh fixture: cùng số phát hiện và mã biển, IoU ≥ 0,95, chênh lệch confidence ≤ 0,03. Đây là kiểm tra hồi quy trên ảnh mẫu, chưa phải đánh giá mAP hoặc recall trên toàn bộ dữ liệu.

```sh
adb shell am instrument -w -e class com.signa.app.vision.detector.GpuTrialTest com.signa.app.test/androidx.test.runner.AndroidJUnitRunner
```

Thư viện GPU và GPU API dùng cùng phiên bản LiteRT 1.4.2 với CPU hiện tại. [Hướng dẫn GPU với Interpreter của Google](https://developers.google.com/edge/litert/android/gpu).

Lượt thử ngày 13/12/2026 trên CPH2251 ghi trung vị GPU 62,10 ms/ảnh và CPU 310,27 ms/ảnh với cùng model. Bốn fixture và vòng đời camera đạt kiểm thử; số này chưa phải FPS toàn chuỗi. [Báo cáo và dữ liệu gốc](../ai/experiments/android-cph2251-gpu640-trial/README.md)

### Quy trình phát lại

Lọc kết quả hiện đọc một lần từ bộ đệm native sang mảng CPU, tái sử dụng mảng giữa các khung; không đổi ngưỡng, NMS hay thứ tự kết quả. [Phép thử trên Samsung SM-X110](../ai/experiments/android-sm-x110-work-assignment/README.md) ghi bước lọc giảm từ khoảng 55 xuống 27 ms. Shader GPU tiền xử lý được giữ riêng trong `androidTest` để đối chứng, không nằm trong APK ứng dụng chính.

Camera và phát lại dùng chung bộ chuẩn hóa **640 × 480**, giữ tỉ lệ nội dung và thêm viền RGB 114. Ảnh đã đúng kích thước được dùng lại, không thu nhỏ thêm. Khung nguồn tạm được nhả sau khi tạo khung mới. Video dùng khung chuẩn hóa cho cả nhận diện và hiển thị; camera đổi box về tọa độ ảnh đã xoay trước khi chiếu lên PreviewView. Khi hình học hoặc góc xoay nguồn camera thay đổi, kết thúc track cũ trước khung tiếp theo.

Phát lại vẫn giải mã đủ từng khung bằng `getFrameAtIndex`, không bỏ khung để tăng số FPS. Chi phí chuẩn hóa video nằm trong `videoDecodeMs`; chi phí chuẩn hóa camera được tính trong `preprocessMs`.

`frameSize` trong log là `640x480`, `sourceFrameSize` ghi kích thước khung video nguồn và `preprocessRuntime` luôn là CPU. Log camera ghi cả `analysis` thực tế và `normalized=640x480`. Model vẫn chạy GPU khi được hỗ trợ và vẫn nhận tensor **640 × 640**. Việc giảm ảnh trước model có thể ảnh hưởng nhận diện biển nhỏ; dùng cùng quy trình chuẩn hóa khi đối chiếu các lượt.

[Lượt kiểm tra tích hợp trên Samsung](../ai/experiments/android-sm-x110-replay-640/README.md) đạt 10 kiểm thử thiết bị; clip fixture 48 khung tăng từ 3,94 lên 7,49 FPS sau chuẩn hóa. Đây là kết quả trên clip mẫu, chưa phải nghiệm thu NFR-01.

Ở [bản chuẩn hóa chung camera/video sau đó](../ai/experiments/android-sm-x110-replay-640/README.md#chuẩn-hóa-chung-camera-và-video), 9 ca kiểm thử thiết bị đạt, gồm hai ca đổi tọa độ box về khung camera gốc. Clip fixture ghi 7,30 FPS; nhánh chọn GPU tiền xử lý và các ca kiểm thử tương ứng đã được bỏ khỏi runtime.

1. Cài bản debug trên Android 9 trở lên, rồi vào **Cài đặt → Công cụ kiểm thử → Kiểm thử video**. Xem [hướng dẫn đo và xuất báo cáo](TESTING.md).
2. Chọn video MP4 cục bộ. Ứng dụng xử lý từng khung theo thứ tự, hiển thị khung biển đã xác nhận và giữ ảnh cuối.
3. Đọc kết quả bằng `adb logcat -d -s SignaReplay:I`. JSON ghi FPS, số khung và p50/p95 (ms) cho giải mã, tiền xử lý, suy luận, NMS, tracker và toàn khung.

Số đo mặc định tính từ khung đầu và gồm thời gian giải mã. Số đo trên emulator x86_64 phục vụ kiểm tra tích hợp. Nghiệm thu NFR-01 và NFR-06 cần thiết bị tham chiếu và video thực địa theo giao thức trong tài liệu AI. [Giao thức đo Android](../ai/README.md#đo-fps-trên-android)

Bốn ảnh fixture được đối chiếu bằng tensor thô rút gọn và inference LiteRT trực tiếp. Unit test yêu cầu SHA-256 đầu vào giống hệt, cùng mã biển, IoU ≥ 0,99 và chênh lệch độ tin cậy ≤ 0,0001. Test Android yêu cầu cùng mã, IoU ≥ 0,98 và chênh lệch ≤ 0,005 để tính đến sai số giữa runtime và CPU. [Cách sinh fixture](app/src/test/resources/vision/README.md)

## Tham khảo

- [CameraX Preview](https://developer.android.com/media/camera/camerax/preview)
- [CameraX release notes](https://developer.android.com/jetpack/androidx/releases/camera)
- [CameraState và lỗi camera](https://developer.android.com/reference/androidx/camera/core/CameraState)
