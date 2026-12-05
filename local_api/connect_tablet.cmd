@echo off
setlocal
set "ADB=D:\Android\Sdk\platform-tools\adb.exe"
if not exist "%ADB%" set "ADB=adb"
"%ADB%" -d reverse tcp:8000 tcp:8000
if errorlevel 1 (
    echo USB forwarding failed. Connect and unlock one physical tablet and allow USB debugging.
    pause
    exit /b 1
)
"%ADB%" -d reverse --list
echo USB forwarding configured. Keep the local server running.
pause
