# ADR-0008: Huấn luyện trên Colab và Kaggle

**Status**: Proposed

**Ngày đề xuất**: 2026-11-30

## Bối cảnh

Q4 chốt Colab với ngân sách 200 compute unit. Từ 28/11/2026, nhóm bổ sung Kaggle khi ngân sách Colab đã hết. Lượt YOLOv8s 960 đã hoàn tất trên hai phiên Kaggle T4 và có kết quả val. Notebook YOLOv8 dùng chung cho Colab và Kaggle, kể cả cấu hình v1.1-syn. [PR #65](https://github.com/hana200804/DA/pull/65)

## Quyết định đề xuất

Dùng Colab hoặc Kaggle theo GPU và hạn mức còn lại. Khi chạy Kaggle, dùng kernel và dataset private, ghi phiên bản dataset và giữ checkpoint của từng phiên để tiếp tục. Dữ liệu VN82 vẫn chờ xác nhận giấy phép ở [Q3](../02-dac-ta-yeu-cau.md#11-vấn-đề-cần-làm-rõ).

## Các phương án đã xem xét

| Phương án | Lợi ích | Chi phí |
| --- | --- | --- |
| Chỉ dùng Colab | Một môi trường quen thuộc, thuận tiện giữ cấu hình đồng nhất | Lịch chạy phụ thuộc ngân sách compute unit và GPU được cấp |
| Chỉ dùng Kaggle | Có quota GPU theo tuần, hỗ trợ dataset private và phiên bản đầu ra | Lượt dài phải chia phiên, thời gian chờ GPU thay đổi |
| Dùng cả hai | Có thể tiếp tục thí nghiệm khi một nền tảng hết hạn mức | Phải kiểm tra khả năng tiếp tục từ checkpoint và lưu khác biệt giữa môi trường |

## Phân tích đánh đổi

Ưu tiên khả năng tiếp tục huấn luyện khi hết hạn mức. Khi so sánh cấu hình, giữ cố định manifest, tập chia, giao thức chấm và seed. Nếu GPU hoặc runtime khác giữa hai lượt, ghi rõ trong báo cáo và lặp lại trên cùng môi trường khi cần quy chênh lệch cho một biến, chẳng hạn kích thước ảnh.

## Hệ quả

- Ghi mỗi phiên trong `meta.json` gồm runtime, GPU, mốc thời gian, số giờ GPU, commit notebook, phiên bản thư viện và cấu hình như batch. Giữ thông tin chia phiên và tiếp tục từ checkpoint. [Metadata lượt 960](https://github.com/hana200804/DA/blob/ff4abf423e5659c6eaf5b158b775ffcd03867ff0/ai/experiments/yolov8s-960-v1.1-main-s0/meta.json)
- Hạn mức Kaggle ghi nhận cho nhóm là 30 giờ GPU/tuần. Hàng đợi có thể làm lỡ mốc chạy, và một phiên được cấu hình tối đa 12 giờ. Lưu `last.pt`, trạng thái optimizer và `early-stopping.json` trước khi hết phiên để tiếp tục từ cùng trạng thái. [Hướng dẫn và nhật ký phiên](https://github.com/hana200804/DA/pull/65)

## Việc cần làm

1. [ ] Duyệt quy ước dùng hai nền tảng cho các lượt sau
2. [ ] Gắn hồ sơ các phiên v1.1-syn và kết quả val vào đối chứng dữ liệu tổng hợp
