@echo off
setlocal
rem Double-click to stop the shared develop server. The database is kept.
rem The steps are in tools\dev-server\dev-server.ps1. Keep this file ASCII: cmd misreads UTF-8 Korean text.
set "PSModulePath="
title devServer-stop
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0tools\dev-server\dev-server.ps1" stop
set "launcher_exit=%errorlevel%"
echo.
pause
exit /b %launcher_exit%
