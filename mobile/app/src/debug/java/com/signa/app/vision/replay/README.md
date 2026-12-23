# Phát lại video

`VideoReplay.kt` lấy từng khung theo chỉ số từ video cục bộ qua MediaMetadataRetriever và chạy `VisionPipeline` dùng chung với camera. Chọn video MP4 có số khung trong metadata tại **Cài đặt → Công cụ kiểm thử → Kiểm thử video** ở bản debug, Android 9 trở lên. Mã replay chỉ nằm trong `src/debug`; bản release không chứa runner hoặc màn này.

Màn hình chiếu box lên ảnh và giữ khung cuối để đối chiếu. Chế độ đo chạy nhanh hết khả năng xử lý và không dùng GPS hay hàng đợi. Có thể bật/tắt Tracker, loại 60 giây khởi động, dừng và xuất JSON. Kết quả trên giao diện và file xuất là số liệu chính; Logcat `SignaReplay` giữ bản tổng hợp cũ gồm mọi khung để chẩn đoán, không áp dụng lựa chọn loại khởi động. Xem [hướng dẫn](../../../../../../../../../TESTING.md).
