@echo off
chcp 65001 >nul
setlocal
cd /d "%~dp0"

rem RocketMQ 发行版解压目录（包含 bin\mqnamesrv.cmd）
set "ROCKETMQ_HOME=%~dp0.tools\rocketmq\rocketmq-all-5.3.2-bin-release"

rem 优先使用项目内置 JDK
if exist "%~dp0.tools\jdk\jdk-21.0.13.1+2\bin\java.exe" (
  set "JAVA_HOME=%~dp0.tools\jdk\jdk-21.0.13.1+2"
)

if not exist "%ROCKETMQ_HOME%\bin\mqnamesrv.cmd" (
  echo 未找到 RocketMQ：请将 rocketmq-all-5.3.2-bin-release 解压到 .tools\rocketmq\ 目录
  pause
  exit /b 1
)

netstat -ano | findstr ":9876" >nul
if errorlevel 1 (
  echo [1/2] 启动 NameServer（端口 9876）...
  start "RocketMQ NameServer" /D "%ROCKETMQ_HOME%\bin" cmd /k mqnamesrv.cmd
) else (
  echo [1/2] NameServer 已在运行
)

rem 等 NameServer 起来后再启动 Broker
timeout /t 6 /nobreak >nul

netstat -ano | findstr ":10911" >nul
if errorlevel 1 (
  echo [2/2] 启动 Broker（端口 10911）...
  start "RocketMQ Broker" /D "%ROCKETMQ_HOME%\bin" cmd /k "mqbroker.cmd -n 127.0.0.1:9876 -c %ROCKETMQ_HOME%\conf\broker.conf"
) else (
  echo [2/2] Broker 已在运行
)

echo.
echo RocketMQ 启动完成，可关闭本窗口（不要关闭新打开的 NameServer / Broker 窗口）
pause
