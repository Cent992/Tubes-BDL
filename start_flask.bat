@echo off
title Klinik Pratama Sehat Bersama - Python Flask Web App
echo ============================================================
echo   Klinik Pratama Sehat Bersama (Python Flask + MySQL)
echo   URL: http://127.0.0.1:5000
echo ============================================================
cd /d "%~dp0klinik-flask"
"%~dp0klinik-flask\.venv\Scripts\python.exe" app.py
pause
