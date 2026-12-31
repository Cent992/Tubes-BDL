@echo off
title Klinik Pratama Sehat Bersama - Flask MVC App
cd /d "%~dp0"
if not exist ".venv\Scripts\python.exe" (
    python -m venv .venv
    .venv\Scripts\pip.exe install -r requirements.txt
)
.venv\Scripts\python.exe app.py
pause
