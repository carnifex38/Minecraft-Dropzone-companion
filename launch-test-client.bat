@echo off
REM Launches the Dropzone mod's test client (gradlew runClient).
REM %~dp0 resolves to this file's own folder, so it works no matter where it's launched from
REM (e.g. a desktop shortcut whose "Start in" folder might differ).
cd /d "%~dp0"
echo Building and launching Dropzone test client...
call gradlew.bat runClient
echo.
echo Client closed (exit code %ERRORLEVEL%).
pause
