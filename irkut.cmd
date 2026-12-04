@echo off
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0irkut.ps1" %*
exit /b %errorlevel%
