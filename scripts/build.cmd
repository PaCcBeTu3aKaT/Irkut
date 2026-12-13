@echo off
java -Dfile.encoding=UTF-8 "%~dp0Build.java" "%~dp0.."
exit /b %errorlevel%
