#!/usr/bin/env bash
# MiniDraw 启动脚本（Linux / macOS / Git Bash / MSYS2）
set -e
cd "$(dirname "$0")"

if [ ! -f MiniDraw.jar ]; then
    echo "[MiniDraw] 还没有构建过，正在先执行 build.sh ..."
    bash build.sh
fi

echo "[MiniDraw] 正在启动画图工具..."
java -jar MiniDraw.jar
