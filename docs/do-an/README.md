# Quyển đồ án tốt nghiệp

Bản v1 của quyển đồ án theo định dạng PTIT: A4, Times New Roman 13, giãn dòng 1,3, lề trên 2,5 cm, dưới 2,5 cm, trái 3 cm, phải 2 cm.

| Tệp | Nội dung |
| --- | --- |
| [`Signa-quyen-do-an-v1.docx`](Signa-quyen-do-an-v1.docx) | Bản Word, mở được bằng Google Docs |
| [`Signa-quyen-do-an-v1.pdf`](Signa-quyen-do-an-v1.pdf) | Bản PDF để xem nhanh |
| `nguon/noi-dung/` | Nội dung từng chương, cú pháp riêng của bộ dựng |
| `nguon/thong-tin.json`, `nguon/phan-dau.json` | Bìa, lời cảm ơn, lời cam đoan, tóm tắt, từ viết tắt |
| `nguon/so-do/`, `hinh/` | Nguồn Mermaid và ảnh sơ đồ, biểu đồ |

## Mở bằng Google Docs

Tải `Signa-quyen-do-an-v1.docx` lên Google Drive, nhấp chuột phải và chọn **Mở bằng → Google Tài liệu**.

## Việc cần làm trước khi nộp

- Điền họ tên, mã sinh viên, lớp, khoá trong `nguon/thong-tin.json` và chèn logo Học viện ở bìa.
- Thay hai khung nét đứt ở mục 4.5 bằng ảnh chụp web quản trị thật; mục 4.4.4 đã có ảnh Android nghiệm thu.
- Cập nhật số liệu khi đo xong NFR-01, NFR-02, NFR-06, NFR-12 và mục tiêu G3–G5.
- Đối chiếu lề và giãn dòng với mẫu mới nhất của khoa.

## Dựng lại

Cần Node.js với thư viện `docx`, LibreOffice và Poppler. Chạy từ `nguon/`:

```sh
node dung_quyen.js ../Signa-quyen-do-an-v1.docx
soffice --headless --convert-to pdf --outdir .. ../Signa-quyen-do-an-v1.docx
python3 kiem_trang.py ../Signa-quyen-do-an-v1.pdf .muc-luc.json trang.json
node dung_quyen.js ../Signa-quyen-do-an-v1.docx trang.json
```

Lượt thứ hai điền số trang vào mục lục, danh mục hình và danh mục bảng. Chạy lại `kiem_trang.py` nếu số trang thay đổi. Sơ đồ dựng lại bằng `render_so_do.js` (Mermaid), `ve_so_do_uml.py` và `ve_bieu_do.py`.
