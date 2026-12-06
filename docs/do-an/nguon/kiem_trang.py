"""Đo số trang của đề mục, hình và bảng trong bản PDF để điền mục lục tĩnh.

Cách dùng: python kiem_trang.py <quyen.pdf> [.muc-luc.json] [trang.json]
Tìm tuần tự từ sau trang "DANH MỤC CÁC TỪ VIẾT TẮT", nên thứ tự đề mục trong PDF
phải giống thứ tự trong .muc-luc.json. Trang thân bài số 1 là trang có "MỞ ĐẦU".
"""
import json
import re
import subprocess
import sys


def norm(s):
    return re.sub(r"\s+", " ", s.replace("`", "").replace("*", "")).strip().upper()


def pages(pdf):
    out = subprocess.run(["pdftotext", "-layout", pdf, "-"], capture_output=True, text=True, check=True).stdout
    return [norm(p) for p in out.split("\f")]


def main():
    pdf = sys.argv[1]
    meta = json.load(open(sys.argv[2] if len(sys.argv) > 2 else ".muc-luc.json", encoding="utf-8"))
    dest = sys.argv[3] if len(sys.argv) > 3 else "trang.json"
    ps = pages(pdf)
    start = max(i for i, p in enumerate(ps) if "DANH MỤC CÁC TỪ VIẾT TẮT" in p)
    # trang chứa đề mục đầu tiên của thân bài
    first = next(i for i in range(start + 1, len(ps)) if "MỞ ĐẦU" in ps[i][:200])
    items = [("h", t["text"], t["text"]) for t in meta["toc"]]
    caps = [("c", t["text"], t["text"]) for t in meta["figList"] + meta["tabList"]]
    result, missing = {}, []
    cur = first
    for kind, key, text in items:
        needle = norm(text)[:60]
        i = next((j for j in range(cur, len(ps)) if needle in ps[j]), None)
        if i is None:
            missing.append(text)
            continue
        cur = i
        result[f"h:{key}"] = i - first + 1
    for kind, key, text in caps:
        needle = norm(text)[:50]
        i = next((j for j in range(first, len(ps)) if needle in ps[j]), None)
        if i is None:
            missing.append(text)
            continue
        result["c:" + ".".join(key.split(".")[:2])] = i - first + 1
    json.dump(result, open(dest, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    print(f"{len(result)} mục, thiếu {len(missing)}; thân bài bắt đầu ở trang PDF {first + 1}")
    for m in missing:
        print("  thiếu:", m)


if __name__ == "__main__":
    main()
