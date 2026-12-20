#!/usr/bin/env sh
# 拉取构建所需的第三方原生库（不纳入仓库，避免仓库里塞 56MB 二进制）
# 用法：sh scripts/fetch-deps.sh
set -eu

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
LIBS_DIR="$ROOT_DIR/app/libs"
AAR_NAME="sherpa-onnx-2.0.4.aar"
AAR_URL="https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.4/${AAR_NAME}"

mkdir -p "$LIBS_DIR"
if [ -f "$LIBS_DIR/$AAR_NAME" ]; then
  echo "[skip] $LIBS_DIR/$AAR_NAME 已存在"
  exit 0
fi

echo "[download] $AAR_URL"
curl -fL --retry 3 -o "$LIBS_DIR/$AAR_NAME" "$AAR_URL"
echo "[ok] 已下载到 $LIBS_DIR/$AAR_NAME"
echo "接下来：./gradlew assembleDebug"
