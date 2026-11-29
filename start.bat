@echo off
chcp 65001 >nul
cd /d "%~dp0"

echo ============================================
echo   AI 商城运营管理后台 - 一键启动（Windows）
echo   请确保 MySQL(3307) 与 Redis(6379) 已启动
echo ============================================

rem ---- MinIO：9000 未监听时启动内置服务 ----
netstat -ano | findstr ":9000" >nul
if errorlevel 1 (
  if exist "%~dp0.tools\minio.exe" (
    echo [0/3] 启动 MinIO（API 9000 / 控制台 9001）...
    start "mall-minio" /D "%~dp0" cmd /c "set MINIO_ROOT_USER=minioadmin&&set MINIO_ROOT_PASSWORD=minioadmin&&.tools\minio.exe server .tools\minio-data --address :9000 --console-address :9001"
  )
)

rem ---- RocketMQ：9876/10911 未监听时启动内置服务（可选，未启动后端自动降级）----
set "ROCKETMQ_HOME=%~dp0.tools\rocketmq\rocketmq-all-5.3.2-bin-release"
if exist "%~dp0.tools\jdk\jdk-21.0.13.1+2\bin\java.exe" set "JAVA_HOME=%~dp0.tools\jdk\jdk-21.0.13.1+2"
if exist "%ROCKETMQ_HOME%\bin\mqnamesrv.cmd" (
  netstat -ano | findstr ":9876" >nul
  if errorlevel 1 (
    echo [0/3] 启动 RocketMQ NameServer（9876）...
    start "RocketMQ NameServer" /D "%ROCKETMQ_HOME%\bin" cmd /k mqnamesrv.cmd
    timeout /t 6 /nobreak >nul
  )
  netstat -ano | findstr ":10911" >nul
  if errorlevel 1 (
    echo [0/3] 启动 RocketMQ Broker（10911）...
    start "RocketMQ Broker" /D "%ROCKETMQ_HOME%\bin" cmd /k "mqbroker.cmd -n 127.0.0.1:9876 -c %ROCKETMQ_HOME%\conf\broker.conf"
  )
)

start "mall-backend" cmd /c "%~dp0start-backend.bat"
echo 等待后端启动（约 25 秒）...
timeout /t 25 /nobreak >nul

start "mall-frontend" cmd /c "%~dp0start-frontend.bat"
echo 等待前端启动（约 8 秒）...
timeout /t 8 /nobreak >nul

echo 正在打开浏览器：http://127.0.0.1:5173
start "" "http://127.0.0.1:5173"
exit /b 0
