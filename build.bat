@echo off
chcp 65001 >nul
set JAVA_HOME=C:\Program Files\Eclipse Adoptium\jdk-21.0.3.9-hotspot
cd /d "%~dp0"
call gradlew.bat build --no-daemon
echo.
echo EXITCODE=%ERRORLEVEL%
echo JAR: %~dp0build\libs\
pause
