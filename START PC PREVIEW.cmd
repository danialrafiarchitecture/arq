@echo off
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0Launch PC Preview.ps1"
if errorlevel 1 pause
