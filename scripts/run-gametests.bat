@echo off
setlocal

cd /d "%~dp0.."

set "LOG_FILE=%TEMP%\dropzone-gametests-%RANDOM%-%RANDOM%.log"
call ".\gradlew.bat" runGameTestServer > "%LOG_FILE%" 2>&1
set "GRADLE_EXIT=%ERRORLEVEL%"
type "%LOG_FILE%"

if not "%GRADLE_EXIT%"=="0" (
    del "%LOG_FILE%"
    exit /b %GRADLE_EXIT%
)

findstr /R /C:"========= [1-9][0-9]* GAME TESTS COMPLETE" "%LOG_FILE%" >nul
set "TEST_EXIT=%ERRORLEVEL%"
del "%LOG_FILE%"
exit /b %TEST_EXIT%
