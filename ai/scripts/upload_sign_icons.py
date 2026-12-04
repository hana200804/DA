"""Nạp ảnh minh họa từ bộ danh mục nhãn vào Signa qua API quản trị."""

from __future__ import annotations

import argparse
import json
from pathlib import Path
from urllib.error import HTTPError, URLError
from urllib.parse import quote, urlsplit
from urllib.request import HTTPRedirectHandler, Request, build_opener
from uuid import uuid4

ICONS = Path(__file__).resolve().parents[1] / "data/sign-icons/256"


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


def admin_credentials(env_file: Path) -> dict[str, str]:
    values = {}
    for line in env_file.read_text().splitlines():
        key, _, value = line.strip().partition("=")
        if key in {"SIGNA_BOOTSTRAP_ADMIN_EMAIL", "SIGNA_BOOTSTRAP_ADMIN_PASSWORD"}:
            value = value.strip()
            if value[:1] in {"'", '"'} and value[-1:] == value[:1]:
                value = value[1:-1]
            values[key.removeprefix("SIGNA_BOOTSTRAP_ADMIN_").lower()] = value
    if not values.get("email") or not values.get("password"):
        raise ValueError("Tệp môi trường thiếu email hoặc mật khẩu quản trị.")
    return values


def upload(base_url: str, env_file: Path) -> None:
    base_url = base_url.rstrip("/")
    parsed = urlsplit(base_url)
    if parsed.scheme not in {"http", "https"} or not parsed.hostname or (
        parsed.username is not None or parsed.path or parsed.query or parsed.fragment
    ):
        raise ValueError("--base-url phải là URL gốc của gateway (không có /api/v1).")
    files = {path.stem: path.read_bytes() for path in sorted(ICONS.glob("*.png"))}
    if not files:
        raise ValueError("Không tìm thấy ảnh PNG trong bộ hình biển.")

    opener = build_opener(NoRedirect())

    def request(path, *, data=None, method="GET", headers=None):
        if not path.startswith("/") or path.startswith("//"):
            raise ValueError("API trả URL ảnh không thuộc gateway.")
        req = Request(base_url + path, data=data, method=method, headers=headers or {})
        with opener.open(req, timeout=30) as response:
            return response.read()

    try:
        session = json.loads(request(
            "/api/v1/auth/login",
            data=json.dumps({**admin_credentials(env_file), "client": "WEB"}).encode(),
            method="POST",
            headers={"Content-Type": "application/json"},
        ))
    except HTTPError as error:
        raise ValueError(f"Đăng nhập quản trị thất bại (HTTP {error.code}).") from None
    auth = {"Authorization": "Bearer " + session["token"]}
    catalog_path = "/api/v1/admin/sign-types"
    catalog = json.loads(request(catalog_path, headers=auth))["items"]
    types = {row["code"]: row.get("iconUrl") for row in catalog}
    missing = files.keys() - types.keys()
    if missing:
        raise ValueError("Danh mục chưa có mã: " + ", ".join(sorted(missing)))

    uploaded = 0
    for code, content in files.items():
        current = types[code]
        try:
            if current and request(current) == content:
                continue
        except HTTPError as error:
            if error.code != 404:
                raise
        boundary = uuid4().hex
        data = (
            f"--{boundary}\r\n"
            f'Content-Disposition: form-data; name="icon"; filename="{code}.png"\r\n'
            "Content-Type: image/png\r\n\r\n"
        ).encode() + content + f"\r\n--{boundary}--\r\n".encode()
        try:
            request(
                f"{catalog_path}/{quote(code, safe='')}/icon",
                data=data,
                method="PUT",
                headers={**auth, "Content-Type": f"multipart/form-data; boundary={boundary}"},
            )
        except HTTPError as error:
            raise ValueError(f"Tải ảnh {code} thất bại (HTTP {error.code}).") from None
        uploaded += 1
    print(f"Đã tải {uploaded} ảnh. Bỏ qua {len(files) - uploaded} ảnh trùng nội dung.")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base-url", required=True)
    parser.add_argument("--env-file", required=True, type=Path)
    args = parser.parse_args()
    try:
        upload(args.base_url, args.env_file)
    except HTTPError as error:
        parser.exit(1, f"Không thể đọc danh mục hoặc ảnh đang phục vụ (HTTP {error.code}).\n")
    except URLError:
        parser.exit(1, "Không thể kết nối gateway.\n")
    except (KeyError, OSError, ValueError) as error:
        parser.exit(1, f"{error}\n")


if __name__ == "__main__":
    main()
