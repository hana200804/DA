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
models=(yolov5s yolov8s-960-syn detr-r50)

check_sha256() {
  if command -v sha256sum >/dev/null 2>&1; then
    sha256sum -c
  else
    shasum -a 256 -c
  fi
}

check_files() (
  cd -- "$1" || exit 1
  grep -E "$2" "$checksums" | check_sha256
)

weights_pattern='  [^/]+/best\.pt$'
cards_pattern='  [^/]+/model_card\.json$'
if check_files "$models_dir" "$weights_pattern|$cards_pattern" >/dev/null 2>&1; then
  printf 'Ba mô hình đã khớp SHA-256 trong %s\n' "$models_dir"
  exit 0
fi

mkdir -p -- "$models_dir"
models_dir=$(cd -- "$models_dir" && pwd)
stage=$(mktemp -d "$models_dir/.download-models.XXXXXX")
trap 'rm -rf -- "$stage"' EXIT

if ! check_files "$models_dir" "$weights_pattern" >/dev/null 2>&1; then
  curl -fL --output "$stage/$archive" "$release_url/$archive"
  (cd -- "$stage" && grep -F "  $archive" "$checksums" | check_sha256)
  tar -xzf "$stage/$archive" -C "$stage"
  check_files "$stage" "$weights_pattern"
fi

for model in "${models[@]}"; do
  mkdir -p -- "$stage/$model"
  curl -fL --output "$stage/$model/model_card.json" "$release_url/$model-model_card.json"
done
check_files "$stage" "$cards_pattern"

for model in "${models[@]}"; do
  target="$models_dir/$model"
  if [ -L "$target" ] || [ -d "$target/best.pt" ] || [ -d "$target/model_card.json" ]; then
    printf 'Không thể ghi tệp mô hình vào %s\n' "$target" >&2
    exit 1
  fi
done

for model in "${models[@]}"; do
  target="$models_dir/$model"
  mkdir -p -- "$target"
  if [ -f "$stage/$model/best.pt" ] && ! cmp -s "$stage/$model/best.pt" "$target/best.pt"; then
    mv -f -- "$stage/$model/best.pt" "$target/best.pt"
  fi
  mv -f -- "$stage/$model/model_card.json" "$target/model_card.json"
done

printf 'Đã cài ba mô hình trong %s\n' "$models_dir"
