#!/usr/bin/env bash
# MiniDraw 自动测试脚本（Linux / macOS / Git Bash / MSYS2）
set -e
cd "$(dirname "$0")"

echo "[MiniDraw] 先重新编译主程序，确保测试的是最新代码..."
bash build.sh

echo "[MiniDraw] 正在编译测试代码..."
javac -source 8 -target 8 -encoding UTF-8 -Xlint:-options \
    -cp "out/main:out" -sourcepath src -d out \
    src/minidraw/test/SelfTest.java src/minidraw/test/UiPreview.java src/minidraw/test/StudioTest.java src/minidraw/test/GraphTest.java src/minidraw/test/FormulaTest.java src/minidraw/test/SurfaceTest.java src/minidraw/test/SolidTest.java

echo "[MiniDraw] 正在运行 headless 自动测试..."
java -Djava.awt.headless=true -cp "out/main:out" minidraw.ui.SolidTest
java -Djava.awt.headless=true -cp "out/main:out" minidraw.ui.SurfaceTest
java -Djava.awt.headless=true -cp "out/main:out" minidraw.ui.FormulaTest
java -Djava.awt.headless=true -cp "out/main:out" minidraw.ui.GraphTest
java -Djava.awt.headless=true -cp "out/main:out" minidraw.test.StudioTest
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -Djava.awt.headless=true -cp "out/main:out" minidraw.test.SelfTest

echo ""
echo "[MiniDraw] 自动测试全部通过。"
