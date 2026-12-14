# Thử phân chia tiền xử lý và lọc kết quả giữa CPU/GPU

Ngày đo: 13/12/2026, trên Samsung SM-X110. **Không nên giao mọi việc cho GPU:** tiền xử lý ảnh 640 × 480 trên CPU nhanh hơn, còn ảnh 1280 × 720 nhanh hơn khi dùng GPU. Lọc kết quả trên CPU bằng mảng giảm gần một nửa thời gian so với đọc từng phần tử bộ đệm native.

## Điều kiện và cách đo

- Samsung SM-X110, Android 14, `arm64-v8a`, trạng thái nhiệt hệ thống trước/sau đều `0`.
- Giữ nguyên model YOLOv8n 640 FP16, SHA-256 `63738ac0f4e006c1e0ec3aab341a624c64cf5eaf9790cded56cc3d329ff31ad0`. LiteRT 1.4.2 GPU chạy suy luận trong **cả ba cấu hình**.
- Cùng ảnh `vts_002564.png`, tạo hai bitmap đầu vào 640 × 480 và 1280 × 720. Đây là kích thước tương ứng cấu hình camera và video quan sát trước đó, không phải hai lượt đo camera/video trực tiếp.
- Mỗi kích thước chạy theo thứ tự A → B → C → C → B → A. Mỗi lượt tạo detector mới, làm nóng 3 lần, đo 8 lần; mỗi cấu hình có 16 mẫu. Có partial wake lock trong bài thử.
- A: tiền xử lý CPU hiện tại, lọc kết quả đọc trực tiếp `FloatBuffer`.
- B: tiền xử lý CPU hiện tại, đọc một lần từ `FloatBuffer` sang mảng rồi lọc bằng thuật toán cũ.
- C: tiền xử lý bằng compute shader OpenGL ES 3.1, lọc kết quả CPU như B. Thời gian GPU **gồm sao chép pixel, upload, dispatch, chờ GPU, đọc tensor về và sao chép vào bộ đệm model**.
- Tổng gồm `Bitmap.getPixels`, tiền xử lý, suy luận và giải mã/lọc kết quả; chưa gồm giải mã video, tracker, CameraX, cập nhật UI hoặc khởi tạo tài nguyên.

## Kết quả trung vị, ms/khung

| Đầu vào | Cấu hình | Chuẩn bị ảnh | Model GPU | Lọc CPU | Tổng |
| --- | --- | --- | --- | --- | --- |
| 640 × 480 | A: CPU cũ | 4,85 | 93,53 | 54,72 | 152,76 |
| 640 × 480 | B: CPU dùng mảng | **4,88** | 97,39 | **27,15** | **129,73** |
| 640 × 480 | C: GPU chuẩn bị ảnh | 15,94 | 98,02 | 26,97 | 143,35 |
| 1280 × 720 | A: CPU cũ | 92,85 | 100,65 | 55,05 | 249,01 |
| 1280 × 720 | B: CPU dùng mảng | 93,49 | 99,54 | 27,64 | 220,30 |
| 1280 × 720 | C: GPU chuẩn bị ảnh | **16,12** | 90,61 | **27,76** | **139,65** |

Mỗi cột là trung vị riêng, nên tổng các trung vị thành phần không nhất thiết bằng trung vị tổng. Thời gian suy luận vẫn dao động dù cùng model; không lấy dao động đó làm bằng chứng GPU tiền xử lý cải thiện bản thân model.

Ở 640 × 480, ảnh chỉ cần thêm viền để đạt tensor 640 × 640, CPU đi qua nhánh sao chép RGB nhanh. GPU vẫn phải upload và đọc lại tensor, nên chậm hơn. Ở 1280 × 720, CPU phải nội suy xuống 640 × 360 rồi thêm viền; GPU tiết kiệm phần nội suy đủ lớn để bù chi phí chuyển dữ liệu.

[Mẫu thời gian gốc](instrumentation.txt), [môi trường](environment.txt).

## Kiểm tra tính đúng và trạng thái triển khai

- Bài thử phân chia công việc: `OK (1 test)`, 53,29 giây. Lọc CPU bằng mảng cho danh sách kết quả bằng hệt bản đọc trực tiếp trên các ảnh đo, giữ nguyên nhãn, ngưỡng, thứ tự, NMS và `maxDet`. Các kiểm tra tham chiếu Python hiện có vẫn đạt.
- GPU tiền xử lý được đối chiếu trên cả bốn fixture: cùng số phát hiện, cùng mã biển, IoU ≥ 0,95 và chênh lệch confidence ≤ 0,03.
- Tensor GPU **không giống từng byte** với tensor CPU. Sai lệch tối đa khoảng `1/255`, xảy ra ở 79–165 kênh màu trong tổng 1.228.800 kênh của mỗi fixture (ngưỡng đếm sai khác `1e-6`). Chưa đánh giá mAP/recall đầy đủ cho thay đổi nội suy này.
- Đã dùng cách đọc mảng CPU trong app và cài bản debug trên Samsung. Cấu hình GPU tiền xử lý vẫn chỉ nằm trong `androidTest`, chưa tự bật vào camera/phát lại. Đây là lựa chọn có số đo tốt cho video lớn, cần kiểm chứng độ chính xác đầy đủ trước khi dùng mặc định.
- Kiểm tra detector và phát lại video fixture: `OK (3 tests)`, 19,835 giây. Video 48 khung kích thước 512 × 288 chạy GPU với lọc mảng CPU, trung vị bước lọc **25,73 ms**, toàn lượt **3,94 FPS**. Đây là clip khác video 1280 × 720 của người dùng, không dùng hai FPS đó để kết luận mức cải thiện. [Kết quả kiểm thử](replay-validation.txt), [log phát lại](replay-log.txt).
- Build debug, APK kiểm thử, unit test và lint Android đạt. Hai bài benchmark GPU chỉ chạy trên thiết bị thật, tránh coi hiệu năng GPU giả lập là số đo điện thoại.

Sau phép thử này, đã [tích hợp phát lại 640 × 480 và lựa chọn CPU/GPU theo kích thước](../android-sm-x110-replay-640/README.md). Trạng thái GPU chỉ nằm trong kiểm thử ở các mục trên là trạng thái tại thời điểm đo; bản tích hợp sau đó đã đưa shader vào pipeline ứng dụng theo yêu cầu triển khai.

## Lựa chọn sau thử nghiệm

1. Giữ GPU chạy model ở cấu hình hiện tại.
2. Dùng CPU lọc kết quả bằng mảng; đã áp dụng, không đổi thuật toán.
3. Giữ CPU chuẩn bị ảnh khi không cần nội suy, như đầu vào 640 × 480 trong phép thử.
4. GPU chuẩn bị ảnh là ứng viên cho đầu vào cần nội suy như 1280 × 720, nếu kiểm tra độ chính xác tiếp theo đạt yêu cầu. Không bật GPU cho mọi kích thước chỉ dựa vào tên bộ xử lý.

Không diễn giải `1000 / tổng ms` trong bảng thành FPS camera/video thực tế. Muốn nghiệm thu NFR-01, vẫn cần đo toàn chuỗi và nhiệt khi chạy lâu theo thiết bị Q7.

## Chạy lại

Sau khi build và cài hai APK theo [hướng dẫn camera](../../../mobile/CAMERA_SETUP.md#chạy-và-kiểm-tra):

```sh
adb shell am instrument -w -e class com.signa.app.vision.analyzer.WorkAssignmentTrialTest com.signa.app.test/androidx.test.runner.AndroidJUnitRunner
adb shell am instrument -w -e class com.signa.app.vision.detector.SignDetectorTest,com.signa.app.ui.drive.replay.VideoReplayTest com.signa.app.test/androidx.test.runner.AndroidJUnitRunner
```

[Bài đo](../../../mobile/app/src/androidTest/java/com/signa/app/vision/analyzer/WorkAssignmentTrialTest.kt), [compute shader tiền xử lý](../../../mobile/app/src/androidTest/java/com/signa/app/vision/analyzer/GpuPreprocessorTrial.kt), [lọc kết quả CPU](../../../mobile/app/src/main/java/com/signa/app/vision/detector/DetectionDecoder.kt). Cách dispatch và đồng bộ compute shader tham khảo [hướng dẫn OpenGL ES 3.1 của Android](https://developer.android.com/guide/topics/renderscript/migrate/migrate-gles).

Ở bản chuẩn hóa chung sau đó, camera và video đều đưa khung 640 × 480 vào pipeline CPU; shader chuẩn bị ảnh đã chuyển lại riêng về `androidTest`. [Trạng thái tích hợp mới nhất](../android-sm-x110-replay-640/README.md#chuẩn-hóa-chung-camera-và-video)
