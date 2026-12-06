# Mapillary v1

Tập ảnh đường phố Việt Nam dùng để đánh giá bổ sung AI-03 ngoài VN82. Toàn bộ
ảnh thuộc `test`, giữ nguyên nhóm chuỗi ảnh, không dùng để huấn luyện, chọn
ngưỡng hay hiệu chỉnh. Phép đo FPS và nghiệm thu recall sau tracker
(NFR-01, NFR-06) cần video có GPS do nhóm tự quay theo
[§4 · Video thực địa](../../../docs/05-du-lieu.md#4-video-thực-địa).

## Nguồn và ghi công

Ảnh có GPS từ [Mapillary Graph API v4](https://www.mapillary.com/developer/api-documentation/).
Ảnh Mapillary được chia sẻ theo
[CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). Khi chia sẻ
ảnh hoặc ảnh đã sửa, ghi công người chụp, dẫn về ảnh gốc và giấy phép, nêu
thay đổi đã thực hiện. Chia sẻ ảnh đã sửa theo cùng giấy phép. Dùng
`image_id` và `creator` trong manifest để tạo ghi công theo mẫu
“Ảnh Mapillary `<image_id>` của `<creator>`, CC BY-SA 4.0”. Trang ảnh là
`https://www.mapillary.com/app/?pKey=<image_id>`. Trang tác giả là
`https://www.mapillary.com/app/user/<creator>`. Xem
[hướng dẫn ghi công](https://help.mapillary.com/hc/en-us/articles/115001770409-CC-BY-SA-license-for-open-data)
và [điều khoản Mapillary](https://www.mapillary.com/terms).

Mapillary tự động làm mờ mặt người và biển số xe. Khi phát hiện chỗ sót,
đề nghị làm mờ bằng Blur Editor và kiểm tra ảnh trước khi đưa vào bản chia sẻ.
Khi Mapillary thay ảnh đã làm mờ, `restore` sẽ báo nếu nội dung khác hash
trong manifest. [Chính sách làm mờ](https://help.mapillary.com/hc/en-us/articles/115001663705-Blurring-images-on-Mapillary)

## Kiểm kê và dựng tập

Chạy từ `ai/`. Token đọc từ `~/.config/signa/mapillary-token`. Script ghi
ảnh, phản hồi kiểm kê và nhãn vào `~/signa-cache/mapillary-v1/`. Repo lưu
manifest CSV, bảng ánh xạ, script và tài liệu.

```sh
uv venv --python 3.11 .venv-mapillary
uv pip install --python .venv-mapillary/bin/python -e '.[mapillary,eval]'
.venv-mapillary/bin/python -m scripts.mapillary_dataset coverage
```

- `coverage` chia ô truy vấn ảnh không toàn cảnh, lọc điểm GPS theo ranh giới
  nội đô và khử trùng theo ID. Quận dùng ranh giới lịch sử ADM2 của
  [geoBoundaries](https://www.geoboundaries.org/) để giữ vùng lấy mẫu ổn định.
- Thống kê từng thành phố gồm số ảnh không toàn cảnh, chuỗi, người chụp, phân
  bố ngày/đêm và số ảnh có phát hiện biển theo bốn tiền tố
  `regulatory--`, `warning--`, `information--`, `complementary--`. Ảnh dùng
  được phải có metadata cần thiết và ít nhất một polygon chuyển được thành box
  cao từ 10 px. Số JPEG thực sự tải được xác nhận ở bước `build`.
- Dừng sau kiểm kê nếu Hà Nội có dưới 200 ảnh dùng được. Thêm TP.HCM nếu
  Hà Nội đạt ngưỡng nhưng chưa chọn đủ 500 ảnh theo giới hạn lấy mẫu.
  Chỉ tải ảnh khi đã chọn được ít nhất 200 ảnh từ 20 chuỗi.
  Chọn tối đa 25 ảnh mỗi chuỗi, cân bằng số ảnh theo quận trong giới hạn
  nguồn và dùng seed 0. Ảnh có biển do Mapillary phát hiện được lấy mẫu ưu tiên,
  nên chỉ số không đại diện cho toàn bộ luồng camera, nhất là cảnh không biển.
- `captured_at` lưu UTC. Ngày là 06:00 đến trước 18:00 giờ Việt Nam
  (UTC+07:00), đêm là phần còn lại. Đây là thẻ theo giờ chụp. Thời tiết
  ghi `null`. `build` sinh `ai/data/manifests/mapillary-v1.csv`, gồm GPS,
  hướng la bàn nếu có, kích thước JPEG, tác giả và SHA-256 từng ảnh.
  Bước tải bỏ các ảnh trùng SHA-256 trong mẫu hoặc với manifest VN82 v1.1.
- `build` và `restore` in `free -m` và `df -h /` trước khi tải, giữ ít
  nhất 3 GB trống. Khi đã có manifest, chạy
  `.venv-mapillary/bin/python -m scripts.mapillary_dataset restore` để lấy
  lại ảnh theo ID và kiểm SHA-256 trước khi lưu.

Sau khi kiểm kê đạt ngưỡng trên, chạy
`.venv-mapillary/bin/python -m scripts.mapillary_dataset build`.
Khi đã lưu danh sách ứng viên đủ điều kiện vào một JSON có khóa
`candidates`, có thể dựng từ snapshot đó bằng `build --candidate-snapshot <tệp>`.

Kết quả kiểm kê ở `coverage-hanoi.json` và, nếu cần, `coverage-hcm.json`
trong cache. `prelabels/` chứa `coco.json`, nhãn YOLO tại `labels/`,
`review.csv` và `stats.json`. Bảng
[ánh xạ Mapillary → Signa](mapillary-to-signa.csv) ưu tiên tên chính xác
rồi chọn tiền tố khớp dài nhất. Lớp mơ hồ, polygon lỗi hoặc box cao dưới
10 px được đưa vào bảng rà. Tỉ lệ cần người xem là số phát hiện có
`needs_review=true` chia tổng số phát hiện trong `review.csv`.
Toàn bộ nhãn trước đến từ detections của Mapillary.

### Phạm vi kiểm kê khi tạo v1

Khảo sát Hà Nội xác minh 950 ảnh đủ điều kiện trước khi tải mẫu. Danh sách
ứng viên kết hợp ảnh liên kết với map feature biển báo qua 58 ô truy vấn
và ảnh chọn ngẫu nhiên có seed 0 trong bốn ô tại Bắc Từ Liêm, Hà Đông,
Long Biên và Nam Từ Liêm. Mỗi ô khảo sát metadata lấy điểm đại diện trong
quận ±0,0075° và cắt theo ranh giới quận. Mọi ứng viên đều có phát hiện
Mapillary với polygon dùng được.

Bốn ô đã kiểm kê có 83.260 ảnh không toàn cảnh, 627 chuỗi và 16 người
chụp. Kiểm tra detections trên 1.300 ảnh mỗi ô, tổng 5.200 ảnh, xác nhận
629 ảnh có biển và đủ điều kiện. Các số này thuộc phạm vi khảo sát, trong
khi 950 là số ứng viên đã xác minh từ hai cách tìm ảnh.

[Manifest v1](../manifests/mapillary-v1.csv) chốt 500 ảnh của 12 người
chụp ở 12 quận, gồm 322 chuỗi. Chuỗi có nhiều ảnh nhất đóng góp 16 ảnh.
Có 412 ảnh ngày và 88 ảnh đêm. Nhãn trước xuất được 729 box. Trong 829
phát hiện gốc, 655 phát hiện (79,01%) có cờ cần người rà. Cần hoàn tất
gán nhãn và QC trước khi chấm chính thức.

## Gán nhãn và QC

Dùng X-AnyLabeling bản CPU trên máy có giao diện đồ họa, chạy cục bộ bằng
venv riêng. Chỉ dùng chức năng vẽ và sửa box thủ công.
[Hướng dẫn công cụ](https://xanylabeling.com/docs/x-anylabeling/user_guide)

```sh
.venv-mapillary/bin/python -m scripts.mapillary_dataset prepare-labeling
uv venv --python 3.12 "$HOME/.local/state/signa-mapillary-labeling"
uv pip install --python "$HOME/.local/state/signa-mapillary-labeling/bin/python" \
  'x-anylabeling-cvhub[cpu]==4.3.4'
export MAPILLARY="$HOME/signa-cache/mapillary-v1"
export XANY="$HOME/.local/state/signa-mapillary-labeling/bin/xanylabeling"
L="$MAPILLARY/labeling"
"$XANY" --filename "$L/images" --output "$L/primary" --nodata --no-auto-update-check \
  --labels "$L/primary/classes.txt" --validatelabel exact
```

1. Với 90% ảnh ở `images`, nhập nhãn từ `primary` bằng **Import
   Annotations → YOLO → Detection**, chọn `primary/classes.txt` làm danh mục.
   Rà mọi ảnh gốc để sửa mã và box, xóa box sai và thêm biển phát hiện thiếu.
   Đối chiếu dòng theo ID ảnh trong `prelabels/review.csv`.
2. Hai người gán từ đầu trên cùng 10% ảnh chọn bằng seed 0 tại `qc-images`.
   Mỗi người mở ảnh và lưu sang thư mục riêng. Giữ kín nhãn trước và nhãn của
   người còn lại đến khi cả hai đã chốt. Chạy lệnh dưới với `qc-a` cho người
   thứ nhất và đổi thành `qc-b` cho người thứ hai.

   ```sh
   "$XANY" --filename "$L/qc-images" --output "$L/qc-a" --nodata --no-auto-update-check \
     --labels "$L/qc-a/classes.txt" --validatelabel exact
   ```

3. Vẽ box ôm mép biển và viền, bỏ cột. Mỗi biển cùng cột có box riêng. Phóng
   to để xem biển nhỏ, lấy chiều cao tối thiểu 10 px trên ảnh gốc. Biển bị che
   vẫn gán mã nếu còn nhận diện được, hoặc chọn `other_<nhóm>` nếu chỉ xác định
   được nhóm. Ghi thẻ `occluded` và các thuộc tính quan sát được theo
   [quy tắc gán nhãn](../../../docs/05-du-lieu.md#3-hướng-dẫn-gán-nhãn) trong
   hồ sơ QC theo ID ảnh và box. Ghi box biển phụ với lớp `S` riêng trong hồ sơ
   QC vì danh mục mô hình v1 chưa có lớp này. Bỏ mặt sau, biển lệch quá 60°
   và biển xuất hiện trên quảng cáo, xe hoặc ảnh phản chiếu.
4. Ghép box một-một trên mỗi ảnh QC. Yêu cầu ít nhất 95% box có cùng mã và
   IoU ≥ 0,8, tính cả box thiếu/thừa là bất đồng. Hai người cùng đối chiếu
   ảnh gốc và danh mục để thống nhất các bất đồng. Người thứ ba phân xử khi
   vẫn còn khác ý. Ghi cách giải quyết và quy tắc mới nếu có. Nếu dưới
   ngưỡng, sửa hướng dẫn và rà lại lô liên quan trước khi chốt.
5. Xuất **Export Annotations → YOLO → Detection**, dùng đúng `classes.txt`
   theo thứ tự Signa v1. Tập hợp nhãn đã rà từ 90% ảnh và nhãn đã thống nhất
   của 10% QC vào `$L/verified`. Lưu một `<image_id>.txt` cho mỗi ảnh và
   `classes.txt` gốc. Ảnh đã rà nhưng không có lớp Signa có tệp nhãn rỗng.
   Giữ riêng nhật ký QC và bản gán độc lập để truy lại.

Với 500 ảnh, dự trù **22–34 giờ-người**. Cụ thể, 450 ảnh rà nhãn trước
× 2–3 phút, 50 ảnh × 2 người gán độc lập × 3–4 phút, và 2–4 giờ giải
quyết bất đồng, đối chiếu đủ tệp và xuất nhãn.

## Chấm CPU với ngưỡng khóa trên val

Trọng số [models-v1.1](https://github.com/hana200804/DA/releases/tag/models-v1.1)
đọc từ `~/.local/state/signa-full-local/`. Script so SHA-256 của trọng số
với thẻ mô hình và SHA-256 của ảnh với manifest. AP dùng các dự đoán ở sàn
điểm của bộ chấm. Precision, recall và F1 dùng ngưỡng đã khóa trên val.

| Tên trong lệnh | Cấu hình | Ngưỡng val |
| --- | --- | --- |
| `yolov5s` | YOLOv5s 640 | 0.4176335334777832 |
| `yolov8s-960-syn` | YOLOv8s 960-syn | 0.31058818101882935 |
| `detr-r50` | DETR-R50 640 | 0.706530917812261 |
| `yolov8n-tflite` | YOLOv8n TFLite 640 FP16 syn | 0.05004703998565674 |

Chuẩn bị hai môi trường CPU từ `ai/` hoặc dùng môi trường đã cài tương ứng.
Chạy từng tiến trình với số luồng mặc định là 2. Môi trường server dùng
`ultralytics==8.4.201` cho checkout YOLOv5 gốc. Có thể trỏ
`SIGNA_YOLOV5_REPO` tới checkout khác cùng commit ghi trong
[hướng dẫn dịch vụ](../../README.md#chạy-dịch-vụ-nhận-diện).

```sh
uv venv --python 3.11 .venv-mapillary-server
uv pip install --python .venv-mapillary-server/bin/python \
  --index https://download.pytorch.org/whl/cpu torch torchvision
uv pip install --python .venv-mapillary-server/bin/python -e '.[serve-all,eval]'

uv venv --python 3.11 .venv-mapillary-tflite
uv pip install --python .venv-mapillary-tflite/bin/python -e '.[data,eval]' \
  'ai-edge-litert==2.4.1'
```

Chạy thử duy nhất 10 ảnh với nhãn trước. Thêm `--smoke` vào lệnh chạy mỗi
mô hình và đặt `--gt "$MAPILLARY/prelabels/coco.json"`. Chế độ này chỉ thông
báo pipeline chạy xong, không xuất điểm hay dự đoán.

Khi nhãn đã qua QC, chạy từ `ai/` với các môi trường đã chuẩn bị:

```sh
export MAPILLARY="$HOME/signa-cache/mapillary-v1"
L="$MAPILLARY/labeling"
.venv-mapillary/bin/python -m scripts.mapillary_dataset export-verified \
  --yolo "$L/verified" --out "$MAPILLARY/ground-truth.json"

for model in yolov5s yolov8s-960-syn detr-r50; do
  .venv-mapillary-server/bin/python -m scripts.evaluate_mapillary \
    --model "$model" --gt "$MAPILLARY/ground-truth.json" || break
done
.venv-mapillary-tflite/bin/python -m scripts.evaluate_mapillary \
  --model yolov8n-tflite --gt "$MAPILLARY/ground-truth.json"
```

Bộ chấm `signa_ai.evaluate` ghi `metrics.json`, `predictions.json` và
`config.json` vào `evaluation/<model>/` trong cache. Khi đọc kết quả, báo
số box theo lớp và số ảnh theo ngày/đêm cùng với chỉ số.
