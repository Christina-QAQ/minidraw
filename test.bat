@echo off
chcp 65001 >nul
cd /d "%~dp0"
setlocal

echo [MiniDraw] 先重新编译主程序，确保测试的是最新代码...
call build.bat
if errorlevel 1 exit /b 1

echo [MiniDraw] 正在编译测试代码...
javac -source 8 -target 8 -encoding UTF-8 -Xlint:-options -cp "out/main;out" -sourcepath src -d out src\minidraw\test\SelfTest.java src\minidraw\test\UiPreview.java src\minidraw\test\StudioTest.java src/minidraw/test/GraphTest.java src/minidraw/test/FormulaTest.java src/minidraw/test/SurfaceTest.java src/minidraw/test/SolidTest.java
if errorlevel 1 goto :fail

echo [MiniDraw] 正在运行 headless 自动测试...
java -Djava.awt.headless=true -cp "out/main;out" minidraw.ui.SolidTest
if errorlevel 1 goto :fail
java -Djava.awt.headless=true -cp "out/main;out" minidraw.ui.SurfaceTest
if errorlevel 1 goto :fail
java -Djava.awt.headless=true -cp "out/main;out" minidraw.ui.FormulaTest
if errorlevel 1 goto :fail
java -Djava.awt.headless=true -cp "out/main;out" minidraw.ui.GraphTest
if errorlevel 1 goto :fail
java -Djava.awt.headless=true -cp "out/main;out" minidraw.test.StudioTest
if errorlevel 1 goto :fail
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -Djava.awt.headless=true -cp "out/main;out" minidraw.test.SelfTest
if errorlevel 1 goto :fail

echo.
echo [MiniDraw] 自动测试全部通过。
goto :eof

:fail
echo.
echo [MiniDraw] 测试没有通过，请查看上面的输出。
exit /b 1
