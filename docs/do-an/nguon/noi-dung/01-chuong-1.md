# Tổng quan và cơ sở lý thuyết

Chương này trình bày bài toán nhận diện biển báo giao thông Việt Nam, các nghiên cứu và sản phẩm liên quan, cơ sở lý thuyết về phát hiện đối tượng bằng học sâu và ba mô hình YOLOv5, YOLOv8, DETR. Phần cuối chương trình bày kỹ thuật suy luận trên điện thoại, mô hình Beta dùng để chấm điểm tin cậy và các công nghệ dùng để xây dựng hệ thống.

## 1.1. Bài toán nhận diện biển báo giao thông Việt Nam

### 1.1.1. Hệ thống biển báo theo QCVN 41:2024/BGTVT

QCVN 41:2024/BGTVT là quy chuẩn kỹ thuật quốc gia về báo hiệu đường bộ, có hiệu lực từ ngày 01/01/2025 [1]. Quy chuẩn chia biển báo thành các nhóm theo chức năng, mỗi nhóm có hình dạng và màu sắc đặc trưng (@tab:nhom-bien). Mỗi biển có một mã, ví dụ `P.123a` là biển cấm rẽ trái, `W.207a` là biển giao nhau với đường không ưu tiên. Biển tốc độ tối đa có chung mã `P.127` nhưng khác con số trên biển.

!tab nhom-bien | Các nhóm biển báo chính theo QCVN 41:2024/BGTVT | 3,3,5,5
| Nhóm | Tiền tố mã | Đặc điểm nhận biết | Ví dụ |
| --- | --- | --- | --- |
| Biển cấm | P | Hình tròn, viền đỏ, nền trắng, hình vẽ đen | P.102 cấm đi ngược chiều, P.127_50 tốc độ tối đa 50 km/h |
| Biển hiệu lệnh | R | Hình tròn, nền xanh lam, hình vẽ trắng | R.303 nơi giao nhau chạy theo vòng xuyến |
| Biển nguy hiểm và cảnh báo | W | Tam giác đều, viền đỏ, nền vàng | W.207a giao nhau với đường không ưu tiên |
| Biển chỉ dẫn | I | Hình chữ nhật hoặc vuông, nền xanh | I.423 đường người đi bộ sang ngang |
| Biển phụ | S | Hình chữ nhật, đặt dưới biển chính | Khung giờ, loại xe áp dụng |

Biển lắp theo QCVN 41:2019 vẫn còn trên đường, nên dữ liệu thực tế gồm cả hai kiểu biển. Đồ án thống nhất lấy mã theo phiên bản 2024; bảng ánh xạ từ nhãn của bộ dữ liệu nguồn sang mã QCVN 41:2024 được lưu cùng dữ liệu (mục 3.1.1).

### 1.1.2. Đặc thù của bài toán

Bài toán đặt ra là: với một ảnh RGB, tìm mọi biển báo trong ảnh, mỗi biển gồm một khung bao (bounding box), mã biển và độ tin cậy. Đây là bài toán phát hiện đối tượng (object detection). Biển báo Việt Nam có bốn đặc thù ảnh hưởng tới thiết kế mô hình và cách đọc kết quả:

- **Biển nhỏ.** Trong ảnh chụp từ xe, biển ở xa chỉ chiếm vài chục điểm ảnh, nhiều biển thuộc nhóm nhỏ theo chuẩn COCO (dưới 32 × 32 điểm ảnh). Bộ phát hiện phải giữ được chi tiết ở độ phân giải cao.
- **Nhiều mã giống nhau.** Các biển cùng nhóm có cùng hình dạng và màu, chỉ khác ký hiệu hoặc con số, ví dụ `P.127_60` và `P.127_80`, hay `P.124a` (cấm quay đầu) và `P.103c` (cấm ô tô rẽ trái).
- **Mất cân bằng lớp.** Một số mã xuất hiện hàng trăm lần, nhiều mã chỉ vài lần. Chỉ số trung bình có thể che lớp hiếm.
- **Lật ngang đổi nghĩa.** Lật ngang biển cấm rẽ trái cho ra biển cấm rẽ phải. Vì vậy không dùng phép tăng cường lật ngang, khác với thông lệ khi huấn luyện bộ phát hiện đối tượng tổng quát.

## 1.2. Các nghiên cứu và sản phẩm liên quan

**Bộ dữ liệu biển báo.** GTSRB [16] là bộ phân loại biển báo Đức với hơn 50.000 ảnh đã cắt sẵn, phù hợp bài toán phân loại nhưng không có ngữ cảnh toàn cảnh. GTSDB [17] bổ sung bài toán phát hiện trên ảnh toàn cảnh. Tsinghua-Tencent 100K [18] gồm ảnh đường phố Trung Quốc độ phân giải cao, trong đó biển chiếm tỉ lệ rất nhỏ. Mapillary Traffic Sign Dataset [19] thu thập ảnh cộng đồng trên nhiều quốc gia với hơn 300 lớp biển. Với Việt Nam, các bộ dữ liệu công khai như bộ dữ liệu phát hiện biển báo trên Hugging Face [29] và dữ liệu của cuộc thi Zalo AI Challenge cung cấp ảnh đường phố trong nước. Đồ án dùng bộ dữ liệu [29] (gọi là VN82 vì có 82 lớp gốc) làm nguồn chính. Tập kiểm thử ảnh đường phố Mapillary v1 gồm 500 ảnh tại 12 quận Hà Nội, khoảng 82% ban ngày, theo CC BY-SA 4.0; tập đang chờ gán nhãn chuẩn và chưa có kết quả chấm.

**Mô hình.** Các nghiên cứu nhận diện biển báo những năm gần đây chủ yếu dùng bộ phát hiện một giai đoạn họ YOLO vì tốc độ cao, hoặc hai giai đoạn như Faster R-CNN [7] khi ưu tiên độ chính xác. Gần đây các bộ phát hiện dựa trên Transformer như DETR [5] và RT-DETR [23] được đánh giá cao nhờ bỏ được bước NMS. Phần lớn công bố chỉ so sánh trên một bộ công cụ đánh giá của từng mô hình, nên các con số khó so sánh trực tiếp.

**Sản phẩm bản đồ và dữ liệu cộng đồng.** OpenStreetMap [27] cho thấy dữ liệu bản đồ do cộng đồng đóng góp có thể đạt độ phủ lớn nếu có cơ chế kiểm soát chất lượng. Mapillary dùng ảnh cộng đồng để trích xuất vị trí biển báo tự động. Các ứng dụng dẫn đường phổ biến hiển thị giới hạn tốc độ trên một số tuyến, nhưng chưa có lớp dữ liệu biển báo đầy đủ theo mã QCVN cho người dùng Việt Nam tra cứu.

**Khoảng trống mà đồ án hướng tới.** Đồ án kết hợp ba phần thường làm riêng: (1) so sánh công bằng ba họ mô hình trên cùng dữ liệu biển Việt Nam bằng một bộ chấm chung; (2) nhận diện ngay trên điện thoại khi không có mạng; và (3) quy trình đưa kết quả nhận diện thành dữ liệu bản đồ qua gom cụm, chấm điểm và phê duyệt có trợ giúp.

## 1.3. Phát hiện đối tượng bằng học sâu

### 1.3.1. Bộ phát hiện hai giai đoạn và một giai đoạn

Bộ phát hiện **hai giai đoạn** như Faster R-CNN [7] đầu tiên sinh các vùng đề xuất có thể chứa đối tượng, sau đó phân loại và tinh chỉnh khung của từng vùng. Cách này chính xác nhưng chậm. Bộ phát hiện **một giai đoạn** như YOLO [2] và RetinaNet [33] dự đoán trực tiếp khung và lớp trên lưới đặc trưng trong một lần lan truyền, nhanh hơn và phù hợp chạy thời gian thực.

Các bộ phát hiện một giai đoạn chia tiếp thành hai hướng. Hướng **dùng anchor** đặt sẵn các khung mẫu với kích thước và tỉ lệ cố định tại mỗi ô lưới, rồi dự đoán độ lệch so với khung mẫu [34]. Hướng **không dùng anchor** dự đoán trực tiếp khoảng cách từ tâm ô tới các cạnh khung. Ngoài ra, DETR [5] coi phát hiện đối tượng là bài toán dự đoán tập hợp và dùng Transformer, không cần anchor và không cần NMS.

### 1.3.2. Các khái niệm đánh giá

**IoU (Intersection over Union)** đo mức trùng giữa khung dự đoán B_p và khung thật B_g:

$$ IoU(B_p, B_g) = |B_p ∩ B_g| / |B_p ∪ B_g|

Một dự đoán được coi là đúng (TP) khi cùng lớp với một khung thật chưa được ghép và có IoU không nhỏ hơn ngưỡng. Dự đoán không ghép được là phát hiện sai (FP); khung thật không được ghép là bỏ sót (FN). Từ đó:

$$ Precision = TP / (TP + FP),   Recall = TP / (TP + FN),   F1 = 2·P·R / (P + R)

**NMS (Non-Maximum Suppression)** loại các khung trùng nhau: sắp dự đoán theo độ tin cậy giảm dần, giữ khung cao nhất và bỏ các khung còn lại có IoU với nó vượt ngưỡng. YOLOv5 và YOLOv8 cần NMS; DETR thì không.

**AP (Average Precision)** là diện tích dưới đường precision–recall của một lớp khi quét ngưỡng tin cậy [38]. **mAP** là trung bình AP trên các lớp. Theo chuẩn COCO [6]:

- **mAP@0.5** tính AP ở ngưỡng IoU 0,5, phản ánh khả năng tìm đúng biển.
- **mAP@0.5:0.95** lấy trung bình AP trên 10 ngưỡng IoU từ 0,50 tới 0,95, bước 0,05, phản ánh thêm độ khít của khung.
- **AP theo kích thước:** nhỏ (diện tích < 32² điểm ảnh), vừa (từ 32² tới 96²) và lớn (> 96²).

Đồ án dùng `pycocotools`, bộ chấm chuẩn của COCO, để tính mọi chỉ số AP cho cả ba họ mô hình.

## 1.4. Mô hình YOLOv5

YOLOv5 do Ultralytics phát hành năm 2020 [3], kế thừa ý tưởng của YOLOv3 [34] và YOLOv4 [35]. Kiến trúc gồm ba phần:

- **Backbone CSPDarknet** dùng các khối C3 theo ý tưởng Cross Stage Partial [9]: chia luồng đặc trưng thành hai nhánh, một nhánh qua các khối bottleneck, rồi ghép lại. Cách này giảm tính toán trùng lặp mà vẫn giữ luồng gradient. Cuối backbone là khối SPPF gom đặc trưng ở nhiều kích thước vùng nhận.
- **Neck PANet** [10] kết hợp đường từ trên xuống của FPN [8] với đường từ dưới lên, trộn đặc trưng ngữ nghĩa sâu với đặc trưng chi tiết ở ba mức P3, P4, P5 (bước 8, 16, 32 điểm ảnh).
- **Head dùng anchor:** mỗi mức có ba anchor. Với mỗi anchor, mô hình dự đoán độ lệch khung, điểm có đối tượng (objectness) và xác suất lớp. Trước khi huấn luyện, cơ chế AutoAnchor kiểm tra độ khớp của anchor mặc định với dữ liệu và tính lại bằng k-means nếu chưa đủ khớp.

Hàm mất mát gồm mất mát khung CIoU [36], mất mát objectness và mất mát phân loại dạng binary cross-entropy. YOLOv5 có các cỡ n, s, m, l, x khác nhau ở độ sâu và độ rộng mạng. Đồ án dùng hai cỡ **n** (1,8 triệu tham số) và **s** (7,1 triệu tham số).

Nhóm dùng **mã nguồn YOLOv5 gốc** thay vì bản `yolov5u` trong gói `ultralytics`. Bản `yolov5u` đã đổi sang đầu không anchor của YOLOv8, nên nếu dùng thì phép so sánh với YOLOv8 chỉ còn khác ở backbone. Bản gốc giữ đúng đặc trưng “dùng anchor” của YOLOv5.

## 1.5. Mô hình YOLOv8

YOLOv8 do Ultralytics phát hành năm 2023 [4]. So với YOLOv5, YOLOv8 có ba thay đổi chính:

- **Khối C2f** thay khối C3. C2f ghép đầu ra của mọi bottleneck thay vì chỉ đầu ra cuối, giúp luồng gradient phong phú hơn với chi phí nhỏ.
- **Head tách rời và không dùng anchor.** Nhánh phân loại và nhánh hồi quy khung tách riêng. Mỗi điểm trên lưới dự đoán trực tiếp khoảng cách tới bốn cạnh khung, không còn objectness.
- **Gán nhãn và mất mát mới.** Task-Aligned Assigner [12] chọn mẫu dương theo tích của điểm phân loại và IoU, nên khung được chọn vừa đúng lớp vừa khít. Mất mát khung gồm CIoU và Distribution Focal Loss [11], biểu diễn mỗi cạnh khung như một phân phối rời rạc.

Đồ án dùng hai cỡ **YOLOv8n** (3,0 triệu tham số) và **YOLOv8s** (11,2 triệu tham số). Giả thuyết của nhóm là YOLOv8 chính xác hơn YOLOv5 cùng cỡ, nhất là với biển nhỏ, nhờ đầu không anchor và cách gán nhãn mới.

## 1.6. Mô hình DETR

DETR (DEtection TRansformer) do Carion và cộng sự công bố năm 2020 [5]. DETR coi phát hiện đối tượng là bài toán dự đoán trực tiếp một **tập** đối tượng:

1. **Backbone CNN** ResNet-50 [15] trích bản đồ đặc trưng có độ phân giải bằng 1/32 ảnh gốc.
2. **Encoder Transformer** [14] gồm 6 tầng tự chú ý trên toàn bộ bản đồ đặc trưng, kèm mã hoá vị trí, giúp mỗi vị trí nhìn được ngữ cảnh toàn ảnh.
3. **Decoder Transformer** gồm 6 tầng nhận N = 100 truy vấn đối tượng (object query) đã học. Mỗi truy vấn sinh một dự đoán gồm lớp (kể cả lớp “không có đối tượng”) và khung.
4. **Ghép cặp Hungary** [13] tìm phép ghép một–một giữa N dự đoán và các đối tượng thật có tổng chi phí nhỏ nhất. Chi phí gồm xác suất lớp, sai số L1 và GIoU [37] của khung. Mất mát chỉ tính trên các cặp đã ghép.

Vì mỗi đối tượng thật chỉ ghép với một dự đoán, DETR không cần NMS và không có tham số anchor. Đổi lại, DETR **hội tụ chậm** (bài báo gốc huấn luyện 300–500 epoch trên COCO) và **yếu với đối tượng nhỏ** vì chỉ dùng một bản đồ đặc trưng độ phân giải thấp [5], [48]. Đây đúng là đặc thù của biển báo, nên đồ án đặt giả thuyết DETR sẽ kém hai họ YOLO ở biển nhỏ.

Đề tài ghi đích danh DETR, nên nhóm dùng **DETR-R50 gốc** qua thư viện Hugging Face Transformers [32]. Biến thể thời gian thực RT-DETR [23] được ghi nhận là hướng mở rộng. @tab:so-sanh-3-mo-hinh tóm tắt ba hướng thiết kế.

!tab so-sanh-3-mo-hinh | So sánh hướng thiết kế của ba mô hình | 3.2,4.3,4.3,4.2
| Tiêu chí | YOLOv5 | YOLOv8 | DETR |
| --- | --- | --- | --- |
| Hướng thiết kế | CNN một giai đoạn, dùng anchor | CNN một giai đoạn, không anchor, head tách rời | Transformer, dự đoán tập, ghép cặp Hungary |
| Hậu xử lý | NMS | NMS | Không cần NMS |
| Đặc trưng đa mức | P3–P5 qua PANet | P3–P5 qua PANet | Một mức (1/32) |
| Biến thể dùng trong đồ án | n, s | n, s | R50 |
| Chạy trên điện thoại | Được | Được | Không, quá nặng cho 15 FPS |
| Giả thuyết | Ổn định, nhẹ; anchor cố định kém với biển rất nhỏ | Chính xác hơn v5 cùng cỡ | Mạnh về ngữ cảnh, yếu với biển nhỏ, hội tụ chậm |

## 1.7. Suy luận mô hình trên thiết bị di động

Để nhận diện qua camera khi không có mạng, mô hình phải chạy ngay trên điện thoại. Đồ án dùng **LiteRT** (tên mới của TensorFlow Lite) [44]. Mô hình PyTorch được xuất sang định dạng `.tflite`, đóng gói trong ứng dụng và chạy bằng trình thông dịch LiteRT với bộ tăng tốc XNNPACK trên CPU, hoặc GPU delegate nếu thiết bị hỗ trợ.

**Lượng tử hoá** giảm kích thước và tăng tốc mô hình bằng cách lưu trọng số với ít bit hơn [20]:

- **FP16** lưu trọng số dạng số thực 16 bit, giảm khoảng một nửa kích thước so với FP32, độ chính xác gần như không đổi.
- **INT8** lưu trọng số và phép tính dạng số nguyên 8 bit, nhỏ hơn nữa nhưng cần dữ liệu hiệu chỉnh và có thể giảm độ chính xác rõ rệt với mô hình nhỏ.

Trên điện thoại, chuỗi xử lý gồm: nhận khung hình từ CameraX [45], đổi YUV sang RGB, co ảnh giữ tỉ lệ và đệm viền (letterbox) về 640 × 640, chạy mô hình, NMS, rồi theo dõi biển qua nhiều khung hình để lọc nhiễu. Ngân sách cho 15 FPS là khoảng 66 ms mỗi khung.

## 1.8. Ước lượng Bayes với phân phối Beta

Khi nhiều người gửi đề xuất về cùng một biển, hệ thống cần một con số thể hiện mức tin rằng biển có thật và đúng mã. Nhóm mô hình hoá bằng ước lượng Bayes cho một xác suất θ chưa biết.

Phân phối Beta(α, β) trên đoạn [0; 1] là tiên nghiệm liên hợp của phân phối Bernoulli [22]. Nếu tiên nghiệm là Beta(α₀, β₀) và quan sát được s lần ủng hộ, f lần phản đối, thì hậu nghiệm là Beta(α₀ + s, β₀ + f), có kỳ vọng:

$$ E[θ] = (α₀ + s) / (α₀ + β₀ + s + f)

**Tiên nghiệm Jeffreys** Beta(0,5; 0,5) [21] là tiên nghiệm không mang thông tin, bất biến khi đổi tham số. Với tiên nghiệm này, khi chưa có bằng chứng điểm bằng 0,5. Một bằng chứng ủng hộ với trọng số 1 đưa điểm lên 0,75; bằng chứng tích luỹ càng nhiều thì điểm càng ổn định. Đồ án mở rộng s và f thành tổng trọng số liên tục, trong đó mỗi đề xuất có trọng số bằng độ tin cậy của mô hình nhân hệ số chống lặp. Chi tiết công thức ở mục 2.9.

## 1.9. Công nghệ xây dựng hệ thống

@tab:cong-nghe tóm tắt công nghệ dùng cho từng thành phần. Lựa chọn bám theo yêu cầu của đề tài (MySQL, Redis, MinIO) và năng lực của nhóm.

!tab cong-nghe | Công nghệ dùng trong hệ thống Signa | 3.2,5.5,7.3
| Thành phần | Công nghệ | Vai trò |
| --- | --- | --- |
| Backend | Java 21, Spring Boot 4.2, Spring Security, JdbcClient, Flyway [39] | API REST, nghiệp vụ, phân quyền, migration CSDL |
| Dịch vụ nhận diện | Python 3.11, FastAPI, Uvicorn, PyTorch, Ultralytics, YOLOv5, Transformers [31], [32], [40] | Nạp ba mô hình, nhận ảnh, trả khung và mã biển |
| Cơ sở dữ liệu | MySQL 8, kiểu `POINT SRID 4326`, `SPATIAL INDEX` [42] | Dữ liệu chuẩn: người dùng, danh mục, biển, đề xuất, đánh giá, báo cáo, lịch sử |
| Dữ liệu tạm | Redis 7: Hash, Counter, Stream với consumer group [41] | Phiên đăng nhập, OTP, giới hạn tần suất, cache danh mục, hàng đợi gom cụm |
| Lưu ảnh | MinIO, tương thích S3, URL ký có hạn [43] | Ảnh cắt đề xuất, ảnh báo cáo, ảnh minh hoạ biển |
| Ứng dụng di động | Kotlin, Jetpack Compose, Hilt, Room, Retrofit, CameraX, LiteRT, VietMap SDK | Nhận diện, bản đồ, tra cứu, đóng góp, hàng đợi ngoại tuyến |
| Web quản trị | React 18, TypeScript, Vite, MapLibre GL [46] | Phê duyệt, báo cáo, danh mục, người dùng, lịch sử, thống kê |
| Hạ tầng | Docker Compose, nginx [47] | Đóng gói, định tuyến, TLS |
| Huấn luyện | Google Colab (L4, A100, T4), Kaggle (T4), Albumentations [30], pycocotools | Huấn luyện và đánh giá mô hình |
| Quy trình | GitHub, Pull Request, GitHub Actions, ADR | Quản lý mã, CI, ghi quyết định |

Một số điểm kỹ thuật đáng chú ý:

- **Redis Stream với consumer group** cho phép một nhóm consumer đọc tuần tự các mục, xác nhận bằng `XACK` và nhận lại mục chưa xác nhận khi consumer lỗi. Đồ án dùng cơ chế này để gom cụm đề xuất tuần tự (mục 2.6.3).
- **MySQL spatial** hỗ trợ kiểu hình học theo hệ toạ độ WGS84 (SRID 4326) và chỉ mục không gian R-tree. Truy vấn biển trong khung nhìn bản đồ dùng `MBRContains` qua `SPATIAL INDEX`.
- **URL ký có hạn (presigned URL)** của MinIO cho phép web và ứng dụng đọc ảnh riêng tư trong 10 phút mà không cần lộ khoá truy cập.

## 1.10. Kết luận chương 1

Chương 1 đã xác định bài toán nhận diện biển báo Việt Nam với bốn đặc thù: biển nhỏ, mã giống nhau, mất cân bằng lớp và không được lật ngang. Ba mô hình của đề tài đại diện cho ba hướng thiết kế bộ phát hiện: CNN dùng anchor (YOLOv5), CNN không anchor (YOLOv8) và Transformer dự đoán tập (DETR). Chương cũng trình bày các chỉ số đánh giá theo chuẩn COCO, kỹ thuật lượng tử hoá để chạy trên điện thoại, mô hình Beta cho điểm tin cậy và các công nghệ xây dựng hệ thống. Chương 2 sẽ dùng các nền tảng này để phân tích và thiết kế hệ thống Signa.
