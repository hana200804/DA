# VisionMap — Web quản trị biển báo

VisionMap là web quản trị của Signa, viết bằng React, TypeScript và Vite.
Web hỗ trợ chế độ demo dùng dữ liệu mẫu và chế độ API kết nối gateway Signa.
Xem [đặc tả FR-30 đến FR-38](../docs/02-dac-ta-yeu-cau.md#8-tiêu-chí-chấp-nhận)
và [hợp đồng API](../docs/07-api.md).

## Chạy nhanh bằng dữ liệu mẫu

Nếu dùng bản ZIP đã có `dist`, chạy lệnh dưới đây để xem demo mà không cần cài thư viện. Khi clone repo, dùng hướng dẫn bên dưới.

```powershell
node scripts/preview-demo.mjs
```

Mở <http://127.0.0.1:5173>. Nhấn Ctrl+C trong terminal để dừng. Script này chỉ phục vụ bản demo đã build; để sửa mã hoặc kết nối backend, dùng quy trình bên dưới.

Cần Node.js **22.18 trở lên** và npm. Để chạy riêng chế độ demo, sao chép
`.env.example` thành `.env` rồi đổi `VITE_DATA_MODE=api` thành `VITE_DATA_MODE=demo`.
Mở terminal và chạy:

```powershell
npm ci
npm run dev
```

Mở <http://127.0.0.1:5173>, chọn **Vào không gian trải nghiệm**. Không cần tài khoản hoặc backend.

- Có 16 biển báo mẫu, 5 nhóm biển, 38 bản ghi đăng tải và 6 người đóng góp.
- Có thể sửa tên, duyệt, từ chối, xử lý báo cáo và xóa bản ghi từ lịch sử người dùng.
- Dữ liệu mẫu được lưu trong `localStorage`; nút **Đặt lại dữ liệu** khôi phục bộ dữ liệu ban đầu.
- Ảnh minh họa là SVG phục vụ trình bày giao diện; không phải ảnh chụp thực tế hoặc bộ ảnh biển báo chuẩn.
- Biểu đồ tuần được tính từ ngày đăng tải của bộ dữ liệu mẫu, ghi rõ thời gian mẫu.
- Phiên đăng nhập lưu trong `sessionStorage`, tách biệt giữa demo và API.

## Kết nối gateway Signa

Khởi động backend theo [hướng dẫn Docker Compose](../infra/README.md#http-local).
Trong thư mục `web-admin`, sao chép `.env.example` thành `.env` và đặt:

```dotenv
VITE_DATA_MODE=api
SIGNA_TARGET=http://localhost:8080
```

Chạy `npm ci` và `npm run dev`. Mở <http://127.0.0.1:5173> và đăng nhập
bằng tài khoản Signa có quyền duyệt. Vite chuyển tiếp `/api/v1` và `/icons/`
tới gateway, giữ cùng origin với web. Khi gateway lỗi, web hiển thị lỗi và cho thử lại.

## Bản đồ nền

VisionMap dùng MapLibre GL JS với ô ảnh OpenStreetMap và dòng ghi công mặc định.
Có thể chọn nguồn khác trong `.env` của web:

- `VITE_REVIEW_TILE_URL` nhận mẫu URL raster XYZ với `{z}/{x}/{y}`. Có thể dùng
  `{ratio}` nếu máy chủ phục vụ biến thể `@2x` cho màn hình mật độ điểm ảnh cao.
  Đặt `VITE_REVIEW_TILE_ATTRIBUTION` theo nhà cung cấp raster đã chọn.
- `VITE_REVIEW_STYLE_URL` nhận URL style JSON của MapLibre và được ưu tiên khi có giá trị.
  Khai báo ghi công của từng nguồn trong style. Máy chủ style và ô bản đồ cần cho phép CORS.

Với Docker, truyền các biến trên bằng `docker build --build-arg` và build lại web.
Các giá trị này được trình duyệt đọc từ bundle. Nhà cung cấp chính thức vẫn chờ Q6.

## Kiểm duyệt biển theo đặc tả Signa (FR-31)

Mở **Biển báo chờ duyệt**, chọn một hồ sơ để xem ảnh cắt, vị trí, phân bố mã,
điểm tin cậy, gợi ý và biển liên quan. Có thể duyệt, sửa rồi duyệt hoặc từ chối.
Khi sửa vị trí, kéo ghim trên bản đồ hoặc nhập tọa độ. Với biển đang rà soát,
thao tác sửa và giữ gửi một yêu cầu `POST /api/v1/admin/signs/{id}/keep`
kèm phiên bản hiện tại và các trường thay đổi.

## Xử lý báo cáo biển sai theo đặc tả Signa (FR-32)

Mở **Báo cáo cộng đồng** để xem các báo cáo theo từng biển. Trong hộp thoại, chọn một báo cáo rồi chọn **Chấp nhận và sửa biển**, **Chấp nhận và gỡ biển** hoặc **Từ chối**. Từ chối yêu cầu nhập lý do. Bộ lọc trạng thái cho phép xem lại kết quả. Nếu đã dùng bản demo trước, chọn **Đặt lại dữ liệu** để thử nhóm mẫu có hai báo cáo.

Web gọi `GET /api/v1/admin/reports` để tải từng nhóm biển và báo cáo. Các thao tác
gọi `POST /api/v1/admin/reports/{id}/accept` hoặc `POST /api/v1/admin/reports/{id}/dismiss`
bằng Bearer token. Khi chấp nhận và sửa, web gửi `{ action, version, changes }`
trong một yêu cầu để Signa cập nhật biển và báo cáo cùng giao dịch.

## Quản lý biển trực tiếp trên bản đồ (FR-33)

Mở **Bản đồ biển báo**. Chọn **Thêm biển**, đặt ghim trên bản đồ và chọn mã trong danh mục. Khi chọn một biển đã hiển thị, có thể sửa mã, kéo ghim, đổi hướng từ 0 đến 359 độ hoặc để trống nếu chưa biết. **Gỡ biển** yêu cầu lý do. Có thể kéo bản đồ, cuộn chuột để thu phóng, dùng nút điều hướng hoặc tới một tọa độ cụ thể.

Ở chế độ Signa, VisionMap tải biển theo khung nhìn từ `/api/v1/signs` sau khi bản đồ dừng di chuyển và lấy `version` từ chi tiết quản trị. Các thao tác tạo, sửa và gỡ dùng `/api/v1/admin/signs`. Ứng dụng gửi mã, vị trí và `headingDeg` (hoặc `null`), kèm `version` khi sửa hoặc gỡ. Sau lỗi xung đột, bản đồ và chi tiết được tải lại.

Bản demo lưu các thao tác tạo, sửa và gỡ cùng lịch sử mẫu trong bộ nhớ trình duyệt. Backend Signa chịu trách nhiệm ghi lịch sử thật trong cùng giao dịch. Các bản ghi được hiển thị ở mục **Lịch sử xử lý**.

## Tra cứu lịch sử xử lý (FR-34)

Mở **Lịch sử xử lý** hoặc chọn **Xem lịch sử biển** từ chi tiết trên bản đồ. Lọc theo ID biển, ID người thực hiện, hành động và khoảng ngày. Bấm vào ID biển hoặc tên người thực hiện trên bảng để lọc nhanh. Chi tiết hiển thị dữ liệu trước và sau, lý do, thời điểm và mã truy vết nếu có. Bộ lọc ngày dùng múi giờ UTC+7 và gửi mốc UTC đến máy chủ.

Chế độ Signa gọi `GET /api/v1/admin/audit-logs` với quyền `audit:read`. Danh sách dùng định dạng phân trang chung và tên trường camelCase từ lược đồ audit. Demo ghi lịch sử cho các thao tác duyệt biển, xử lý báo cáo và thay đổi biển trực tiếp. Các bản ghi bản đồ từ bản demo FR-33 vẫn đọc được.

## Quản lý nhóm và loại biển (FR-35)

Mở **Nhóm biển báo** để thêm hoặc sửa tên, mô tả và thứ tự hiển thị. Trong **Danh mục biển báo**, quản trị viên có thể thêm loại **chỉ nhập tay**, sửa nhóm, tên, ý nghĩa, tốc độ, ảnh và trạng thái. Mã là khóa định danh của bản ghi. Để ngừng sử dụng loại biển, chọn trạng thái **Ngừng sử dụng**. Demo giữ loại biển trong lịch sử và loại nó khỏi danh sách chọn khi thêm biển trên bản đồ.

Chế độ Signa tải nhóm biển từ `/api/v1/sign-categories`. Tài khoản có quyền `catalog:manage` đọc `/api/v1/admin/sign-types` để xem cả loại đang dùng và đã ngừng sử dụng. Tài khoản chỉ tra cứu và bản đồ tiếp tục dùng `/api/v1/sign-types` công khai. Các thao tác ghi cần quyền `catalog:manage`.

Ảnh được gửi bằng multipart qua `PUT /api/v1/admin/sign-types/{code}/icon`. Ảnh PNG, JPEG hoặc WebP tối đa 1 MB (1.000.000 byte) được gửi ở trường `icon`. Khi tạo loại biển thủ công, adapter gửi `recognizable: false`. Nếu thông tin đã lưu nhưng tải ảnh lỗi, hộp thoại cho thử tải ảnh lại. Gateway Signa phục vụ ảnh ở `/icons/`.

## Quản lý người dùng (FR-36)

Mở **Quản lý người dùng** để tìm theo email và lọc theo vai trò hoặc trạng thái. Mở chi tiết tài khoản rồi xác nhận đổi vai trò, khóa hoặc mở khóa. VisionMap dùng ID trả từ đăng nhập để nhận biết tài khoản của chính quản trị viên. Phiên cũ thiếu ID sẽ đối chiếu email. Tài khoản đang đăng nhập không có nút tự hạ vai trò hoặc tự khóa.

Chế độ Signa yêu cầu quyền `user:manage` và dùng `GET /api/v1/admin/users?q=&role=&status=` cùng `PATCH /api/v1/admin/users/{id}`. Mỗi thao tác chỉ gửi trường `role` hoặc `status` cần đổi. Backend chịu trách nhiệm kiểm tra quyền, ngăn tự khóa/tự hạ vai trò và thu hồi mọi phiên của tài khoản bị khóa. Demo mô phỏng trạng thái và ghi lịch sử xử lý, không có phiên thật của các tài khoản mẫu.

## So sánh mô hình (FR-37)

Mở **So sánh mô hình**, chọn một ảnh JPEG, PNG hoặc WebP tối đa 10.000.000 byte rồi bấm **So sánh 3 mô hình**. Ba kết quả dùng cùng ảnh, hiển thị khung, mã, độ tin cậy và thời gian suy luận. Trong demo, kết quả suy luận chỉ mang tính minh họa và ảnh ở trong trình duyệt.

Chế độ Signa yêu cầu `recognition:compare` và gửi một yêu cầu multipart có trường `image` đến `POST /api/v1/admin/recognition/compare`. Phản hồi có kích thước ảnh và mảng `results` để vẽ khung trên cùng ảnh. Bảng đánh giá đọc các mục `modelCard.val` và `modelCard.test` từ `GET /api/v1/recognition/models`, đồng thời hỗ trợ `modelCard.evaluations` của bản cũ.

Trong chế độ Signa, bảng chỉ hiển thị chỉ số từ thẻ mô hình do máy chủ trả về.
Mô hình thiếu số liệu hiện **Chưa có kết quả đánh giá**. Chế độ demo có thể
hiển thị số liệu tham khảo kèm nhãn tương ứng.

## Thống kê (FR-38)

Mở **Thống kê** để xem số đề xuất từng ngày, tỉ lệ duyệt và từ chối, thời gian
xử lý trung bình, số biển theo nhóm và mật độ trên bản đồ. Bộ lọc theo ngày UTC.
Tỉ lệ dùng tổng số **biển** đã được duyệt hoặc từ chối làm mẫu số. Thời gian xử lý
trung bình hiển thị từ số liệu mili giây và số mẫu do API trả về. Số biển theo nhóm
và mật độ tính trên toàn bộ biển đang ở trạng thái đã duyệt, bất kể khoảng ngày đã chọn.

Chế độ Signa gọi `GET /api/v1/admin/stats?from=&to=` với quyền `stats:read`.
Demo dùng dữ liệu mẫu và cùng cách hiển thị số liệu.

## Đăng nhập và phân quyền (FR-30)

Chế độ Signa đăng nhập bằng email với `client: WEB`. Chỉ `MODERATOR` và `ADMIN` có quyền `review:decide` mới vào được web. VisionMap lọc menu, kiểm tra đường dẫn trực tiếp theo quyền và chỉ cho `ADMIN` có quyền tương ứng ghi danh mục hoặc quản lý người dùng. Kiểm duyệt viên vẫn có thể tra cứu danh mục công khai.

VisionMap lưu token, email và hạn phiên trong `sessionStorage`. Khi tải lại, web lấy lại danh tính và quyền từ `GET /api/v1/me` trước khi mở màn hình. Lỗi `401` từ yêu cầu có phiên đưa người dùng về đăng nhập. Lỗi `403` tại chức năng được hiển thị mà phiên vẫn giữ. Backend Signa thực thi quyền ở từng API và xử lý thu hồi phiên qua `POST /api/v1/auth/logout`.

**Tổng quan** hiển thị số loại biển và tóm tắt hàng đợi duyệt, báo cáo theo quyền.
**Người đóng góp** dùng dữ liệu demo. Tài khoản Signa có quyền `user:manage`
quản trị tài khoản trong **Quản lý người dùng**.

## Chạy Docker với Signa

Dockerfile mặc định build VisionMap ở chế độ API Signa. Nginx phục vụ giao diện ở cổng 3000 và chuyển nguyên đường dẫn, query và yêu cầu của trình duyệt từ `/api/v1` và `/icons/` đến gateway Signa cùng origin.

```powershell
docker build -t visionmap-admin:signa .
docker run --rm --network signa_default -p 127.0.0.1:3000:3000 -e SIGNA_TARGET=http://nginx:80 visionmap-admin:signa
```

Thay `signa_default` bằng mạng Compose của nhóm. `SIGNA_TARGET` mặc định là `http://nginx:80`. Giá trị này là địa chỉ gateway Signa mà container truy cập được, chỉ gồm giao thức, host và cổng. Gateway phải phục vụ cả API và ảnh MinIO theo thiết kế. Nếu gateway chạy trên máy Windows ở cổng 8080, có thể dùng `http://host.docker.internal:8080` trên mạng Docker do người dùng tạo.

Mở <http://localhost:3000> và đăng nhập bằng tài khoản Signa. Các biến `VITE_*` được đóng vào bundle khi build. Có thể đổi `SIGNA_TARGET` lúc tạo container mà không cần build lại web.

`npm run preview` chỉ phục vụ file tĩnh. Để kiểm tra API với backend, dùng `npm run dev` hoặc container Nginx.

## Build và kiểm tra

```powershell
npm run build
npm test
npm run test:ct
npx playwright install chromium
npm run test:e2e -- --workers=1
```

Đặt `VITE_DATA_MODE=demo` để tạo bản demo độc lập. Vite và Dockerfile mặc định
build bản kết nối Signa (`api`). Giá trị khác `api` và `demo` làm Vite báo lỗi.

- `npm test` kiểm tra logic và hợp đồng gửi, nhận dữ liệu của API Signa.
- `test:ct` chạy các bài kiểm thử component bằng Vitest, Testing Library và MSW.
- `test:e2e` chạy các luồng kiểm thử bằng Playwright trên Chromium với API Signa giả lập.
- Kết quả chạy với backend thật có trong [biên bản nghiệm thu](../docs/nghiem-thu/2026-12-01-web-p1-local.md).

## Cấu trúc mã nguồn

- `src/App.tsx` quản lý phiên, điều hướng và khung giao diện.
- `src/api.ts` chọn nguồn dữ liệu Signa hoặc demo. `src/reviewApi.ts` gọi API Signa.
- `src/pages/` chứa các màn hình nghiệp vụ.
- `src/demo.ts` và các mô-đun demo quản lý dữ liệu mẫu trong trình duyệt.
- `tests/` chứa kiểm thử logic, component và E2E.
