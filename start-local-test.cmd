@echo off
setlocal
rem Let Windows PowerShell find its own modules when launched from PowerShell 7.
set "PSModulePath="
rem Run from the checkout even when opened by double-clicking.
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0tools\start-local-test.ps1"
set "launcher_exit=%errorlevel%"
if not "%launcher_exit%"=="0" pause
exit /b %launcher_exit%
