@echo off
chcp 65001 >nul
cd /d "%~dp0"
setlocal

echo [MiniDraw] 先重新编译主程序，确保截图反映最新界面...
call build.bat
if errorlevel 1 exit /b 1

echo [MiniDraw] 正在编译截图工具...
javac -source 8 -target 8 -encoding UTF-8 -Xlint:-options -cp "out/main;out" -sourcepath src -d out src\minidraw\test\UiPreview.java
if errorlevel 1 goto :fail

echo [MiniDraw] 正在生成界面截图 docs\screenshot.png ...
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -cp "out/main;out" minidraw.test.UiPreview docs\screenshot.png
if errorlevel 1 goto :fail

echo [MiniDraw] 界面截图已更新。
goto :eof

:fail
echo.
echo [MiniDraw] 生成截图失败，请查看上面的输出。
exit /b 1
