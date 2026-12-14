#! MỞ ĐẦU {0}

## 1. Tính cấp thiết của đề tài

Biển báo là kênh thông tin bắt buộc giữa người quản lý đường bộ và người tham gia giao thông. QCVN 41:2024/BGTVT, ban hành kèm Thông tư 51/2024/TT-BGTVT, quy định hàng trăm mã biển thuộc các nhóm biển cấm, biển hiệu lệnh, biển nguy hiểm và cảnh báo, biển chỉ dẫn và biển phụ [1]. Nhiều biển chỉ khác nhau ở một ký hiệu nhỏ hoặc một con số, ví dụ biển cấm rẽ trái và biển cấm quay đầu, hay biển tốc độ tối đa 60 km/h và 80 km/h.

Người tham gia giao thông thường gặp ba khó khăn. Thứ nhất, họ không hiểu hết ý nghĩa của biển. Thứ hai, họ chỉ thấy biển khi đã tới gần, vì không có nơi nào tra được đoạn đường phía trước có những biển gì. Thứ ba, các bản đồ số phổ biến chưa có lớp dữ liệu biển báo đầy đủ và cập nhật, trong khi biển thay đổi theo thời gian. Khảo sát thủ công để lập bản đồ biển thì tốn công và nhanh lỗi thời.

Các mô hình học sâu phát hiện đối tượng như YOLO và DETR đã đủ chính xác để nhận diện biển báo từ ảnh, và các mô hình cỡ nhỏ đã chạy được trên điện thoại. Điều này mở ra hướng dùng chính điện thoại của người tham gia giao thông vừa để nhận diện biển, vừa để thu thập dữ liệu vị trí biển. Tuy nhiên dữ liệu do cộng đồng gửi lên có thể sai mã, lệch vị trí hoặc trùng lặp, nên cần một quy trình kiểm duyệt trước khi công bố lên bản đồ.

Từ những lý do trên, nhóm chọn đề tài **“Xây dựng hệ thống hỗ trợ nhận diện và hiển thị biển báo giao thông trên bản đồ số”**. Đề tài yêu cầu dùng ba mô hình YOLOv5, YOLOv8 và DETR để nhận diện biển báo từ hình ảnh, xây dựng ứng dụng di động, backend và web quản trị hỗ trợ nhận diện, tra cứu, hiển thị biển trên bản đồ, quản lý và phê duyệt dữ liệu biển. Dữ liệu lưu trong MySQL, Redis lưu dữ liệu tạm và MinIO lưu hình ảnh biển báo.

## 2. Mục tiêu của đồ án

Mục tiêu tổng quát là xây dựng một chuỗi khép kín: từ hình ảnh, hệ thống nhận diện biển, người dùng đóng góp kết quả thành đề xuất có vị trí, kiểm duyệt viên phê duyệt, biển được hiển thị trên bản đồ số và tiếp tục được người dùng xác nhận. Nhóm cụ thể hoá thành năm mục tiêu đo được ở @tab:muc-tieu.

!tab muc-tieu | Mục tiêu đo được của đồ án | 1.2,5,4.6,3.2
| # | Mục tiêu | Đo bằng | Ngưỡng đạt |
| --- | --- | --- | --- |
| G1 | Chọn mô hình nhận diện tốt nhất cho biển báo Việt Nam bằng số liệu | Báo cáo so sánh YOLOv5, YOLOv8, DETR | Đủ 3 mô hình, cùng dữ liệu, cùng giao thức |
| G2 | Nhận diện chính xác | mAP@0.5 của mô hình tốt nhất trên tập test | ≥ 0,85 |
| G3 | Nhận diện thời gian thực trên điện thoại, không cần mạng | FPS trên thiết bị tham chiếu | ≥ 15 FPS |
| G4 | Bản đồ biển chính xác, kiểm duyệt viên tốn ít công | Precision biển đã duyệt; số quyết định so với duyệt từng đề xuất | ≥ 0,95; giảm ≥ 60% |
| G5 | Tra cứu biển nhanh | Số thao tác từ màn hình chính tới ý nghĩa một biển | ≤ 3 thao tác |

## 3. Đối tượng và phạm vi nghiên cứu

**Đối tượng nghiên cứu** gồm các mô hình phát hiện đối tượng YOLOv5, YOLOv8 và DETR áp dụng cho biển báo Việt Nam; kỹ thuật suy luận mô hình trên điện thoại; phương pháp gom cụm và chấm điểm tin cậy cho dữ liệu do cộng đồng đóng góp; và kiến trúc phần mềm của một hệ thống gồm ứng dụng di động, backend, dịch vụ nhận diện và web quản trị.

**Phạm vi** của đồ án được giới hạn như sau:

- Nhận diện biển cấm, biển hiệu lệnh, biển nguy hiểm và cảnh báo, một số biển chỉ dẫn và biển phụ theo QCVN 41, với danh mục 46 lớp. Biển phụ chỉ được phát hiện vùng, không đọc chữ.
- Nhận diện từ ảnh tải lên (trên server, cả ba mô hình) và từ camera (trên điện thoại, một mô hình YOLO cỡ nhỏ).
- Ứng dụng chạy trên Android 8.0 trở lên. Không làm iOS.
- Ngoài phạm vi: dẫn đường, đọc chữ trên biển phụ, huấn luyện lại tự động, cập nhật mô hình qua mạng, vạch kẻ đường và đèn tín hiệu. Thông báo biển và cảnh báo vượt tốc độ bằng giọng nói là phần mở rộng ưu tiên thấp.

## 4. Phương pháp nghiên cứu

Đồ án kết hợp nghiên cứu lý thuyết với thực nghiệm và phát triển phần mềm:

- **Nghiên cứu tài liệu:** tìm hiểu QCVN 41:2024, các bài báo gốc của YOLO, DETR và các bộ dữ liệu biển báo công khai.
- **Thực nghiệm có kiểm soát:** huấn luyện ba họ mô hình trên cùng dữ liệu và cùng bảng tăng cường, khoá ngưỡng trên tập val trước khi chấm tập test, và chấm mọi mô hình bằng một bộ đánh giá `pycocotools` chung. Mọi lượt chạy được lưu cấu hình, mã băm SHA-256 của trọng số và nhật ký để tái tạo.
- **Thiết kế trước khi lập trình:** nhóm viết đặc tả yêu cầu, kiến trúc, thiết kế AI, dữ liệu, cơ sở dữ liệu, API và kế hoạch kiểm thử trước khi viết mã. Mỗi quyết định kiến trúc quan trọng được ghi thành một ADR (Architecture Decision Record) [28].
- **Phát triển lặp theo lát dọc:** mỗi lát gồm migration, logic, API và kiểm thử của một nhóm yêu cầu. Mọi thay đổi đi qua Pull Request trên GitHub và chạy CI.
- **Kiểm thử nhiều tầng:** kiểm thử đơn vị, tích hợp với MySQL, Redis, MinIO thật qua Testcontainers, kiểm thử giao diện, kiểm thử đầu–cuối, kiểm thử bảo mật và kiểm thử tải.

## 5. Đóng góp chính

!tab dong-gop | Các đóng góp chính của đồ án | 1,6,6
| # | Đóng góp | Kết quả trình bày |
| --- | --- | --- |
| C1 | So sánh YOLOv5, YOLOv8 và DETR cho biển báo Việt Nam theo cùng một giao thức | Bảng chỉ số tổng, theo kích thước, theo lớp, cặp mã hay nhầm, chi phí, thời gian suy luận, khoảng tin cậy bootstrap và hiệu chỉnh độ tin cậy (Chương 3) |
| C2 | Nhận diện biển qua camera trên điện thoại, không cần mạng | Mô hình YOLOv8n TFLite FP16 6,2 MB, tracker bỏ phiếu đa khung (Chương 3, 4) |
| C3 | Phê duyệt có trợ giúp: gom cụm đề xuất và điểm tin cậy Beta | Thuật toán, công thức và kết quả nghiệm thu chức năng (Chương 2, 4) |
| C4 | Hệ thống hoàn chỉnh triển khai bằng Docker Compose | Ứng dụng Android, backend, dịch vụ nhận diện, web quản trị và luồng đầu–cuối (Chương 4) |

## 6. Bố cục của đồ án

Ngoài phần mở đầu, kết luận, tài liệu tham khảo và phụ lục, đồ án gồm bốn chương:

- **Chương 1. Tổng quan và cơ sở lý thuyết** trình bày bài toán nhận diện biển báo, các nghiên cứu liên quan, lý thuyết phát hiện đối tượng, ba mô hình YOLOv5, YOLOv8, DETR, suy luận trên thiết bị, ước lượng Bayes với phân phối Beta và các công nghệ dùng để xây dựng hệ thống.
- **Chương 2. Phân tích và thiết kế hệ thống** đặc tả tác nhân, use case, yêu cầu chức năng và phi chức năng, sau đó trình bày kiến trúc, các luồng xử lý, cơ sở dữ liệu, API, thuật toán gom cụm và điểm tin cậy.
- **Chương 3. Xây dựng và đánh giá mô hình nhận diện** trình bày dữ liệu, giao thức huấn luyện và đánh giá, kết quả so sánh ba mô hình, các thí nghiệm bổ sung và lựa chọn mô hình triển khai.
- **Chương 4. Triển khai hệ thống và kiểm thử** trình bày cài đặt từng thành phần, triển khai, kết quả kiểm thử và mức độ đáp ứng mục tiêu.
