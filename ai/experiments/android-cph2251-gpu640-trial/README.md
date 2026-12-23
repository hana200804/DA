# YOLOv8n 640 FP16: CPU và GPU trên CPH2251

Ngày đo: 13/12/2026. **GPU đạt trung vị 62,10 ms/ảnh, nhanh hơn CPU khoảng 5 lần** trên cùng điện thoại, cùng tệp model. Bản debug đã cài trên CPH2251, chế độ tự động chọn GPU thành công.

## Điều kiện

- CPH2251, Android 13, `arm64-v8a`, nền tảng `mt6877`.
- LiteRT Android 1.4.2; CPU XNNPACK 2 luồng đối chiếu với GPU delegate cùng phiên bản, backend OpenCL.
- Model giữ nguyên `yolov8n-640-v1.1-syn-main-s0-fp16`, SHA-256 `63738ac0f4e006c1e0ec3aab341a624c64cf5eaf9790cded56cc3d329ff31ad0`; đầu vào 640 × 640. Không đổi trọng số, nhãn, ngưỡng hay NMS.
- Thứ tự CPU → GPU → GPU → CPU; mỗi lượt nạp mới, đối chiếu bốn fixture, làm nóng 4 lần rồi đo 10 lần suy luận trên `vts_002564.png`.
- Giữ CPU thức bằng partial wake lock trong bài đo. Trạng thái nhiệt hệ thống trước và sau đều là `0`.

## Kết quả

| Backend | Trung vị lượt 1 | Trung vị lượt 2 | Trung vị gộp 20 mẫu | Suy luận/giây theo trung vị gộp |
| --- | --- | --- | --- | --- |
| CPU XNNPACK, 2 luồng | 308,86 ms | 312,53 ms | 310,27 ms | 3,22 |
| GPU, OpenCL | 63,87 ms | 61,06 ms | 62,10 ms | 16,10 |

Thời gian nạp và khởi tạo đo riêng: CPU 105,55–128,72 ms; GPU 1.181,56–1.404,69 ms. Chi phí khởi tạo GPU cao hơn, được trả khi tạo pipeline thay vì cho mỗi ảnh. Khi camera đóng rồi mở lại, pipeline được tạo lại.

[Số liệu từng mẫu và kết quả kiểm thử](instrumentation.txt), [môi trường](environment.txt), [log chọn backend và delegate](runtime-log.txt), [kiểm thử vòng đời camera](camera-lifecycle.txt).

Log LiteRT ghi GPU thay thế **383/383 nút**, tạo một partition và một GPU delegate kernel; xác nhận phép đo này không chỉ tạo GPU delegate rồi chạy phần lớn model trên CPU. CPU tiếp tục tiền xử lý ảnh, NMS và tracker ngoài model.

## Kiểm tra kết quả và tích hợp

- `GpuTrialTest` và `SignDetectorTest`: `OK (3 tests)`. Bốn fixture trên GPU có cùng số phát hiện và mã biển với CPU; đối chiếu box IoU ≥ 0,95 và chênh lệch confidence ≤ 0,03. Đối chứng CPU vẫn đạt kiểm tra với tham chiếu Python. Chế độ `AUTO` báo backend `GPU` sau khi chạy suy luận.
- `CameraControllerTest`: `OK (1 test)`, 12,228 giây. Mỗi lần mở lại camera phải có ít nhất hai khung đã phân tích; kiểm tra tạm dừng/bật lại, ra nền/quay lại, phục hồi sau lỗi phân tích mô phỏng và nhả camera khi rời màn. GPU được nạp và đóng theo worker của từng phiên.
- App mặc định ưu tiên GPU khi nằm trong danh sách hỗ trợ của LiteRT, tự dùng CPU nếu không hỗ trợ hoặc khởi tạo/suy luận GPU báo lỗi. Chế độ GPU bắt buộc trong bài đo không tự chuyển về CPU.
- Build APK debug và androidTest, unit test và lint đều thành công. Bộ JVM có 126 ca, 1 ca bỏ qua, không có lỗi hoặc thất bại; kiểm tra kiến trúc trên các file Android của thay đổi này đạt 0 lỗi, 0 cảnh báo.

## Giới hạn

Số ms chỉ đo lời gọi suy luận, gồm chuyển dữ liệu qua giao diện interpreter; không gồm tiền xử lý, NMS, tracker, camera hay giao diện. **16,10 lần suy luận/giây chưa phải FPS camera và chưa chứng minh đạt NFR-01.** Cần đo video/camera đầy đủ, độ trễ và nhiệt khi chạy lâu trên thiết bị tham chiếu Q7.

Đối chiếu bốn ảnh là kiểm tra hồi quy, chưa thay thế đánh giá mAP và recall của GPU trên toàn bộ dữ liệu. Phép đo ngắn này không dự đoán hiệu năng GPU trên các điện thoại khác.

## Chạy lại

Build và cài hai APK theo [hướng dẫn camera](../../../mobile/CAMERA_SETUP.md#chạy-và-kiểm-tra), rồi chạy:

```sh
adb shell am instrument -w -e class com.signa.app.vision.detector.GpuTrialTest,com.signa.app.vision.detector.SignDetectorTest com.signa.app.test/androidx.test.runner.AndroidJUnitRunner
adb shell am instrument -w -e class com.signa.app.vision.camera.CameraControllerTest com.signa.app.test/androidx.test.runner.AndroidJUnitRunner
adb logcat -d -s SignaRuntime:I tflite:I
```

[Bài đo GPU](../../../mobile/app/src/androidTest/java/com/signa/app/vision/detector/GpuTrialTest.kt), [chọn backend và dự phòng CPU](../../../mobile/app/src/main/java/com/signa/app/vision/detector/DetectorRuntime.kt).
