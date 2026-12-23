# Phân tích và thiết kế hệ thống

Chương này đặc tả yêu cầu của hệ thống Signa theo cách tiếp cận của tài liệu đặc tả yêu cầu phần mềm (SRS), sau đó trình bày thiết kế kiến trúc, luồng xử lý, cơ sở dữ liệu, API, thuật toán gom cụm và điểm tin cậy. Toàn bộ yêu cầu được đặt mã `FR-xx` (chức năng), `NFR-xx` (phi chức năng) và `AI-xx` (mô hình) để truy vết tới thiết kế và ca kiểm thử.

## 2.1. Phát biểu bài toán và quy trình nghiệp vụ

Hệ thống cần nhận diện biển báo từ hình ảnh bằng học sâu, cho phép người dùng đóng góp kết quả nhận diện thành dữ liệu biển có vị trí, để kiểm duyệt viên phê duyệt trước khi hiển thị trên bản đồ số và phục vụ tra cứu. @fig:chuoi mô tả chuỗi nghiệp vụ khép kín của Signa.

!fig h1-chuoi-khep-kin.png | 16 | Chuỗi nghiệp vụ khép kín của hệ thống Signa | chuoi

Chuỗi gồm bảy bước. Người dùng chụp ảnh hoặc bật camera; hệ thống nhận diện biển bằng YOLOv5, YOLOv8 hoặc DETR; kết quả được gửi lên thành đề xuất gồm mã, vị trí và ảnh cắt. Backend gom các đề xuất trùng thành một biển ứng viên và chấm điểm tin cậy. Kiểm duyệt viên phê duyệt, biển được hiển thị trên bản đồ. Người dùng khác tiếp tục đánh giá “còn đúng” hoặc “không đúng” và báo cáo biển sai; các bằng chứng này quay lại cập nhật điểm tin cậy và đưa biển bị nghi ngờ về hàng đợi rà soát.

Một số thuật ngữ nghiệp vụ dùng xuyên suốt đồ án:

- **Đề xuất (submission):** một lần người dùng gửi “có biển mã X tại vị trí Y”, kèm ảnh cắt vùng biển và độ tin cậy của mô hình.
- **Biển (sign):** một biển báo thật trên đường, gom từ nhiều đề xuất. Biển có năm trạng thái `PENDING`, `APPROVED`, `UNDER_REVIEW`, `REJECTED`, `REMOVED`.
- **Điểm tin cậy:** mức tin rằng biển có thật và đúng mã, trong đoạn [0; 1].
- **Gợi ý:** Nên duyệt, Cần xem kỹ hoặc Chờ thêm, do hệ thống đề xuất cho kiểm duyệt viên.
- **Lịch sử xử lý:** bản ghi mọi thay đổi của biển gồm ai, lúc nào, làm gì, giá trị trước và sau, lý do.

## 2.2. Tác nhân và phân quyền

Hệ thống có bốn tác nhân (@tab:tac-nhan). Mỗi tài khoản có đúng một vai trò. Backend kiểm tra **quyền** của vai trò ở mọi API, không chỉ ẩn nút trên giao diện, và kiểm tra theo mã quyền chứ không theo tên vai trò, nên đổi phân quyền chỉ cần sửa dữ liệu.

!tab tac-nhan | Các tác nhân của hệ thống | 3,2.6,3,7.4
| Tác nhân | Mã vai trò | Kênh | Quyền chính |
| --- | --- | --- | --- |
| Khách | — | Màn xác thực Android | Đăng ký, đăng nhập, khôi phục mật khẩu |
| Người dùng | `USER` | Ứng dụng di động | Nhận diện, tra cứu danh mục, xem bản đồ, gửi đề xuất, đánh giá, báo cáo và xem đề xuất của mình |
| Kiểm duyệt viên | `MODERATOR` | Web quản trị | Phê duyệt đề xuất, xử lý báo cáo, thêm và sửa biển, xem lịch sử, so sánh mô hình, thống kê |
| Quản trị viên | `ADMIN` | Web quản trị | Quyền của kiểm duyệt viên; quản lý danh mục biển, người dùng và vai trò |

!tab quyen | Ma trận quyền theo vai trò | 4.2,1.6,2,1.6,6.6
| Mã quyền | USER | MODERATOR | ADMIN | Dùng cho |
| --- | --- | --- | --- | --- |
| `submission:create` | ✓ | ✓ | ✓ | Gửi đề xuất (FR-04) |
| `sign:rate` | ✓ | ✓ | ✓ | Đánh giá biển (FR-09) |
| `report:create` | ✓ | ✓ | ✓ | Báo cáo biển sai (FR-10) |
| `review:decide` | | ✓ | ✓ | Phê duyệt (FR-31) |
| `report:resolve` | | ✓ | ✓ | Xử lý báo cáo (FR-32) |
| `sign:edit` | | ✓ | ✓ | Sửa biển trực tiếp (FR-33) |
| `audit:read` | | ✓ | ✓ | Xem lịch sử (FR-34) |
| `stats:read`, `recognition:compare` | | ✓ | ✓ | Thống kê, so sánh mô hình (FR-37, FR-38) |
| `catalog:manage` | | | ✓ | Quản lý danh mục (FR-35) |
| `user:manage` | | | ✓ | Quản lý người dùng (FR-36) |

## 2.3. Biểu đồ use case và đặc tả use case

### 2.3.1. Biểu đồ use case

@fig:uc-mobile ghi lại thiết kế ban đầu của ứng dụng di động. Bản Android hiện tại yêu cầu đăng nhập để nhận diện, tra cứu và xem bản đồ. @fig:uc-web mô tả web quản trị, trong đó quản trị viên kế thừa các use case của kiểm duyệt viên.

!fig h2a-use-case-di-dong.png | 15.5 | Biểu đồ use case của ứng dụng di động | uc-mobile

!fig h2b-use-case-web.png | 15.5 | Biểu đồ use case của web quản trị | uc-web

### 2.3.2. Đặc tả một số use case chính

Phần này đặc tả bốn use case quan trọng nhất của chuỗi nghiệp vụ, theo mẫu gồm tác nhân, tiền điều kiện, luồng chính, luồng thay thế và hậu điều kiện.

!tab uc-nhan-dien | Đặc tả use case “Nhận diện ảnh qua server” (FR-02) | 4,12
| Mục | Nội dung |
| --- | --- |
| Tác nhân | Người dùng |
| Mô tả | Người dùng chụp hoặc chọn một ảnh, chọn mô hình và nhận danh sách biển trong ảnh kèm mã, tên, ý nghĩa và độ tin cậy |
| Tiền điều kiện | Có phiên đăng nhập hợp lệ và kết nối mạng; ảnh là JPEG, PNG hoặc WebP, không quá 10 MB |
| Luồng chính | 1. Người dùng chụp hoặc chọn ảnh.<br>2. Người dùng chọn YOLOv5, YOLOv8 hoặc DETR (mặc định là mô hình được chọn ở AI-04).<br>3. Ứng dụng chuẩn hoá hướng ảnh và gửi lên `POST /recognition/detect`.<br>4. Backend kiểm tra tần suất, định dạng, kích thước, thu nhỏ ảnh và gọi dịch vụ nhận diện.<br>5. Ứng dụng vẽ khung từng biển, hiển thị mã, tên, ý nghĩa, độ tin cậy, tên mô hình và thời gian xử lý. |
| Luồng thay thế | 3a. Ảnh quá 10 MB hoặc không phải ảnh: báo lỗi trước khi gửi.<br>4a. Vượt giới hạn tần suất: trả `429` kèm `Retry-After`.<br>4b. Dịch vụ nhận diện quá tải hoặc quá 5 giây: trả `503`.<br>5a. Không có biển: hiển thị “Không tìm thấy biển báo”. |
| Hậu điều kiện | Ảnh gốc không được lưu ở server (NFR-09). Người dùng đã đăng nhập có thể bấm “Gửi lên bản đồ” |

!tab uc-camera | Đặc tả use case “Nhận diện qua camera và gửi đề xuất” (FR-03, FR-04) | 4,12
| Mục | Nội dung |
| --- | --- |
| Tác nhân | Người dùng |
| Mô tả | Điện thoại nhận diện biển qua camera không cần mạng, theo dõi biển qua nhiều khung và tự sinh đúng một đề xuất cho mỗi biển đi qua |
| Tiền điều kiện | Đã cấp quyền camera và vị trí; đã đăng nhập và bật đóng góp dữ liệu |
| Luồng chính | 1. Người dùng mở chế độ lái xe; màn hình không tự tắt.<br>2. Mỗi khung hình được đưa qua mô hình YOLOv8n trên thiết bị.<br>3. Tracker ghép phát hiện qua các khung; biển xuất hiện ở ít nhất 3 trong 5 khung liên tiếp được hiển thị là “đã xác nhận”.<br>4. Khi track kết thúc, ứng dụng tạo một đề xuất gồm mã thắng phiếu, độ tin cậy, toạ độ GPS, hướng, ảnh cắt và phiên bản mô hình.<br>5. Đề xuất vào hàng đợi và được gửi lên `POST /submissions` khi có mạng phù hợp. |
| Luồng thay thế | 4a. Mã thắng chiếm dưới 60% tổng phiếu: gắn cờ `SPLIT_VOTE`.<br>4b. Tốc độ dưới 5 km/h: không gửi hướng.<br>5a. Không có Wi-Fi khi bật “chỉ gửi qua Wi-Fi”: giữ trong hàng đợi (tối đa 500 mục).<br>5b. Gửi lại cùng `clientId`: server trả `200` với đề xuất cũ, không tạo bản ghi trùng. |
| Hậu điều kiện | Đề xuất ở trạng thái `RECEIVED`, ảnh cắt nằm trong bucket riêng tư `sign-crops` |

!tab uc-phe-duyet | Đặc tả use case “Phê duyệt biển chờ duyệt” (FR-31) | 4,12
| Mục | Nội dung |
| --- | --- |
| Tác nhân | Kiểm duyệt viên, Quản trị viên |
| Mô tả | Kiểm duyệt viên xem một biển ứng viên đã gom từ nhiều đề xuất và quyết định duyệt, sửa rồi duyệt hoặc từ chối |
| Tiền điều kiện | Đăng nhập web với quyền `review:decide`; có biển `PENDING` hoặc `UNDER_REVIEW` |
| Luồng chính | 1. Kiểm duyệt viên mở hàng đợi; biển “Nên duyệt” xếp trước, sau đó theo điểm giảm dần.<br>2. Mở một biển: xem vị trí trên bản đồ, ảnh cắt của các đề xuất, phân bố mã, điểm tin cậy, gợi ý và biển đã duyệt gần đó.<br>3. Chọn **Duyệt** (mã dẫn đầu), **Sửa rồi duyệt** (đổi mã hoặc kéo vị trí) hoặc **Từ chối** (bắt buộc nhập lý do).<br>4. Hệ thống cập nhật biển và các đề xuất thành viên, ghi lịch sử trong cùng giao dịch. |
| Luồng thay thế | 3a. Với biển `UNDER_REVIEW`: giữ, sửa hoặc gỡ (`REMOVED`).<br>4a. Người khác đã xử lý trước (sai `version`): trả `409 SIGN_ALREADY_PROCESSED`, web thông báo và tải lại. |
| Hậu điều kiện | Biển `APPROVED` hiện trên bản đồ; đề xuất cùng mã thành `ACCEPTED`, khác mã thành `REJECTED`; có dòng `audit_logs` |

!tab uc-danh-gia | Đặc tả use case “Đánh giá và báo cáo biển” (FR-09, FR-10, FR-22) | 4,12
| Mục | Nội dung |
| --- | --- |
| Tác nhân | Người dùng |
| Mô tả | Người dùng xác nhận một biển trên bản đồ còn đúng hay không, hoặc báo cáo biển sai kèm lý do |
| Tiền điều kiện | Đã đăng nhập; biển đang hiển thị (`APPROVED` hoặc `UNDER_REVIEW`) |
| Luồng chính | 1. Người dùng mở chi tiết biển.<br>2. Chọn “Còn đúng” hoặc “Không đúng”; đánh giá lại thì ghi đè.<br>3. Hoặc chọn “Báo cáo”, chọn lý do (không tồn tại, sai loại, sai vị trí, khác), nhập mô tả, đính kèm ảnh tuỳ chọn.<br>4. Backend cập nhật điểm tin cậy; biển có điểm dưới 0,5 hoặc nhận ≥ 3 đánh giá “không đúng” từ người khác nhau chuyển `UNDER_REVIEW`. |
| Luồng thay thế | 2a. Người đã gửi đề xuất cho biển không được tự đánh giá: trả `422`.<br>3a. Đã có một báo cáo đang chờ cho biển này: trả `409`.<br>3b. Lý do “khác” mà thiếu mô tả: trả `400`. |
| Hậu điều kiện | Kiểm duyệt viên thấy biển trong hàng đợi rà soát hoặc báo cáo trong danh sách báo cáo |

## 2.4. Yêu cầu chức năng

Yêu cầu chức năng được chia ba mức ưu tiên: **P0** bắt buộc, **P1** nên có, **P2** mở rộng chỉ làm khi xong P0 và P1. @tab:fr-mobile, @tab:fr-backend và @tab:fr-web liệt kê yêu cầu theo thành phần.

!tab fr-mobile | Yêu cầu chức năng của ứng dụng di động | 1.6,11.4,1.4
| Mã | Yêu cầu | Ưu tiên |
| --- | --- | --- |
| FR-01 | Đăng ký, đăng nhập, đăng xuất, đổi mật khẩu | P0 |
| FR-02 | Nhận diện ảnh chụp hoặc ảnh chọn từ máy trên server, chọn được mô hình | P0 |
| FR-03 | Nhận diện qua camera trên thiết bị, theo dõi biển qua nhiều khung hình | P0 |
| FR-04 | Gửi đề xuất từ kết quả nhận diện ảnh hoặc tự động từ camera | P0 |
| FR-05 | Bản đồ số hiển thị biển `APPROVED` và `UNDER_REVIEW` theo vùng đang xem | P0 |
| FR-06 | Lọc biển trên bản đồ theo nhóm biển | P0 |
| FR-07 | Chi tiết biển: ảnh, mã, tên, ý nghĩa, điểm tin cậy, số đánh giá | P0 |
| FR-08 | Tra cứu danh mục biển theo mã, tên, nhóm, dùng được khi mất mạng | P0 |
| FR-09 | Đánh giá biển “còn đúng” hoặc “không đúng” | P0 |
| FR-10 | Báo cáo biển sai kèm lý do | P0 |
| FR-11 | Xem danh sách đề xuất của tôi và trạng thái | P1 |
| FR-12 | Hàng đợi gửi khi mất mạng; tuỳ chọn chỉ gửi qua Wi-Fi | P1 |
| FR-13 | Quên mật khẩu bằng mã OTP qua email | P1 |
| FR-14 | Tìm địa điểm để di chuyển bản đồ | P1 |
| FR-15 | Tải trước biển của một vùng để xem khi mất mạng | P2 |
| FR-16 | Đọc tên biển đã xác nhận và cảnh báo vượt tốc độ bằng giọng nói | P2 |

!tab fr-backend | Yêu cầu chức năng của backend | 1.6,11.4,1.4
| Mã | Yêu cầu | Ưu tiên |
| --- | --- | --- |
| FR-20 | Gom đề xuất thành biển theo nhóm, khoảng cách và hướng nếu có | P0 |
| FR-21 | Tính điểm tin cậy và gợi ý quyết định cho biển `PENDING` | P0 |
| FR-22 | Cập nhật điểm theo đánh giá; biển `APPROVED` bị nghi ngờ chuyển `UNDER_REVIEW` | P0 |
| FR-23 | Ghi lịch sử mọi thay đổi trạng thái, mã, vị trí của biển | P0 |
| FR-24 | Dịch vụ nhận diện phục vụ YOLOv5, YOLOv8, DETR | P0 |
| FR-25 | Tự duyệt biển có điểm rất cao từ đủ nhiều người khác nhau (mặc định tắt) | P1 |

!tab fr-web | Yêu cầu chức năng của web quản trị | 1.6,11.4,1.4
| Mã | Yêu cầu | Ưu tiên |
| --- | --- | --- |
| FR-30 | Đăng nhập cho `MODERATOR`, `ADMIN` | P0 |
| FR-31 | Hàng đợi phê duyệt: duyệt, sửa rồi duyệt, từ chối | P0 |
| FR-32 | Xử lý báo cáo biển sai | P0 |
| FR-33 | Thêm, sửa, gỡ biển trực tiếp trên bản đồ | P0 |
| FR-34 | Xem lịch sử xử lý theo biển và theo người thực hiện | P0 |
| FR-35 | Quản lý danh mục nhóm biển và loại biển | P0 |
| FR-36 | Quản lý người dùng: đổi vai trò, khoá, mở khoá | P0 |
| FR-37 | So sánh 3 mô hình trên cùng một ảnh | P1 |
| FR-38 | Thống kê: số đề xuất, tỉ lệ duyệt, thời gian xử lý, độ phủ | P1 |

Phần nghiên cứu của đề tài có bảy yêu cầu riêng về mô hình (@tab:ai-req). AI-02 và AI-03 bảo đảm phép so sánh ba mô hình là công bằng.

!tab ai-req | Yêu cầu về mô hình nhận diện | 1.6,11.4,1.4
| Mã | Yêu cầu | Ưu tiên |
| --- | --- | --- |
| AI-01 | Một danh mục nhãn dùng chung cho dữ liệu, mô hình, CSDL và ứng dụng, có số phiên bản | P0 |
| AI-02 | Huấn luyện YOLOv5, YOLOv8, DETR trên cùng tập train/val, cùng kích thước ảnh | P0 |
| AI-03 | Đánh giá cả 3 mô hình trên cùng tập test và tập thực địa, cùng giao thức | P0 |
| AI-04 | Chọn mô hình triển khai cho server và điện thoại, ghi lý do bằng số liệu | P0 |
| AI-05 | Xuất mô hình điện thoại sang TFLite và đo trên thiết bị tham chiếu | P0 |
| AI-06 | Mỗi mô hình phát hành có thẻ mô hình: dữ liệu, cấu hình, chỉ số, hạn chế | P0 |
| AI-07 | Thí nghiệm bổ sung: biển nhỏ (ảnh lớn hơn), lượng tử hoá INT8 và FP16 | P1 |

## 2.5. Yêu cầu phi chức năng

!tab nfr | Yêu cầu phi chức năng | 1.6,2.2,8.2,4
| Mã | Nhóm | Yêu cầu | Chỉ tiêu |
| --- | --- | --- | --- |
| NFR-01 | Hiệu năng | Tốc độ nhận diện qua camera trên thiết bị tham chiếu | ≥ 15 FPS |
| NFR-02 | Hiệu năng | Thời gian nhận diện ảnh trên server tham chiếu | YOLO p95 ≤ 1 s; DETR p95 ≤ 3 s |
| NFR-03 | Hiệu năng | Truy vấn biển theo vùng (≤ 500 biển) | p95 < 300 ms |
| NFR-04 | Hiệu năng | Tiếp nhận đề xuất | ≥ 50 đề xuất/giây |
| NFR-05 | Độ chính xác | mAP@0.5 trên tập test: mô hình server / điện thoại | ≥ 0,85 / ≥ 0,80 |
| NFR-06 | Độ chính xác | Recall nhóm biển cấm (gồm biển tốc độ) trên điện thoại | ≥ 0,85 |
| NFR-07 | Tài nguyên | Kích thước mô hình đóng gói trong ứng dụng | < 15 MB |
| NFR-08 | Khả dụng | Nhận diện camera và tra cứu danh mục hoạt động không cần mạng | 100% FR-03, FR-08 |
| NFR-09 | Riêng tư | Ảnh cắt và ảnh báo cáo trong bucket riêng tư; không lưu ảnh gốc nhận diện; không lưu lộ trình | Review mã, kiểm tra bucket |
| NFR-10 | Bảo mật | BCrypt; phiên có hạn và thu hồi được; phân quyền mọi API; giới hạn tần suất; HTTPS | Đạt ca kiểm thử bảo mật |
| NFR-11 | Truy vết | Lịch sử xử lý ghi trong cùng giao dịch với thay đổi biển | 100%, test tích hợp |
| NFR-12 | Tương thích | Android 8.0 (API 26) trở lên; GPU delegate, dự phòng CPU | ≥ 2 thiết bị khác phân khúc |
| NFR-13 | Bảo trì | Test tự động; API mô tả bằng OpenAPI; cấu hình qua biến môi trường | CI xanh |

## 2.6. Thiết kế kiến trúc

### 2.6.1. Yêu cầu chi phối và nguyên tắc thiết kế

Một số yêu cầu quyết định hình dạng kiến trúc (@tab:chi-phoi). Nhóm áp dụng năm nguyên tắc: **đúng tầm** (chọn kiến trúc nhỏ nhất đáp ứng yêu cầu); **AI tách khỏi nghiệp vụ** (dịch vụ nhận diện không có trạng thái, không ghi CSDL); **một nguồn sự thật cho danh mục nhãn** (tệp `labels.yaml` sinh ra dữ liệu huấn luyện, bảng `sign_types` và danh mục trong ứng dụng); **gửi ít, lưu ít** (chỉ gửi và lưu ảnh cắt vùng biển); **truy vết xử lý biển** (ghi lịch sử trong cùng giao dịch).

!tab chi-phoi | Yêu cầu chi phối kiến trúc và hệ quả | 6,10
| Yêu cầu | Hệ quả kiến trúc |
| --- | --- |
| Đề tài bắt buộc YOLOv5, YOLOv8, DETR (AI-02, FR-24) | Một dịch vụ Python riêng nạp cả 3 mô hình; backend Java không chạy mô hình |
| Camera ≥ 15 FPS, không cần mạng (NFR-01, NFR-08) | Một mô hình nhỏ chạy trên điện thoại bằng TFLite; DETR chỉ chạy trên server |
| Phê duyệt có trợ giúp, không xử lý chồng (FR-20, FR-21, FR-31) | Gom cụm tuần tự qua một hàng đợi; khoá lạc quan khi phê duyệt |
| Lịch sử xử lý biển (FR-23, NFR-11) | Ghi lịch sử trong cùng giao dịch với thay đổi |
| MySQL, Redis, MinIO theo đề tài | MySQL là nguồn dữ liệu chuẩn; Redis cho phiên, giới hạn tần suất, hàng đợi; MinIO cho ảnh |
| Nhóm 3 người, 16 tuần | Backend một khối chia module, không tách microservice |

### 2.6.2. Sơ đồ ngữ cảnh và sơ đồ thành phần

@fig:ngu-canh là sơ đồ ngữ cảnh. Ứng dụng di động và web quản trị gọi hệ thống qua HTTPS REST. Ứng dụng dùng VietMap cho bản đồ nền và tìm địa điểm; web quản trị dùng bản đồ nền OpenStreetMap. Hệ thống gửi mã OTP qua máy chủ email.

!fig h3-ngu-canh.png | 15 | Sơ đồ ngữ cảnh của hệ thống Signa | ngu-canh

@fig:thanh-phan là sơ đồ thành phần. Backend Spring Boot là một khối triển khai duy nhất nhưng chia thành năm module nghiệp vụ. Mỗi module sở hữu bảng dữ liệu riêng và chỉ gọi module khác qua gói `api` công khai. Ranh giới này được kiểm tra tự động bằng ArchUnit, để sau này có thể tách thành dịch vụ riêng nếu cần.

!fig h4-thanh-phan.png | 16 | Sơ đồ thành phần của hệ thống Signa | thanh-phan

!tab trach-nhiem | Trách nhiệm và dữ liệu sở hữu của từng thành phần | 3.2,6.3,6.5
| Thành phần | Trách nhiệm | Dữ liệu sở hữu |
| --- | --- | --- |
| Ứng dụng di động | Nhận diện camera, gửi ảnh nhận diện, bản đồ, tra cứu, đề xuất, đánh giá, báo cáo, hàng đợi gửi | Room: danh mục biển, hàng đợi đề xuất, cài đặt |
| `identity` | Đăng ký, đăng nhập, phiên, OTP, vai trò, quyền, quản lý người dùng | `users`, `roles`, `permissions`, `role_permissions`; Redis `session:*`, `otp:*` |
| `catalog` | Nhóm biển, loại biển, ảnh minh hoạ, nạp từ `labels.yaml` | `sign_categories`, `sign_types`; bucket `sign-icons` |
| `sign` | Đề xuất, gom cụm, điểm tin cậy, gợi ý, phê duyệt, đánh giá, báo cáo, bản đồ, thống kê | `signs`, `sign_code_weights`, `submissions`, `sign_ratings`, `sign_reports`; bucket `sign-crops`, `report-photos` |
| `recognition` | Kiểm tra ảnh, giới hạn tần suất, gọi dịch vụ nhận diện, bổ sung tên và ý nghĩa biển | Không có; không lưu ảnh gốc |
| `audit` | Ghi và truy vấn lịch sử xử lý | `audit_logs` (chỉ đọc qua API) |
| Dịch vụ nhận diện | Nạp YOLOv5, YOLOv8, DETR; nhận ảnh, trả khung và mã; công bố thẻ mô hình | Không có (tệp mô hình đóng gói trong image) |
| Web quản trị | Giao diện cho kiểm duyệt viên và quản trị viên | Không có; không truy cập trực tiếp CSDL, MinIO |

### 2.6.3. Các luồng xử lý chính

**Nhận diện ảnh trên server (FR-02).** @fig:seq-nhan-dien mô tả luồng nhận diện. Backend kiểm tra giới hạn tần suất bằng bộ đếm Redis, kiểm tra định dạng theo chữ ký tệp (không theo đuôi), thu nhỏ cạnh dài về 1.280 điểm ảnh rồi gọi dịch vụ nhận diện với thời gian chờ 5 giây. Kết quả được bổ sung tên và ý nghĩa từ danh mục, và khung được quy đổi về kích thước ảnh ứng dụng đã gửi. Ảnh chỉ nằm trong bộ nhớ.

!fig h6-seq-nhan-dien.png | 15.5 | Biểu đồ tuần tự nhận diện ảnh trên server | seq-nhan-dien

**Nhận diện qua camera (FR-03).** @fig:seq-camera mô tả luồng trên thiết bị. CameraX dùng chiến lược chỉ giữ khung mới nhất: khi xử lý chậm thì bỏ khung cũ thay vì dồn hàng đợi. Tracker sinh đề xuất khi một track kết thúc (chi tiết ở mục 4.4.3).

!fig h7-seq-camera.png | 15.5 | Biểu đồ tuần tự nhận diện qua camera trên thiết bị | seq-camera

**Gửi đề xuất và gom cụm (FR-04, FR-20, FR-21).** @fig:seq-de-xuat mô tả luồng tiếp nhận. Backend lưu ảnh cắt vào MinIO, ghi đề xuất trạng thái `RECEIVED` vào MySQL và commit, sau đó đẩy ID đề xuất vào Redis Stream `stream:submissions`. Một clustering worker duy nhất đọc stream qua consumer group, khoá đề xuất, kiểm tra còn `RECEIVED` rồi gom cụm, cập nhật điểm và ghi lịch sử trong cùng giao dịch. Cặp `(userId, clientId)` duy nhất giúp gửi lại không tạo bản ghi trùng.

!fig h8-seq-de-xuat.png | 16 | Biểu đồ tuần tự gửi đề xuất và gom cụm | seq-de-xuat

Thiết kế này giải quyết hai rủi ro. Thứ nhất, nếu hai đề xuất cùng biển được xử lý song song, cả hai có thể không thấy biển của nhau và tạo hai biển trùng; gom cụm tuần tự qua một consumer loại bỏ điều kiện tranh chấp này. Thứ hai, nếu Redis lỗi sau khi MySQL đã commit, API vẫn trả `201`; worker quét lại các đề xuất còn `RECEIVED` khi khởi động và định kỳ. Vì mỗi lần xử lý chỉ cập nhật khi đề xuất còn `RECEIVED`, một mục được giao lại không cộng điểm lần thứ hai.

**Phê duyệt (FR-31).** @fig:seq-phe-duyet mô tả luồng phê duyệt với khoá lạc quan. Mỗi biển có cột `version`. Lệnh cập nhật chỉ thành công khi `version` gửi lên khớp; nếu không có dòng nào bị ảnh hưởng, người đến sau nhận `409 SIGN_ALREADY_PROCESSED`.

!fig h9-seq-phe-duyet.png | 15.5 | Biểu đồ tuần tự phê duyệt biển với khoá lạc quan | seq-phe-duyet

**Xác thực (FR-01).** @fig:seq-xac-thuc mô tả luồng đăng nhập và kiểm tra phiên. Token là chuỗi ngẫu nhiên 256 bit, không dùng JWT, để thu hồi được ngay khi đăng xuất, đổi mật khẩu hay khoá tài khoản. Redis chỉ lưu SHA-256 của token, nên đọc được Redis cũng không dùng lại được phiên. Mỗi request đọc trạng thái, phiên bản thông tin xác thực (`credential_version`) và vai trò hiện hành từ MySQL theo khoá chính, nên việc thu hồi có hiệu lực ngay khi MySQL commit.

!fig h10-seq-xac-thuc.png | 15.5 | Biểu đồ tuần tự đăng nhập và kiểm tra phiên | seq-xac-thuc

### 2.6.4. Các quyết định kiến trúc

Nhóm ghi mỗi quyết định ảnh hưởng nhiều thành phần thành một ADR gồm bối cảnh, các phương án, đánh đổi và hệ quả. Tám ADR đã được chấp nhận, riêng ADR-0008 còn ở trạng thái đề xuất (@tab:adr). Muốn đổi một quyết định đã chốt, nhóm viết ADR mới và chuyển ADR cũ sang trạng thái thay thế.

!tab adr | Các quyết định kiến trúc (ADR) của dự án | 1.3,9.4,5.3
| ADR | Quyết định | Lý do chính |
| --- | --- | --- |
| 0001 | Ghi nhận quyết định kiến trúc bằng ADR | Giữ lý do của quyết định khi nhóm và mã thay đổi |
| 0002 | Server chạy cả 3 mô hình cho ảnh chụp; điện thoại chạy một YOLO nhỏ bằng TFLite | Đáp ứng đề tài và yêu cầu ngoại tuyến 15 FPS |
| 0003 | Phát hiện một tầng trực tiếp trên mã biển | Ba mô hình giải cùng bài toán, so sánh công bằng |
| 0004 | Gom cụm đề xuất và điểm tin cậy Beta chỉ gợi ý; kiểm duyệt viên quyết định | Giảm công kiểm duyệt mà vẫn giữ con người chịu trách nhiệm |
| 0005 | Backend một khối chia module; dịch vụ nhận diện Python qua HTTP | Đúng tầm nhóm 3 người, 16 tuần |
| 0006 | Chỉ lưu ảnh cắt vùng biển trên MinIO; ảnh nhận diện xử lý trong bộ nhớ | Riêng tư và tiết kiệm lưu trữ |
| 0007 | Gom cụm tuần tự qua một consumer Redis Stream | Tránh tạo biển trùng khi đề xuất đến đồng thời |
| 0008 | Huấn luyện trên Colab và Kaggle (đang đề xuất) | Tiếp tục thí nghiệm khi hết hạn mức một nền tảng |
| 0009 | Ước lượng khoảng tin cậy bằng bootstrap theo ảnh và đo hiệu chỉnh độ tin cậy (mở rộng) | Biết khác biệt giữa các mô hình có vượt qua nhiễu lấy mẫu không, và điểm tin cậy có đáng tin không |

Phương án hai tầng (phát hiện theo nhóm rồi phân loại mã) bị loại ở ADR-0003 vì khi đó chỉ một phần của hệ thống là YOLO hay DETR, và phép so sánh ba mô hình không còn công bằng. Phương án microservice bị loại ở ADR-0005 vì cần thêm hạ tầng và kiểm thử phân tán mà không đem lại lợi ích ở quy mô đồ án.

### 2.6.5. Kiến trúc triển khai

@fig:trien-khai là sơ đồ triển khai bằng Docker Compose. Chỉ nginx mở cổng ra ngoài. nginx định tuyến `/api/v1/*` tới backend, `/icons/*` tới bucket ảnh minh hoạ công khai của MinIO, và `/` tới tệp tĩnh của web quản trị. Dịch vụ nhận diện, MySQL và Redis chỉ mở trong mạng nội bộ Docker. Riêng nhóm endpoint `/actuator` chỉ mở hai đường kiểm tra sức khoẻ; các đường còn lại trả `404`.

!fig h5-trien-khai.png | 14 | Sơ đồ triển khai bằng Docker Compose | trien-khai

## 2.7. Thiết kế cơ sở dữ liệu

### 2.7.1. Đối chiếu với nhóm dữ liệu của đề tài

CSDL dùng MySQL 8, InnoDB, bảng mã `utf8mb4` với collation `utf8mb4_0900_ai_ci` để tìm kiếm không phân biệt hoa thường và dấu (FR-08). Khoá chính của thực thể lộ ra API là UUID; bảng lịch sử dùng số tự tăng. Thời gian lưu theo UTC. Toạ độ lưu kiểu `POINT SRID 4326`. @tab:doi-chieu-csdl đối chiếu các bảng với nhóm dữ liệu mà đề tài yêu cầu.

!tab doi-chieu-csdl | Đối chiếu nhóm dữ liệu của đề tài với các bảng | 6,10
| Nhóm dữ liệu theo đề tài | Bảng |
| --- | --- |
| Người dùng và tài khoản | `users` |
| Phân quyền | `roles`, `permissions`, `role_permissions` |
| Loại biển báo | `sign_categories` |
| Thông tin biển báo | `sign_types` |
| Biển báo giao thông thời gian thực | `signs`, `sign_code_weights`, `submissions` |
| Đánh giá | `sign_ratings` |
| Báo cáo | `sign_reports` |
| Lịch sử cập nhật, xử lý dữ liệu | `audit_logs` |

### 2.7.2. Sơ đồ quan hệ thực thể

@fig:erd là sơ đồ quan hệ thực thể rút gọn, chỉ hiện các cột chính. Mỗi bảng thuộc đúng một module backend.

!fig h14-erd.png | 16 | Sơ đồ quan hệ thực thể (rút gọn) | erd

### 2.7.3. Các bảng chính

!tab bang-signs | Bảng signs – biển báo trên bản đồ | 4,3.6,8.4
| Cột | Kiểu | Mô tả |
| --- | --- | --- |
| `id` | CHAR(36), PK | UUID của biển |
| `sign_type_code` | VARCHAR(30), FK | Mã dẫn đầu, hoặc mã đã chốt khi duyệt |
| `category_code` | VARCHAR(20) | Sao chép từ loại biển để gom cụm theo nhóm không cần join |
| `location` | POINT SRID 4326, SPATIAL INDEX | Vị trí biển |
| `heading_deg` | SMALLINT, NULL | Hướng xe nhìn thấy biển, 0–359 |
| `status` | ENUM | `PENDING`, `APPROVED`, `UNDER_REVIEW`, `REJECTED`, `REMOVED` |
| `confidence` | DECIMAL(5,4) | Điểm tin cậy |
| `suggestion` | ENUM, NULL | `APPROVE`, `INSPECT`, `WAIT` |
| `distinct_submitters` | INT | Số người đề xuất khác nhau |
| `deny_since_review` | INT | Đánh giá “không đúng” kể từ lần duyệt gần nhất |
| `moderator_boost` | DECIMAL(4,2) | Hệ số M trong công thức điểm |
| `flags` | JSON | Ví dụ `DIFFERS_FROM_APPROVED` |
| `source` | ENUM | `FIELD` (thực địa) hoặc `OSM_DEMO` (minh hoạ) |
| `reviewed_at` | DATETIME(3) | Thời điểm quyết định gần nhất |
| `version` | INT | Khoá lạc quan khi phê duyệt |

!tab bang-submissions | Bảng submissions – đề xuất của người dùng | 4,3.6,8.4
| Cột | Kiểu | Mô tả |
| --- | --- | --- |
| `id` | CHAR(36), PK | UUID của đề xuất |
| `user_id`, `client_id` | CHAR(36), UNIQUE cặp | Chống gửi trùng |
| `sign_id` | CHAR(36), FK, NULL | Gán sau khi gom cụm |
| `sign_type_code` | VARCHAR(30), FK | Mã do mô hình hoặc người dùng đưa ra |
| `confidence`, `weight` | DECIMAL | Độ tin cậy mô hình p; trọng số w tính khi gom cụm |
| `location`, `heading_deg` | POINT, SMALLINT | Vị trí và hướng lúc ghi nhận |
| `source` | ENUM | `CAMERA` hoặc `PHOTO` |
| `flags` | JSON | `SPLIT_VOTE`, `USER_EDITED` |
| `crop_key` | VARCHAR(255) | Khoá ảnh cắt trong bucket `sign-crops` |
| `model_name`, `model_version`, `label_map_version` | VARCHAR, INT | Truy vết phiên bản mô hình và danh mục nhãn |
| `received_at` | DATETIME(3) | Thời điểm server nhận, dùng cho luật chống lặp |
| `status` | ENUM | `RECEIVED`, `GROUPED`, `ACCEPTED`, `REJECTED` |

Bảng `audit_logs` lưu loại thực thể, ID, hành động, tác nhân (`USER` hoặc `SYSTEM`), giá trị trước và sau dạng JSON, lý do và `request_id` để đối chiếu với log. Tài khoản CSDL của backend chỉ được cấp `SELECT, INSERT` trên bảng này, nên lịch sử không thể sửa hay xoá qua ứng dụng (FR-23). Bảng `sign_reports` dùng cột sinh `pending_flag` bằng 1 khi báo cáo đang chờ và `NULL` khi đã xử lý, cùng ràng buộc `UNIQUE(sign_id, user_id, pending_flag)`. Vì MySQL cho phép nhiều giá trị `NULL` trong chỉ mục duy nhất, mỗi người chỉ có một báo cáo đang chờ cho mỗi biển nhưng có thể có nhiều báo cáo đã xử lý.

### 2.7.4. Truy vấn không gian

MySQL 8 hiểu SRID 4326 theo thứ tự trục vĩ độ trước. Để tránh nhầm trục, mọi câu lệnh tạo điểm ghi rõ `'axis-order=long-lat'`. Truy vấn biển trong khung nhìn bản đồ (FR-05, NFR-03) lọc bằng `MBRContains` trên chỉ mục không gian, chỉ lấy biển `APPROVED` và `UNDER_REVIEW`, áp dụng bộ lọc nhóm và mã, và đọc tối đa 501 dòng. Nếu vượt 500 biển ở mức zoom dưới 17, backend chạy truy vấn gộp theo ô lưới vuông cạnh 360 / 2^zoom / 8 độ và trả số đếm mỗi ô. Từ zoom 17, API trả tối đa 2.000 biển lẻ và cờ `truncated`.

Khi gom cụm, backend tìm biển cách đề xuất không quá 20 m: lọc thô bằng khung chữ nhật có nửa cạnh Δlat = 20 / 111.320 độ và Δlng = 20 / (111.320 · cos(lat)) độ, sau đó lọc chính xác bằng `ST_Distance_Sphere`.

### 2.7.5. Redis và MinIO

!tab redis | Các khoá Redis | 5.4,2.8,7.8
| Khoá | TTL | Mục đích |
| --- | --- | --- |
| `session:{sha256(token)}` | 30 ngày (MOBILE), 8 giờ (WEB), gia hạn mỗi lần dùng | Phiên đăng nhập |
| `user-sessions:{userId}` | — | Tập phiên của người dùng, dùng để thu hồi |
| `otp:{sha256(email)}` | 10 phút | Mã OTP (lưu HMAC) và số lần nhập sai |
| `rl:login:{email}:{ip}` | 15 phút | Giới hạn 10 lần đăng nhập sai |
| `rl:otp:{sha256(email)}:{ip}` | 15 phút | Tối đa 3 yêu cầu gửi OTP |
| `rl:recognize:user:{id}`, `rl:recognize:ip:{ip}` | 1 phút | 10 lần/phút mỗi tài khoản, 30 lần/phút mỗi IP khách |
| `rl:password:*`, `rl:compare:user:*`, `rl:places:ip:*` | Theo cửa sổ | Giới hạn đặt lại mật khẩu, so sánh mô hình, tìm địa điểm |
| `cache:sign-types:{generation}` | Theo phiên bản danh mục | Cache danh mục và ETag |
| `stream:submissions` | Xoá mục sau khi xác nhận | Hàng đợi gom cụm, group `clustering` |

MinIO có ba bucket. `sign-crops` chứa ảnh cắt đề xuất và `report-photos` chứa ảnh đính kèm báo cáo; cả hai riêng tư, chỉ đọc được qua URL ký có hạn 10 phút. `sign-icons` chứa ảnh minh hoạ chuẩn của loại biển, đọc công khai qua đường dẫn `/icons/` của nginx.

## 2.8. Thiết kế API

API dùng tiền tố `/api/v1`, JSON UTF-8 với tên trường `camelCase`, tải ảnh bằng `multipart/form-data`, xác thực bằng `Authorization: Bearer`, thời gian ISO-8601 UTC và toạ độ dạng `{ "lat", "lng" }`. Mọi lỗi dùng một định dạng chung gồm `code`, `message`, `details` và `requestId`. @tab:api tóm tắt các nhóm endpoint; tài liệu OpenAPI đầy đủ được springdoc sinh tự động.

!tab api | Tóm tắt các nhóm endpoint của API | 6.6,3.4,6
| Endpoint | Quyền | Chức năng |
| --- | --- | --- |
| `POST /auth/register`, `/auth/login`, `/auth/logout` | Công khai / đăng nhập | Đăng ký, đăng nhập, đăng xuất (FR-01, FR-30) |
| `POST /auth/password/forgot`, `/auth/password/reset` | Công khai | Quên mật khẩu bằng OTP (FR-13) |
| `GET, PATCH /me`, `PUT /me/password` | Đăng nhập | Hồ sơ, đổi mật khẩu |
| `GET /sign-categories`, `/sign-types`, `/sign-types/{code}` | Công khai | Danh mục biển, hỗ trợ ETag (FR-08) |
| `GET /recognition/models`, `POST /recognition/detect` | Công khai, giới hạn tần suất | Mô hình có sẵn, nhận diện ảnh (FR-02) |
| `GET /signs?bbox=&categories=&zoom=`, `GET /signs/{id}` | Công khai | Biển theo vùng, chi tiết biển (FR-05 → FR-07) |
| `PUT /signs/{id}/rating`, `POST /signs/{id}/reports` | `sign:rate`, `report:create` | Đánh giá, báo cáo (FR-09, FR-10) |
| `POST /submissions`, `GET /me/submissions`, `GET /me/reports` | `submission:create` / đăng nhập | Gửi và xem đề xuất, báo cáo (FR-04, FR-11) |
| `GET /admin/review-queue`, `GET /admin/signs/{id}` | `review:decide` | Hàng đợi và hồ sơ phê duyệt (FR-31) |
| `POST /admin/signs/{id}/approve`, `/reject`, `/keep`, `/remove` | `review:decide`, `sign:edit` | Quyết định phê duyệt, sửa, gỡ (FR-31, FR-33) |
| `GET, POST /admin/reports/...` | `report:resolve` | Xử lý báo cáo (FR-32) |
| `GET /admin/audit-logs` | `audit:read` | Lịch sử xử lý (FR-34) |
| `/admin/sign-categories`, `/admin/sign-types` | `catalog:manage` | Quản lý danh mục (FR-35) |
| `/admin/users` | `user:manage` | Quản lý người dùng (FR-36) |
| `POST /admin/recognition/compare`, `GET /admin/statistics` | `recognition:compare`, `stats:read` | So sánh mô hình, thống kê (FR-37, FR-38) |

Dịch vụ nhận diện nội bộ có ba endpoint, chỉ backend gọi trong mạng Docker: `POST /v1/detect` nhận ảnh và tên mô hình, trả danh sách khung, mã, độ tin cậy, `inferenceMs` và phiên bản; `GET /v1/models` trả mô hình mặc định và thẻ mô hình; `GET /healthz` trả `200` khi cả ba mô hình đã nạp xong.

## 2.9. Thiết kế thuật toán gom cụm và điểm tin cậy

Thuật toán chạy trong clustering worker. Mỗi biển đại diện cho một biển thật; mỗi đề xuất được gán vào đúng một biển. Đây là phần cốt lõi của đóng góp C3 (ADR-0004).

### 2.9.1. Gán đề xuất vào biển

@fig:gom-cum mô tả quy tắc gán. Ứng viên là các biển **cùng nhóm** với mã đề xuất, cách không quá 20 m và, nếu cả hai có hướng, lệch hướng không quá 45°. Các quy tắc được xét theo thứ tự: ưu tiên biển đã duyệt cùng mã (đề xuất thành một xác nhận); sau đó biển `PENDING` gần nhất; sau đó biển bị từ chối cùng mã trong 30 ngày (đề xuất bị từ chối theo); cuối cùng tạo biển `PENDING` mới, gắn cờ `DIFFERS_FROM_APPROVED` nếu gần đó có biển đã duyệt khác mã. Gom theo nhóm thay vì theo mã giúp các mã cạnh tranh của cùng một biển nằm trong cùng một hồ sơ kiểm duyệt.

!fig h15-gom-cum.png | 11 | Lưu đồ gán đề xuất vào biển | gom-cum

### 2.9.2. Trọng số đề xuất

Mỗi đề xuất có trọng số:

$$ w = p × k × f

trong đó p là độ tin cậy của mô hình (đề xuất người dùng đã sửa mã dùng p = 0,7 cố định); k là hệ số chống lặp, bằng 1 cho lần đầu và 0 cho các lần sau của cùng một người với cùng một biển trong 12 giờ; f bằng 0,5 nếu đề xuất có cờ `SPLIT_VOTE`, ngược lại bằng 1. Biển giữ tổng trọng số theo từng mã W_c trong bảng `sign_code_weights`. Mã dẫn đầu c∗ là mã có W_c lớn nhất; với biển đã duyệt, mã dẫn đầu là mã kiểm duyệt viên chốt.

### 2.9.3. Điểm tin cậy

Điểm tin cậy là kỳ vọng hậu nghiệm của phân phối Beta với tiên nghiệm Jeffreys Beta(0,5; 0,5) (mục 1.8):

$$ α = 0,5 + W(c∗) + R⁺ + M,     β = 0,5 + Σ_{c ≠ c∗} W(c) + R⁻,     điểm = α / (α + β)

với R⁺, R⁻ là số đánh giá “còn đúng” và “không đúng” (mỗi đánh giá trọng số 1), M = 2 nếu kiểm duyệt viên đã duyệt hoặc tạo biển, ngược lại M = 0. Ví dụ: hai người cùng gửi một mã với p = 0,9 cho α = 2,3, β = 0,5 và điểm 0,82; một người cho điểm 0,74.

Sau khi kiểm duyệt viên quyết định, mọi bằng chứng phản đối có trước thời điểm quyết định `reviewed_at` được coi là đã xem xét. Khi đó β chỉ tính bằng chứng phản đối mới, còn α vẫn tính toàn bộ bằng chứng ủng hộ. Nếu không làm vậy, một biển vừa được duyệt bằng mã không dẫn đầu, hoặc vừa được giữ sau nhiều đánh giá “không đúng”, có thể có điểm dưới 0,5 và bị đưa lại hàng đợi ngay ở lần đánh giá kế tiếp. Ví dụ, biển có mã A với W = 1,8 (2 người) và mã B với W = 0,9 (1 người). Kiểm duyệt viên duyệt bằng B: α = 0,5 + 0,9 + 2 = 3,4, β = 0,5, điểm 0,87. Theo công thức đầy đủ, điểm chỉ là 0,60 và một đánh giá “không đúng” đã kéo xuống 0,51. Không dòng nào trong `sign_code_weights` bị xoá, nên hồ sơ vẫn hiển thị đủ phân bố mã.

### 2.9.4. Gợi ý, tự duyệt và rà soát lại

Với s₂ là tỉ lệ trọng số của mã đứng thứ hai trên tổng trọng số và n là số người đề xuất khác nhau, gợi ý được xét theo thứ tự ở @tab:goi-y.

!tab goi-y | Quy tắc gợi ý cho kiểm duyệt viên | 4,12
| Gợi ý | Điều kiện (xét theo thứ tự) |
| --- | --- |
| Cần xem kỹ (`INSPECT`) | s₂ ≥ 0,3, hoặc có cờ `DIFFERS_FROM_APPROVED`, hoặc biển đang `UNDER_REVIEW` |
| Nên duyệt (`APPROVE`) | điểm ≥ 0,8 và n ≥ 2 |
| Chờ thêm (`WAIT`) | Các trường hợp còn lại |
| Tự duyệt (FR-25, mặc định tắt) | Gợi ý Nên duyệt, điểm ≥ 0,85, n ≥ 3 và s₂ < 0,1 |
| Rà soát lại (FR-22) | Biển `APPROVED` có điểm < 0,5, hoặc ≥ 3 đánh giá “không đúng” từ người khác nhau kể từ lần duyệt gần nhất |

**Vị trí biển** là trung vị có trọng số theo w của vị trí các đề xuất mang mã dẫn đầu, tính riêng cho vĩ độ và kinh độ, cho tới khi kiểm duyệt viên chốt vị trí. Trung vị bền với một vài đề xuất GPS lệch hơn trung bình cộng.

### 2.9.5. Vòng đời của biển

@fig:trang-thai là biểu đồ trạng thái của biển. Khi biển chuyển trạng thái, các đề xuất thành viên cập nhật theo: biển `APPROVED` thì đề xuất cùng mã thành `ACCEPTED`, khác mã thành `REJECTED`; biển `REJECTED` thì mọi đề xuất thành `REJECTED`.

!fig h13-trang-thai-bien.png | 8 | Biểu đồ trạng thái của biển | trang-thai

## 2.10. Thiết kế bảo mật

Thiết kế bảo mật bám theo NFR-09 và NFR-10:

- **Mật khẩu** băm BCrypt với cost 12, dài 8–72 ký tự và không quá 72 byte UTF-8, vì BCrypt chỉ dùng 72 byte đầu.
- **Phiên** là token ngẫu nhiên 256 bit; Redis chỉ lưu SHA-256 của token. Đổi mật khẩu, đặt lại mật khẩu, đổi vai trò hoặc khoá tài khoản làm tăng `credential_version` và thu hồi các phiên cũ.
- **Phân quyền** bằng annotation trên từng endpoint theo mã quyền. Ma trận vai trò × endpoint được kiểm thử tự động.
- **Chống dò tài khoản:** đăng nhập sai trả cùng một thông điệp dù email có tồn tại hay không; quên mật khẩu luôn trả `202`.
- **Giới hạn tần suất** cho đăng nhập, gửi OTP, nhận diện ảnh và tìm địa điểm, trả `429` kèm `Retry-After`.
- **OTP** gồm 6 chữ số, lưu dưới dạng HMAC-SHA256, hiệu lực 10 phút, bị xoá sau lần nhập sai thứ 5.
- **Kiểm tra đầu vào:** ảnh được nhận dạng theo chữ ký tệp; ảnh giả đuôi trả `415`; toạ độ ngoài miền và chuỗi quá dài trả `400`.
- **Riêng tư:** ảnh gửi để nhận diện không được lưu; ảnh cắt và ảnh báo cáo nằm trong bucket riêng tư; hệ thống không lưu lộ trình di chuyển.

## 2.11. Kết luận chương 2

Chương 2 đã đặc tả 4 tác nhân, 31 yêu cầu chức năng, 7 yêu cầu về mô hình và 13 yêu cầu phi chức năng, kèm đặc tả các use case chính. Kiến trúc được chọn là backend một khối chia module cùng một dịch vụ nhận diện Python, với MySQL làm nguồn dữ liệu chuẩn, Redis cho dữ liệu tạm và hàng đợi gom cụm, MinIO cho ảnh. Chương cũng trình bày thiết kế CSDL, API và thuật toán gom cụm với điểm tin cậy Beta. Chương 3 trình bày phần nghiên cứu mô hình nhận diện.
