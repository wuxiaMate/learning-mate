@echo off
setlocal
rem Double-click to open the phone-test URL (Tailscale). The steps are in tools\phone-tunnel.ps1.
rem Keep this file ASCII: cmd misreads UTF-8 Korean text.
set "PSModulePath="
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0tools\phone-tunnel.ps1"
set "launcher_exit=%errorlevel%"
echo.
pause
exit /b %launcher_exit%
