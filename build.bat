@echo off
chcp 65001 >nul
cd /d "%~dp0"
setlocal

if not exist out\main mkdir out\main
echo [MiniDraw] 正在编译源代码（需要 JDK 8 及以上）...
javac -source 8 -target 8 -encoding UTF-8 -Xlint:-options -cp "lib/*" -sourcepath src -d out\main src\minidraw\MiniDrawApp.java
if errorlevel 1 goto :fail

echo [MiniDraw] 正在打包可执行 jar...
pushd out\main
jar xf ../../lib/flatlaf.jar com META-INF/LICENSE META-INF/versions/9/com
if errorlevel 1 exit /b 1
jar xf ../../lib/gson.jar com
if errorlevel 1 exit /b 1
popd
copy /Y lib\NOTICE.txt out\main\META-INF\NOTICE.txt >nul
jar cfm MiniDraw.jar manifest.mf -C out\main minidraw -C out\main com -C out\main META-INF
if errorlevel 1 goto :fail

echo.
echo [MiniDraw] 构建成功：MiniDraw.jar
echo [MiniDraw] 运行方式：双击 run.bat，或在命令行执行 java -jar MiniDraw.jar
goto :eof

:fail
echo.
echo [MiniDraw] 构建失败，请检查上面的错误信息。
exit /b 1
