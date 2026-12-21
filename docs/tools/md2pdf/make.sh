#!/bin/sh
# docs/*.md를 docs/pdf/*.pdf로 다시 만든다. 문서를 고치면 그 문서의 PDF도 다시 만든다. (CLAUDE.md)
# 사용: docs/tools/md2pdf/make.sh API PRD        (인자 없으면 docs/*.md 전부)
# 필요: Node, Google Chrome. 처음 한 번 이 폴더에서 npm install
set -e
HERE=$(cd "$(dirname "$0")" && pwd)
DOCS=$(cd "$HERE/../.." && pwd)
CHROME="/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
[ -d "$HERE/node_modules/marked" ] || (cd "$HERE" && npm install --silent)
if [ $# -eq 0 ]; then set -- $(cd "$DOCS" && ls *.md | sed 's/\.md$//'); fi
for d in "$@"; do
  node "$HERE/build.mjs" "$DOCS/$d.md" "$TMP/$d.html"
  "$CHROME" --headless=new --disable-gpu --user-data-dir="$TMP/chrome" --no-pdf-header-footer \
    --virtual-time-budget=8000 --print-to-pdf="$DOCS/pdf/$d.pdf" "file://$TMP/$d.html" 2>/dev/null
  echo "docs/pdf/$d.pdf"
done
