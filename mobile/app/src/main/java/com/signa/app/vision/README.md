# Vision · Nhận diện biển trên điện thoại

## Trạng thái hiện tại

| Package | Trạng thái |
| --- | --- |
| [camera](camera/) | CameraX chạy Preview và ImageAnalysis cùng ViewPort, nhả tài nguyên theo vòng đời. |
| [analyzer](analyzer/) | Nhận khung mới nhất, xoay, chuẩn hóa chung camera/video về 640 × 480 rồi tạo tensor bằng CPU và chạy chuỗi xử lý. |
| [detector](detector/) | YOLOv8n 640 FP16 đóng gói sẵn, ưu tiên LiteRT GPU và dự phòng CPU XNNPACK; NMS theo lớp chạy CPU. |
| [tracker](tracker/) | Xác nhận 3/5 khung, bỏ phiếu nhãn, giữ ảnh cắt theo từng mã và kết thúc track. |
| geo | `ObservationLocator` gắn GPS và hướng cho khung giữ ảnh cắt. |
| [photo](photo/) | `PhotoProcessorImpl` triển khai `domain/vision/PhotoProcessor`: đọc ảnh, xoay EXIF, nén JPEG và cắt vùng biển. |
| [replay (debug)](../../../../../../debug/java/com/signa/app/vision/replay/) | Công cụ debug phát lại video qua cùng pipeline, hiển thị số liệu và xuất JSON. |

## Luồng xử lý

```mermaid
flowchart LR
    C[CameraX đã xoay] --> F[FrameNormalizer · 640 × 480]
    V[Video cục bộ · debug] --> F
    F --> P[RGB và letterbox · CPU]
    P --> D[LiteRT · YOLOv8n · GPU hoặc CPU]
    D --> N[NMS]
    N --> T[Tracker]
    T -->|Đã xác nhận| UI[Khung · mã · tên · độ tin cậy · FPS]
    T -->|Track camera kết thúc| Q[Hàng đợi đề xuất Room]
    L[GPS · lúc giữ ảnh cắt] --> Q
    Q -->|Có mạng theo cài đặt| B[POST /submissions]
```

`vision` giữ pipeline ngoài luồng UI. Quy tắc gắn GPS và hướng với khung giữ ảnh cắt (fix ≤ 15 m, cũ tối đa 2 giây, hướng khi ≥ 5 km/h) nằm ở `geo/ObservationLocator.kt`; ViewModel chỉ đưa `CaptureSource` (phiên + vị trí mới nhất), analyzer trả `SignSighting` cho ViewModel. Adapter Compose chiếu tọa độ phân tích sang PreviewView. `LocationRepositoryImpl` cung cấp vị trí và ViewModel gọi `SubmissionRepository.enqueueSighting` để đưa biển vào hàng đợi đề xuất. Mô hình camera đọc danh mục nhúng cùng mô hình, nên thiết bị mất mạng vẫn dùng được nhận diện.

Xem [cách chạy và đối chiếu](../../../../../../../../CAMERA_SETUP.md) và [kiến trúc Android](../../../../../../../../ARCHITECTURE.md).

`FrameNormalizer` giữ tỉ lệ, thêm viền RGB 114 và dùng lại bitmap nếu đã đúng kích thước. `VisionPipeline` chỉ nhận khung 640 × 480, gọi trực tiếp `FramePreprocessor` CPU để tạo tensor 640 × 640. Box camera được đổi về tọa độ ảnh đã xoay trước khi áp dụng phép chiếu của CameraX; khi góc xoay hoặc kích thước nguồn thay đổi thì kết thúc track cũ. GPU tiền xử lý chỉ còn trong `androidTest` để đo đối chứng.
