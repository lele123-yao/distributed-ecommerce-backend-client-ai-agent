@echo off
chcp 65001 >nul
setlocal
cd /d "%~dp0backend"

rem 优先使用项目内置 JDK（.tools 目录），否则使用系统 JAVA_HOME
if exist "%~dp0.tools\jdk\jdk-21.0.13.1+2\bin\java.exe" (
  set "JAVA_HOME=%~dp0.tools\jdk\jdk-21.0.13.1+2"
)
if defined JAVA_HOME (
  set "PATH=%JAVA_HOME%\bin;%PATH%"
)

if not exist "target\mall-admin.jar" (
  echo [1/2] 首次启动，正在打包后端，请稍候...
  call mvn -DskipTests package
  if errorlevel 1 (
    echo 打包失败，请检查 JDK 21 / Maven 是否安装正确
    pause
    exit /b 1
  )
)

echo [2/2] 启动后端：http://127.0.0.1:8080
if defined JAVA_HOME (
  "%JAVA_HOME%\bin\java.exe" -Dfile.encoding=UTF-8 -jar target\mall-admin.jar
) else (
  java -Dfile.encoding=UTF-8 -jar target\mall-admin.jar
)
pause
