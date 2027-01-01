@echo off
chcp 65001 >nul
cd /d "%~dp0"

rem Always put the latest built mod into .minecraft\mods before launching.
if exist "build\libs\tapefeeder-1.0.0.jar" copy /Y "build\libs\tapefeeder-1.0.0.jar" "%APPDATA%\.minecraft\mods\tapefeeder-1.0.0.jar" >nul
if exist "tapefeeder-1.0.0.jar" copy /Y "tapefeeder-1.0.0.jar" "%APPDATA%\.minecraft\mods\tapefeeder-1.0.0.jar" >nul

where node >nul 2>nul
if errorlevel 1 (
  echo Node.js не найден. Запусти игру вручную через TLauncher: профиль fabric-loader-1.21.11.
  pause
  exit /b 1
)

if not exist "tools\node_modules\minecraft-launcher-core" (
  echo Первый запуск: устанавливаю launcher-зависимость...
  pushd "%~dp0tools"
  call npm install --omit=dev --no-audit --no-fund
  popd
)

node "%~dp0tools\launch.cjs" %*
if errorlevel 1 pause
