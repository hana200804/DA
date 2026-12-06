# Xây dựng và đánh giá mô hình nhận diện

Chương này trình bày phần nghiên cứu của đồ án: chuẩn bị dữ liệu, giao thức huấn luyện và đánh giá dùng chung cho ba mô hình, kết quả so sánh YOLOv5, YOLOv8 và DETR, các thí nghiệm bổ sung và cách chọn mô hình triển khai. Mọi số liệu trong chương lấy từ hồ sơ thí nghiệm lưu trong thư mục `ai/experiments` của mã nguồn. Mỗi hồ sơ gồm cấu hình, nhật ký, mã băm SHA-256 của trọng số và tệp dự đoán để chấm lại được.

## 3.1. Dữ liệu

### 3.1.1. Nguồn dữ liệu và danh mục nhãn

Nguồn chính là bộ dữ liệu biển báo Việt Nam công khai [29], gọi là VN82 vì có 82 lớp gốc. Nhóm đối chiếu từng lớp gốc với mã của QCVN 41:2024 và lập bảng ánh xạ. Lớp nào có dưới 100 box trong tập train được gộp vào lớp `other_<nhóm>` của nhóm biển tương ứng, vì quá ít mẫu để mô hình học được. Box đèn tín hiệu bị bỏ nhưng ảnh vẫn giữ. Khi rà soát thủ công, nhóm phát hiện 48 box biển tốc độ 60 km/h bị ghi nhầm thành `W.202` và đã sửa lại thành `P.127_60`.

Kết quả là **danh mục nhãn v1 gồm 46 lớp**: 42 mã QCVN và 4 lớp gộp. Danh mục được lưu trong một tệp duy nhất `labels.yaml` (AI-01). Tệp này sinh ra nhãn huấn luyện, bảng `sign_types` trong CSDL và danh mục trong ứng dụng, kèm tên và ý nghĩa của từng mã theo quy chuẩn. Phân bố theo nhóm ở @tab:nhan-theo-nhom; danh mục đầy đủ ở Phụ lục A.

!tab nhan-theo-nhom | Phân bố 46 lớp của danh mục nhãn v1 theo nhóm biển | 6,3,7
| Nhóm biển | Số lớp | Ví dụ |
| --- | --- | --- |
| Biển cấm (`prohibitory`) | 21 | `P.102` Cấm đi ngược chiều, `P.127_60` Tốc độ tối đa 60 km/h |
| Biển nguy hiểm và cảnh báo (`warning`) | 15 | `W.203c` Đường bị hẹp về phía phải, `W.224` Người đi bộ cắt ngang |
| Biển hiệu lệnh (`mandatory`) | 5 | `R.302a` Hướng phải đi vòng chướng ngại vật |
| Biển chỉ dẫn và biển khác (`other`) | 5 | `I.409` Chỗ quay xe, `I.434a` Bến xe buýt |
| **Tổng** | **46** | |

### 3.1.2. Chia tập dữ liệu chống rò rỉ

Tập chia gốc của VN82 có nhiều khung hình gần trùng nhau (cắt từ cùng một đoạn video) nằm ở cả train, val và test. Nếu giữ nguyên, điểm trên test sẽ cao giả vì mô hình đã “thấy” gần đúng ảnh đó khi huấn luyện. Nhóm viết công cụ gom mọi ảnh cùng cảnh vào một nhóm rồi chia theo nhóm. Hai ảnh được coi là cùng cảnh khi mã băm cảm nhận dHash 256 bit lệch không quá 60 bit, hoặc lệch không quá 80 bit kèm hệ số tương quan của ảnh xám 32 × 24 từ 0,88 trở lên. Hai ảnh liền số chỉ cần dHash lệch không quá 70 bit. Thuật toán tạo được 2.108 nhóm, sau đó phân nhóm vào ba tập sao cho số box từng lớp cân bằng. Sau khi chia, không còn cặp ảnh cùng cảnh nào nằm ở hai tập khác nhau.

!tab tap-du-lieu | Bộ dữ liệu v1.1 sau khi chia theo nhóm cảnh | 4,4,4
| Tập | Số ảnh | Số box |
| --- | --- | --- |
| Train | 6.679 | 13.283 |
| Val | 1.599 | 2.685 |
| Test | 1.700 | 2.664 |
| **Tổng** | **9.978** | **18.632** |

Mỗi phiên bản dữ liệu có một tệp manifest ghi nguồn, nhóm cảnh, tập và SHA-256 của từng ảnh. Toàn bộ 9.978 ảnh trong bản giải nén khớp mã băm trong manifest. Hai hạn chế cần lưu ý: lớp `P.124c` chỉ có 10 box ở val và 9 box ở test vì phần lớn box nằm trong một nhóm cảnh lớn, nên AP của lớp này dao động nhiều; và tập test vẫn cùng nguồn VN82 với tập train.

### 3.1.3. Dữ liệu tổng hợp cho lớp hiếm (v1.1-syn)

Mười hai lớp có dưới 150 box train (ví dụ `P.124a`, `W.203c`, `I.409`). Để bổ sung mẫu cho các lớp này (AI-07), nhóm viết công cụ dán hình vẽ chuẩn của biển lên ảnh nền thật. Hình vẽ lấy từ Wikimedia Commons, kiểm tra giấy phép từng tệp và ghi công trong gói dữ liệu. Mỗi biển dán được biến đổi phối cảnh nhẹ, xoay tối đa 10°, có chiều cao 16–200 điểm ảnh, thay đổi độ sáng và tương phản, làm nhoè, thêm nhiễu và có thể bị che một phần. Để biển dán không nét hơn hẳn ảnh nền, công cụ thu nhỏ biển với hệ số ngẫu nhiên 0,45–0,75 rồi phóng lại trước khi thêm nhiễu.

Mỗi lớp nhận tối đa ⌊box thật × 3/7⌋ box dán, tức biển dán chiếm không quá 30% tổng số box của lớp. Ảnh nền chỉ lấy từ tập train, ưu tiên ảnh không có hoặc chỉ có một box, và loại ảnh có box cao hơn 25% chiều cao ảnh. Với seed 0, công cụ tạo **618 ảnh tổng hợp**. Tập train v1.1-syn có 7.297 ảnh và 14.323 box, gồm 13.283 box gốc, 618 box dán và 422 box thật được chép thêm theo ảnh nền. Val và test giữ nguyên từng byte so với v1.1, nên kết quả hai bộ so sánh được trực tiếp.

## 3.2. Giao thức huấn luyện

Mục tiêu của giao thức là **so sánh công bằng** (ADR-0003): ba mô hình giải cùng bài toán phát hiện một tầng trực tiếp trên 46 mã, trên cùng dữ liệu, cùng kích thước ảnh và cùng bảng tăng cường. @tab:giao-thuc tóm tắt các quy định chung.

!tab giao-thuc | Giao thức huấn luyện chung cho ba mô hình | 4.5,11.5
| Hạng mục | Quy định |
| --- | --- |
| Dữ liệu | Bộ v1.1, cùng tập train và val |
| Khởi tạo | Trọng số tiền huấn luyện trên COCO của từng mô hình |
| Kích thước ảnh | 640 × 640, co giữ tỉ lệ và đệm viền; thí nghiệm 960 ở AI-07 |
| Tăng cường | Cùng tập phép biến đổi và cùng tham số (@tab:tang-cuong) |
| Chọn checkpoint, dừng sớm | Theo mAP@0.5:0.95 trên val, kiên nhẫn 30 epoch. Trần 200 epoch cho YOLO, 300 epoch cho DETR |
| Chọn siêu tham số, ngưỡng | Chỉ dùng val. Tập test chỉ chấm một lần sau khi đã khoá cấu hình |
| Seed | 0 cho mọi lượt chính |
| Ghi lại | Cấu hình, commit, phiên bản dữ liệu, nhật ký, giờ GPU, SHA-256 trọng số |

Mỗi bộ công cụ đặt tên tham số tăng cường khác nhau và có pipeline mặc định riêng. Để ba mô hình thật sự dùng cùng phép biến đổi, nhóm viết một pipeline Albumentations [30] chung cho các phép ảnh và vá vào YOLOv5, YOLOv8 thay pipeline mặc định. Phép hình học dùng tham số sẵn có của từng công cụ với cùng giá trị. Một kiểm thử tự động bảo đảm tệp tham số của YOLOv5 khớp với tham số truyền cho YOLOv8.

!tab tang-cuong | Bảng tăng cường dữ liệu dùng chung | 5.5,5.5,5
| Phép biến đổi | Giá trị | Lý do |
| --- | --- | --- |
| Lật ngang, lật dọc | Tắt | Lật làm đổi nghĩa biển (rẽ trái thành rẽ phải) |
| Đổi sắc độ, độ bão hoà | Tắt | Màu là đặc trưng phân biệt nhóm biển |
| Độ sáng, tương phản | ±30%, p = 0,5 | Mô phỏng điều kiện ánh sáng |
| Nhoè chuyển động | Kernel 3–9 px, p = 0,2 | Ảnh chụp từ xe đang chạy |
| Mưa, sương mù | p = 0,1 | Thời tiết |
| Nhiễu Gauss | 1–5% giá trị tối đa, p = 0,2 | Cảm biến điện thoại |
| Nén JPEG | Chất lượng 40–90, p = 0,3 | Ảnh nén khi gửi lên |
| Co giãn, dịch, xoay | ±50%, ±10%, ≤ 10° | Khoảng cách và góc nhìn |
| Mosaic, MixUp, Copy-paste | Tắt | DETR không có phép tương ứng |

YOLOv5 và YOLOv8 huấn luyện trên Google Colab với GPU L4. DETR-R50 cần bộ nhớ lớn hơn nên huấn luyện trên GPU A100. Các lượt 960 và lượt dữ liệu tổng hợp chạy trên Kaggle (T4) và Colab, theo đề xuất ADR-0008.

## 3.3. Giao thức đánh giá

Mỗi bộ công cụ tự tính mAP theo cách hơi khác nhau. Để công bằng, mọi mô hình xuất dự đoán ra cùng định dạng COCO JSON ở ngưỡng tin cậy 0,001, rồi một script duy nhất dùng `pycocotools` tính chỉ số. Sự khác biệt này không nhỏ: cùng checkpoint YOLOv8s ở epoch 166 đạt mAP@0.5:0.95 **73,63%** theo validator của Ultralytics nhưng chỉ **69,56%** theo bộ chấm chung, chênh 4,1 điểm phần trăm. Nguyên nhân là khác biệt về NMS (đa nhãn so với đơn nhãn), tiền xử lý theo lô hay từng ảnh, và giới hạn số phát hiện. Nếu lấy số tự báo của mỗi công cụ, phép so sánh giữa các họ mô hình sẽ không tin cậy.

Các chỉ số được tính gồm: mAP@0.5 và mAP@0.5:0.95; AP theo kích thước box (nhỏ < 32² px, vừa, lớn > 96² px) tính trên ảnh gốc; precision, recall và recall nhóm biển cấm ở **ngưỡng vận hành**; ma trận nhầm lẫn và mười cặp mã hay nhầm nhất; số tham số, GFLOPs, dung lượng tệp và thời gian suy luận.

**Ngưỡng vận hành và khoá cấu hình.** Mô hình server dùng ngưỡng cho F1 lớn nhất trên val. Mô hình điện thoại dùng ngưỡng ưu tiên recall: từ ngưỡng F1 lớn nhất, hạ dần tới ngưỡng cao nhất đạt recall biển cấm ≥ 0,85 trên val, vì tracker phía sau sẽ lọc nhiễu. Trước khi chấm test, nhóm khoá SHA-256 trọng số, kích thước ảnh, thiết lập xuất và ngưỡng của từng mô hình. Kết quả test không được dùng để chọn lại mô hình hay ngưỡng; nếu ứng viên không đạt trên test thì ghi nhận là chưa đạt.

## 3.4. Kết quả so sánh trên tập val

@tab:ket-qua-val trình bày kết quả của năm lượt chính trên tập val. YOLOv8s đạt cao nhất ở cả mAP@0.5 (84,03%) và mAP@0.5:0.95 (69,56%). DETR-R50 thấp nhất ở mọi chỉ số độ chính xác, dù có số tham số lớn nhất.

!tab ket-qua-val | Kết quả năm lượt chính trên tập val v1.1 (1.599 ảnh, 2.685 box) | 2.8,2.2,2,2.4,2,2.6,2.4,2.6
| Mô hình | Epoch chạy / chọn | mAP@0.5 | mAP@0.5:0.95 | AP nhỏ | F1 tối đa (ngưỡng) | Recall biển cấm | GPU · giờ |
| --- | --- | --- | --- | --- | --- | --- | --- |
| YOLOv5n | 200 / 171 | 78,35% | 61,58% | 51,0% | 81,3% (0,39) | **83,58%** | L4 · 6,7 |
| YOLOv5s | 200 / 183 | 81,41% | 65,97% | **52,5%** | 83,5% (0,42) | 82,74% | L4 · 6,9 |
| YOLOv8n | 187 / 157 | 81,46% | 65,57% | 51,2% | 82,8% (0,43) | 80,45% | L4 · 5,5 |
| YOLOv8s | 196 / 166 | **84,03%** | **69,56%** | 51,1% | **85,0%** (0,53) | 79,75% | L4 · 6,1 |
| DETR-R50 | 249 / 219 | 76,09% | 56,79% | 37,4% | 79,1% (0,71) | 75,43% | A100 · 14,6 |

@fig:duong-hoc là đường học mAP@0.5:0.95 trên val theo epoch. Bốn mô hình YOLO tăng nhanh trong 30 epoch đầu rồi tiến chậm; hai lượt YOLOv5 chạm trần 200 epoch khi vẫn còn cải thiện nhẹ. DETR-R50 tăng chậm hơn rõ rệt và cần 219 epoch mới đạt điểm tốt nhất, phù hợp với nhận xét về tốc độ hội tụ của DETR ở mục 1.6. Thời gian huấn luyện DETR cũng dài nhất: 14,6 giờ trên A100, trong khi mỗi lượt YOLO mất 5,5–6,9 giờ trên L4 (giờ GPU giữa hai loại GPU không so sánh trực tiếp được).

!fig b4-duong-hoc.png | 15 | Đường học mAP@0.5:0.95 trên val của năm lượt chính | duong-hoc

## 3.5. Chi phí tính toán

Nhóm đếm tham số và GFLOPs của cả ba họ bằng cùng một bộ đếm `FlopCounterMode` của PyTorch, trên một ảnh 1 × 3 × 640 × 640, tính từ tensor đầu vào tới đầu ra mô hình (trước NMS). Kết quả ở @tab:chi-phi và @fig:chi-phi.

!tab chi-phi | Chi phí của năm checkpoint | 3.5,4,3,3,3
| Mô hình | Tham số | GFLOPs | Dung lượng (MB) | mAP@0.5:0.95 test |
| --- | --- | --- | --- | --- |
| YOLOv5n | 1.826.155 | 4,322 | 4,033 | 60,27% |
| YOLOv5s | 7.143.691 | 16,141 | 14,686 | 66,49% |
| YOLOv8n | 3.019.818 | 8,131 | 6,286 | 63,86% |
| YOLOv8s | 11.153.402 | 28,530 | 22,573 | 66,50% |
| DETR-R50 | 41.513.203 | 77,118 | 166,684 | 55,81% |

!fig b3-chinh-xac-chi-phi.png | 13.5 | Độ chính xác trên test so với chi phí tính toán (kích thước bong bóng tỉ lệ với số tham số) | chi-phi

DETR-R50 tốn GFLOPs gấp 2,7 lần YOLOv8s và gần 18 lần YOLOv5n nhưng có độ chính xác thấp nhất. Trong các YOLO, độ chính xác tăng theo chi phí nhưng chậm dần: từ YOLOv5s lên YOLOv8s, GFLOPs tăng 1,8 lần mà mAP@0.5:0.95 trên test gần như không đổi.

## 3.6. Phân tích lỗi

### 3.6.1. Độ chính xác theo kích thước biển

@fig:ap-kich-thuoc so sánh AP theo ba nhóm kích thước box trên val. Bốn mô hình YOLO có AP nhỏ xấp xỉ nhau, 51,0–52,5%. DETR-R50 chỉ đạt 37,4%, thấp hơn 13,6–15,1 điểm phần trăm. Ở nhóm vừa, khoảng cách thu hẹp còn 2,8–8,9 điểm; ở nhóm lớn, DETR-R50 (62,1%) còn vượt YOLOv5n (57,8%). Khoảng cách lớn nhất nằm ở nhóm nhỏ, phù hợp với giả thuyết DETR yếu với biển nhỏ do chỉ dùng một bản đồ đặc trưng ở độ phân giải 1/32.

!fig b2-ap-kich-thuoc.png | 14.5 | AP@0.5:0.95 trên val theo kích thước box | ap-kich-thuoc

Giả thuyết ban đầu “YOLOv8 chính xác hơn YOLOv5 cùng cỡ, nhất là với biển nhỏ” chỉ đúng một nửa. YOLOv8 hơn YOLOv5 về mAP@0.5:0.95 chung ở cả hai cỡ (+3,99 điểm ở cỡ n, +3,60 điểm ở cỡ s), nhưng AP nhỏ chỉ hơn 0,26 điểm ở cỡ n và còn kém 1,31 điểm ở cỡ s. Với một seed, chênh lệch cỡ vài phần mười điểm chưa đủ để kết luận.

### 3.6.2. Các cặp mã hay nhầm

Ma trận nhầm lẫn được tính tại ngưỡng F1 lớn nhất, ghép dự đoán với box thật có IoU ≥ 0,5 và cho phép khác mã. @tab:cap-nham liệt kê các cặp nhầm nổi bật.

!tab cap-nham | Các cặp mã hay nhầm trên val (số lượt nhầm theo mô hình) | 2.6,2.8,5.6,1.4,1.4,1.4,1.4,1.4
| Mã thật | Mã dự đoán | Ý nghĩa | v5n | v5s | v8n | v8s | DETR |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `P.124a` | `P.103c` | Cấm quay đầu bị nhận thành cấm ô tô rẽ trái | 20 | 10 | 20 | 11 | 20 |
| `other_warning` | `W.203c` | Biển cảnh báo hiếm bị nhận thành đường hẹp phải | 17 | 19 | — | 8 | — |
| `I.409` ↔ `I.407a` | | Chỗ quay xe và đường một chiều | 25 | 5 | — | — | 10 |
| `W.203c` | `W.203a` | Đường hẹp phải và đường hẹp hai bên | 7 | 6 | 8 | — | 7 |
| `P.127_x` | `P.127_y` | Nhầm giữa các biển tốc độ tối đa | — | 5 | 10 | 14 | 13 |
| `P.130` | `P.131a` | Cấm dừng đỗ và cấm đỗ | — | — | — | 14 | — |

(Dấu “—” nghĩa là cặp này không nằm trong mười cặp nhầm nhiều nhất của mô hình đó.)

Cặp nhầm nhiều nhất ở cả năm mô hình là `P.124a` (cấm quay đầu) với `P.103c` (cấm ô tô rẽ trái): hai biển đều là vòng tròn viền đỏ với mũi tên cong bị gạch chéo, chỉ khác hình dạng mũi tên. Nhóm nhầm thứ hai là giữa các biển tốc độ tối đa, vốn chỉ khác nhau con số ở giữa; đây là nhóm có ý nghĩa an toàn cao. Các lớp có AP thấp nhất cũng tập trung ở những biển có hình gần giống nhau: `P.124a` có AP 25–41% và recall chỉ 29–44% tuỳ mô hình; `P.123a`, `P.123b` (cấm rẽ trái, cấm rẽ phải) có AP 28–42%.

Những kết quả này gợi ý hai hướng cải thiện: tăng độ phân giải đầu vào để mô hình thấy rõ chi tiết bên trong biển, và bổ sung mẫu cho các lớp hiếm. Hai hướng này được thử ở mục 3.8.

## 3.7. Kết quả trên tập test

Sau khi khoá cấu hình, năm checkpoint chính được chấm một lần trên tập test gồm 1.700 ảnh và 2.664 box (@tab:ket-qua-test, @fig:test-map). Precision, recall và recall biển cấm tính ở ngưỡng vận hành đã khoá trên val.

!tab ket-qua-test | Kết quả trên tập test v1.1 (1.700 ảnh, 2.664 box) | 3.4,2.2,2.6,2,2.2,2,2.6
| Mô hình | mAP@0.5 | mAP@0.5:0.95 | AP nhỏ | Precision | Recall | Recall biển cấm |
| --- | --- | --- | --- | --- | --- | --- |
| YOLOv5n 640 | 77,75% | 60,27% | 51,58% | 83,52% | 80,44% | 84,26% |
| YOLOv5s 640 | 82,19% | 66,49% | 53,54% | 88,78% | 82,28% | 83,98% |
| YOLOv8n 640 | 78,93% | 63,86% | 50,68% | 86,14% | 79,54% | 81,66% |
| YOLOv8s 640 | 81,11% | 66,50% | 52,37% | 89,99% | 81,01% | 80,53% |
| DETR-R50 640 | 73,65% | 55,81% | 39,63% | 83,97% | 72,97% | 73,86% |
| YOLOv8s 960 | 84,86% | 69,93% | **56,63%** | **90,08%** | 86,56% | 86,79% |
| YOLOv8s 960-syn | **84,90%** | **70,50%** | 56,55% | 87,78% | **87,61%** | **87,07%** |

!fig b1-test-map.png | 16 | mAP trên tập test của bảy cấu hình, so với mốc NFR-05 cho server | test-map

Trên test, thứ hạng giữa các YOLO cỡ s thay đổi so với val: YOLOv5s và YOLOv8s gần như bằng nhau về mAP@0.5:0.95 (66,49% và 66,50%), và YOLOv5s còn cao hơn về mAP@0.5. Ở cỡ n, YOLOv8n vẫn hơn YOLOv5n 3,59 điểm mAP@0.5:0.95. DETR-R50 vẫn thấp nhất ở mọi chỉ số, với khoảng cách lớn nhất ở AP nhỏ. So với val, mAP@0.5 trên test của bốn mô hình thấp hơn 0,6–2,9 điểm phần trăm, riêng YOLOv5s cao hơn 0,78 điểm. Mức chênh này nhỏ, phù hợp với việc val và test được chia theo cùng một quy tắc nhóm cảnh.

## 3.8. Thí nghiệm bổ sung

### 3.8.1. Tăng độ phân giải ảnh lên 960

Vì biển nhỏ và các biển chỉ khác chi tiết bên trong là nguồn lỗi chính, nhóm huấn luyện lại YOLOv8s ở ảnh 960 × 960. Trên test, mAP@0.5 tăng từ 81,11% lên 84,86% (+3,75 điểm), AP nhỏ tăng từ 52,37% lên 56,63% (+4,26 điểm) và recall biển cấm tăng từ 80,53% lên 86,79% (+6,26 điểm). Đổi lại, thời gian suy luận tăng: trên cùng máy RTX 3050, vòng suy luận trên val mất 46,64 giây ở ảnh 960 so với 26,08 giây ở ảnh 640, tức chậm khoảng 1,8 lần.

### 3.8.2. Dữ liệu tổng hợp

Lượt YOLOv8s 960-syn dùng cùng cấu hình với lượt 960 nhưng huấn luyện trên v1.1-syn. Trên val, mAP@0.5 tăng 0,94 điểm, mAP@0.5:0.95 tăng 0,84 điểm và recall biển cấm tăng 0,97 điểm, còn AP nhỏ giảm 2,42 điểm. Trên riêng 12 lớp hiếm (313 box val), AP trung bình theo lớp tăng từ 70,74% lên 77,01% (+6,26 điểm) và recall từ 78,97% lên 89,20% (+10,23 điểm). Trên test, mức tăng nhỏ hơn: mAP@0.5 +0,04 điểm, mAP@0.5:0.95 +0,57 điểm, recall +1,05 điểm, trong khi precision giảm 2,30 điểm. Dữ liệu tổng hợp giúp rõ nhất ở các lớp hiếm mà nó nhắm tới. Tuy nhiên hai lượt chạy trên GPU và phiên bản PyTorch khác nhau, mỗi lượt một seed, nên chưa tách được hoàn toàn tác động riêng của dữ liệu tổng hợp.

### 3.8.3. Lượng tử hoá cho điện thoại

Hai ứng viên điện thoại YOLOv5n và YOLOv8n được xuất sang TFLite ở hai kích thước ảnh (640, 480) và hai mức lượng tử hoá (FP16, INT8), rồi chấm lại trên val (@tab:tflite, @fig:tflite). Thời gian đo trên CPU Colab hai luồng chỉ dùng để so sánh tương đối giữa các cấu hình, không thay cho phép đo trên điện thoại.

!tab tflite | Tám cấu hình TFLite trên val | 2.6,4.2,2,3.4,3.4
| Mô hình | Ảnh, lượng tử hoá | MB | ms/ảnh (CPU Colab) | mAP@0.5 val |
| --- | --- | --- | --- | --- |
| YOLOv5n | 640, FP16 | 3,76 | 137,40 | 78,34% |
| YOLOv5n | 640, INT8 | 2,06 | 164,50 | 58,46% |
| YOLOv5n | 480, FP16 | 3,75 | 80,75 | 75,82% |
| YOLOv5n | 480, INT8 | 2,05 | 96,66 | 53,31% |
| YOLOv8n | 640, FP16 | 6,20 | 223,16 | **81,50%** |
| YOLOv8n | 640, INT8 | 3,28 | 235,45 | 74,62% |
| YOLOv8n | 480, FP16 | 6,16 | 130,30 | 78,47% |
| YOLOv8n | 480, INT8 | 3,26 | 137,65 | 70,40% |

!fig b5-tflite.png | 13.5 | Độ chính xác và thời gian của tám cấu hình TFLite | tflite

Bản FP16 giữ gần như nguyên độ chính xác của mô hình PyTorch. Lượng tử hoá INT8 sau huấn luyện làm giảm mạnh độ chính xác: 19,9 điểm mAP@0.5 với YOLOv5n và 6,9 điểm với YOLOv8n ở ảnh 640. Trên CPU x86 của Colab, INT8 còn chậm hơn FP16, nên INT8 không có lợi trong thí nghiệm này. Cả tám cấu hình đều nhỏ hơn 15 MB (NFR-07). Lượng tử hoá có huấn luyện (QAT) có thể giảm mất mát của INT8 nhưng nằm ngoài phạm vi đồ án.

Bản YOLOv8n 640 FP16 sau đó được xuất lại từ lượt huấn luyện trên v1.1-syn. Trên test, bản v1.1-syn đạt mAP@0.5 **81,98%** so với 78,91% của bản v1.1, nhưng recall biển cấm trước tracker là 84,82% so với 85,80%.

### 3.8.4. Khoảng tin cậy bootstrap theo ảnh

Mỗi cấu hình chỉ chạy một seed, nên nhóm bổ sung phân tích bootstrap theo ảnh [49] (ADR-0009, phần mở rộng) để biết chênh lệch giữa các mô hình trên test có vượt qua dao động do việc chọn ảnh hay không. Mỗi mẫu lấy lại 1.700 ảnh test có hoàn lại, giữ nguyên mọi nhãn và dự đoán của ảnh được lấy, rồi tổng hợp lại AP bằng `pycocotools`. Chín bộ dự đoán đã lưu dùng chung 1.000 mẫu với cùng seed, nên trong từng mẫu có thể lấy AP của mô hình này trừ mô hình kia để được hiệu số ghép cặp. Khoảng tin cậy 95% là phân vị 2,5% và 97,5% của các mẫu. Trước khi chạy, script kiểm tra mã băm SHA-256 của nhãn và tệp dự đoán, rồi tính lại mAP toàn tập; kết quả khớp @tab:ket-qua-test. Cả phân tích chạy trên CPU laptop trong khoảng 89 giây.

!tab bootstrap | Khoảng tin cậy bootstrap 95% của mAP trên test (1.000 mẫu) | 4.2,2.2,3,3.4,3
| Mô hình | mAP@0.5 | Khoảng 95% | mAP@0.5:0.95 | Khoảng 95% |
| --- | --- | --- | --- | --- |
| YOLOv5n 640 | 77,75% | 75,48–80,02% | 60,27% | 58,70–62,44% |
| YOLOv5s 640 | 82,19% | 80,18–84,10% | 66,49% | 65,04–68,37% |
| YOLOv8n 640 | 78,93% | 76,70–81,07% | 63,86% | 62,21–65,93% |
| YOLOv8s 640 | 81,11% | 79,07–83,17% | 66,50% | 64,88–68,46% |
| DETR-R50 640 | 73,65% | 71,43–75,89% | 55,81% | 54,23–57,89% |
| YOLOv8s 960 | 84,86% | 82,93–86,63% | 69,93% | 68,53–71,77% |
| YOLOv8s 960-syn | 84,90% | 82,95–86,75% | 70,50% | 69,09–72,39% |
| YOLOv8n TFLite 640 FP16 | 78,91% | 76,65–81,03% | 63,88% | 62,22–65,95% |
| YOLOv8n-syn TFLite 640 FP16 | 81,98% | 80,12–83,81% | 65,25% | 63,85–67,20% |

!tab hieu-so | Hiệu số ghép cặp trên test, tính bằng điểm phần trăm | 4.3,2.2,2.8,3.6,3.1
| Cặp so sánh | Δ mAP@0.5 | Khoảng 95% | Δ mAP@0.5:0.95 | Khoảng 95% |
| --- | --- | --- | --- | --- |
| YOLOv5s 640 − YOLOv8s 640 | +1,08 | [−0,18; +2,18] | −0,01 | [−1,09; +0,97] |
| YOLOv8s 960-syn − YOLOv8s 640 | +3,79 | [+2,52; +4,91] | +4,01 | [+3,00; +4,97] |
| YOLOv8s 640 − DETR-R50 640 | +7,46 | [+5,87; +9,04] | +10,68 | [+9,43; +11,95] |

@tab:hieu-so cho ba kết luận. Thứ nhất, cả hai khoảng hiệu số giữa YOLOv5s và YOLOv8s ở ảnh 640 đều chứa 0, nên trên test chưa có khác biệt có ý nghĩa ở mức 95% giữa hai thế hệ ở cỡ s. Thứ hai, mức tăng của YOLOv8s 960-syn so với YOLOv8s 640 và khoảng cách giữa YOLOv8s với DETR-R50 có khoảng nằm hoàn toàn trên 0 ở cả hai chỉ số. Thứ ba, mốc 85% của NFR-05 nằm trong khoảng 82,95–86,75% của YOLOv8s 960-syn: mức thiếu 0,10 điểm nhỏ hơn nhiều so với độ rộng khoảng. Dù vậy, nhóm không dùng khoảng tin cậy để đổi kết luận đã khoá theo giao thức, và vẫn ghi NFR-05 cho server là chưa đạt (mục 3.10).

Khoảng bootstrap chỉ mô tả dao động theo ảnh với checkpoint cố định trên nguồn VN82. Nó không thay cho việc huấn luyện lại nhiều seed. Các ảnh cùng một cảnh có thể tương quan với nhau, nên khoảng thực tế có thể rộng hơn.

### 3.8.5. Hiệu chỉnh độ tin cậy

Độ tin cậy (confidence) của mô hình đi vào thành phần p của trọng số đề xuất (mục 2.9), nên nhóm kiểm tra xem confidence có khớp với tỷ lệ đúng thực tế không. Một phát hiện được tính là đúng nếu ghép được với một box thật cùng lớp có IoU ≥ 0,5; các phát hiện được xét theo confidence giảm dần và mỗi box thật chỉ được ghép một lần. Sai số hiệu chỉnh kỳ vọng (ECE) [50] chia confidence thành 15 khoảng đều trên [0, 1]:

$$ ECE = Σ_b (n_b / N) × | conf(b) − acc(b) |

trong đó n_b là số phát hiện trong khoảng b, N là tổng số phát hiện, conf(b) và acc(b) là confidence trung bình và tỷ lệ phát hiện đúng trong khoảng đó. Nhóm thử hiệu chỉnh Platt [51] riêng cho từng mô hình: khớp hàm sigmoid(a × logit(p) + b) trên val, khoá hệ số rồi đo trên test. Hai cột cuối của @tab:ece chỉ tính các phát hiện vượt ngưỡng vận hành đã chốt trong báo cáo test.

!tab ece | ECE trên test trước và sau hiệu chỉnh Platt | 5.2,2.4,2.4,2.6,2.6
| Mô hình | ECE gốc | ECE Platt | ECE gốc tại ngưỡng | ECE Platt tại ngưỡng |
| --- | --- | --- | --- | --- |
| YOLOv5n 640 | 1,72% | 1,67% | 3,94% | 3,81% |
| YOLOv5s 640 | 3,00% | 3,23% | 5,84% | 6,55% |
| YOLOv8n 640 | 2,42% | 2,50% | 3,11% | 4,13% |
| YOLOv8s 640 | 4,37% | 4,24% | 4,56% | 4,66% |
| DETR-R50 640 | 2,36% | **0,47%** | 12,07% | **3,05%** |
| YOLOv8s 960 | 4,84% | 4,13% | 7,86% | 6,27% |
| YOLOv8s 960-syn | 4,68% | 4,07% | 7,23% | 5,88% |
| YOLOv8n TFLite 640 FP16 | 2,41% | 2,53% | 3,73% | 4,54% |
| YOLOv8n-syn TFLite 640 FP16 | 2,42% | 2,13% | 4,24% | 4,07% |

!fig b6-do-tin-cay.png | 14 | Biểu đồ độ tin cậy trên test của chín mô hình trước (đỏ) và sau (xanh) hiệu chỉnh Platt; đường chéo là hiệu chỉnh hoàn hảo | do-tin-cay

Confidence của các YOLO đã khá sát tỷ lệ đúng, với ECE gốc 1,7–4,8%. Hiệu chỉnh Platt giảm ECE ở 6/9 mô hình khi tính mọi phát hiện và ở 5/9 mô hình tại ngưỡng vận hành; với các mô hình còn lại, ECE tăng nhẹ. DETR-R50 là trường hợp rõ nhất: tại ngưỡng vận hành, mô hình quá tự tin với ECE 12,07% (đường đỏ nằm dưới đường chéo trên @fig:do-tin-cay), và Platt giảm còn 3,05%. Nhóm **chưa đưa hệ số Platt vào dịch vụ nhận diện**. Muốn dùng cho p, cần đánh giá trên đề xuất thực địa có nhãn đã xác minh, đo ECE sau tracker và tác động lên hàng đợi duyệt, rồi mới quyết định có dùng hệ số theo từng phiên bản mô hình.

## 3.9. Thời gian suy luận

@tab:thoi-gian là thời gian của toàn bộ chuỗi xử lý một ảnh, từ bytes JPEG trong bộ nhớ tới danh sách box theo toạ độ ảnh gốc, đo trên 200 ảnh val sau 10 ảnh khởi động. Do nhóm chưa có server tham chiếu, các phép đo chạy trên laptop và Colab nên chỉ có giá trị tham khảo.

!tab thoi-gian | Thời gian p95 của chuỗi suy luận trên các máy sẵn có | 2.6,8.6,2.4,2.4
| Mô hình | Nơi đo | p95 CPU (ms) | p95 GPU (ms) |
| --- | --- | --- | --- |
| YOLOv5n | Laptop Core i5-11400H (4 luồng), RTX 3050 | 135,4 | 25,9 |
| YOLOv5s | Laptop Core i5-11400H (4 luồng), RTX 3050 | 234,8 | 16,9 |
| YOLOv8n | Colab Xeon 2,0 GHz (1 luồng), T4 | 270,5 | 19,7 |
| YOLOv8s | Colab Xeon 2,0 GHz (1 luồng), T4 | 555,9 | 16,2 |
| DETR-R50 | Colab Xeon 2,0 GHz (2 luồng), T4 | 2.712,6 | 54,1 |

Trên GPU, cả năm mô hình đều dưới 60 ms mỗi ảnh. Trên CPU, các YOLO ở ảnh 640 nằm trong khoảng 135–556 ms, còn DETR-R50 cần khoảng 2,7 giây, sát mốc 3 giây của NFR-02. Yêu cầu NFR-02 đo qua HTTP trên server tham chiếu 4 vCPU, 8 GB RAM, nên **chưa được nghiệm thu** trong phạm vi bản này.

## 3.10. Chọn mô hình triển khai

**Mô hình server.** Theo quy tắc AI-04, mô hình mặc định trên server là mô hình có mAP@0.5:0.95 trên val cao nhất. Trong các lượt 640, đó là YOLOv8s. Sau thí nghiệm AI-07, ứng viên được thay bằng YOLOv8s 960, rồi YOLOv8s 960-syn theo quy tắc đã khoá trước: chỉ thay khi mAP@0.5 trên val cao hơn và recall biển cấm giảm không quá 1 điểm phần trăm. YOLOv8s 960-syn đạt mAP@0.5 87,37% trên val nhưng **84,90% trên test, thiếu 0,10 điểm phần trăm so với mốc 85% của NFR-05**. Theo giao thức, nhóm giữ nguyên lựa chọn dựa trên val và ghi nhận chỉ tiêu này **chưa đạt**. Server vẫn phục vụ cả YOLOv5, YOLOv8 và DETR để người dùng và kiểm duyệt viên chọn và so sánh (FR-02, FR-37).

**Mô hình điện thoại.** Ứng dụng dùng **YOLOv8n TFLite 640 FP16 v1.1-syn**, kích thước 6,20 MB. Trên test, mô hình đạt mAP@0.5 81,98%, vượt mốc 80% của NFR-05 cho điện thoại 1,98 điểm. Recall biển cấm trên ảnh test trước tracker là 84,82%, thiếu 0,18 điểm so với mốc 85%; NFR-06 được định nghĩa sau tracker trên video thực địa nên còn chờ đo. FPS trên thiết bị tham chiếu (NFR-01) cũng còn chờ chốt thiết bị.

!tab doi-chieu-nfr05 | Đối chiếu mô hình được chọn với NFR-05 | 5.6,2.6,2.6,2.6,2.6
| Vai trò, mô hình | mAP@0.5 val | mAP@0.5 test | Mốc | Kết luận |
| --- | --- | --- | --- | --- |
| Server: YOLOv8s 960-syn | 87,37% | 84,90% | ≥ 85% | Chưa đạt (−0,10) |
| Điện thoại: YOLOv8n 640 FP16 v1.1 | 81,50% | 78,91% | ≥ 80% | Chưa đạt (−1,09) |
| Điện thoại: YOLOv8n 640 FP16 v1.1-syn | 83,68% | 81,98% | ≥ 80% | Đạt (+1,98) |

## 3.11. Thảo luận và hạn chế

Từ các kết quả trên, nhóm rút ra một số nhận xét:

- **Hai họ YOLO phù hợp với bài toán hơn DETR gốc.** DETR-R50 có nhiều tham số và GFLOPs nhất, huấn luyện lâu nhất nhưng chính xác thấp nhất, và yếu rõ ở biển nhỏ. Kết quả này đúng với DETR gốc; các biến thể như Deformable DETR [48] hay RT-DETR [23] dùng đặc trưng đa tỉ lệ và có thể thu hẹp khoảng cách.
- **YOLOv8 hơn YOLOv5 cùng cỡ trên val, nhưng khoảng cách ở cỡ s biến mất trên test.** Khoảng hiệu số bootstrap giữa YOLOv5s và YOLOv8s chứa 0 ở cả hai chỉ số (mục 3.8.4), nên chưa thể khẳng định thế hệ nào tốt hơn ở cỡ s.
- **Độ phân giải là đòn bẩy hiệu quả nhất.** Tăng ảnh từ 640 lên 960 cải thiện mAP@0.5 trên test 3,75 điểm và recall biển cấm 6,26 điểm, nhiều hơn mọi khác biệt giữa các kiến trúc YOLO.
- **Lỗi chủ yếu là nhầm giữa các biển gần giống nhau**, đặc biệt các biển tốc độ và các biển cấm rẽ, quay đầu. Đây là lý do hệ thống luôn đưa kết quả nhận diện qua bước kiểm duyệt của con người trước khi công bố.

Đánh giá có các hạn chế sau, được ghi trung thực để người đọc diễn giải đúng:

- Mỗi cấu hình chỉ chạy **một seed** do giới hạn GPU, nên chưa có độ lệch giữa các lần huấn luyện. Khoảng bootstrap ở mục 3.8.4 chỉ phản ánh dao động theo ảnh test. Khoảng hiệu số ghép cặp rộng khoảng 2–3 điểm phần trăm, nên chênh lệch cỡ 1 điểm như giữa YOLOv5s và YOLOv8s chưa đủ để kết luận.
- Hiệu chỉnh Platt mới được đánh giá trên ảnh test, **chưa kiểm định trên đề xuất thực địa**, nên chưa được dùng cho điểm tin cậy của bản đồ.
- Tập test **cùng nguồn VN82** với tập train. Kết quả có thể lạc quan hơn khi áp dụng cho ảnh từ camera và vùng địa lý khác.
- Manifest chưa có thẻ ngày, đêm, mưa, nên **chưa đo được độ chính xác theo điều kiện**.
- **Tập thực địa** (video có GPS đồng bộ và nhãn theo tuyến) chưa thu thập xong, nên chưa đánh giá được chuỗi camera có tracker (NFR-06) và độ chính xác của bản đồ.
- Các phép đo thời gian chạy trên nhiều máy khác nhau, chưa có server và điện thoại tham chiếu (NFR-01, NFR-02).

## 3.12. Kết luận chương 3

Chương 3 đã xây dựng bộ dữ liệu 46 lớp từ VN82 với cách chia chống rò rỉ, một bộ dữ liệu tổng hợp cho lớp hiếm, và một giao thức huấn luyện, đánh giá chung cho ba mô hình. Kết quả cho thấy YOLOv8s chính xác nhất trên val ở ảnh 640, DETR-R50 kém nhất và yếu rõ với biển nhỏ. Thí nghiệm tăng độ phân giải và dữ liệu tổng hợp nâng mAP@0.5 trên test lên 84,90%, sát mốc 85% (khoảng tin cậy 95% là 82,95–86,75%). Phân tích bootstrap cho thấy YOLOv5s và YOLOv8s ở ảnh 640 chưa khác nhau có ý nghĩa trên test, còn khoảng cách giữa YOLO và DETR-R50 là rõ rệt. Hiệu chỉnh Platt giảm mạnh sai số hiệu chỉnh của DETR-R50 tại ngưỡng vận hành, nhưng chưa được đưa vào hệ thống. Mô hình điện thoại YOLOv8n TFLite FP16 6,2 MB đạt mAP@0.5 81,98% trên test. Chương 4 trình bày việc tích hợp các mô hình này vào hệ thống hoàn chỉnh.
