# So sánh có và không có dữ liệu tổng hợp trên val

- Gốc: `experiments/yolov8s-960-v1.1-main-s0/metrics.json`. Có dữ liệu tổng hợp: `experiments/yolov8s-960-v1.1-syn-main-s0/metrics.json`.
- Danh mục nhãn v1, 1.599 ảnh val, 2.685 box GT.
- Recall tính tại ngưỡng F1 cao nhất trên val của từng lượt (gốc 0,3795, v1.1-syn 0,3106).
- Δ tính bằng điểm phần trăm, bằng v1.1-syn trừ gốc.

## Lớp hiếm

| Mã lớp | Box GT val | AP@0.5:0.95 gốc | AP@0.5:0.95 v1.1-syn | Δ AP | Recall gốc | Recall v1.1-syn | Δ recall |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| `I.409` | 33 | 81,11% | 77,67% | −3,44 | 81,82% | 100,00% | +18,18 |
| `P.104` | 25 | 88,10% | 88,09% | −0,02 | 100,00% | 100,00% | ±0,00 |
| `P.123a` | 30 | 53,71% | 59,40% | +5,70 | 56,67% | 66,67% | +10,00 |
| `P.124a` | 34 | 31,73% | 71,72% | +39,99 | 35,29% | 76,47% | +41,18 |
| `P.124d` | 22 | 62,96% | 88,03% | +25,07 | 68,18% | 90,91% | +22,73 |
| `P.135` | 29 | 80,63% | 81,51% | +0,88 | 96,55% | 100,00% | +3,45 |
| `R.420` | 25 | 88,08% | 88,30% | +0,22 | 100,00% | 100,00% | ±0,00 |
| `W.203a` | 22 | 78,95% | 70,29% | −8,67 | 81,82% | 77,27% | −4,55 |
| `W.203c` | 26 | 60,46% | 66,23% | +5,77 | 57,69% | 80,77% | +23,08 |
| `W.208` | 23 | 59,70% | 63,63% | +3,93 | 69,57% | 78,26% | +8,70 |
| `W.220` | 19 | 84,36% | 89,20% | +4,84 | 100,00% | 100,00% | ±0,00 |
| `W.239b` | 25 | 79,11% | 80,00% | +0,89 | 100,00% | 100,00% | ±0,00 |
| **Trung bình 12 lớp hiếm** | 313 | 70,74% | 77,01% | +6,26 | 78,97% | 89,20% | +10,23 |

Trung bình là trung bình cộng các lớp có giá trị, mỗi lớp cùng trọng số.

## Toàn bộ val

| Chỉ số | Gốc | v1.1-syn | Δ |
| --- | ---: | ---: | ---: |
| mAP@0.5 | 86,43% | 87,37% | +0,94 |
| mAP@0.5:0.95 | 71,17% | 72,02% | +0,84 |

## Ghi chú

- Mỗi cấu hình chỉ có một lượt huấn luyện với seed 0, nên chưa đo được độ dao động giữa các seed.
- Val có ít box cho mỗi lớp hiếm, lớp ít nhất có 19 box, nên chênh lệch nhỏ có thể là nhiễu.
- v1.1-syn chép thêm 422 box thật từ ảnh nền, ngoài 618 box dán. Một phần chênh lệch có thể do lặp lại nhãn thật. Số box chép theo lớp nằm ở mục "Bộ dữ liệu tổng hợp v1.1-syn" của `ai/data/README.md`.
- So sánh dùng val. Không dùng test để quyết định có dùng dữ liệu tổng hợp hay không.
