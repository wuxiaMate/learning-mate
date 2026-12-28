@echo off
setlocal
rem Double-click to run the shared develop server and keep it up to date.
rem The steps are in tools\dev-server\dev-server.ps1. Keep this file ASCII: cmd misreads UTF-8 Korean text.
set "PSModulePath="
title devServer
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0tools\dev-server\dev-server.ps1"
set "launcher_exit=%errorlevel%"
echo.
pause
exit /b %launcher_exit%
