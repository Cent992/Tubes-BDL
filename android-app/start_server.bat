@echo off
title Klinik Pratama Sehat Bersama - Laravel REST API
cd /d "%~dp0klinik-api-live"
echo Starting PHP Laravel REST API on http://0.0.0.0:8000/api/ ...
echo Kotlin Android Emulator API URL: http://10.0.2.2:8000/api/
echo Press Ctrl+C to stop.
"%~dp0tools\php83\php.exe" artisan serve --host=0.0.0.0 --port=8000
pause
