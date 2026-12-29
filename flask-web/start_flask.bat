@echo off
title Klinik Pratama Sehat Bersama - Python Flask Web App
echo ============================================================
echo   Klinik Pratama Sehat Bersama (Python Flask + MySQL)
echo   URL: http://127.0.0.1:5000
echo ============================================================
cd /d "%~dp0"
if not exist ".venv\Scripts\python.exe" (
    echo Creating Python virtual environment and installing dependencies...
    python -m venv .venv
    .venv\Scripts\pip.exe install -r requirements.txt
)
.venv\Scripts\python.exe app.py
pause
