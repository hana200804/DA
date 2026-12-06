# Triển khai hệ thống và kiểm thử

Chương này trình bày quá trình hiện thực hệ thống theo thiết kế ở Chương 2 và tích hợp các mô hình đã chọn ở Chương 3. Nội dung gồm môi trường và quy trình phát triển, cài đặt từng thành phần, triển khai, kết quả kiểm thử và đánh giá mức độ đáp ứng các mục tiêu, yêu cầu đã đặt ra.

## 4.1. Môi trường và quy trình phát triển

### 4.1.1. Tổ chức mã nguồn

Toàn bộ mã nguồn, tài liệu thiết kế và hồ sơ thí nghiệm nằm trong một kho Git duy nhất trên GitHub (@tab:cau-truc-repo). Cách tổ chức một kho giúp một thay đổi chạm nhiều thành phần (ví dụ thêm một trường API ở backend và ứng dụng) nằm trong cùng một Pull Request và được kiểm thử cùng nhau.

!tab cau-truc-repo | Cấu trúc kho mã nguồn | 3,6.5,6.5
| Thư mục | Nội dung | Quy mô |
| --- | --- | --- |
| `docs/` | Đặc tả, kiến trúc, thiết kế AI, dữ liệu, CSDL, API, kiểm thử, kế hoạch, 9 ADR, biên bản nghiệm thu | 9 tài liệu thiết kế |
| `ai/` | Chuẩn bị dữ liệu, huấn luyện, bộ chấm, dữ liệu tổng hợp, dịch vụ nhận diện FastAPI, notebook, hồ sơ thí nghiệm | 16 module Python, 7 notebook |
| `backend/` | Spring Boot, 5 module nghiệp vụ, migration Flyway | 220 tệp Java, 15 migration |
| `mobile/` | Ứng dụng Android Kotlin, Jetpack Compose | 175 tệp Kotlin |
| `web-admin/` | Web quản trị React, TypeScript | 11 trang, 38 tệp TS/TSX |
| `infra/` | Docker Compose, cấu hình nginx, kịch bản tải k6 | |

### 4.1.2. Quy trình làm việc

Nhóm làm việc theo lát dọc: mỗi lát hiện thực trọn một nhóm yêu cầu từ migration CSDL, logic nghiệp vụ, API đến kiểm thử. Mọi thay đổi đi qua Pull Request, được thành viên khác xem xét và phải qua CI trước khi ghép vào nhánh chính. Đến thời điểm viết đồ án, kho có **317 commit** và **105 Pull Request đã ghép**. Các lỗi phát hiện khi nghiệm thu được ghi thành issue, sửa bằng Pull Request riêng và dẫn lại trong biên bản nghiệm thu.

CI dùng GitHub Actions với sáu workflow (@tab:ci). Mỗi workflow chỉ chạy khi Pull Request chạm thư mục tương ứng, riêng quét bí mật chạy trên mọi Pull Request.

!tab ci | Các workflow CI | 3,13
| Workflow | Kiểm tra |
| --- | --- |
| `backend` | Định dạng mã (Spotless), kiểm thử đơn vị, kiểm thử kiến trúc ArchUnit, kiểm thử tích hợp với MySQL, Redis, MinIO thật qua Testcontainers [25], báo cáo độ phủ JaCoCo |
| `ai` | Ruff, pytest cho bộ chấm, tăng cường, dữ liệu tổng hợp và dịch vụ nhận diện |
| `mobile` | Lint, kiểm thử đơn vị, kiểm thử giao diện Compose, phát lại khung hình trên máy ảo |
| `web-admin` | Kiểm tra kiểu TypeScript, kiểm thử đơn vị, kiểm thử thành phần, kiểm thử đầu–cuối Playwright |
| `docs` | markdownlint, kiểm tra liên kết |
| `gitleaks` | Quét khoá bí mật lỡ đưa vào mã nguồn |

## 4.2. Backend

Backend viết bằng Java 21 trên Spring Boot, đóng gói thành một tệp JAR duy nhất. Mã nguồn chia thành năm gói tương ứng với năm module `identity`, `catalog`, `sign`, `recognition`, `audit`. Mỗi module có ba gói con: `api` (giao diện công khai cho module khác), `internal` (cài đặt) và `web` (controller REST). Kiểm thử ArchUnit bảo đảm không module nào gọi vào gói `internal` của module khác và không có phụ thuộc vòng.

Truy cập dữ liệu dùng `JdbcClient` với câu SQL viết tay thay cho ORM. Lựa chọn này phù hợp vì nhiều truy vấn dùng hàm không gian của MySQL (`MBRContains`, `ST_Distance_Sphere`) và câu cập nhật có điều kiện cho khoá lạc quan. Lược đồ CSDL được quản lý bằng 15 migration Flyway, chạy bằng một container riêng trước khi backend khởi động. Migration `V3__app_grants.sql` thu hồi quyền `UPDATE` và `DELETE` trên bảng `audit_logs` của tài khoản ứng dụng.

Một số điểm cài đặt đáng chú ý:

- **Clustering worker** là một luồng nền đọc `stream:submissions` bằng `XREADGROUP` với tên consumer cố định. Mỗi mục được xử lý trong một giao dịch MySQL: khoá dòng đề xuất bằng `SELECT … FOR UPDATE`, bỏ qua nếu không còn `RECEIVED`, gán biển theo thuật toán ở mục 2.9, cập nhật `sign_code_weights`, tính lại điểm và gợi ý, ghi lịch sử. Sau khi commit, worker mới `XACK`. Một tác vụ định kỳ quét các đề xuất còn `RECEIVED` quá 1 phút để đẩy lại vào stream.
- **Tính điểm tin cậy** là một lớp thuần không phụ thuộc Spring, được kiểm thử đơn vị với các ví dụ số ở mục 2.9 và các trường hợp biên (biển chưa có bằng chứng, biển vừa duyệt bằng mã không dẫn đầu).
- **Nhận diện** gọi dịch vụ Python qua HTTP với thời gian chờ 5 giây. Một semaphore giới hạn số ảnh được giải mã cùng lúc để tránh tràn bộ nhớ. Quá tải, hết giờ hoặc mất kết nối tới dịch vụ đều được chuyển thành `503 RECOGNITION_UNAVAILABLE` kèm `Retry-After: 1` thay vì để yêu cầu treo.
- **Lỗi** được chuyển thành định dạng chung `code`, `message`, `details`, `requestId` tại một `@RestControllerAdvice`. `requestId` cũng được ghi vào log và `audit_logs` để truy vết.
- **Tài liệu API** sinh tự động bằng springdoc-openapi; web quản trị dùng tài liệu này để kiểm thử ma trận quyền.

## 4.3. Dịch vụ nhận diện

Dịch vụ nhận diện viết bằng FastAPI, chạy trong một container riêng. Khi khởi động, dịch vụ nạp ba checkpoint: YOLOv5s, YOLOv8s 960-syn và DETR-R50, kiểm tra SHA-256 của từng tệp trọng số so với thẻ mô hình, và chỉ trả `200` ở `/healthz` khi cả ba đã sẵn sàng. Mỗi checkpoint đi kèm một thẻ mô hình (AI-06) ghi phiên bản dữ liệu, cấu hình huấn luyện, ngưỡng vận hành, điểm val và test cùng các hạn chế đã biết; thẻ được công bố qua `GET /v1/models` và hiển thị trên trang so sánh mô hình của web quản trị.

Endpoint `POST /v1/detect` nhận ảnh và tên mô hình, chạy tiền xử lý đúng như khi đánh giá (cùng kích thước ảnh, cùng ngưỡng đã khoá), hậu xử lý NMS và trả danh sách box theo toạ độ ảnh đầu vào, mã biển, độ tin cậy và `inferenceMs`. Dịch vụ không lưu ảnh và không ghi CSDL. Mỗi mô hình có một khe xử lý, quản lý bằng semaphore bất đồng bộ, để không chạy song song hai lượt suy luận trên cùng mô hình. Yêu cầu chờ khe quá thời gian hàng đợi cấu hình được trả `503`, nhờ đó một mô hình chậm như DETR không làm nghẽn hai mô hình còn lại.

## 4.4. Ứng dụng Android

### 4.4.1. Kiến trúc ứng dụng

Ứng dụng viết bằng Kotlin, giao diện Jetpack Compose [24], theo kiến trúc nhiều tầng (@fig:android). Tầng giao diện gồm các màn hình Compose và ViewModel giữ trạng thái. Tầng miền chứa các use case và mô hình dữ liệu thuần. Tầng dữ liệu gồm repository kết hợp nguồn từ xa (Retrofit gọi API) và nguồn cục bộ (Room cho danh mục biển, hàng đợi đề xuất; DataStore cho cài đặt). Tầng `vision` chứa chuỗi nhận diện trên thiết bị. Các phụ thuộc được tiêm bằng Hilt, giúp thay backend thật bằng backend giả khi kiểm thử.

!fig h16-android.png | 14 | Kiến trúc các tầng của ứng dụng Android | android

Hàng đợi đề xuất dùng WorkManager: mỗi đề xuất được lưu vào Room trước, sau đó một tác vụ nền gửi lên khi có mạng phù hợp (FR-12). Mỗi đề xuất mang một `clientId` sinh khi tạo, nên nếu tác vụ gửi lại sau khi mất kết nối giữa chừng, server nhận ra và không tạo bản ghi trùng. Hàng đợi đề xuất được giữ khi nâng cấp ứng dụng. Bản phát hành yêu cầu URL backend HTTPS. Danh mục biển được đồng bộ bằng ETag và lưu trong Room để tra cứu khi mất mạng (FR-08, NFR-08).

### 4.4.2. Chuỗi nhận diện qua camera

@fig:pipeline mô tả chuỗi nhận diện trên thiết bị. CameraX cung cấp khung hình YUV theo chiến lược chỉ giữ khung mới nhất. Khung được đổi sang RGB, co giữ tỉ lệ và đệm viền về 640 × 640, rồi đưa vào mô hình YOLOv8n TFLite FP16 chạy bằng LiteRT với bộ tăng tốc XNNPACK trên CPU hai luồng. Đầu ra được lọc bằng ngưỡng ưu tiên recall đã khoá ở Chương 3, qua NMS, rồi chuyển cho tracker. Ngân sách 66 ms mỗi khung cho 15 FPS được chia thành 8 ms tiền xử lý, 40 ms cho mô hình, 3 ms cho NMS và tracker, còn lại là dự phòng. Khi máy nóng, ứng dụng xử lý cách một khung.

!fig h11-pipeline-thiet-bi.png | 16 | Chuỗi nhận diện qua camera trên điện thoại | pipeline

### 4.4.3. Tracker bỏ phiếu đa khung

Một biển xuất hiện trong nhiều khung liên tiếp. Tracker gom các phát hiện của cùng một biển thành một **track** để không hiển thị nhiễu của một khung, bỏ phiếu mã từ nhiều góc nhìn và sinh đúng một đề xuất cho mỗi biển (@fig:tracker).

!fig h12-tracker.png | 12 | Biểu đồ trạng thái của một track | tracker

1. **Ghép:** ở mỗi khung, phát hiện được ghép tham lam vào track đang mở có IoU lớn nhất, với IoU ≥ 0,3, không phân biệt mã.
2. **Bỏ phiếu:** mỗi phát hiện cộng `độ tin cậy × diện tích box` vào phiếu của mã đó. Biển càng gần thì box càng lớn và rõ, nên phiếu nặng hơn.
3. **Trạng thái:** track mới ở trạng thái tạm thời, được xác nhận khi khớp ít nhất 3 trong 5 khung liên tiếp. Track đã xác nhận chuyển sang tạm mất khi không khớp và kết thúc khi mất quá 10 khung.
4. **Sinh đề xuất:** khi track đã từng xác nhận kết thúc, mã của track là mã có phiếu lớn nhất, độ tin cậy là trung bình độ tin cậy của các phát hiện mang mã đó. Nếu mã thắng chiếm dưới 60% tổng phiếu, đề xuất mang cờ `SPLIT_VOTE`. Ảnh cắt là box lớn nhất mang mã thắng, nới 10% mỗi cạnh, nén JPEG chất lượng 85, cạnh dài không quá 256 điểm ảnh. Vị trí là toạ độ GPS tại khung lấy ảnh cắt.

Tracker viết thuần Kotlin, không phụ thuộc Android, nên được kiểm thử đơn vị bằng chuỗi phát hiện giả lập và bằng phát lại khung hình thật trên máy ảo trong CI.

### 4.4.4. Giao diện

Ứng dụng có thanh điều hướng dưới với năm mục: Bản đồ, Lái xe, Tra cứu, Cài đặt và Tài khoản. Bản đồ dùng VietMap SDK, hiển thị biển bằng biểu tượng của loại biển và gộp thành ô đếm khi thu nhỏ. Mục Lái xe là chế độ nhận diện qua camera không cần mạng. Nhận diện ảnh trên server cho phép chụp hoặc chọn ảnh, chọn mô hình và gửi kết quả lên bản đồ. Mục Tra cứu dùng danh mục lưu trên máy. Khi hết phiên, người dùng vẫn mở được bản đồ, camera và danh mục; gửi đề xuất, đánh giá và báo cáo cần phiên hợp lệ. Biển `OSM_DEMO` được ghi “Minh hoạ từ OSM” và bản đồ ghi công ODbL. @fig:ui-ban-do, @fig:ui-nhan-dien và @fig:ui-camera là một số màn hình chính.

!fig ban-do-ha-noi-zoom17.png | 7 | Bản đồ biển báo tại Hà Nội | ui-ban-do

!fig chi-tiet-osm.png | 7 | Chi tiết biển minh hoạ từ OSM | ui-nhan-dien

!fig camera-het-phien.png | 7 | Camera khi hết phiên | ui-camera

## 4.5. Web quản trị

Web quản trị viết bằng React và TypeScript, đóng gói bằng Vite thành tệp tĩnh do nginx phục vụ. Bản đồ dùng MapLibre GL với nền OpenStreetMap. Mỗi trang chỉ hiện với vai trò có quyền tương ứng; backend vẫn kiểm tra quyền ở mọi API. @tab:trang-web liệt kê 11 trang.

!tab trang-web | Các trang của web quản trị | 4.4,9,2.6
| Trang | Chức năng | Yêu cầu |
| --- | --- | --- |
| Tổng quan | Số biển chờ duyệt, báo cáo chờ xử lý, đề xuất trong ngày | FR-38 |
| Phê duyệt biển | Hàng đợi chờ duyệt và rà soát, hồ sơ biển với bản đồ, ảnh cắt, phân bố mã, điểm, gợi ý, biển gần | FR-31 |
| Báo cáo | Báo cáo nhóm theo biển, ảnh đính kèm, chấp nhận sửa, chấp nhận gỡ, từ chối | FR-32 |
| Bản đồ biển | Xem, thêm, sửa, gỡ biển trực tiếp | FR-33 |
| Người đóng góp | Danh sách người gửi đề xuất và mức đóng góp | FR-38 |
| Chi tiết đóng góp | Các đề xuất và ảnh cắt của một người | FR-31 |
| Lịch sử xử lý | Lọc theo biển, người thực hiện, hành động, khoảng ngày | FR-34 |
| Danh mục | Nhóm biển, loại biển, ảnh minh hoạ, ngừng dùng | FR-35 |
| Tài khoản | Tìm, đổi vai trò, khoá, mở khoá | FR-36 |
| So sánh mô hình | Một ảnh, ba kết quả cạnh nhau, thẻ mô hình | FR-37 |
| Thống kê | Số đề xuất, tỉ lệ duyệt, thời gian xử lý, mật độ biển | FR-38 |

Trang phê duyệt là trang được dùng nhiều nhất (@fig:ui-phe-duyet). Hồ sơ biển hiển thị phân bố trọng số mã dạng thanh, các ảnh cắt của từng đề xuất, điểm tin cậy và gợi ý, cùng các biển đã duyệt trong bán kính 50 m để kiểm duyệt viên phát hiện trùng lặp. Khi gặp lỗi `409`, trang thông báo người khác đã xử lý và tải lại hồ sơ.

!ph 9.5 | Trang phê duyệt biển của web quản trị | ui-phe-duyet

!ph 8 | Trang so sánh ba mô hình trên cùng một ảnh | ui-so-sanh

## 4.6. Triển khai

Hệ thống được đóng gói bằng Docker Compose gồm các dịch vụ nginx, web quản trị, backend, dịch vụ nhận diện, MySQL, Redis và MinIO, cùng một container `migrate` chạy migration Flyway bằng tài khoản CSDL riêng có quyền đổi lược đồ rồi dừng. Backend chỉ khởi động sau khi `migrate` hoàn tất, dùng tài khoản CSDL có quyền hạn chế, tự tạo bucket MinIO nếu chưa có và nạp danh mục 46 lớp từ `labels.yaml`. Mọi cấu hình (chuỗi kết nối, khoá MinIO, thông số email, cờ tự duyệt) truyền qua biến môi trường đọc từ tệp `infra/.env`; thiếu biến bắt buộc thì Compose dừng với thông báo rõ ràng. Chỉ nginx mở cổng ra ngoài; MySQL, Redis và MinIO chỉ bind vào địa chỉ nội bộ. Môi trường phát triển thêm Mailpit để bắt email OTP.

Môi trường nghiệm thu là một laptop Core i5-11400H, 16 GB RAM, chạy toàn bộ stack và nhận diện trên CPU. Ứng dụng Android được kiểm thử trên hai máy ảo Android 13 x86_64 trỏ tới gateway của laptop. Server và điện thoại tham chiếu (Q7) chưa được chốt, nên các chỉ tiêu hiệu năng đo trên laptop chỉ mang tính tham khảo.

## 4.7. Kiểm thử

### 4.7.1. Chiến lược kiểm thử

Kế hoạch kiểm thử chia năm tầng: kiểm thử đơn vị cho logic thuần (điểm tin cậy, tracker, bộ chấm); kiểm thử tích hợp với MySQL, Redis, MinIO thật qua Testcontainers; kiểm thử giao diện (Compose, React Testing Library); kiểm thử đầu–cuối (Playwright cho web, luồng M6 qua gateway); và kiểm thử phi chức năng gồm bảo mật và tải bằng k6 [26]. Mỗi yêu cầu `FR` và `NFR` được ánh xạ tới ít nhất một ca kiểm thử (Phụ lục B).

### 4.7.2. Kiểm thử tự động

@tab:test-tu-dong là kết quả chạy các bộ kiểm thử tự động ngày 03/12/2026 trên laptop nghiệm thu. Tổng cộng **1.226 ca** của AI, backend và web đều đạt; bộ kiểm thử Android chạy trong CI và trong hồ sơ nghiệm thu Android.

!tab test-tu-dong | Kết quả các bộ kiểm thử tự động | 5.4,1.8,8.8
| Bộ kiểm thử | Kết quả | Số ca |
| --- | --- | --- |
| AI (pytest, PyTorch CPU) | Đạt | 329 đạt, 0 lỗi |
| Backend: đơn vị và kiến trúc | Đạt | 710 đạt, 0 lỗi, 0 bỏ qua |
| Backend: tích hợp qua Testcontainers | Đạt | 119 đạt, 0 lỗi, 0 bỏ qua |
| Web quản trị: đơn vị | Đạt | 58 đạt, 0 lỗi |
| Web quản trị: thành phần | Đạt | 4 đạt, 0 lỗi |
| Web quản trị: Playwright | Đạt | 6 đạt, 0 lỗi |

### 4.7.3. Kiểm thử luồng nghiệp vụ đầu–cuối

Luồng M6 kiểm tra toàn bộ chuỗi khép kín ở @fig:chuoi trên hệ thống thật qua gateway (@tab:m6).

!tab m6 | Kết quả kiểm thử luồng đầu–cuối M6 | 3.6,1.6,10.8
| Bước | Kết quả | Quan sát |
| --- | --- | --- |
| Đăng ký, đăng nhập | Đạt | Đăng ký trả `201`, đăng nhập trả `200` |
| Nhận diện ảnh | Đạt | Cùng một ảnh, cả ba mô hình trả `200` và có phát hiện. YOLOv5 122 ms, YOLOv8 135 ms, DETR 538 ms |
| Gửi đề xuất | Đạt | Ba tài khoản gửi `R.303` ở cùng vị trí, cả ba trả `201` |
| Gom cụm qua Redis Stream | Đạt | Ba đề xuất gom vào cùng một biển `PENDING`, điểm 86,26%, gợi ý Nên duyệt. Stream còn 0 mục chờ |
| Kiểm duyệt viên duyệt | Đạt | Playwright đăng nhập web thật, mở hồ sơ, duyệt, nhận `204` |
| Biển hiện trên bản đồ | Đạt | API bản đồ trả biển `APPROVED` trong vùng thử |
| Đánh giá “không đúng” | Đạt | Ba tài khoản khác đánh giá; ở lượt thứ ba biển chuyển `UNDER_REVIEW`, điểm còn 59,49% |
| Báo cáo và xử lý | Đạt | Báo cáo có ảnh trả `201`; kiểm duyệt viên từ chối, người gửi thấy trạng thái `DISMISSED` |
| Lịch sử xử lý | Đạt | Có đủ `CREATED`, `APPROVED`, `MARKED_UNDER_REVIEW`, `DISMISSED`; web hiển thị dòng phê duyệt |

Các chức năng của web quản trị được nghiệm thu riêng ngày 01/12/2026. Hai kiểm duyệt viên mở cùng một hồ sơ: người thứ nhất duyệt thành công, người thứ hai nhận `409 SIGN_ALREADY_PROCESSED` như thiết kế. Tự duyệt (FR-25) hoạt động đúng khi bật: biển có ba người gửi đạt điểm 0,8741 được duyệt tự động với tác nhân `SYSTEM` trong lịch sử, còn biển có mã cạnh tranh vẫn chờ. Lượt nghiệm thu này phát hiện hai lỗi (cờ tự duyệt bị Compose bỏ qua và nhãn tập đánh giá hiển thị sai trên trang so sánh), cả hai đã được sửa bằng Pull Request riêng.

### 4.7.4. Kiểm thử bảo mật

!tab bao-mat | Kết quả kiểm thử bảo mật | 4.4,1.6,10
| Hạng mục | Kết quả | Quan sát |
| --- | --- | --- |
| Thiếu token, token sai, token đã thu hồi | Đạt | 93/93 phản hồi `401` trên 31 endpoint cần đăng nhập |
| Ma trận vai trò × endpoint quản trị | Đạt | 22 endpoint × 3 vai trò, 66/66 khớp thiết kế |
| Truy cập dữ liệu người khác (IDOR) | Đạt | Không đọc được đề xuất, báo cáo của người khác qua ID |
| Kiểm tra đầu vào | Đạt | Sai kiểu, chuỗi quá dài, toạ độ ngoài miền trả `400`; ảnh giả đuôi trả `415` |
| Giới hạn tần suất | Đạt | Đăng nhập sai lần 11, gửi OTP lần 4, nhận diện lần 11 (tài khoản) và 31 (khách) trả `429` kèm `Retry-After` |
| OTP và chống dò tài khoản | Đạt | Email tồn tại và không tồn tại đều trả `202`; OTP bị xoá sau 5 lần sai hoặc khi dùng; hết hạn sau 10 phút |
| Đặt lại mật khẩu | Đạt | Sau đặt lại, hai phiên cũ trả `401`, mật khẩu cũ bị từ chối |
| Lưu mật khẩu và log | Đạt | 17/17 tài khoản thử lưu hash BCrypt; quét log 7 container không thấy thông tin xác thực |
| Bucket MinIO riêng tư | Đạt | URL ký trả `200`; bỏ chữ ký trả `403` |
| Cổng nội bộ | Đạt | MySQL, Redis, MinIO, dịch vụ nhận diện không nhận kết nối từ mạng ngoài |

### 4.7.5. Kiểm thử ứng dụng Android

Ứng dụng được nghiệm thu với backend thật trên hai máy ảo Android 13 (@tab:android). Phần lớn chức năng đạt. Bản đồ nền VietMap bị máy chủ tile từ chối do hạn mức của khoá API thử nghiệm (HTTP 423), trong khi lớp biển của Signa vẫn hiển thị đúng; đây là vấn đề cấu hình khoá, không phải lỗi của ứng dụng.

!tab android | Kết quả nghiệm thu ứng dụng Android trên máy ảo | 1.6,3.4,11
| Mã | Kết quả | Quan sát |
| --- | --- | --- |
| FR-01 | Đạt | Đăng ký và đăng nhập bằng tài khoản mới |
| FR-02 | Đạt | Cả ba mô hình trả khung, mã, độ tin cậy và thời gian xử lý |
| FR-03 | Đạt với phát lại | Ở chế độ máy bay, xử lý 48 khung bằng LiteRT CPU, nhận `P.130` với độ tin cậy 89% |
| FR-04 | Đạt | Gửi đề xuất với GPS giả lập, server trả `201`, web có hồ sơ chờ duyệt |
| FR-05 | Đạt lớp biển | Đổi vùng nhìn thì tải lại biển; nền VietMap bị giới hạn hạn mức |
| FR-06 | Đạt | Lọc nhóm Biển cấm, bộ lọc giữ khi mở lại ứng dụng |
| FR-07 | Đạt một phần | Đủ ảnh cắt, mã, tên, nhóm, điểm, lượt đánh giá; mã thử thiếu mô tả |
| FR-08 | Đạt | Tra cứu khi tắt mạng từ danh mục lưu trên máy |
| FR-09, FR-10 | Đạt | Đánh giá ghi đè được; báo cáo hiện trạng thái Chờ xử lý |
| FR-11, FR-12 | Đạt | Đề xuất lúc mất mạng ở trạng thái Đang chờ gửi, tự gửi khi có Wi-Fi |
| FR-14 | Đạt | Tìm địa điểm và di chuyển bản đồ |

Trên máy ảo x86_64, chuỗi camera đạt khoảng 4,9 FPS. Con số này chỉ dùng để xác nhận tích hợp vì máy ảo không có tăng tốc phần cứng tương đương điện thoại; NFR-01 cần đo trên thiết bị tham chiếu.

### 4.7.6. Kiểm thử tải

Nhóm dùng k6 để đo tải trên laptop nghiệm thu (@tab:k6). Vì không phải server tham chiếu, kết quả chỉ để tham khảo.

!tab k6 | Kết quả kiểm thử tải bằng k6 trên laptop | 4.6,2,4.6,4.8
| Kịch bản | p95 | Lỗi | Đối chiếu |
| --- | --- | --- | --- |
| Bản đồ, 50 người dùng ảo, 500 biển | 132 ms | 0/35.906 | Dưới mốc 300 ms của NFR-03 |
| Đề xuất, tăng dần tới 50/giây | 13 ms | 0/4.424 | Đạt tải 50/giây của NFR-04; sau tải 100% đề xuất đã gom cụm |
| Nhận diện YOLOv5, 2 yêu cầu/giây | 418 ms | 0/121 | Dưới mốc 1 s của NFR-02 |
| Nhận diện YOLOv8, 2 yêu cầu/giây | 479 ms | 0/121 | Dưới mốc 1 s của NFR-02 |
| Nhận diện DETR, 2 yêu cầu/giây | 4.953 ms | 50/121 trả `503` đúng hợp đồng | Vượt mốc 3 s của NFR-02 trên CPU laptop |

Kết quả cho thấy cơ chế hàng chờ hoạt động đúng: khi DETR quá tải trên CPU, server trả `503` kèm `Retry-After` thay vì để yêu cầu treo, và không có yêu cầu nào bị mất. DETR trên CPU không đáp ứng được mốc thời gian ở tải 2 yêu cầu/giây; vấn đề được ghi thành issue để đo lại trên server tham chiếu, có thể cần GPU.

## 4.8. Đánh giá mức độ đáp ứng

@tab:danh-gia-muc-tieu đối chiếu kết quả với năm mục tiêu ở phần Mở đầu. Nhóm ghi **Chưa đo** cho các chỉ tiêu cần thiết bị, server tham chiếu hoặc dữ liệu thực địa chưa có, thay vì suy ra từ số đo khác.

!tab danh-gia-muc-tieu | Mức độ đáp ứng các mục tiêu của đồ án | 1,4.4,7,3.6
| # | Mục tiêu | Kết quả | Đánh giá |
| --- | --- | --- | --- |
| G1 | So sánh ba mô hình bằng số liệu | Đủ 3 mô hình, cùng dữ liệu, cùng bộ chấm; có kết quả theo kích thước, lớp, cặp nhầm, chi phí, thời gian, khoảng tin cậy bootstrap và hiệu chỉnh độ tin cậy | Đạt |
| G2 | mAP@0.5 ≥ 0,85 trên test | YOLOv8s 960-syn đạt 0,8490 (khoảng 95%: 0,8295–0,8675) | Chưa đạt (thiếu 0,001) |
| G3 | ≥ 15 FPS trên điện thoại | Máy ảo 4,9 FPS (chỉ kiểm tra tích hợp) | Chưa đo |
| G4 | Precision bản đồ ≥ 0,95; giảm ≥ 60% quyết định | Luồng gom cụm, điểm, gợi ý, tự duyệt hoạt động đúng | Chức năng đạt; chỉ số chưa đo (cần thực địa) |
| G5 | ≤ 3 thao tác để tra một biển | Tra cứu hoạt động cả khi mất mạng | Chưa đo với người dùng |

!tab danh-gia-nfr | Mức độ đáp ứng các yêu cầu phi chức năng | 1.6,4.4,7.2,2.8
| Mã | Chỉ tiêu | Kết quả | Đánh giá |
| --- | --- | --- | --- |
| NFR-01 | ≥ 15 FPS | Chờ thiết bị tham chiếu | Chưa đo |
| NFR-02 | YOLO p95 ≤ 1 s; DETR p95 ≤ 3 s | Laptop: YOLOv5 418 ms, YOLOv8 479 ms, DETR 4.953 ms | Chưa nghiệm thu (chờ server) |
| NFR-03 | p95 < 300 ms | Laptop: 132 ms | Đạt tham khảo |
| NFR-04 | ≥ 50 đề xuất/giây | Laptop: 50/giây, 0 lỗi | Đạt tham khảo |
| NFR-05 | Server ≥ 0,85; điện thoại ≥ 0,80 | 0,8490; 0,8198 | Server chưa đạt; điện thoại đạt |
| NFR-06 | Recall biển cấm ≥ 0,85 sau tracker | Trước tracker trên ảnh test: 0,8482 | Chưa đo |
| NFR-07 | < 15 MB | 6,20 MB | Đạt |
| NFR-08 | Camera và tra cứu không cần mạng | Đạt ở chế độ máy bay trên máy ảo | Đạt |
| NFR-09 | Riêng tư ảnh và vị trí | Bucket riêng tư, không lưu ảnh gốc, không lưu lộ trình | Đạt |
| NFR-10 | Bảo mật | Đạt toàn bộ ca kiểm thử bảo mật ở mục 4.7.4; HTTPS kiểm khi triển khai server | Đạt trên laptop |
| NFR-11 | Lịch sử trong cùng giao dịch | Kiểm thử tích hợp đạt | Đạt |
| NFR-12 | Android 8.0+, ≥ 2 thiết bị | Mới kiểm tra trên máy ảo Android 13 | Chưa đo |
| NFR-13 | Kiểm thử tự động, OpenAPI, CI xanh | 1.226 ca đạt, CI xanh | Đạt |

## 4.9. Tiến độ thực hiện

Dự án được lập kế hoạch 16 tuần với sáu cột mốc (@fig:milestone): M1 thiết kế và nền tảng, M2 dữ liệu, M3 ba mô hình, M4 bản đồ và phê duyệt, M5 ứng dụng di động, M6 tích hợp và đánh giá. M4 (bản đồ và phê duyệt) đã hoàn thành toàn bộ. Các cột mốc còn lại đã xong phần chính; @tab:viec-con-mo liệt kê các hạng mục còn mở tại thời điểm viết đồ án.

!tab viec-con-mo | Các hạng mục còn mở theo cột mốc | 1.4,10.6,4
| Mốc | Hạng mục còn mở | Lý do |
| --- | --- | --- |
| M1 | Duyệt bộ thiết kế với GVHD; chốt giấy phép dữ liệu (Q3); đo trên server tham chiếu | Chờ GVHD, chờ Q7 |
| M2 | Gán nhãn chuẩn Mapillary v1 và kiểm tra chéo; video thực địa ngày, đêm, mưa có GPS và nhãn chuẩn | Mapillary v1 có 500 ảnh, chờ gán nhãn 22–34 giờ-người; chưa thu video thực địa |
| M3 | Chấm ba mô hình trên tập thực địa; đo NFR-02 qua HTTP và TFLite trên thiết bị tham chiếu | Chờ tập thực địa và Q7 |
| M5 | Đọc GPS từ EXIF và ghim vị trí khi gửi đề xuất từ ảnh thư viện; đo trên điện thoại thật; FR-15, FR-16 (P2) | Ứng dụng hiện lấy vị trí từ thiết bị khi gửi |
| M6 | Đánh giá trên thiết bị, thực địa; đo hiệu quả phê duyệt có trợ giúp (G4); triển khai bản demo có HTTPS | Chờ Q7 và dữ liệu thực địa |

Thí nghiệm RT-DETR-L bổ sung đã được chủ động bỏ ngày 01/12/2026 để dành tài nguyên GPU cho các lượt chính.

!fig h17-milestone.png | 16 | Kế hoạch 16 tuần theo các cột mốc | milestone

## 4.10. Kết luận chương 4

Chương 4 đã trình bày việc hiện thực đầy đủ bốn thành phần: backend Spring Boot chia module, dịch vụ nhận diện phục vụ ba mô hình, ứng dụng Android với nhận diện ngoại tuyến và tracker, và web quản trị 11 trang. Hệ thống được triển khai bằng Docker Compose và vượt qua 1.226 ca kiểm thử tự động, luồng nghiệp vụ đầu–cuối và các ca kiểm thử bảo mật. Các chỉ tiêu về độ chính xác của mô hình điện thoại, kích thước mô hình, khả năng ngoại tuyến, bảo mật và truy vết đã đạt. Chỉ tiêu mAP của mô hình server thiếu 0,10 điểm phần trăm; các chỉ tiêu hiệu năng trên thiết bị, server tham chiếu và dữ liệu thực địa chưa đo được trong phạm vi bản này.
