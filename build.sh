#!/usr/bin/env bash
# MiniDraw 构建脚本（Linux / macOS / Git Bash / MSYS2）
set -e
cd "$(dirname "$0")"

mkdir -p out/main
echo "[MiniDraw] 正在编译源代码（需要 JDK 8 及以上）..."
javac -source 8 -target 8 -encoding UTF-8 -Xlint:-options \
    -cp "lib/*" -sourcepath src -d out/main src/minidraw/MiniDrawApp.java

echo "[MiniDraw] 正在打包可执行 jar..."
(cd out/main && jar xf ../../lib/flatlaf.jar com META-INF/LICENSE META-INF/versions/9/com && jar xf ../../lib/gson.jar com && cp ../../lib/NOTICE.txt META-INF/NOTICE.txt)
jar cfm MiniDraw.jar manifest.mf -C out/main minidraw -C out/main com -C out/main META-INF

echo ""
echo "[MiniDraw] 构建成功：MiniDraw.jar"
echo "[MiniDraw] 运行方式：bash run.sh 或 java -jar MiniDraw.jar"
