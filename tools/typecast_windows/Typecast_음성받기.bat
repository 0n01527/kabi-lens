@echo off
chcp 65001 >nul
rem Kabi Lens - Typecast voices (no Python needed). Double-click, paste the API key, Enter.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0typecast_download.ps1"
echo.
pause
