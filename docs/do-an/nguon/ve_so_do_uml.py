"""Vẽ sơ đồ use case UML và vòng nghiệp vụ bằng matplotlib (hình dùng trong quyển đồ án)."""
from pathlib import Path
import math
import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.patches import Ellipse, FancyBboxPatch, FancyArrowPatch

OUT = Path(__file__).resolve().parent.parent / "hinh"
plt.rcParams["font.family"] = "Liberation Serif"
plt.rcParams["font.size"] = 12


def actor(ax, x, y, name):
    ax.add_patch(plt.Circle((x, y + 0.55), 0.18, fill=False, lw=1.4))
    ax.plot([x, x], [y + 0.37, y - 0.15], "k", lw=1.4)
    ax.plot([x - 0.3, x + 0.3], [y + 0.2, y + 0.2], "k", lw=1.4)
    ax.plot([x, x - 0.25], [y - 0.15, y - 0.55], "k", lw=1.4)
    ax.plot([x, x + 0.25], [y - 0.15, y - 0.55], "k", lw=1.4)
    ax.text(x, y - 0.8, name, ha="center", va="top", fontsize=12, fontweight="bold")


def usecase(ax, x, y, text, w=3.4, h=0.85):
    ax.add_patch(Ellipse((x, y), w, h, fill=True, fc="#f2f2f2", ec="black", lw=1.1))
    ax.text(x, y, text, ha="center", va="center", fontsize=11)
    return (x, y, w, h)


def link(ax, a, uc, dashed=False, label=None):
    ax0, ay0 = a
    x, y, w, h = uc
    # điểm trên elip phía actor
    ang = math.atan2(ay0 - y, ax0 - x)
    ex, ey = x + (w / 2) * math.cos(ang), y + (h / 2) * math.sin(ang)
    ax.plot([ax0, ex], [ay0, ey], "k", lw=0.9, ls="--" if dashed else "-")


def generalize(ax, child, parent):
    ax.add_patch(FancyArrowPatch(child, parent, arrowstyle="-|>", mutation_scale=18,
                                 fc="white", ec="black", lw=1.1))


def diagram(fname, title, left, right, lcases, rcases, size):
    """Actor trái nối cột use case trái, actor phải nối cột phải; actor phải kế thừa actor trái."""
    Wd, Hd = size
    fig, ax = plt.subplots(figsize=size)
    ax.set_xlim(0, Wd); ax.set_ylim(0, Hd); ax.axis("off")
    bx0, bx1, by0, by1 = 2.4, Wd - 2.4, 1.3, Hd - 0.2
    ax.add_patch(FancyBboxPatch((bx0, by0), bx1 - bx0, by1 - by0, boxstyle="square,pad=0", fill=False, lw=1.3))
    ax.text((bx0 + bx1) / 2, by1 - 0.2, title, ha="center", va="top", fontsize=13, fontweight="bold")
    cl, cr = bx0 + 2.1, bx1 - 2.1
    def column(cases, cx):
        n = len(cases); top = by1 - 1.15; gap = (top - (by0 + 0.6)) / max(n - 1, 1)
        return [usecase(ax, cx, top - i * gap, t) for i, t in enumerate(cases)]
    L = column(lcases, cl); R = column(rcases, cr)
    ay = (by0 + by1) / 2
    actor(ax, 1.1, ay, left); actor(ax, Wd - 1.1, ay, right)
    for u in L: link(ax, (1.45, ay + 0.2), u)
    for u in R: link(ax, (Wd - 1.45, ay + 0.2), u)
    # quan hệ kế thừa: actor phải -> actor trái, đi vòng dưới khung
    yb = 0.55
    ax.plot([Wd - 1.1, Wd - 1.1, 1.1], [ay - 1.25, yb, yb], "k", lw=1.0)
    ax.add_patch(FancyArrowPatch((1.1, yb), (1.1, ay - 1.15), arrowstyle="-|>", mutation_scale=18,
                                 fc="white", ec="black", lw=1.0))
    ax.text(Wd / 2, yb + 0.08, "kế thừa (generalization)", ha="center", va="bottom", fontsize=10, style="italic")
    fig.savefig(OUT / fname, dpi=200, bbox_inches="tight")
    plt.close(fig)


diagram("h2a-use-case-di-dong.png", "Ứng dụng di động Signa", "Khách", "Người dùng",
        ["Nhận diện ảnh qua server", "Nhận diện qua camera\nngoại tuyến", "Tra cứu danh mục biển",
         "Xem bản đồ biển", "Xem chi tiết biển", "Tìm địa điểm", "Đăng ký · đăng nhập ·\nquên mật khẩu"],
        ["Gửi đề xuất biển", "Đánh giá biển\n(còn đúng / không đúng)", "Báo cáo biển sai",
         "Xem đề xuất của tôi", "Cài đặt chỉ gửi qua Wi-Fi", "Đổi mật khẩu · đăng xuất"],
        size=(14, 9.5))

diagram("h2b-use-case-web.png", "Web quản trị Signa", "Kiểm duyệt viên", "Quản trị viên",
        ["Đăng nhập quản trị", "Phê duyệt / sửa rồi duyệt /\ntừ chối biển", "Xử lý báo cáo biển sai",
         "Thêm · sửa · gỡ biển\ntrên bản đồ", "Xem lịch sử xử lý", "So sánh 3 mô hình\ntrên một ảnh",
         "Xem thống kê"],
        ["Quản lý nhóm biển", "Quản lý loại biển", "Đổi vai trò người dùng", "Khoá · mở khoá tài khoản"],
        size=(14, 9.5))

# Vòng nghiệp vụ khép kín
fig, ax = plt.subplots(figsize=(11.5, 4.2))
ax.axis("off"); ax.set_xlim(-0.1, 11.45); ax.set_ylim(0, 4.2)
boxes = {
    "A": (0.0, 2.6, "Hình ảnh\ncamera · ảnh chụp"), "B": (2.9, 2.6, "Nhận diện\nYOLOv5 · YOLOv8 · DETR"),
    "C": (5.8, 2.6, "Đề xuất biển\nmã · vị trí · ảnh cắt"), "D": (8.7, 2.6, "Gom cụm và\nđiểm tin cậy"),
    "E": (8.7, 0.4, "Phê duyệt của\nkiểm duyệt viên"), "F": (5.8, 0.4, "Bản đồ số\nhiển thị · tra cứu"),
    "G": (2.9, 0.4, "Đánh giá · báo cáo\ncủa người dùng"),
}
W, H = 2.6, 1.1
for k, (x, y, t) in boxes.items():
    ax.add_patch(FancyBboxPatch((x, y), W, H, boxstyle="round,pad=0.05", fc="#f2f2f2", ec="black", lw=1.1))
    ax.text(x + W / 2, y + H / 2, t, ha="center", va="center", fontsize=12)
def arr(p, q):
    ax.add_patch(FancyArrowPatch(p, q, arrowstyle="-|>", mutation_scale=16, lw=1.2, color="black"))
arr((0.0 + W, 3.15), (2.9, 3.15)); arr((2.9 + W, 3.15), (5.8, 3.15)); arr((5.8 + W, 3.15), (8.7, 3.15))
arr((8.7 + W / 2, 2.6), (8.7 + W / 2, 1.55)); arr((8.7, 0.95), (5.8 + W, 0.95)); arr((5.8, 0.95), (2.9 + W, 0.95))
ax.add_patch(FancyArrowPatch((2.9 + W / 2, 1.55), (8.7 + 0.3, 2.6), connectionstyle="arc3,rad=-0.2",
             arrowstyle="-|>", mutation_scale=16, lw=1.0, ls="--", color="black"))
ax.text(4.3, 1.95, "cập nhật điểm tin cậy, đưa biển nghi ngờ về rà soát", fontsize=10.5, style="italic", ha="center")
fig.savefig(OUT / "h1-chuoi-khep-kin.png", dpi=200, bbox_inches="tight"); plt.close(fig)
print("done")
