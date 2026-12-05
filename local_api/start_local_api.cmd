@echo off
setlocal
cd /d "%~dp0"
if not exist ".venv\Scripts\python.exe" (
    py -m venv .venv
    if errorlevel 1 goto failed
)
.venv\Scripts\python.exe -c "import fastapi,uvicorn,pydantic" >nul 2>&1
if errorlevel 1 (
    .venv\Scripts\python.exe -m pip install -r requirements.txt
    if errorlevel 1 goto failed
)
.venv\Scripts\python.exe server.py --seed
if errorlevel 1 goto failed
exit /b 0
:failed
echo Local API startup failed. See the error above.
pause
exit /b 1
