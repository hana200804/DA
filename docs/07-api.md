# 07 · API

## Mục lục

1. [Quy ước chung](#1-quy-ước-chung)
2. [Định dạng lỗi](#2-định-dạng-lỗi)
3. [Tài khoản](#3-tài-khoản)
4. [Danh mục biển](#4-danh-mục-biển)
5. [Nhận diện](#5-nhận-diện)
6. [Biển, đề xuất, đánh giá, báo cáo](#6-biển-đề-xuất-đánh-giá-báo-cáo)
7. [Dịch vụ nhận diện nội bộ](#7-dịch-vụ-nhận-diện-nội-bộ)
8. [Quản trị](#8-quản-trị)
9. [Tài liệu OpenAPI](#9-tài-liệu-openapi)

## 1. Quy ước chung

| Hạng mục | Quy ước |
| --- | --- |
| Tiền tố | `/api/v1` |
| Định dạng | JSON UTF-8, tên trường `camelCase`; tải ảnh bằng `multipart/form-data` |
| Xác thực | `Authorization: Bearer <token>`; endpoint "Công khai" không cần |
| Phân quyền | Cột **Quyền** ghi mã quyền ([CSDL §4](06-co-so-du-lieu.md#4-người-dùng-và-phân-quyền)); "Đăng nhập" là mọi tài khoản |
| Thời gian | ISO-8601 UTC, ví dụ `2026-01-15T08:30:12.345Z` |
| Toạ độ | `{ "lat": 21.0285, "lng": 105.8048 }`, WGS84 |
| Vùng | `bbox=minLng,minLat,maxLng,maxLat` |
| Phân trang | `page` (từ 0), `size` (≤ 100); trả `{ items, page, size, total }` |
| Chống gửi trùng | `clientId` (UUID do client sinh) trong đề xuất |
| Khoá lạc quan | Thao tác quản trị trên biển gửi `version` đọc được lần trước |
| Truy vết | `X-Request-Id`, trả lại trong response và lỗi |

## 2. Định dạng lỗi

```json
{
  "code": "VALIDATION_ERROR",
  "message": "Dữ liệu không hợp lệ",
  "details": [
    { "field": "location.lat", "issue": "phải nằm trong [-90, 90]" }
  ],
  "requestId": "7f3c2a1e-…"
}
```

| HTTP | `code` | Khi nào |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | Dữ liệu đầu vào sai |
| 401 | `UNAUTHENTICATED` | Thiếu hoặc hết hạn phiên |
| 403 | `FORBIDDEN` | Không đủ quyền; tài khoản bị khoá |
| 404 | `NOT_FOUND` | Không có tài nguyên |
| 409 | `CONFLICT` | Trùng email, đã có báo cáo đang chờ |
| 409 | `SIGN_ALREADY_PROCESSED` | `version` không khớp: biển đã được người khác xử lý |
| 413 | `PAYLOAD_TOO_LARGE` | Ảnh > 10 MB |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | Không phải JPEG, PNG, WebP |
| 422 | `BUSINESS_RULE` | Vi phạm quy tắc nghiệp vụ, ví dụ `labelMapVersion` không hỗ trợ, đánh giá biển của chính mình |
| 429 | `RATE_LIMITED` | Vượt giới hạn tần suất; có header `Retry-After` |
| 500 | `INTERNAL_ERROR` | Lỗi không lường trước |
| 503 | `RECOGNITION_UNAVAILABLE` | Dịch vụ nhận diện quá tải hoặc không phản hồi |

## 3. Tài khoản

| Method | Đường dẫn | Quyền | Mô tả | FR |
| --- | --- | --- | --- | --- |
| POST | `/auth/register` | Công khai | Đăng ký, vai trò `USER` | FR-01 |
| POST | `/auth/login` | Công khai | Đăng nhập, trả token | FR-01, FR-30 |
| POST | `/auth/logout` | Đăng nhập | Thu hồi token hiện tại | FR-01 |
| POST | `/auth/password/forgot` | Công khai | Yêu cầu OTP qua email; trả `202` trong hạn mức | FR-13 |
| POST | `/auth/password/reset` | Công khai | Đặt lại mật khẩu bằng OTP | FR-13 |
| GET | `/me` | Đăng nhập | Thông tin tài khoản và danh sách quyền | FR-01 |
| PATCH | `/me` | Đăng nhập | Sửa tên hiển thị | FR-01 |
| PUT | `/me/password` | Đăng nhập | Đổi mật khẩu, thu hồi các phiên khác | FR-01 |

```http
POST /api/v1/auth/login
Content-Type: application/json

{ "email": "user@example.com", "password": "••••••••", "client": "MOBILE" }
```

```json
{
  "token": "q7Zr…",
  "expiresAt": "2026-03-14T08:30:12Z",
  "user": {
    "id": "4e0c…",
    "displayName": "Nguyễn Văn A",
    "role": "USER",
    "permissions": ["submission:create", "sign:rate", "report:create"]
  }
}
```

`GET /me` trả trực tiếp đối tượng `user` như trên, thêm trường `email`. Đối tượng này không được bọc trong `{ "user": … }`.

`client` là `MOBILE` hoặc `WEB`, quyết định thời hạn phiên. Web quản trị chỉ chấp nhận đăng nhập của tài khoản có `review:decide`. Trong 15 phút, đăng nhập cho phép tối đa 10 lần thử mật khẩu theo tài khoản và theo cặp tài khoản/IP, cùng 120 yêu cầu theo IP. Xác thực đúng mật khẩu xoá bộ đếm theo tài khoản và theo cặp.

Ràng buộc đầu vào: email được trim và chuyển chữ thường, ≤ 255 ký tự. Mật khẩu mới dài 8–72 ký tự và không quá 72 byte UTF-8, vì BCrypt chỉ dùng 72 byte đầu. `displayName` được trim, dài 1–100 ký tự.

| Endpoint | Thành công | Lỗi riêng |
| --- | --- | --- |
| `POST /auth/register` `{ email, password, displayName }` | `201`, thân như `GET /me` | `409 CONFLICT` khi email đã đăng ký; `429` khi quá 30 yêu cầu/IP hoặc 5 yêu cầu/email trong 15 phút |
| `POST /auth/login` | `200` | `401` cùng một thông điệp dù email có tồn tại hay không; `403` khi tài khoản `LOCKED` hoặc `WEB` thiếu `review:decide`, chỉ sau khi mật khẩu đúng; `429` kèm `Retry-After` |
| `POST /auth/logout` | `204` | |
| `POST /auth/password/forgot` `{ email }` | `202`, thân rỗng, bất kể email có tồn tại | `429 RATE_LIMITED` kèm `Retry-After` sau 3 yêu cầu theo cặp email/IP, 6 theo email hoặc 30 theo IP trong 15 phút |
| `POST /auth/password/reset` `{ email, code, newPassword }` | `204`; thu hồi mọi phiên | Cùng lỗi `422 BUSINESS_RULE` khi mã sai, hết hạn hoặc đã bị xoá sau 5 lần sai |
| `GET /me` | `200` | |
| `PATCH /me` `{ displayName }` | `200`, thân như `GET /me` | |
| `PUT /me/password` `{ currentPassword, newPassword }` | `204`; phiên đang dùng vẫn hợp lệ | `422 BUSINESS_RULE` khi sai mật khẩu hiện tại; `429` khi sai quá 10 lần trong 15 phút |

Đăng ký tạo tài khoản hoạt động ngay. Quên mật khẩu và gửi lại mã dùng cùng endpoint `/auth/password/forgot`. OTP chỉ gửi cho tài khoản `ACTIVE`. Mã gồm 6 chữ số, có hiệu lực 10 phút và thay thế mã trước đó. Gửi `code` dưới dạng chuỗi để giữ chữ số 0 ở đầu.

Token thiếu, sai hoặc đã thu hồi ở endpoint cần đăng nhập trả `401` kèm `WWW-Authenticate: Bearer`. Ở endpoint công khai, token như vậy bị bỏ qua và request được xử lý như khách. `expiresAt` tính tại lúc đăng nhập; mỗi lần dùng, phiên được gia hạn thêm một khoảng thời hạn đầy đủ.

## 4. Danh mục biển

| Method | Đường dẫn | Quyền | Mô tả | FR |
| --- | --- | --- | --- | --- |
| GET | `/sign-categories` | Công khai | Nhóm biển | FR-06, FR-08 |
| GET | `/sign-types` | Công khai | Toàn bộ loại biển đang dùng; hỗ trợ `If-None-Match` | FR-08 |
| GET | `/sign-types/{code}` | Công khai | Chi tiết một loại biển | FR-08 |

```json
{
  "labelMapVersion": 1,
  "items": [
    {
      "code": "P.127_50",
      "categoryCode": "PROHIBITORY",
      "name": "Tốc độ tối đa cho phép 50 km/h",
      "description": "Cấm các loại xe cơ giới chạy với tốc độ vượt quá 50 km/h…",
      "speedKmh": 50,
      "iconUrl": "/icons/P.127_50.png",
      "recognizable": true
    }
  ]
}
```

Ứng dụng tải danh mục một lần, lưu vào Room và chỉ tải lại khi ETag đổi.

Ba endpoint GET công khai của danh mục trả `Cache-Control: no-cache`. `GET /sign-types` trả thêm `ETag` mạnh (băm nội dung). Gửi `If-None-Match` khớp thì nhận `304` không có body. Danh sách chỉ gồm loại đang dùng. `labelMapVersion` là phiên bản danh mục nhãn lớn nhất trong các loại đó, `null` khi chưa nạp nhãn. `iconUrl` là `/icons/{icon_key}` hoặc `null`; `recognizable` là `true` khi loại có trong danh mục nhãn.

`GET /sign-types/{code}` trả một phần tử cùng dạng, `404 NOT_FOUND` nếu không có mã hoặc loại đã ngừng dùng.

`GET /sign-categories` trả `{ "items": [{ "code", "name", "description", "sortOrder" }] }`, sắp theo `sortOrder`.

## 5. Nhận diện

| Method | Đường dẫn | Quyền | Mô tả | FR |
| --- | --- | --- | --- | --- |
| GET | `/recognition/models` | Công khai | Mô hình có sẵn, mô hình mặc định, thẻ mô hình | FR-02, FR-37 |
| POST | `/recognition/detect` | Công khai, giới hạn tần suất | Nhận diện một ảnh | FR-02 |

`GET /api/v1/recognition/models` trả mã mô hình mặc định và các mô hình có thể
chọn. Dùng `modelName` làm giá trị part `model` khi gửi ảnh.

```json
{
  "defaultModel": "yolov8",
  "models": [
    {
      "modelName": "yolov8",
      "modelVersion": "yolov8s-v1.0",
      "labelMapVersion": 1,
      "modelCard": { "val": { "mAP50": 0.9 }, "test": { "mAP50": 0.88 } }
    }
  ]
}
```

`modelCard` chứa thẻ mô hình dưới dạng đối tượng JSON khi có dữ liệu.

```http
POST /api/v1/recognition/detect
Content-Type: multipart/form-data; boundary=…

image=<ảnh JPEG>
model=yolov8        # yolov5 | yolov8 | detr | bỏ trống = mặc định
```

```json
{
  "model": { "name": "yolov8", "version": "yolov8s-v1.0", "labelMapVersion": 1 },
  "image": { "width": 1280, "height": 960 },
  "inferenceMs": 142,
  "detections": [
    {
      "box": { "x": 812, "y": 233, "width": 64, "height": 66 },
      "signTypeCode": "P.123a",
      "confidence": 0.93,
      "name": "Cấm rẽ trái",
      "description": "Cấm các loại xe rẽ trái…",
      "iconUrl": "/icons/P.123a.png"
    }
  ]
}
```

Ứng dụng chuẩn hóa hướng ảnh trước khi tải lên. Với JPEG còn thẻ EXIF Orientation, backend dùng hướng hiển thị sau khi áp dụng thẻ. `image.width` và `image.height` là kích thước ảnh gốc theo hướng này, trước khi thu nhỏ để suy luận. Backend quy đổi box về cùng hệ tọa độ, với gốc ở góc trên trái. Ứng dụng dùng ảnh đã tải lên để cắt. Giới hạn là 10 yêu cầu/phút mỗi tài khoản, 30/phút mỗi IP cho khách và 60/phút mỗi IP tính chung.

Toạ độ box là số thực theo pixel. `name`, `description`, `iconUrl` là `null` khi danh mục chưa có thông tin. Lỗi riêng của endpoint:

| HTTP | `code` | Khi nào |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | Thiếu `image`, hoặc `model` không thuộc `yolov5`, `yolov8`, `detr` |
| 413 | `PAYLOAD_TOO_LARGE` | Ảnh lớn hơn 10 000 000 byte hoặc 25 triệu pixel |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | Nội dung không phải JPEG, PNG, WebP, dù đuôi file là gì |
| 429 | `RATE_LIMITED` | Vượt giới hạn; `Retry-After` là số giây tới cửa sổ sau |
| 503 | `RECOGNITION_UNAVAILABLE` | Dịch vụ nhận diện quá tải, lỗi hoặc không trả lời trong 5 giây; `Retry-After: 1` |

## 6. Biển, đề xuất, đánh giá, báo cáo

| Method | Đường dẫn | Quyền | Mô tả | FR |
| --- | --- | --- | --- | --- |
| GET | `/signs?bbox=&categories=&signTypeCodes=&zoom=` | Công khai | Biển `APPROVED`, `UNDER_REVIEW` trong vùng, hoặc điểm gộp | FR-05, FR-06, FR-08 |
| GET | `/signs/{id}` | Công khai | Chi tiết biển; kèm đánh giá của tôi nếu đã đăng nhập | FR-07 |
| PUT | `/signs/{id}/rating` | `sign:rate` | Đánh giá `CONFIRM` / `DENY` | FR-09 |
| POST | `/signs/{id}/reports` | `report:create` | Báo cáo biển sai, multipart nếu có ảnh | FR-10 |
| POST | `/submissions` | `submission:create` | Gửi một đề xuất | FR-04, FR-12 |
| GET | `/me/submissions` | Đăng nhập | Đề xuất của tôi | FR-11 |
| GET | `/me/reports` | Đăng nhập | Báo cáo của tôi và kết quả | FR-10 |
| GET | `/places/search?q=` | Công khai | Khung tìm địa điểm phía backend | FR-14 |

Chi tiết biển công khai áp dụng cùng trạng thái hiển thị như bản đồ. API trả `404` khi ID không tồn tại hoặc biển chưa công bố, đã bị từ chối hay đã gỡ.

### Tìm địa điểm

`GET /places/search` nhận `q` dài 2–100 ký tự sau khi bỏ khoảng trắng hai đầu. Thiếu `q` hoặc độ dài không hợp lệ trả `400 VALIDATION_ERROR`. Mỗi IP được tối đa 30 truy vấn hợp lệ trong một cửa sổ 60 giây. Khi vượt, API trả `429 RATE_LIMITED` kèm `Retry-After`.

`PlacesController` và `NoopPlaceSearch` là khung tích hợp phía backend. Với `signa.places.provider=none`, API trả `200` và `{ "items": [] }`. Hợp đồng khi có nhà cung cấp trả các mục dạng `{ name, location: { lat, lng } }`.

Ứng dụng Android thực hiện FR-14 bằng cách gọi trực tiếp VietMap Search để lấy gợi ý và tọa độ.

### Biển trong vùng

```http
GET /api/v1/signs?bbox=105.79,21.02,105.82,21.05&zoom=14&categories=PROHIBITORY
```

```json
{
  "mode": "SIGNS",
  "truncated": false,
  "items": [
    {
      "id": "c1a9…",
      "signTypeCode": "P.123a",
      "categoryCode": "PROHIBITORY",
      "location": { "lat": 21.0285, "lng": 105.8048 },
      "headingDeg": 92,
      "status": "APPROVED",
      "confidence": 0.91,
      "source": "FIELD"
    }
  ]
}
```

Mỗi biển trong `GET /signs` và các API chi tiết có `source` là `FIELD` hoặc
`OSM_DEMO`. `OSM_DEMO` là biển minh hoạ suy từ dữ liệu đường OpenStreetMap.

`bbox` bắt buộc và phải có cận dưới nhỏ hơn cận trên ở cả hai trục. Tách vùng
vắt qua kinh tuyến 180° thành hai truy vấn. `categories` và `signTypeCodes`
là hai danh sách tuỳ chọn, phân cách bằng dấu phẩy, mỗi danh sách tối đa 50
mã sau khi loại trùng. Nếu gửi cả hai, mỗi biển phải khớp cả nhóm lẫn mã.
Tham số không hợp lệ trả `400 VALIDATION_ERROR` với tên tham số trong
`details[].field`.

Ở zoom dưới 17, nếu còn hơn 500 biển sau khi lọc thì API trả `"mode": "CLUSTERS"`
theo ô lưới. Từ zoom 17, API trả `"mode": "SIGNS"` với tối đa 2.000 biển và
`truncated: true` nếu vùng còn biển ngoài danh sách. Thu hẹp vùng xem để
lấy các biển còn lại.

```json
{
  "mode": "CLUSTERS",
  "items": [{ "location": { "lat": 21.03, "lng": 105.8 }, "count": 501 }]
}
```

Ô lưới là hình vuông theo độ, cạnh `360 / 2^zoom / 8`, với `zoom` là số
nguyên từ 0 tới 22, mặc định 14. `location` là trung bình toạ độ các biển
trong ô. Tổng `count` bằng số biển khớp bộ lọc trong `bbox`.

`GET /signs/{id}` trả các trường của một mục `SIGNS`, thêm `confirmCount`,
`denyCount`, `updatedAt` và `coverCropUrl` (URL ký có hạn 10 phút hoặc
`null`). Khi đã đăng nhập, kết quả có thêm `myRating`. Tra tên và ảnh minh
họa chuẩn theo `signTypeCode` trong danh mục.

### Gửi đề xuất

Cửa sổ 60 giây cho phép tối đa 20 đề xuất/tài khoản và 60 đề xuất/IP.
Khi vượt, API trả `429 RATE_LIMITED` kèm `Retry-After`.

```http
POST /api/v1/submissions
Authorization: Bearer q7Zr…
Content-Type: multipart/form-data; boundary=…

metadata=<JSON bên dưới>
crop=<ảnh cắt JPEG, ≤ 200 KiB, ≤ 4096 px mỗi cạnh, ≤ 4 triệu pixel>
```

```json
{
  "clientId": "0b8f6d2e-d2c3-42a6-ad9b-8e2e79758f97",
  "signTypeCode": "P.123a",
  "confidence": 0.88,
  "location": { "lat": 21.0285, "lng": 105.8048 },
  "headingDeg": 92,
  "source": "CAMERA",
  "flags": [],
  "model": { "name": "yolov8n", "version": "yolov8n-v1.0", "labelMapVersion": 1 },
  "capturedAt": "2026-01-15T08:30:12.345Z"
}
```

`201` trả kết quả sau khi ảnh đã lưu và bản ghi đã commit.

```json
{ "id": "44bbdd61-f75b-4825-97a0-d3376ea5706f", "status": "RECEIVED" }
```

Gửi lại cùng `clientId` trong cùng tài khoản trả `200` với ID và trạng thái
hiện tại của đề xuất, kể cả khi hai yêu cầu đến đồng thời. Hàng đợi trên ứng
dụng gửi tuần tự từng đề xuất.

`metadata` là đối tượng JSON. Mã biển phải đang dùng và phiên bản danh mục trong `model.labelMapVersion` phải được hỗ trợ. Trường sai trả `400 VALIDATION_ERROR` kèm `details`, phiên bản chưa hỗ trợ trả `422 BUSINESS_RULE`. Ảnh được nhận dạng theo chữ ký JPEG. Ảnh quá 200 KiB trả `413 PAYLOAD_TOO_LARGE`, ảnh sai định dạng trả `415 UNSUPPORTED_MEDIA_TYPE`.

### Đề xuất của tôi

`GET /api/v1/me/submissions?page=0&size=20` chỉ trả đề xuất của tài khoản đang đăng nhập, theo `receivedAt` giảm dần. Kết quả theo phân trang ở §1. Mỗi mục gồm `id`, `signTypeCode`, `status` (`RECEIVED`, `GROUPED`, `ACCEPTED`, `REJECTED`), `rejectReason`, `signId`, `location`, `receivedAt` và `capturedAt`. `signId` và `rejectReason` có thể là `null`.

### Đánh giá và báo cáo

Cửa sổ 60 giây cho phép tối đa 30 đánh giá/tài khoản và 120 đánh giá/IP.
Báo cáo dùng chung hạn mức cho JSON và multipart, 10/tài khoản và 30/IP.
Khi vượt, API trả `429 RATE_LIMITED` kèm `Retry-After`.

```json
PUT /api/v1/signs/{id}/rating
{ "value": "DENY" }
```

```json
POST /api/v1/signs/{id}/reports
{ "reason": "WRONG_TYPE", "description": "Biển là cấm rẽ phải" }
```

`PUT /signs/{id}/rating` trả `204`. Người đã gửi đề xuất cho biển tự đánh giá nhận `422 BUSINESS_RULE`.
Chi tiết biển của người đã đăng nhập có `myRating` là `CONFIRM`, `DENY` hoặc `null`.
Sau lần duyệt, thành phần bằng chứng phản đối trong điểm chỉ lấy dữ liệu có thời điểm lớn hơn `reviewed_at`.
Xem [Thiết kế AI §6](04-thiet-ke-ai.md#sau-quyết-định-của-kiểm-duyệt-viên).

Báo cáo có ảnh dùng `multipart/form-data` với part `metadata` chứa cùng JSON và part `photo` chứa ảnh JPEG,
PNG hoặc WebP tối đa 5 MB, 4096 px mỗi cạnh và 8 triệu pixel. Tệp sai cấu trúc hoặc không giải mã được trả `415 UNSUPPORTED_MEDIA_TYPE`. `reason` nhận `NOT_EXIST`, `WRONG_TYPE`, `WRONG_LOCATION` hoặc `OTHER`.
Mô tả tối đa 1000 ký tự, bắt buộc khi chọn `OTHER`. Tạo thành công trả `201` với `{ id, status }`.
Cả hai thao tác trả `404` nếu biển chưa hiển thị hoặc đã gỡ. Báo cáo đang chờ trùng trả `409 CONFLICT`.

`GET /me/reports` phân trang theo báo cáo của người gọi. Mỗi mục có `id`, `signId`, `reason`,
`description`, `status`, `resolution`, `resolutionNote`, `createdAt`, `resolvedAt`,
`signTypeCode`, `signName`, `signVisible` và `photoUrl`.
Mã và tên phản ánh thông tin hiện tại của biển, kể cả khi biển đã bị gỡ. `signVisible` cho biết có thể mở chi tiết biển công khai.
`photoUrl` là URL ký 10 phút cho ảnh đính kèm còn trong thời hạn lưu giữ, hoặc `null` khi không có ảnh còn hiệu lực.
Phản hồi dùng `Cache-Control: no-store`.

## 7. Dịch vụ nhận diện nội bộ

Chỉ backend gọi, trong mạng nội bộ Docker, không qua nginx.

| Method | Đường dẫn | Mô tả |
| --- | --- | --- |
| POST | `/v1/detect` | Multipart bắt buộc có `image`. Các trường `model`, `conf`, `iou` là tuỳ chọn. Kết quả gồm `detections` theo mã biển, `inferenceMs` và thông tin phiên bản |
| GET | `/v1/models` | `defaultModel` (họ mô hình mặc định) và danh sách mô hình đã nạp kèm thẻ mô hình |
| GET | `/healthz` | `200` khi cả ba mô hình đã nạp xong |

`model` nhận `yolov5`, `yolov8`, `detr` hoặc `modelVersion` của mô hình đã nạp.
Bỏ trường này để dùng mô hình mặc định trong cấu hình dịch vụ. `/v1/models` trả giá trị đó
trong `defaultModel`, nên backend đọc từ đây thay vì cấu hình lại. DETR bỏ qua `iou`.
Nếu ảnh còn thẻ EXIF Orientation, dịch vụ xoay ảnh theo thẻ trước khi suy luận và box tính theo
pixel của ảnh đã xoay. Ảnh đã chuẩn hóa hướng như §5 không bị đổi.

**Mở rộng về hàng chờ.** Hàng chờ đầy hoặc hết hạn chờ slot trả `503` kèm
`Retry-After: 1`. Backend chuyển lỗi thành `503 RECOGNITION_UNAVAILABLE`.
Dịch vụ bỏ yêu cầu hết hạn trước khi giải mã ảnh. Mặc định `SIGNA_QUEUE_TIMEOUT_S` là
4 giây để dịch vụ có thời gian trả lỗi trước timeout 5 giây của backend. Hạn này chỉ tính
thời gian chờ slot. Xem [cấu hình dịch vụ](../ai/README.md#cách-dịch-vụ-xử-lý-ảnh).

## 8. Quản trị

### Phê duyệt và biển

| Method | Đường dẫn | Quyền | Mô tả | FR |
| --- | --- | --- | --- | --- |
| GET | `/admin/review-queue?status=&suggestion=&categories=&bbox=` | `review:decide` | Biển `PENDING` / `UNDER_REVIEW`, sắp theo gợi ý rồi điểm | FR-31 |
| GET | `/admin/signs/{id}` | `review:decide` | Chi tiết đầy đủ: đề xuất thành viên, URL ảnh cắt, phân bố mã, biển gần, `version` | FR-31 |
| POST | `/admin/signs/{id}/approve` | `review:decide` | Duyệt; tuỳ chọn đổi `signTypeCode`, `location` | FR-31 |
| POST | `/admin/signs/{id}/reject` | `review:decide` | Từ chối, bắt buộc `reason` | FR-31 |
| POST | `/admin/signs/{id}/keep` | `review:decide` | Giữ biển `UNDER_REVIEW`; tuỳ chọn sửa mã, vị trí, hướng trong cùng thao tác | FR-31 |
| POST | `/admin/signs` | `sign:edit` | Thêm biển trực tiếp | FR-33 |
| PATCH | `/admin/signs/{id}` | `sign:edit` | Sửa mã, vị trí, hướng | FR-33 |
| POST | `/admin/signs/{id}/remove` | `sign:edit` | Gỡ biển, bắt buộc `reason` | FR-33 |

```json
POST /api/v1/admin/signs/{id}/approve
{
  "version": 7,
  "signTypeCode": "P.123b",
  "location": { "lat": 21.02851, "lng": 105.80473 }
}
```

`version` lệch: `409 SIGN_ALREADY_PROCESSED`, web tải lại biển và báo cho kiểm duyệt viên.

Mọi thao tác trên một biển đã có đều gửi `version`. Bảng dưới liệt kê nội dung request của từng thao tác:

| Thao tác | Nội dung |
| --- | --- |
| `approve` | `version`; tuỳ chọn `signTypeCode`, `location` |
| `reject`, `remove` | `version`, `reason` (1–1000 ký tự) |
| `keep` | `version`; tuỳ chọn `signTypeCode`, `location`, `headingDeg`. Có thay đổi thì sửa và giữ trong một giao dịch, ghi lịch sử `EDITED` rồi `KEPT` |
| `PATCH /admin/signs/{id}` | `version` và ít nhất một trong `signTypeCode`, `location`, `headingDeg` (`null` để xoá hướng) |
| `POST /admin/signs` | `signTypeCode`, `location`, `headingDeg` (có thể `null`). Trả `201` với `{ id, version }` |

Các thao tác ghi khác trả `204`.

**Hàng đợi.** `GET /admin/review-queue` trả trang `{ items, page, size, total }`. Mỗi mục có dạng:

```json
{
  "id": "c1a9…",
  "signTypeCode": "P.123a",
  "signName": "Cấm rẽ trái",
  "categoryCode": "PROHIBITORY",
  "location": { "lat": 21.0285, "lng": 105.8048 },
  "headingDeg": 92,
  "status": "PENDING",
  "confidence": 0.82,
  "suggestion": "APPROVE",
  "distinctSubmitters": 2,
  "flags": [],
  "createdAt": "2026-01-15T08:30:12.345Z"
}
```

**Chi tiết.** `GET /admin/signs/{id}` gồm mọi trường của mục hàng đợi, thêm các trường sau:

```json
{
  "version": 7,
  "locationLocked": false,
  "relatedSignId": null,
  "coverCropUrl": "https://…(URL ký 10 phút)",
  "confirmCount": 0,
  "denyCount": 0,
  "codeWeights": { "P.123a": 1.8, "P.123b": 0.4 },
  "submissions": [
    {
      "id": "0b8f…",
      "signTypeCode": "P.123a",
      "confidence": 0.9,
      "weight": 0.9,
      "source": "CAMERA",
      "flags": [],
      "headingDeg": 92,
      "location": { "lat": 21.02851, "lng": 105.80479 },
      "receivedAt": "2026-01-15T08:30:13.002Z",
      "status": "GROUPED",
      "cropUrl": "https://…(URL ký 10 phút)"
    }
  ],
  "nearbySigns": [
    { "id": "77d2…", "signTypeCode": "P.123b", "location": { "lat": 21.0286, "lng": 105.8049 }, "status": "APPROVED" }
  ]
}
```

`flags` của biển có thể chứa `DIFFERS_FROM_APPROVED`; khi đó `relatedSignId` trỏ tới biển đã duyệt mà biển này khác mã. `nearbySigns` gồm các biển `APPROVED` và `UNDER_REVIEW` trong bán kính 50 m.

`GET /admin/review-queue` nhận `status` (`PENDING` hoặc `UNDER_REVIEW`, bỏ trống thì lấy cả hai), `suggestion`, `categories` (danh sách mã nhóm cách nhau bởi dấu phẩy), `bbox` (như `GET /signs`), `page` tính từ 0 và `size` mặc định 20, tối đa 100. Thứ tự là "Nên duyệt" trước, rồi `confidence` giảm dần, rồi `createdAt` tăng dần, cuối cùng theo `id`.

`POST /admin/signs` nhận `source` tùy chọn, mặc định `FIELD`. Hàng đợi, chi tiết và biển lân cận trả `source`.

`GET /admin/signs/{id}` trả biển ở mọi trạng thái, `404` nếu không có. `submissions` sắp theo `receivedAt` tăng dần, mỗi đề xuất có thêm `status`. `codeWeights` gồm cả mã có trọng số 0. `nearbySigns` không gồm chính biển đang xem, biển gần nhất đứng trước.

Trạng thái áp dụng của từng thao tác:

| Thao tác | Trạng thái biển | Kết quả |
| --- | --- | --- |
| `approve` | `PENDING` | `APPROVED`, `M = 2`, `suggestion = null`. Lịch sử `APPROVED` |
| `reject` | `PENDING` | `REJECTED`. Mọi đề xuất thành viên `REJECTED` với lý do của kiểm duyệt viên, cắt còn 500 ký tự. Lịch sử `REJECTED` |
| `keep` | `UNDER_REVIEW` | `APPROVED`, `M = 2`, `deny_since_review = 0`. Lịch sử `EDITED` nếu có sửa, rồi `KEPT` |
| `remove` | `APPROVED`, `UNDER_REVIEW` | `REMOVED`. Đề xuất `GROUPED` chuyển `REJECTED`. Lịch sử `REMOVED` |
| `PATCH` | `PENDING`, `APPROVED`, `UNDER_REVIEW` | Không đổi trạng thái. Lịch sử `EDITED`. Biển `PENDING` chỉ sửa được vị trí và hướng |
| `POST /admin/signs` | | `APPROVED`, `M = 2`, `locationLocked = true`. Lịch sử `CREATED` |

Khi kiểm duyệt viên chốt mã (duyệt, giữ, hoặc sửa mã biển đã công bố), đề xuất khác mã chuyển `REJECTED`. Duyệt, giữ và thêm biển đặt `reviewed_at`; bằng chứng phản đối có trước mốc này không còn tính vào điểm theo [Thiết kế AI §6](04-thiet-ke-ai.md#sau-quyết-định-của-kiểm-duyệt-viên), nên biển vừa duyệt hoặc vừa giữ có điểm không dưới 0,5. `sign_code_weights` không đổi và `codeWeights` vẫn hiển thị đủ. Thao tác có `location` đặt `locationLocked = true`. `headingDeg` trong `keep` để trống thì giữ hướng cũ. Lịch sử ghi `before`, `after` gồm các trường thay đổi trong `status`, `signTypeCode`, `categoryCode`, `location`, `headingDeg`, `locationLocked`, `confidence`.

Lỗi của các thao tác ghi:

| Mã | Khi nào |
| --- | --- |
| `400 VALIDATION_ERROR` | Thiếu `version`, `reason` rỗng hoặc dài quá 1000 ký tự, toạ độ hoặc hướng sai miền, `PATCH` không có thay đổi nào |
| `404 NOT_FOUND` | Không có biển |
| `409 SIGN_ALREADY_PROCESSED` | `version` lệch, hoặc biển không ở trạng thái cho phép thao tác |
| `422 BUSINESS_RULE` | Mã không có hoặc đã ngừng dùng; đổi mã biển `PENDING` bằng `PATCH`; `PATCH` có giá trị trùng hệt biển hiện tại |

### Báo cáo

| Method | Đường dẫn | Quyền | Mô tả | FR |
| --- | --- | --- | --- | --- |
| GET | `/admin/reports?status=&reason=` | `report:resolve` | Báo cáo, gom theo biển | FR-32 |
| POST | `/admin/reports/{id}/accept` | `report:resolve` | Chấp nhận kèm `action`: `EDIT` (với thay đổi) hoặc `REMOVE` | FR-32 |
| POST | `/admin/reports/{id}/dismiss` | `report:resolve` | Từ chối, bắt buộc `note` | FR-32 |

`GET /admin/reports` trả trang theo biển. `status` mặc định là `PENDING`. `photoUrl` là URL ký
có hạn 10 phút khi ảnh còn trong thời hạn lưu giữ. Mỗi mục có dạng:

```json
{
  "sign": {
    "id": "c1a9…",
    "signTypeCode": "P.123a",
    "signName": "Cấm rẽ trái",
    "location": { "lat": 21.0285, "lng": 105.8048 },
    "status": "APPROVED",
    "version": 7
  },
  "reports": [
    {
      "id": "5e21…",
      "reason": "WRONG_TYPE",
      "description": "Biển là cấm rẽ phải",
      "photoUrl": null,
      "reporterName": "Nguyễn Văn A",
      "createdAt": "2026-01-16T02:10:00.000Z",
      "status": "PENDING",
      "resolution": null,
      "resolutionNote": null
    }
  ]
}
```

| Thao tác | Nội dung |
| --- | --- |
| `accept` sửa biển | `{ "action": "EDIT", "version": 7, "changes": { "signTypeCode": "P.123b", "location": { … } } }`. Cần ít nhất một trong hai trường `signTypeCode` và `location` |
| `accept` gỡ biển | `{ "action": "REMOVE", "version": 7 }` |
| `dismiss` | `{ "note": "…" }`, 1–1000 ký tự |

`accept` và `dismiss` trả `204` khi thành công, hoặc `409 CONFLICT` nếu báo cáo không ở
trạng thái `PENDING`. Với `accept`, `version` lệch trả `409 SIGN_ALREADY_PROCESSED`.

`accept` sửa hoặc gỡ biển, đặt báo cáo thành `ACCEPTED` với `resolution` tương ứng là
`EDITED` hoặc `REMOVED`, lưu người và thời điểm xử lý. Lịch sử biển và `REPORT/ACCEPTED` được
ghi trong cùng giao dịch. Các báo cáo khác đang chờ của biển đó vẫn ở trạng thái `PENDING`.

### Lịch sử, thống kê, so sánh mô hình

| Method | Đường dẫn | Quyền | Mô tả | FR |
| --- | --- | --- | --- | --- |
| GET | `/admin/audit-logs?entityType=&entityId=&actorId=&action=&from=&to=` | `audit:read` | Lịch sử xử lý | FR-34 |
| GET | `/admin/stats?from=&to=` | `stats:read` | Thống kê | FR-38 |
| POST | `/admin/recognition/compare` | `recognition:compare` | Một ảnh, trả kết quả của cả ba mô hình | FR-37 |

Mỗi dòng lịch sử có dạng `{ id, entityType, entityId, action, actorType, actorId, actorName, beforeValue, afterValue, reason, requestId, createdAt }`. `actorId` và `actorName` là `null` khi `actorType = SYSTEM`. `from` và `to` là thời điểm ISO-8601.

`GET /admin/audit-logs` trả trang `{ items, page, size, total }`, mặc định `page = 0`, `size = 20`, sắp theo `createdAt` rồi `id` giảm dần. `from` và `to` lấy cả hai đầu. `beforeValue`, `afterValue` là JSON object (không phải chuỗi), `null` khi không có. Trả `400 VALIDATION_ERROR` khi `from > to` (`details[].field = "from"`), `size` ngoài 1–100, `page < 0`, `entityType` lạ, thời điểm sai định dạng, `entityId` hay `actorId` dài quá 36 ký tự, `action` dài quá 40 ký tự. Không có endpoint sửa hay xoá lịch sử (FR-23).

`/admin/stats` nhận `from` và `to` là thời điểm ISO-8601 có độ lệch UTC. Cả hai đầu mút đều được tính. Mặc định `to` là thời điểm hiện tại và `from` là 30 ngày trước `to`. API trả `400 VALIDATION_ERROR` nếu thời điểm không hợp lệ, `from` sau `to` hoặc khoảng dài hơn 366 ngày.

API trả đối tượng sau.

```json
{
  "submissionsByDay": [{ "date": "2026-01-15", "count": 42 }],
  "decisions": { "approved": 30, "rejected": 4 },
  "processingTime": { "averageMs": 5400000, "samples": 34 },
  "signsByCategory": [{ "categoryCode": "PROHIBITORY", "name": "Biển cấm", "count": 120 }],
  "densityCells": [{ "location": { "lat": 21.03, "lng": 105.80 }, "count": 18 }],
  "signSourceCounts": { "communityApproved": 118, "osmDemo": 500 }
}
```

- `submissionsByDay` đếm đề xuất theo `received_at` và ngày UTC. Danh sách theo thứ tự ngày tăng dần, gồm cả ngày có số đếm 0.
- `decisions` đếm biển nguồn `FIELD` ở trạng thái `APPROVED` hoặc `REJECTED` có `reviewed_at` trong khoảng.
- `processingTime` đo mili-giây từ đề xuất đầu tiên của biển tới `reviewed_at` cho các biển được đếm trong `decisions`. Chỉ biển đã có đề xuất tại thời điểm quyết định mới góp mẫu. `averageMs` là `null` khi `samples` bằng 0.
- `signsByCategory` đếm toàn bộ biển `FIELD` ở trạng thái `APPROVED` theo nhóm và trả tên nhóm từ danh mục. `densityCells` gom cùng tập biển theo ô lưới của bản đồ ở zoom 12. Hai trường này phản ánh độ phủ tại thời điểm truy vấn.
- `signSourceCounts.communityApproved` đếm biển `FIELD` đã duyệt có đề xuất. `osmDemo` đếm biển `OSM_DEMO` đang công bố trên bản đồ. Hai số đếm theo trạng thái hiện tại và độc lập với bộ lọc ngày.

`/admin/recognition/compare` nhận multipart `image` và dùng cùng quy tắc kiểm tra ảnh với `/recognition/detect`. Mỗi tài khoản được tối đa 10 lượt so sánh và mỗi IP tối đa 30 lượt trong một cửa sổ 60 giây, với bộ đếm riêng. Khi vượt, API trả `429 RATE_LIMITED` kèm `Retry-After`.

Kết quả theo thứ tự `yolov5`, `yolov8`, `detr`. Kích thước `image` và toạ độ `box` tính theo ảnh gốc trước khi thu nhỏ, theo hướng hiển thị sau khi áp dụng EXIF Orientation của JPEG nếu có. `name` lấy từ danh mục biển và có thể là `null` khi chưa có mã.

```json
{
  "image": { "width": 1280, "height": 960 },
  "results": [
    {
      "model": { "name": "yolov5", "version": "yolov5s-v1.0", "labelMapVersion": 1 },
      "inferenceMs": 155,
      "detections": []
    },
    {
      "model": { "name": "yolov8", "version": "yolov8s-v1.0", "labelMapVersion": 1 },
      "inferenceMs": 142,
      "detections": [
        {
          "box": { "x": 812, "y": 233, "width": 64, "height": 66 },
          "signTypeCode": "P.123a",
          "confidence": 0.93,
          "name": "Cấm rẽ trái"
        }
      ]
    },
    { "model": { "name": "detr" }, "error": { "message": "Dịch vụ nhận diện tạm thời không phản hồi" } }
  ]
}
```

Với ảnh hợp lệ và yêu cầu trong hạn mức, API trả `200` kể cả khi dịch vụ nhận diện lỗi. Mỗi mô hình lỗi trả `model.name` và `error.message`.

### Danh mục và người dùng

| Method | Đường dẫn | Quyền | Mô tả | FR |
| --- | --- | --- | --- | --- |
| GET | `/admin/sign-types?active=` | `catalog:manage` | Mọi loại biển, kể cả loại đã ngừng dùng | FR-35 |
| POST | `/admin/sign-categories` | `catalog:manage` | Thêm nhóm biển | FR-35 |
| PATCH | `/admin/sign-categories/{code}` | `catalog:manage` | Sửa nhóm biển | FR-35 |
| POST | `/admin/sign-types` | `catalog:manage` | Thêm loại biển chỉ nhập tay | FR-35 |
| PATCH | `/admin/sign-types/{code}` | `catalog:manage` | Sửa tên, ý nghĩa, tốc độ, nhóm, `active` | FR-35 |
| PUT | `/admin/sign-types/{code}/icon` | `catalog:manage` | Tải ảnh minh hoạ | FR-35 |
| GET | `/admin/users?q=&role=&status=` | `user:manage` | Danh sách người dùng | FR-36 |
| PATCH | `/admin/users/{id}` | `user:manage` | Đổi `role`, `status` | FR-36 |

`GET /admin/sign-types` trả `{ items: [...] }` với mỗi loại có dạng `{ code, categoryCode, name, description, speedKmh, iconUrl, recognizable, active, updatedAt }`. Dùng `active=true` hoặc `active=false` để lọc. Bỏ tham số để lấy tất cả. Ngừng dùng một loại bằng `PATCH` với `active=false`.

Tạo nhóm hoặc loại trả `201`, trùng mã trả `409 CONFLICT`. Mã nhóm được chuẩn hoá chữ hoa và phải khớp `^[A-Z][A-Z0-9_]{0,19}$`. Mã loại dài 1–30 ký tự sau khi bỏ khoảng trắng ở hai đầu. `POST /admin/sign-types` luôn tạo loại `recognizable = false`. Trong `PATCH`, trường bỏ qua giữ giá trị cũ. Gửi `description: null` hoặc `speedKmh: null` để xoá giá trị tương ứng.

Tải ảnh minh hoạ dùng multipart part `icon`. Backend xác thực cấu trúc và giải mã PNG, JPEG hoặc WebP. Giới hạn là 1 MB, 4096 px mỗi cạnh và 4 triệu pixel. Thành công trả `204`. Tệp vượt giới hạn trả `413 PAYLOAD_TOO_LARGE`. Tệp sai định dạng, sai cấu trúc hoặc không giải mã được trả `415 UNSUPPORTED_MEDIA_TYPE`.

Mã loại biển mới dài từ 1 đến 30 ký tự và khớp `[A-Za-z0-9][A-Za-z0-9._~-]{0,29}`. Khi đổi nhóm của loại, nhóm lưu trên các biển cùng mã cũng đổi trong giao dịch đó.

Mỗi thay đổi danh mục ghi lịch sử `SIGN_CATEGORY` hoặc `SIGN_TYPE` trong cùng giao dịch, với người thực hiện và giá trị trước, sau. Các thay đổi loại biển tăng `catalog_generation` để lần đọc tiếp theo dùng khoá Redis mới. Khoá cũ tự hết hạn theo TTL.

Người dùng trong danh sách có dạng `{ id, email, displayName, role, status, createdAt, lastLoginAt }`. `q` tìm theo một phần email, không phân biệt hoa thường; `%` và `_` trong `q` được hiểu là ký tự thường. `role` là `USER`, `MODERATOR` hoặc `ADMIN`; `status` là `ACTIVE` hoặc `LOCKED`. Trang mặc định `page = 0`, `size = 20`, sắp theo ngày tạo mới nhất. Quản trị viên tự hạ vai trò hoặc tự khoá chính mình thì nhận `422 BUSINESS_RULE`.

`PATCH /admin/users/{id}` nhận `{ "role": "MODERATOR", "status": "LOCKED" }`, cần ít nhất một trường, trường vắng là giữ nguyên. Kết quả:

| Trường hợp | Mã |
| --- | --- |
| Thành công, kể cả khi không có gì thay đổi | `204` |
| Thiếu cả hai trường, giá trị ngoài danh sách | `400 VALIDATION_ERROR` |
| Không có người dùng | `404 NOT_FOUND` |
| Tự hạ vai trò, tự khoá; khoá hoặc hạ vai trò quản trị viên `ACTIVE` cuối cùng | `422 BUSINESS_RULE` |

Khoá tài khoản hoặc đổi vai trò thu hồi mọi phiên của người đó, nên token cũ nhận `401` và người đó phải đăng nhập lại. Mỗi thay đổi ghi một dòng lịch sử `USER` với `ROLE_CHANGED`, `LOCKED` hoặc `UNLOCKED`, kèm giá trị trước và sau.

## 9. Tài liệu OpenAPI

- Backend sinh OpenAPI bằng springdoc tại `/api/v1/openapi.json`; Swagger UI chỉ bật ở môi trường `local`.
- Dịch vụ nhận diện sinh OpenAPI bằng FastAPI tại `/openapi.json` trong mạng nội bộ.
- Web quản trị sinh kiểu TypeScript từ OpenAPI của backend; ứng dụng di động viết tay model theo OpenAPI.
- Thay đổi API được cập nhật trong tài liệu này và OpenAPI trong cùng Pull Request.
