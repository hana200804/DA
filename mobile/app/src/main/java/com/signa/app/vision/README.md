# Vision · Nhận diện biển trên điện thoại

## Trạng thái hiện tại

| Package | Trạng thái |
| --- | --- |
| [camera](camera/) | CameraX chạy Preview và ImageAnalysis cùng ViewPort, nhả tài nguyên theo vòng đời. |
| [analyzer](analyzer/) | Nhận khung mới nhất, chuyển sang RGB, xoay, letterbox và chạy chuỗi xử lý. |
| [detector](detector/) | YOLOv8n 640 FP16 đóng gói sẵn, chạy bằng LiteRT CPU XNNPACK, NMS theo lớp. |
| [tracker](tracker/) | Xác nhận 3/5 khung, bỏ phiếu nhãn, giữ ảnh cắt theo từng mã và kết thúc track. |
| geo | `ObservationLocator` gắn GPS và hướng cho khung giữ ảnh cắt. |
| [photo](photo/) | `PhotoProcessorImpl` triển khai `domain/vision/PhotoProcessor`: đọc ảnh, xoay EXIF, nén JPEG và cắt vùng biển. |
| [replay](replay/) | Bản debug phát lại video cục bộ qua cùng pipeline và ghi thống kê Logcat. |

## Luồng xử lý

```mermaid
flowchart LR
    C[CameraX] --> P[RGB và letterbox]
    V[Video cục bộ · debug] --> P
    P --> D[LiteRT · YOLOv8n]
    D --> N[NMS]
    N --> T[Tracker]
    T -->|Đã xác nhận| UI[Khung · mã · tên · độ tin cậy · FPS]
    T -->|Track camera kết thúc| Q[Hàng đợi đề xuất Room]
    L[GPS · lúc giữ ảnh cắt] --> Q
    Q -->|Có mạng theo cài đặt| B[POST /submissions]
```

`vision` giữ pipeline ngoài luồng UI. Quy tắc gắn GPS và hướng với khung giữ ảnh cắt (fix ≤ 15 m, cũ tối đa 2 giây, hướng khi ≥ 5 km/h) nằm ở `geo/ObservationLocator.kt`; ViewModel chỉ đưa `CaptureSource` (phiên + vị trí mới nhất), analyzer trả `SignSighting` cho ViewModel. Adapter Compose chiếu tọa độ phân tích sang PreviewView. `LocationRepositoryImpl` cung cấp vị trí và ViewModel gọi `SubmissionRepository.enqueueSighting` để đưa biển vào hàng đợi đề xuất. Mô hình camera đọc danh mục nhúng cùng mô hình, nên thiết bị mất mạng vẫn dùng được nhận diện.

Xem [cách chạy và đối chiếu](../../../../../../../../CAMERA_SETUP.md) và [kiến trúc Android](../../../../../../../../ARCHITECTURE.md).
