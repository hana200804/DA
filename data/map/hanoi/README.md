# Nạp biển Hà Nội lên VPS

[signs.csv](signs.csv) chứa 44 biển đã được chọn và đối chiếu ảnh Mapillary,
với ngày xác minh theo từng dòng. Bộ dữ liệu này đã được nhập vào backend
local trước khi gom thư mục. Trạng thái hiện tại trên đường cần kiểm tra lại
khi sử dụng.

## Các tệp đưa lên Git

```text
data/map/hanoi/
  .gitignore
  README.md
  signs.csv
scripts/import-map-signs.ps1
```

CSV giữ mã biển, tọa độ WGS84, ID nguồn `mapillary:…`, URL ảnh đối chiếu và
ngày xác minh. Ảnh, tile và công cụ rà soát cũ đã được dọn khỏi thư mục.
Nhật ký `.import-journal/` riêng theo môi trường được bỏ qua bởi Git.

Nguồn đối chiếu là Mapillary; giữ nguyên `sourceId` và `evidenceUrl` khi
chia sẻ CSV. Thư mục không kèm ảnh nguồn hoặc xác nhận quyền cấp phép lại
dữ liệu. Công bố dữ liệu tuân theo điều khoản nguồn và quyết định của nhóm
về [dữ liệu Q3](../../../docs/02-dac-ta-yeu-cau.md#11-vấn-đề-cần-làm-rõ).

## Nạp dữ liệu

Backend đích cần chạy, có danh mục biển và tài khoản có quyền `sign:edit`.
Dùng PowerShell 7.2 trở lên từ máy cá nhân để nạp qua HTTPS tới VPS;
không cần cài PowerShell trên VPS. Chạy từ gốc repo:

```powershell
$signaApi = 'https://signa.example.com/api/v1/' # Thay bằng tên miền VPS

# Kiểm tra CSV với danh mục backend, chưa tạo biển
./scripts/import-map-signs.ps1 -ApiBaseUrl $signaApi

# Nhập dữ liệu, script hỏi email và mật khẩu của backend đích
./scripts/import-map-signs.ps1 -ApiBaseUrl $signaApi -Apply
```

Mặc định script lấy `data/map/hanoi/signs.csv` theo vị trí script.
Dùng bộ khác bằng `-CsvPath <duong-dan.csv>`.
Nếu chạy trên VPS có PowerShell, có thể dùng URL loopback
`http://127.0.0.1:8080/api/v1/` nếu gateway được mở tại cổng đó.

Script gọi `POST /api/v1/admin/signs` để tạo biển đã duyệt. Chỉ mã biển và
tọa độ được gửi vào API; nguồn, URL ảnh và ngày xác minh giữ trong CSV.
Sau nhập, kiểm tra vị trí và mã trên web quản trị và bản đồ Android.

## Chạy lại và đổi môi trường

- Giữ `.import-journal/` trên máy đã chạy nhập. Script dùng URL API và ID
  nguồn để bỏ qua các dòng đã tạo thành công trên cùng đích.
- Nhật ký của 44 biển đã nhập local được giữ trong `.import-journal/`.
  Các nhật ký này không được push.
- Chỉ chạy một phiên nhập cho mỗi đích; giữ nguyên URL API giữa các lần
  chạy. Nếu đổi máy, chuyển nhật ký đúng môi trường hoặc đối chiếu trước
  khi chạy lại; API chưa chống trùng theo `sourceId`.
- VPS có database mới: dùng URL VPS để nạp 44 biển. Nếu đã chuyển database
  local lên VPS, đối chiếu trước vì biển có thể đã tồn tại và URL mới
  không dùng nhật ký local để bỏ qua các dòng.
- Nếu yêu cầu tạo biển bị ngắt hoặc nhật ký có `id` rỗng, script dừng.
  Đối chiếu backend trước khi thử lại; cập nhật ID đã tạo vào nhật ký,
  hoặc chỉ xóa bản ghi đó sau khi xác nhận biển chưa được tạo.
- Database tạo lại nhưng dùng cùng URL: đối chiếu và lưu riêng nhật ký cũ
  trước khi nhập vì nhật ký vẫn ghi nhận các biển đã tạo.

## Cập nhật CSV

Mỗi dòng là một biển với `sourceId` ổn định, mã thuộc danh mục Signa,
vĩ độ trước kinh độ, URL HTTPS đối chiếu và ngày `yyyy-MM-dd`.
Script kiểm tra mã, tọa độ, ngày và trùng nguồn/mã–tọa độ trong CSV trước
khi nhập. Không dùng tọa độ chụp ảnh thay cho tọa độ biển.

Xem [hợp đồng API quản trị](../../../docs/07-api.md#8-quản-trị).
