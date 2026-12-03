#!/usr/bin/env bash
set -euo pipefail

if [ "$#" -gt 1 ]; then
  printf 'Cách dùng: %s [thư mục mô hình]\n' "$0" >&2
  exit 2
fi

script_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
models_dir=${1:-"$script_dir/../models"}
release_url=https://github.com/hana200804/DA/releases/download/models-v1.1
archive=signa-models-v1.1.tar.gz
checksums="$script_dir/models-v1.1.sha256"

check_sha256() {
  if command -v sha256sum >/dev/null 2>&1; then
    sha256sum -c
  else
    shasum -a 256 -c
  fi
}

check_models() (
  cd -- "$1" || exit 1
  grep -vF "  $archive" "$checksums" | check_sha256
)

if check_models "$models_dir" >/dev/null 2>&1; then
  printf 'Ba mô hình đã khớp SHA-256 trong %s\n' "$models_dir"
  exit 0
fi

mkdir -p -- "$models_dir"
models_dir=$(cd -- "$models_dir" && pwd)
stage=$(mktemp -d "$models_dir/.download-models.XXXXXX")
trap 'rm -rf -- "$stage"' EXIT

curl -fL --output "$stage/SHA256SUMS" "$release_url/SHA256SUMS"
if ! cmp -s "$checksums" "$stage/SHA256SUMS"; then
  printf 'SHA256SUMS khác bản đã ghim trong repo.\n' >&2
  exit 1
fi

curl -fL --output "$stage/$archive" "$release_url/$archive"
(cd -- "$stage" && grep -F "  $archive" SHA256SUMS | check_sha256)
tar -xzf "$stage/$archive" -C "$stage"
check_models "$stage"

for model in yolov5s yolov8s-960-syn detr-r50; do
  target="$models_dir/$model"
  if [ -L "$target" ] || [ -d "$target/best.pt" ] || [ -d "$target/model_card.json" ]; then
    printf 'Không thể ghi tệp mô hình vào %s\n' "$target" >&2
    exit 1
  fi
  mkdir -p -- "$target"
  mv -f -- "$stage/$model/best.pt" "$stage/$model/model_card.json" "$target/"
done

printf 'Đã cài ba mô hình trong %s\n' "$models_dir"
