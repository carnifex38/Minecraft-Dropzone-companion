@echo off
cd /d "%~dp0"
echo Building and launching Dropzone test client...
call ".\gradlew.bat" runClient
echo.
echo Client closed (exit code %ERRORLEVEL%).
pause
