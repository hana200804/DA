# So sánh YOLOv8s 480 và YOLOv8n 640 trên CPH2251

Ngày đo: 13/12/2026. **YOLOv8s 480 FP16 chậm hơn khoảng 1,83 lần** so với YOLOv8n 640 FP16 đang dùng trong ứng dụng. Phép thử này chưa cung cấp lý do để thay model camera hiện tại.

## Cách đo

- Điện thoại CPH2251, Android 13; LiteRT Android 1.4.2, CPU XNNPACK, 2 luồng cho cả hai model.
- Một ảnh cố định `vts_002564.png` trong bộ ảnh kiểm thử Android, tiền xử lý bằng `FramePreprocessor` của ứng dụng.
- Thứ tự: nano → small → small → nano. Mỗi lượt tạo interpreter mới, làm nóng 4 lần rồi đo 10 lần `Interpreter.run` bằng `elapsedRealtimeNanos`.
- Chỉ tính suy luận; không tính nạp model, tiền xử lý, NMS, tracker hoặc hiển thị camera. Số lần suy luận/giây dưới đây là `1000 / trung vị ms`, chưa phải FPS của toàn bộ ứng dụng.
- Bài đo giữ CPU thức bằng partial wake lock, mượn quyền shell trong instrumentation rồi trả quyền và nhả khóa trong `finally`. Trạng thái nhiệt hệ thống trước và sau đều là `0`.

## Kết quả

| Model | Dung lượng TFLite | Trung vị lượt 1 | Trung vị lượt 2 | Trung vị gộp 20 mẫu | Suy luận/giây theo trung vị gộp |
| --- | --- | --- | --- | --- | --- |
| YOLOv8n 640 FP16 | 6.201.028 byte | 296,46 ms | 312,95 ms | 310,78 ms | 3,22 |
| YOLOv8s 480 FP16 | 22.414.456 byte | 554,00 ms | 572,37 ms | 569,92 ms | 1,75 |

[Kết quả instrumentation và mẫu thời gian](instrumentation.txt), [môi trường đo](environment.txt).

Lượt đo trước không giữ CPU thức có mẫu kéo dài tới 300 giây; loại lượt đó khỏi bảng. Một lượt kiểm tra bổ sung đã xác nhận điện thoại tự ngủ trong khi đo. Các kết quả ở bảng lấy từ lượt có wake lock, hoàn tất trong 26,883 giây và đạt `OK (1 test)`.

## Nguồn model và giới hạn

- Baseline lấy từ cấu hình [model Android](../../../mobile/app/src/main/assets/models/model.json): `yolov8n-640-v1.1-syn-main-s0-fp16`, SHA-256 `63738ac0f4e006c1e0ec3aab341a624c64cf5eaf9790cded56cc3d329ff31ad0`.
- Ứng viên xuất từ `ai/models/yolov8s-960-syn/best.pt`, SHA-256 checkpoint `0c112880f3ee2f90d645d129b9c80e53af93479f61f2ea57f77a1b8459b41f89`. Dùng Ultralytics 8.3.203, `format=tflite`, `imgsz=480`, `batch=1`, `opset=19`, `simplify=True`, `nms=False`, `half=True`, `int8=False`.
- SHA-256 TFLite ứng viên: `e608597b2efbf4fdca7e1e5ba53dcf733da92feba061116ad7d3ae446cf59789`. Tệp nằm trong `mobile/app/src/androidTest/assets/signa-trial/yolov8s-480-fp16.tflite`, chỉ phục vụ thử nghiệm.
- Tensor đầu vào FP32 có dạng `1×640×640×3` và `1×480×480×3`; đầu ra lần lượt `1×50×8400` và `1×50×4725`. FP16 ở đây là định dạng trọng số xuất; phép thử dùng CPU XNNPACK và tensor FP32.

Phép thử thay đổi cả kích thước kiến trúc (`n` sang `s`) lẫn đầu vào (640 xuống 480). Đầu vào nhỏ hơn không bảo đảm model lớn hơn sẽ chạy nhanh hơn. Muốn đo riêng hiệu quả giảm đầu vào, cần xuất **chính checkpoint YOLOv8n v1.1-syn** ở 480 rồi đo lại cùng điều kiện.

Chưa chấm độ chính xác cho bản YOLOv8s 480; không suy ra chất lượng nhận diện biển nhỏ từ thời gian suy luận hoặc điểm của checkpoint ở 960. Đây là phép đo ngắn trên một thiết bị và một ảnh, chưa thay thế nghiệm thu video, camera thực tế hoặc thiết bị tham chiếu ở Q7.

## Chạy lại

Bảo đảm điện thoại được kết nối qua ADB và hai tệp model đúng SHA-256 nêu trên. [Bài đo](../../../mobile/app/src/androidTest/java/com/signa/app/vision/Model480TrialTest.kt) yêu cầu Android 10 trở lên để mượn quyền shell trong instrumentation.

Bộ kiểm thử mặc định bỏ qua bài đo này. Đặt model ứng viên đúng đường dẫn trước khi build và bật cờ `signaModel480Trial` khi chạy từ `mobile/`:

```sh
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -e signaModel480Trial true -e class com.signa.app.vision.Model480TrialTest com.signa.app.debug.test/androidx.test.runner.AndroidJUnitRunner
```
