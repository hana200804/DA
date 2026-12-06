"""Vẽ biểu đồ kết quả thí nghiệm AI cho quyển đồ án, từ hồ sơ trong ai/experiments."""
from pathlib import Path
import csv
import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt

ROOT = Path(__file__).resolve().parents[3]
EXP = ROOT / "ai" / "experiments"
OUT = Path(__file__).resolve().parent.parent / "hinh"
plt.rcParams.update({"font.family": "Liberation Serif", "font.size": 12, "axes.spines.top": False,
                     "axes.spines.right": False})
GRAYS = ["#1f1f1f", "#7a7a7a", "#bdbdbd"]

# Số liệu test v1.1 (ai/experiments/test-v1.1.md)
test = [("YOLOv5n\n640", 77.75, 60.27), ("YOLOv5s\n640", 82.19, 66.49), ("YOLOv8n\n640", 78.93, 63.86),
        ("YOLOv8s\n640", 81.11, 66.50), ("DETR-R50\n640", 73.65, 55.81), ("YOLOv8s\n960", 84.86, 69.93),
        ("YOLOv8s\n960-syn", 84.90, 70.50)]
fig, ax = plt.subplots(figsize=(10, 4.6))
x = range(len(test)); w = 0.38
b1 = ax.bar([i - w / 2 for i in x], [t[1] for t in test], w, color=GRAYS[0], label="mAP@0.5")
b2 = ax.bar([i + w / 2 for i in x], [t[2] for t in test], w, color=GRAYS[2], edgecolor="black", lw=0.6,
            label="mAP@0.5:0.95")
for b in list(b1) + list(b2):
    ax.text(b.get_x() + b.get_width() / 2, b.get_height() + 0.6, f"{b.get_height():.1f}".replace(".", ","),
            ha="center", fontsize=9.5)
ax.axhline(85, ls="--", color="black", lw=0.9)
ax.text(-0.45, 86.0, "mốc NFR-05 cho server: mAP@0.5 ≥ 85%", ha="left", fontsize=10)
ax.set_xticks(list(x)); ax.set_xticklabels([t[0] for t in test]); ax.set_ylim(40, 95)
ax.set_ylabel("Điểm trên tập test (%)"); ax.legend(loc="upper left", frameon=False, ncol=2)
fig.tight_layout(); fig.savefig(OUT / "b1-test-map.png", dpi=200); plt.close(fig)

# AP theo kích thước trên val (error-analysis-v1.1-val.md)
size = [("YOLOv5n", 50.99, 68.24, 57.81), ("YOLOv5s", 52.46, 70.54, 70.20), ("YOLOv8n", 51.25, 70.76, 72.03),
        ("YOLOv8s", 51.15, 74.34, 76.09), ("DETR-R50", 37.41, 65.42, 62.11)]
fig, ax = plt.subplots(figsize=(9, 4.2)); w = 0.26
for k, (lab, c) in enumerate(zip(["nhỏ (< 32² px)", "vừa", "lớn (> 96² px)"], GRAYS)):
    bars = ax.bar([i + (k - 1) * w for i in range(5)], [s[k + 1] for s in size], w, color=c, edgecolor="black",
                  lw=0.5, label="AP box " + lab)
    for b in bars:
        ax.text(b.get_x() + b.get_width() / 2, b.get_height() + 0.6, f"{b.get_height():.0f}", ha="center",
                fontsize=9)
ax.set_xticks(range(5)); ax.set_xticklabels([s[0] for s in size]); ax.set_ylim(0, 90)
ax.set_ylabel("AP@0.5:0.95 trên val (%)"); ax.legend(frameon=False, ncol=3, loc="upper left", fontsize=10.5)
fig.tight_layout(); fig.savefig(OUT / "b2-ap-kich-thuoc.png", dpi=200); plt.close(fig)

# Độ chính xác so với chi phí (cost.json + test)
cost = [("YOLOv5n", 4.322, 1.826, 60.27), ("YOLOv5s", 16.141, 7.144, 66.49), ("YOLOv8n", 8.131, 3.020, 63.86),
        ("YOLOv8s", 28.530, 11.153, 66.50), ("DETR-R50", 77.118, 41.513, 55.81)]
fig, ax = plt.subplots(figsize=(8, 4.4))
for n, g, p, m in cost:
    ax.scatter(g, m, s=p * 40, facecolor="#bdbdbd", edgecolor="black", lw=0.8, zorder=3)
    left = n == "YOLOv5s"
    ax.annotate(f"{n}\n{p:.1f} triệu tham số".replace(".", ","), (g, m), textcoords="offset points",
                xytext=(-12 if left else 10, -4 if n != "DETR-R50" else 14), fontsize=10,
                ha="right" if left else "left")
ax.set_xscale("log"); ax.set_xlabel("GFLOPs mỗi ảnh 640×640 (thang log)")
ax.set_ylabel("mAP@0.5:0.95 trên test (%)"); ax.set_ylim(50, 72); ax.set_xlim(3, 200)
ax.grid(alpha=0.3, which="both")
fig.tight_layout(); fig.savefig(OUT / "b3-chinh-xac-chi-phi.png", dpi=200); plt.close(fig)

# Đường học trên val
def read(path, epoch_key, key):
    with open(path, newline="") as f:
        rows = [{k.strip(): v.strip() for k, v in r.items()} for r in csv.DictReader(f)]
    return [int(float(r[epoch_key])) for r in rows], [float(r[key]) * 100 for r in rows]
runs = [("YOLOv5n", "yolov5n-640-v1.1-main-s0", "epoch", "metrics/mAP50-95", ":"),
        ("YOLOv5s", "yolov5s-640-v1.1-main-s0", "epoch", "metrics/mAP50-95", "-."),
        ("YOLOv8n", "yolov8n-640-v1.1-main-s0", "epoch", "metrics/mAP50-95(B)", "--"),
        ("YOLOv8s", "yolov8s-640-v1.1-main-s0", "epoch", "metrics/mAP50-95(B)", "-"),
        ("DETR-R50", "detr-r50-640-v1.1-main-s0", "epoch", "map_50_95", "-")]
fig, ax = plt.subplots(figsize=(9, 4.4))
for name, d, ek, k, ls in runs:
    e, v = read(EXP / d / "results.csv", ek, k)
    ax.plot(e, v, ls=ls, lw=1.6 if name != "DETR-R50" else 1.2,
            color="#7a7a7a" if name == "DETR-R50" else "black", label=name)
ax.set_xlabel("Epoch"); ax.set_ylabel("mAP@0.5:0.95 trên val (%)"); ax.set_ylim(0, 80)
ax.legend(frameon=False, ncol=5, loc="lower right", fontsize=10.5); ax.grid(alpha=0.3)
fig.tight_layout(); fig.savefig(OUT / "b4-duong-hoc.png", dpi=200); plt.close(fig)

# Ứng viên TFLite (model-selection-v1.1.md, CPU Colab 2 luồng)
tfl = [("v5n 640 FP16", 137.40, 78.34), ("v5n 640 INT8", 164.50, 58.46), ("v5n 480 FP16", 80.75, 75.82),
       ("v5n 480 INT8", 96.66, 53.31), ("v8n 640 FP16", 223.16, 81.50), ("v8n 640 INT8", 235.45, 74.62),
       ("v8n 480 FP16", 130.30, 78.47), ("v8n 480 INT8", 137.65, 70.40)]
fig, ax = plt.subplots(figsize=(8.5, 4.4))
for n, ms, m in tfl:
    mk = "o" if "FP16" in n else "s"
    fc = "black" if n.startswith("v8n") else "white"
    ax.scatter(ms, m, marker=mk, s=70, facecolor=fc, edgecolor="black", zorder=3)
    ax.annotate(n, (ms, m), textcoords="offset points", xytext=(7, -3), fontsize=10)
ax.set_xlabel("ms/ảnh trên CPU Colab (2 luồng, tham khảo)"); ax.set_ylabel("mAP@0.5 trên val (%)")
ax.set_xlim(60, 290); ax.set_ylim(50, 86); ax.grid(alpha=0.3)
ax.text(62, 51, "● FP16   ■ INT8   tô đen: YOLOv8n, rỗng: YOLOv5n", fontsize=9.5)
fig.tight_layout(); fig.savefig(OUT / "b5-tflite.png", dpi=200); plt.close(fig)
print("done")
