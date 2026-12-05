@echo off
setlocal
cd /d "%~dp0"
if not exist ".venv\Scripts\python.exe" (
    echo Run start_local_api.cmd first to prepare the Python environment.
    pause
    exit /b 1
)
.venv\Scripts\python.exe test_http.py
if errorlevel 1 (
    echo Local HTTP tests failed.
    pause
    exit /b 1
)
pause
