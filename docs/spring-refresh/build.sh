#!/usr/bin/env bash
#
# Builds one PDF per Markdown sheet with pandoc and headless Chrome.
# Run from anywhere: ./docs/spring-refresh/build.sh
set -euo pipefail

cd "$(dirname "$0")"

if ! command -v pandoc >/dev/null 2>&1; then
  echo "pandoc is required" >&2
  exit 1
fi

chrome=""
for candidate in google-chrome google-chrome-stable chromium chromium-browser; do
  if command -v "$candidate" >/dev/null 2>&1; then
    chrome="$candidate"
    break
  fi
done

if [ -z "$chrome" ]; then
  echo "A Chrome/Chromium binary is required for PDF printing" >&2
  exit 1
fi

shopt -s nullglob
for md in [0-9][0-9]-*.md; do
  html="${md%.md}.html"
  pdf="${md%.md}.pdf"

  pandoc "$md" \
    --from markdown+smart \
    --to html5 \
    --standalone \
    --toc \
    --toc-depth=2 \
    --syntax-highlighting=tango \
    --css=style.css \
    --metadata lang=en \
    -o "$html"

  "$chrome" \
    --headless=new \
    --no-sandbox \
    --disable-gpu \
    --no-pdf-header-footer \
    --print-to-pdf="$PWD/$pdf" \
    "file://$PWD/$html" >/dev/null 2>&1

  rm -f "$html"
  echo "built $pdf"
done
