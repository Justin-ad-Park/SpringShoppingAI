#!/usr/bin/env bash
set -euo pipefail

if [[ $# -lt 2 || $# -gt 3 ]]; then
    printf '사용법: bash save-jpg.sh <원본 이미지> <저장할 .jpg> [긴 변 최대 px]\n' >&2
    exit 2
fi

source_image=$1
output_image=$2
max_pixels=${3:-1200}

if [[ ! -f "$source_image" || "$output_image" != *.jpg || ! "$max_pixels" =~ ^[1-9][0-9]*$ ]]; then
    printf '원본 파일, .jpg 출력 경로, 양의 정수 크기를 확인하세요.\n' >&2
    exit 2
fi

# 절대 경로를 넘겨 파일명이 옵션으로 해석되지 않게 한다.
[[ "$source_image" == /* ]] || source_image="$PWD/$source_image"
[[ "$output_image" == /* ]] || output_image="$PWD/$output_image"
if [[ "$source_image" -ef "$output_image" || -d "$output_image" ]]; then
    printf '원본 파일과 다른 JPG 파일 경로를 지정하세요.\n' >&2
    exit 2
fi

output_directory=$(dirname "$output_image")
mkdir -p "$output_directory"
temporary_directory=$(mktemp -d "$output_directory/.lesson-jpg.XXXXXX")
trap 'rm -rf "$temporary_directory"' EXIT
temporary_image="$temporary_directory/image.jpg"

if command -v sips >/dev/null 2>&1; then
    read -r width height < <(
        sips -g pixelWidth -g pixelHeight "$source_image" | awk '
            $1 == "pixelWidth:" { width = $2 }
            $1 == "pixelHeight:" { height = $2 }
            END { print width, height }
        '
    )
    if [[ ! "$width" =~ ^[1-9][0-9]*$ || ! "$height" =~ ^[1-9][0-9]*$ ]]; then
        printf '이미지의 가로·세로 크기를 읽을 수 없습니다.\n' >&2
        exit 1
    fi
    jpeg_options=(-s format jpeg -s formatOptions 86)
    # sips -Z는 작은 이미지도 확대하므로 상한을 넘을 때만 사용한다.
    if (( width > max_pixels || height > max_pixels )); then
        jpeg_options+=(-Z "$max_pixels")
    fi
    sips "${jpeg_options[@]}" "$source_image" --out "$temporary_image" >/dev/null
elif command -v magick >/dev/null 2>&1; then
    magick "$source_image" -auto-orient -resize "${max_pixels}x${max_pixels}>" \
        -background white -alpha remove -alpha off -strip -quality 86 "$temporary_image"
else
    printf 'JPG 변환에는 macOS의 sips 또는 ImageMagick의 magick이 필요합니다.\n' >&2
    exit 1
fi

mv -f "$temporary_image" "$output_image"
printf '%s (%s bytes)\n' "$output_image" "$(wc -c < "$output_image" | tr -d '[:space:]')"
