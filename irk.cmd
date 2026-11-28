@echo off
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0irk.ps1" %*
exit /b %errorlevel%
