@echo off
chcp 65001 >nul
setlocal
cd /d "%~dp0frontend"

if not exist node_modules (
  echo 首次启动，正在安装前端依赖，请稍候...
  call npm install
  if errorlevel 1 (
    echo 依赖安装失败，请检查 Node.js 是否安装正确
    pause
    exit /b 1
  )
)

echo 启动前端：http://127.0.0.1:5173
call npm run dev -- --host 127.0.0.1
pause
