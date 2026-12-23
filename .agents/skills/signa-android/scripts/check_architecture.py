"""Kiểm tra quy ước kiến trúc của ứng dụng Android Signa.

Cách dùng (từ gốc repo):
    python -I .claude/skills/signa-android/scripts/check_architecture.py mobile/app/src
    python -I .claude/skills/signa-android/scripts/check_architecture.py mobile/app/src --only path/a.kt path/b.kt

In mỗi vi phạm dạng `file:dòng [MÃ] mô tả`. Thoát mã 1 nếu có lỗi mức ERROR.
Script chỉ đọc file, không sửa gì.
"""

from __future__ import annotations

import argparse
import re
import sys
from dataclasses import dataclass
from pathlib import Path

PACKAGE = "com.signa.app"
VIETNAMESE = re.compile(
    r'"[^"\n]*[àáạảãâầấậẩẫăằắặẳẵèéẹẻẽêềếệểễìíịỉĩòóọỏõôồốộổỗơờớợởỡùúụủũưừứựửữỳýỵỷỹđ'
    r'ÀÁẠẢÃÂẦẤẬẨẪĂẰẮẶẲẴÈÉẸẺẼÊỀẾỆỂỄÌÍỊỈĨÒÓỌỎÕÔỒỐỘỔỖƠỜỚỢỞỠÙÚỤỦŨƯỪỨỰỬỮỲÝỴỶỸĐ][^"\n]*"'
)
# Thông điệp cho lập trình viên (exception, require, check) không hiển thị cho người dùng.
DEVELOPER_MESSAGE = re.compile(r"(Exception\(|\berror\(|\brequire(NotNull)?\(|\bcheck(NotNull)?\()")
IMPORT = re.compile(r"^\s*import\s+([\w.]+)")
SHARED_UI = {"components", "theme"}


@dataclass
class Finding:
    level: str
    code: str
    path: Path
    line: int
    message: str


def is_comment_or_log(text: str) -> bool:
    stripped = text.strip()
    return (
        stripped.startswith(("//", "*", "/*"))
        or "Log." in text
        or "@Preview" in text
    )


def layer_of(rel: Path) -> tuple[str, str | None]:
    """Trả về (tầng, tính năng ui cấp 1) cho đường dẫn tương đối với gói gốc."""
    parts = rel.parts
    if not parts:
        return "", None
    layer = parts[0] if len(parts) > 1 else ""
    feature = parts[1] if layer == "ui" and len(parts) > 2 else None
    return layer, feature


def check_file(path: Path, rel: Path, findings: list[Finding]) -> None:
    layer, feature = layer_of(rel)
    name = path.name
    try:
        lines = path.read_text(encoding="utf-8").splitlines()
    except UnicodeDecodeError:
        return

    def add(level: str, code: str, line: int, message: str) -> None:
        findings.append(Finding(level, code, path, line, message))

    hilt_count = 0
    # apiCall áp dụng cho backend Signa; VietMap có định dạng lỗi riêng nên được tự bắt HttpException.
    calls_signa_api = any(f"{PACKAGE}.data.remote.signa.api." in line for line in lines)
    for number, text in enumerate(lines, start=1):
        match = IMPORT.match(text)
        if match:
            target = match.group(1)
            if layer == "domain":
                if target.startswith(("android.", "androidx.", "retrofit2", "okhttp3", "kotlinx.serialization", "com.google.gson")):
                    add("ERROR", "DOMAIN-LIB", number, f"domain import thư viện nền tảng: {target}")
                for other in ("data", "vision", "ui", "di"):
                    if target.startswith(f"{PACKAGE}.{other}."):
                        add("ERROR", "DOMAIN-DEP", number, f"domain phụ thuộc tầng {other}: {target}")
            if layer == "ui":
                if target.startswith(f"{PACKAGE}.data."):
                    add("ERROR", "UI-DATA", number, f"ui import thẳng tầng data: {target}")
                if target.startswith(f"{PACKAGE}.vision.") and not (feature == "drive" and "components" in rel.parts):
                    add("WARN", "UI-VISION", number, f"ui gọi thẳng vision (chỉ drive/components được phép): {target}")
                if target.startswith(f"{PACKAGE}.ui.") and feature not in (None, "navigation"):
                    other = target[len(f"{PACKAGE}.ui."):].split(".")[0]
                    if other not in SHARED_UI and other != feature and other != "navigation":
                        add("WARN", "UI-CROSS", number, f"màn '{feature}' import gói của màn '{other}': {target} — chuyển phần dùng chung vào ui/components")
            if layer == "data" and target.startswith((f"{PACKAGE}.ui.", f"{PACKAGE}.vision.")):
                add("ERROR", "DATA-DEP", number, f"data phụ thuộc ui/vision: {target}")
            if layer == "vision" and target.startswith((f"{PACKAGE}.ui.", f"{PACKAGE}.data.")):
                add("ERROR", "VISION-DEP", number, f"vision phụ thuộc ui/data: {target}")
            if target.startswith("com.google.gson"):
                add("ERROR", "GSON", number, "dùng Gson; dự án dùng kotlinx.serialization")
            if name.endswith("ViewModel.kt") and target == "android.content.Context":
                add("ERROR", "VM-CONTEXT", number, "ViewModel dùng Context")
            continue

        if "hiltViewModel(" in text and not is_comment_or_log(text):
            hilt_count += 1
            if name.endswith("Screen.kt"):
                add("ERROR", "SCREEN-VM", number, "Screen gọi hiltViewModel(); chỉ Route được lấy ViewModel")

        if name.endswith("UiState.kt") and re.search(r":\s*(Bitmap|Context|ImageBitmap|Flow<|StateFlow<)", text):
            add("WARN", "STATE-TYPE", number, "UiState chứa kiểu Android/Flow; giữ dữ liệu thuần")

        if (
            layer in ("ui", "data", "domain")
            and not is_comment_or_log(text)
            and not DEVELOPER_MESSAGE.search(text)
            and VIETNAMESE.search(text)
        ):
            add("WARN", "HARDCODED-TEXT", number, "chuỗi tiếng Việt viết cứng; chuyển vào strings.xml, ViewModel trả enum/@StringRes")

        if layer in ("ui", "data") and re.search(r"\bDispatchers\.(IO|Default)\b", text) and not is_comment_or_log(text):
            add("WARN", "DISPATCHER", number, "Dispatchers viết cứng; inject @IoDispatcher/@DefaultDispatcher từ di/CoroutineModule")

        if (
            layer == "data"
            and "repository" in rel.parts
            and calls_signa_api
            and re.search(r"catch\s*\([^)]*:\s*(retrofit2\.)?HttpException", text)
        ):
            add("ERROR", "API-ERROR", number, "repository tự bắt HttpException; bọc bằng apiCall() rồi đổi ApiException sang lỗi domain")

        if "GlobalScope" in text and not is_comment_or_log(text):
            add("ERROR", "GLOBAL-SCOPE", number, "GlobalScope; dùng @ApplicationScope hoặc WorkManager")

        if "deleteDatabase(" in text and layer == "di":
            add("WARN", "DB-DELETE", number, "xóa database khi khởi động; xử lý bằng migration")

        if "fallbackToDestructiveMigration" in text:
            add("ERROR", "DB-DESTRUCTIVE", number, "fallbackToDestructiveMigration làm mất dữ liệu; viết Migration")

        if name.endswith("Route.kt") and re.search(r"\.(filter|sortedBy|sortedWith|groupBy|associateBy)\s*\{", text):
            add("WARN", "ROUTE-LOGIC", number, "Route đang lọc/sắp xếp dữ liệu; chuyển logic vào ViewModel")

        if layer == "di" and name == "DatabaseModule.kt" and "Room.databaseBuilder" in text:
            findings.append(Finding("COUNT", "DB-BUILDER", path, number, ""))

        if layer == "di" and re.search(r"\.assets\.open\(|readText\(\)", text):
            add("WARN", "PROVIDER-IO", number, "đọc file trong @Provides; chuyển vào hàm suspend của repository")

    if hilt_count > 1 and name.endswith("Route.kt"):
        add("WARN", "MULTI-VM", 1, f"Route lấy {hilt_count} ViewModel; một thư mục màn hình chỉ có một ViewModel")

    if layer == "ui" and name.endswith("Route.kt") and hilt_count == 0 and feature not in (None, "navigation"):
        screen = path.with_name(name.replace("Route.kt", "ViewModel.kt"))
        if not screen.exists():
            add("WARN", "NO-VM", 1, "Route không có ViewModel tương ứng; trạng thái và việc nặng phải nằm trong ViewModel")


def scan(src: Path, only: set[Path] | None) -> list[Finding]:
    findings: list[Finding] = []
    main_root = src / "main" / "java" / Path(*PACKAGE.split("."))
    if not main_root.is_dir():
        sys.exit(f"Không thấy {main_root}. Truyền đường dẫn tới mobile/app/src.")

    for path in sorted(main_root.rglob("*.kt")):
        if only and path.resolve() not in only:
            continue
        check_file(path, path.relative_to(main_root), findings)

    usecase = main_root / "domain" / "usecase"
    if usecase.is_dir() and any(usecase.iterdir()) and not only:
        findings.append(Finding("WARN", "USECASE", usecase, 1, "dự án không dùng tầng use case; chuyển logic vào repository"))

    builders = [f for f in findings if f.code == "DB-BUILDER"]
    findings = [f for f in findings if f.code != "DB-BUILDER"]
    if len(builders) > 1:
        first = builders[0]
        findings.append(Finding("WARN", "MULTI-DB", first.path, first.line, f"{len(builders)} Room database; dự án dùng một SignaDatabase"))

    if not only:
        for kind in ("test", "androidTest"):
            for path in (src / kind).rglob("Example*Test.kt"):
                findings.append(Finding("WARN", "TEMPLATE-TEST", path, 1, "file test mẫu của Android Studio; xóa"))
        for path in (src / "main").rglob("Fake*.kt"):
            findings.append(Finding("ERROR", "FAKE-IN-MAIN", path, 1, "fake nằm trong main; đặt trong src/test/.../fake/"))
    return findings


def main() -> int:
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("src", type=Path, help="đường dẫn tới mobile/app/src")
    parser.add_argument("--only", nargs="*", type=Path, help="chỉ kiểm tra các file này (ví dụ file vừa sửa)")
    args = parser.parse_args()

    only = {p.resolve() for p in args.only} if args.only else None
    findings = scan(args.src, only)
    order = {"ERROR": 0, "WARN": 1}
    findings.sort(key=lambda f: (order.get(f.level, 2), str(f.path), f.line))

    cwd = Path.cwd()
    for f in findings:
        try:
            shown = f.path.resolve().relative_to(cwd)
        except ValueError:
            shown = f.path
        print(f"{shown.as_posix()}:{f.line} {f.level} [{f.code}] {f.message}")

    errors = sum(f.level == "ERROR" for f in findings)
    warnings = sum(f.level == "WARN" for f in findings)
    print(f"\n{errors} lỗi, {warnings} cảnh báo.")
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main())
