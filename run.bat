@echo off
chcp 65001 >nul
cd /d "%~dp0"
setlocal

if not exist MiniDraw.jar (
    echo [MiniDraw] 还没有构建过，正在先执行 build.bat ...
    call build.bat
    if errorlevel 1 exit /b 1
)

echo [MiniDraw] 正在启动画图工具...
java -jar MiniDraw.jar
