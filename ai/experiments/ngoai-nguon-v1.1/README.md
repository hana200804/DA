# Khảo sát dữ liệu khác nguồn VN82

Trạng thái: **đã chấm Zalo 2020** trên mẫu đã lọc trùng. Phép đo theo nhóm và không phân lớp không xác nhận độ chính xác theo từng mã QCVN.

## Khảo sát

| Bộ | Giấy phép công bố | Ảnh, box và lớp | Nguồn ảnh | Truy cập và trạng thái |
| --- | --- | --- | --- | --- |
| [giang](https://universe.roboflow.com/giang-yp9g1/vietnam-traffic-sign-altsi) | CC BY 4.0 trên Roboflow | 9.635 ảnh, 56 lớp; chưa rõ số box | Chưa rõ địa điểm và thiết bị | Xuất YOLOv8 từng trả 403; chưa lấy được ảnh để kiểm trùng. Lớp P-127 không ghi giá trị tốc độ. |
| [Charles Milliaud](https://github.com/CharlesMld/vietnam_traffic_signs_dataset/tree/1bc2c306135dfcbcf62ee435ae7794f9d50161ce) | MIT tại kho; quyền đối với video nguồn chưa rõ | README ghi hơn 4.000 ảnh gán nhãn, 16 lớp; chưa thống kê box | Trích từ 20 video; chưa rõ địa điểm và thiết bị | Loại: nhãn có biển thiếu box; tập test có các biến thể cùng cảnh; bản clone chưa tải đủ. [Danh mục lớp](https://github.com/CharlesMld/vietnam_traffic_signs_dataset/blob/1bc2c306135dfcbcf62ee435ae7794f9d50161ce/config.yaml). |
| [VTSDB100](https://nhattruongpham.github.io/publications/) | Chưa tìm thấy điều khoản bộ dữ liệu | 100 lớp; chưa xác minh số ảnh và box | TP.HCM; chưa rõ thiết bị | Chưa tìm thấy bản tải công khai. |
| [Zalo Traffic Sign 2020](https://datasetninja.com/zalo-traffic-sign) | Chưa rõ | Trang thống kê 5.086 ảnh, 10.892 box, 7 nhóm; có 586 ảnh không nhãn. Cùng trang mô tả bản 4.500 ảnh nên cần xác minh phiên bản. | Google Street View tại Việt Nam; nhiều vùng thành thị và nông thôn | Bản Hugging Face công khai có đủ 4.500 ảnh có nhãn và 586 ảnh không nhãn; giấy phép chưa rõ. Chấm theo nhóm và không phân lớp, không đánh giá mã QCVN chi tiết. |
| [VR-TSD](https://universe.roboflow.com/vietnam-traffic-sign-recognition-benchmark/vr-tsd) | CC BY 4.0 trên Roboflow | [8.078 ảnh, 13.016 box, 58 lớp](https://github.com/LinhNhat07/VR-TSD-Vietnamese-Traffic-Sign-Recognition) | Video và ảnh dashcam 70mai A510, Teyes X5, điện thoại; không nêu địa điểm cụ thể | Chưa xác nhận tải không đăng nhập, chưa đối chiếu trùng. |
| [VNTS Kaggle](https://www.kaggle.com/datasets/maitam/vietnamese-traffic-signs) | Bản VQA ghi CC BY-SA 4.0 | Khoảng 3.216 ảnh, 51–52 lớp theo các mô tả công khai; chưa xác minh số box | Ảnh dashcam và khung video tại Việt Nam | Là nguồn tham chiếu bắt buộc, không phải ứng viên độc lập; API tải không đăng nhập trả 404. |

## Lọc trùng và kết quả

Số liệu bên dưới được tính từ dự đoán thực tế; không suy ra từ kết quả huấn luyện hay từ trang nguồn.

## Kiểm tra thêm ngày 06/12/2026

VN82 v1.1 đã dựng trên ổ DATA; SHA-256 của `coco/test.json` là
`38cad06f9b0c2960d4c4049f0ebd0de71f8bcefbef472022af10acc0031a9950`
và của `coco/val.json` là
`e3ccd276014eadd148030941675efeaf06db1c1ad8deddcd80747d40ec8b08e2`.
Checkpoint YOLOv8s có SHA-256
`0c112880f3ee2f90d645d129b9c80e53af93479f61f2ea57f77a1b8459b41f89`;
checkpoint TFLite có SHA-256
`63738ac0f4e006c1e0ec3aab341a624c64cf5eaf9790cded56cc3d329ff31ad0`.
Cả hai khớp cấu hình đã khóa.

VR-TSD v2 có 8.078 ảnh, trong đó 1.151 ảnh test, theo [trang phiên bản](https://universe.roboflow.com/vietnam-traffic-sign-recognition-benchmark/vr-tsd/dataset/2).
Đường dẫn tải YOLOv8 công khai trả HTTP 403 và trang yêu cầu thử thách Cloudflare
trong môi trường này; chưa chứng minh bộ không thể tải bằng cách khác.

Đã tải đủ 1.026 cặp ảnh và nhãn của `test_dataset` Charles tại commit
`1bc2c306135dfcbcf62ee435ae7794f9d50161ce`, đối chiếu SHA-1 blob Git từng tệp.
Cả 1.026 nhãn đều có lớp 3 và 14; 144 nhãn còn có lớp 0, tổng 2.196 box.
Hai ảnh [11002](https://github.com/CharlesMld/vietnam_traffic_signs_dataset/blob/1bc2c306135dfcbcf62ee435ae7794f9d50161ce/test_dataset/images/11002.jpg)
và [11500](https://github.com/CharlesMld/vietnam_traffic_signs_dataset/blob/1bc2c306135dfcbcf62ee435ae7794f9d50161ce/test_dataset/images/11500.jpg)
là các biến đổi của cùng cảnh; không thể coi chúng là các quan sát độc lập.
Mẫu ngẫu nhiên 20 ảnh từ `data` (seed 1729) có các biến thể cùng cảnh, gồm
6976, 6988, 7668, 7694; ảnh
[6976](https://github.com/CharlesMld/vietnam_traffic_signs_dataset/blob/1bc2c306135dfcbcf62ee435ae7794f9d50161ce/data/images/6976.jpg)
có biển cảnh báo không có box trong
[nhãn](https://github.com/CharlesMld/vietnam_traffic_signs_dataset/blob/1bc2c306135dfcbcf62ee435ae7794f9d50161ce/data/labels/6976.txt).
Loại bộ này khỏi lượt chấm vì thiếu box làm sai lệch số FP; chưa thể xác nhận
phần `data` còn lại có đủ cảnh độc lập và nhãn đầy đủ.

## Giao thức Zalo 2020

Bản [Hugging Face](https://huggingface.co/datasets/vtdung23/zalo-traffic-2020)
được ghim tại commit `d7f74bd49d9077722c0ad72c1a98f6d307ea352f`.
Bản này có 4.500 ảnh có nhãn, 11.000 box thuộc bảy nhóm và 586 ảnh test không
có nhãn; số box khác thống kê 10.892 của Dataset Ninja, nên không gộp hai bản. Chỉ chọn ngẫu nhiên 1.000 ảnh trong 4.500 ảnh có nhãn, seed 1729 (Python 3.10.12);
chúng được dùng **chỉ để đánh giá**. Giấy phép dữ liệu chưa rõ; không đưa ảnh
hay GT Zalo vào repo. Danh sách chọn và kết quả lọc nằm trong
[zalo-images.csv](zalo-images.csv).

Đối chiếu SHA-256 và dHash 16×16 sau cắt viền đen với toàn bộ 9.978 ảnh
VN82 và 1.170 ảnh VNTS hiện có. Đánh gần trùng khi khoảng cách Hamming ≤ 60,
hoặc ≤ 80 và tương quan ảnh xám thu nhỏ ≥ 0,88: 184 ảnh trùng SHA-256 với VNTS, 82 ảnh khác bị coi là gần trùng; loại
tổng 266/1.000 ảnh. Còn 734 ảnh và 1.661 box, thuộc 38 `street_id`;
1.301 box có diện tích gốc nhỏ hơn 32² pixel. Đây là
phép lọc theo ảnh, không bảo đảm đã tìm được mọi ảnh trùng hay mọi quan hệ
giữa các cảnh; bản VNTS tham chiếu chưa được chứng minh đầy đủ.

Đánh giá có hai mức: gộp mọi lớp thành một lớp biển báo, và ánh xạ các mã
Signa có nghĩa rõ ràng sang bảy nhóm Zalo theo [CSV](signa-to-zalo.csv).
Những mã không ánh xạ chắc chắn được bỏ khỏi dự đoán theo nhóm; box VN82
không ánh xạ được đánh `iscrowd` cho từng nhóm để tránh phạt nhầm. Đối chiếu
2.022 box VN82 ánh xạ được với GT v1.1 cho kết quả khớp từng ảnh, nhóm và tọa
độ làm tròn bốn chữ số. GT VN82 được dựng lại từ box nguồn, gồm cả box đã bị loại khỏi GT v1.1, còn đèn tín
hiệu đánh bỏ qua ở mức không phân lớp. Cả hai tập dùng cùng phép chiếu,
ngưỡng xuất 0,001, NMS IoU 0,7, `max_det=300`, ngưỡng vận hành khóa
0,31058818101882935 cho YOLOv8s và 0,05004703998565674 cho TFLite.
COCO AP dùng `maxDets=100` như bộ đánh giá chung. Sau khi gộp lớp, không chạy thêm NMS; các box trùng giữa lớp nguồn vẫn có thể
bị tính là dự đoán thừa ở cả hai tập.

GT của Zalo chỉ có bảy nhóm, nên biển ngoài phạm vi gán nhãn có thể làm tăng
FP, đặc biệt ở mức không phân lớp. Số liệu theo nhóm không đo phân biệt các
mã QCVN trong cùng nhóm. Kích thước gốc Zalo 1622×626 và VN82 640×640 khác
nhau, vì vậy AP theo kích thước pixel không có cùng ý nghĩa vật lý. Không
tính bootstrap theo ảnh: nhiều ảnh cùng `street_id`, nên các ảnh không thể coi
là các quan sát độc lập.

## Dựng lại

Chạy các script trong thư mục này với extra `data,eval` của `ai/`. Trước khi
chạy, dựng VN82 v1.1 và chuẩn bị VN82 Colab cùng bản VNTS đã kiểm kê như trên;
đặt mọi dữ liệu và tệp tạm trên ổ DATA. `download_zalo.py` nhận JSON metadata
từ API Hugging Face của revision đã ghim và chọn đúng 1.000 ảnh với seed 1729.
`filter_duplicates.py` lập cache hash ảnh tham chiếu, so SHA-256 và dHash, rồi
xuất CSV; `prepare_zalo.py` dùng CSV đó dựng GT tạm và bảng ánh xạ nhóm.

`predict_zalo.py` dùng `ultralytics==8.3.203` cho PyTorch và runner
`ai_edge_litert==1.2.0` qua `scripts/export_tflite.py` cho TFLite. Hai
checkpoint và ngưỡng được xác định ở cấu hình test đã khóa, không dùng Zalo
để chọn ngưỡng. `evaluate_zalo.py` dùng `coco_ap` và `match` từ
`signa_ai.evaluate` để chấm các phép chiếu; không thể gọi trực tiếp CLI gốc
vì bảy nhóm Zalo không phải mã trong `labels.yaml`. Dự đoán VN82 dùng lại bản
đã công bố trong các lượt test tương ứng.

Môi trường suy luận cục bộ dùng Python 3.11.18, Torch 2.8.0+cpu,
Ultralytics 8.3.203, NumPy 2.4.6, Pillow 13.0.0 và OpenCV 5.1.0. Bộ chấm
dùng Python 3.12.15, NumPy 2.5.5 và pycocotools 2.0.11. Kiểm tra
30 ảnh đầu của test VN82 bằng runner TFLite hiện tại cho cùng AP@0.5
(0,88088), AP@0.5:0.95 (0,69007) và recall (0,88571) với dự đoán test đã
lưu ở mức không phân lớp. Đây là kiểm tra mẫu, không thay thế tái tạo toàn bộ
lượt test trên runtime gốc. Kiểm tra tương tự 10 ảnh đầu bằng YOLOv8s
cũng cho cùng AP@0.5 (1,0), AP@0.5:0.95 (0,74048) và recall (1,0).

## Kết quả

Các giá trị là phần trăm; AP theo nhóm là trung bình trên bảy nhóm.

| Mô hình | Mức | Tập | mAP@0.5 | mAP@0.5:0.95 | Precision | Recall | Recall biển cấm |
| --- | --- | --- | ---: | ---: | ---: | ---: | ---: |
| YOLOv8s 960-syn | Không phân lớp | VN82 test | 94,94 | 77,26 | 92,06 | 91,89 | — |
| YOLOv8s 960-syn | Không phân lớp | Zalo đã lọc | 28,90 | 18,83 | 90,00 | 16,26 | — |
| YOLOv8s 960-syn | Bảy nhóm | VN82 test | 91,60 | 74,20 | 90,94 | 89,86 | 87,61 |
| YOLOv8s 960-syn | Bảy nhóm | Zalo đã lọc | 18,77 | 13,04 | 91,12 | 14,21 | 16,82 |
| YOLOv8n-syn TFLite | Không phân lớp | VN82 test | 94,00 | 73,10 | 79,37 | 94,89 | — |
| YOLOv8n-syn TFLite | Không phân lớp | Zalo đã lọc | 22,75 | 13,38 | 48,09 | 24,98 | — |
| YOLOv8n-syn TFLite | Bảy nhóm | VN82 test | 87,88 | 66,75 | 79,17 | 91,54 | 88,41 |
| YOLOv8n-syn TFLite | Bảy nhóm | Zalo đã lọc | 13,75 | 8,49 | 49,22 | 18,96 | 17,80 |

AP@0.5:0.95 theo diện tích box gốc; không so kích thước pixel như một độ khó tương đương vì hai tập khác kích thước ảnh.

| Mô hình | Mức | Tập | Nhỏ | Vừa | Lớn |
| --- | --- | --- | ---: | ---: | ---: |
| YOLOv8s 960-syn | Không phân lớp | VN82 test | 67,12 | 81,49 | 82,69 |
| YOLOv8s 960-syn | Không phân lớp | Zalo đã lọc | 10,03 | 51,60 | 52,36 |
| YOLOv8s 960-syn | Bảy nhóm | VN82 test | 66,17 | 81,50 | 82,95 |
| YOLOv8s 960-syn | Bảy nhóm | Zalo đã lọc | 5,99 | 36,15 | 50,95 |
| YOLOv8n-syn TFLite | Không phân lớp | VN82 test | 61,10 | 79,09 | 78,55 |
| YOLOv8n-syn TFLite | Không phân lớp | Zalo đã lọc | 5,08 | 43,45 | 49,61 |
| YOLOv8n-syn TFLite | Bảy nhóm | VN82 test | 55,90 | 76,72 | 80,63 |
| YOLOv8n-syn TFLite | Bảy nhóm | Zalo đã lọc | 2,76 | 29,66 | 38,29 |

AP@0.5:0.95 theo nhóm, sắp theo mức giảm của YOLOv8s; chênh lệch tính bằng điểm phần trăm. Các nhóm là tập hợp mã, không phải kết quả theo mã QCVN.

| Nhóm | Box VN82/Zalo | YOLOv8s VN82 | YOLOv8s Zalo | Δ | TFLite VN82 | TFLite Zalo | Δ |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Cấm ngược chiều | 84/224 | 76,18 | 2,28 | -73,91 | 63,84 | 3,54 | -60,30 |
| Giới hạn tốc độ | 251/112 | 75,51 | 8,66 | -66,85 | 64,06 | 3,26 | -60,80 |
| Hiệu lệnh | 121/165 | 70,99 | 6,74 | -64,25 | 60,33 | 5,60 | -54,73 |
| Cấm còn lại | 240/289 | 72,13 | 10,64 | -61,49 | 65,72 | 6,86 | -58,86 |
| Nguy hiểm | 779/378 | 78,69 | 18,92 | -59,77 | 75,48 | 12,56 | -62,92 |
| Cấm rẽ | 195/81 | 70,02 | 14,74 | -55,27 | 66,65 | 7,48 | -59,17 |
| Cấm dừng và đỗ | 352/412 | 75,89 | 29,33 | -46,56 | 71,17 | 20,12 | -51,05 |

Năm dòng đầu là năm nhóm giảm nhiều nhất theo YOLOv8s. Số liệu từng phép đo có trong các tệp `*-metrics.json`; dự đoán Zalo được lưu nén cạnh tài liệu.

Dự đoán đã nén: [YOLOv8s](yolov8s-zalo-predictions.json.gz) và
[TFLite](tflite-zalo-predictions.json.gz); hash và cấu hình nguồn nằm trong
[provenance.json](provenance.json).

## Nhận xét

Cả hai checkpoint đạt AP trên mẫu Zalo thấp hơn nhiều so với VN82 ở cả hai
phép chiếu; recall tại ngưỡng khóa cũng giảm rõ rệt. Mẫu có nhiều biển nhỏ,
chỉ 38 `street_id`, và hai nguồn có chính sách nhãn khác nhau, nên không thể
quy toàn bộ chênh lệch cho riêng việc đổi nguồn ảnh. Kết quả bảy nhóm không
chứng minh khả năng phân biệt mã QCVN cụ thể hoặc hiệu năng trên mọi tuyến
đường thực tế. Giấy phép Zalo chưa rõ và bản VNTS tham chiếu chưa được chứng
minh đầy đủ; cần giữ các giới hạn đó khi sử dụng kết quả.
