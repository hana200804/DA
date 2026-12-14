# Tích hợp phát lại 640 × 480 và tiền xử lý CPU/GPU

Ngày kiểm tra: 13/12/2026, Samsung SM-X110, Android 14, `arm64-v8a`. Bản debug đã cài lên thiết bị. Giữ nguyên YOLOv8n 640 FP16, SHA-256 `63738ac0f4e006c1e0ec3aab341a624c64cf5eaf9790cded56cc3d329ff31ad0`.

Các mục đo đầu tiên dưới đây ghi trạng thái lúc chỉ chuẩn hóa video. Bản hiện tại đã [chuẩn hóa chung cả camera và video](#chuẩn-hóa-chung-camera-và-video), bỏ nhánh chọn GPU tiền xử lý khỏi ứng dụng.

## Thay đổi

- Chuẩn hóa từng khung phát lại thành **640 × 480** bằng Canvas, giữ tỉ lệ nội dung và thêm viền RGB 114. Khung nguồn được nhả sau bước này. Cả hiển thị và nhận diện dùng khung đã chuẩn hóa, nên tọa độ box trùng nhau.
- Vẫn giải mã từng khung bằng `getFrameAtIndex`, không bỏ khung. Thời gian đổi kích thước nằm trong `videoDecodeMs`.
- Model vẫn nhận tensor **640 × 640**. Chế độ hiện tại ưu tiên GPU chạy model, dự phòng CPU khi không hỗ trợ hoặc GPU lỗi.
- Pipeline dùng CPU tiền xử lý khi cạnh dài đầu vào không vượt kích thước model; khung lớn cần thu nhỏ dùng compute shader GPU. Nếu shader khởi tạo hoặc chạy lỗi, chuyển về CPU cho phần còn lại của phiên, không thử khởi tạo lại ở mỗi khung.
- Lọc kết quả bằng mảng CPU và tracker CPU được giữ nguyên. GPU tiền xử lý và GPU model được tạo, dùng, đóng trên worker sở hữu; context GL trước đó được khôi phục sau mỗi lượt tiền xử lý.

Video đã về 640 × 480 thường dùng **CPU chuẩn bị ảnh + GPU chạy model**. Nhánh GPU chuẩn bị ảnh dành cho khung lớn còn đi vào pipeline, chẳng hạn CameraX chọn độ phân giải lớn hơn cấu hình ưu tiên.

## Đo trước và sau trên cùng video fixture

Clip `vision-replay.mp4`: 48 khung, 4 giây, nguồn 512 × 288; cả hai lượt giữ đủ 48 khung, cùng model GPU và lọc CPU bằng mảng. Trạng thái nhiệt trước/sau ở các lượt đều là `0`.

| Chỉ số | Trước chuẩn hóa | Sau chuẩn hóa |
| --- | --- | --- |
| Khung đưa vào pipeline | 512 × 288 | **640 × 480** |
| Backend tiền xử lý | CPU, nội suy lên kích thước model | CPU, sao chép RGB và thêm viền |
| FPS toàn lượt | 3,94 | **7,49** |
| Tổng thời gian xử lý 48 khung | 12.168,60 ms | **6.409,30 ms** |
| Giải mã + chuẩn hóa, p50 | 7,13 ms | 9,37 ms |
| Chuẩn bị tensor, p50 | 91,68 ms | **5,19 ms** |
| Suy luận GPU, p50 | 99,38 ms | 83,33 ms |
| Lọc kết quả, p50 | 25,73 ms | 26,42 ms |
| Tracker, p50 | 0,12 ms | 0,12 ms |
| Toàn khung, p50 | 235,57 ms | 126,42 ms |

Lượt mới tăng khoảng **1,90 lần** FPS trên clip này. Suy luận GPU cũng có dao động giữa hai lượt, nên không quy toàn bộ mức tăng cho riêng chuẩn hóa ảnh. Không suy ra mọi video sẽ đạt 7,49 FPS hoặc đã đạt NFR-01 (15 FPS).

Log mới ghi `frameSize=640x480`, `sourceFrameSize=512x288`, `runtime=LiteRT GPU`, `preprocessRuntime=CPU`. [Log trước thay đổi](../android-sm-x110-work-assignment/replay-log.txt), [log sau thay đổi](runtime-log.txt).

## Kiểm thử

`OK (10 tests)`, 30,386 giây trên Samsung:

- 3 ca tiền xử lý: tensor CPU cho khung nhỏ bằng hệt bản tham chiếu; mô phỏng GPU không khởi tạo được thì trả đúng tensor CPU và chỉ thử một lần; luân phiên khung lớn GPU và khung nhỏ CPU cùng luồng suy luận.
- 3 ca chuẩn hóa bitmap: video ngang thêm viền trên/dưới; video dọc thêm viền trái/phải; khung đã là 640 × 480 giữ nguyên pixel và không bị nhả trước khi dùng.
- 2 ca detector: đối chiếu tham chiếu Python và kiểm tra SHA-256 sai.
- 1 ca phát lại: đủ 48 khung, vẫn vẽ biển `P.130` đã xác nhận.
- 1 ca camera: có khung đã phân tích sau các lượt mở lại, tạm dừng, ra nền, phục hồi sau lỗi mô phỏng và nhả camera khi thoát.

[Kết quả instrumentation](instrumentation.txt). Dòng `Simulated unavailable GPU` trong log thuộc ca cố ý kiểm tra dự phòng CPU, không phải lỗi GPU thật trên Samsung.

Build debug, APK kiểm thử, unit test và lint Android đều đạt. Kiểm tra kiến trúc trên các file của thay đổi này đạt 0 lỗi, 0 cảnh báo. GPU tiền xử lý có sai khác tối đa khoảng một mức màu so với CPU trong phép thử trước; đánh giá mAP/recall đầy đủ và ảnh hưởng đến biển nhỏ vẫn cần thực hiện khi nghiệm thu. [Phép thử phân chia công việc](../android-sm-x110-work-assignment/README.md)

## Chạy lại

Build và cài hai APK theo [hướng dẫn camera](../../../mobile/CAMERA_SETUP.md#chạy-và-kiểm-tra), rồi chạy trên thiết bị thật hỗ trợ GPU:

```sh
adb shell am instrument -w -e class com.signa.app.vision.replay.ReplayBitmapTest,com.signa.app.vision.detector.SignDetectorTest,com.signa.app.ui.drive.replay.VideoReplayTest,com.signa.app.vision.camera.CameraControllerTest com.signa.app.test/androidx.test.runner.AndroidJUnitRunner
adb logcat -d -s SignaReplay:I SignaVision:D SignaRuntime:I
```

## Chuẩn hóa chung camera và video

Cập nhật tiếp theo trong ngày 13/12/2026:

- Cả hai nguồn đi qua `FrameNormalizer` và đưa đúng khung 640 × 480 vào pipeline. Giữ tỉ lệ, thêm viền RGB 114; nếu ảnh đã đúng kích thước thì dùng lại bitmap.
- `VisionPipeline` gọi trực tiếp `FramePreprocessor` CPU, không còn `AdaptiveFramePreprocessor`. Model vẫn ưu tiên GPU và dự phòng CPU như trước; NMS/tracker chạy CPU. Shader tiền xử lý chỉ giữ trong `androidTest` để đối chứng, đã bỏ khỏi APK ứng dụng chính.
- Camera đổi box từ khung chuẩn hóa về tọa độ ảnh đã xoay bằng cùng hình học letterbox trước khi chiếu sang PreviewView. Khi kích thước hoặc góc xoay nguồn thay đổi, kết thúc track cũ.
- Chuẩn hóa video nằm trong `videoDecodeMs`; chuẩn hóa camera nằm trong `preprocessMs`. Log camera ghi `normalized=640x480`, log phát lại ghi `frameSize=640x480`, `preprocessRuntime=CPU`.

Build debug, APK androidTest, unit test và lint đạt. Kiểm tra kiến trúc các file thay đổi đạt 0 lỗi, 0 cảnh báo. **9 kiểm thử thiết bị đạt** trong 30,736 giây: 5 ca về bitmap và tọa độ box ngang/dọc, 2 ca detector, 1 ca phát lại 48 khung vẫn nhận diện `P.130`, 1 ca vòng đời camera. Ba ca kiểm thử lựa chọn GPU tiền xử lý cũ đã bỏ cùng lớp runtime tương ứng; bổ sung hai ca ánh xạ box về khung camera gốc.

Lượt phát lại mới nhất trên clip fixture 48 khung ghi **7,30 FPS**, p50 chuẩn bị tensor **4,66 ms**, suy luận GPU **83,90 ms**, lọc CPU **26,56 ms**. Trạng thái nhiệt trước/sau vẫn là `0`. Mục tiêu của cập nhật này là thống nhất đầu vào và đơn giản hóa code; không dùng chênh lệch nhỏ so với lượt 7,49 FPS trước đó để kết luận tăng hoặc giảm hiệu năng.

[Kết quả kiểm thử chuẩn hóa chung](normalization-instrumentation.txt), [log mới](normalization-runtime-log.txt), [bộ chuẩn hóa dùng chung](../../../mobile/app/src/main/java/com/signa/app/vision/analyzer/FrameNormalizer.kt).
