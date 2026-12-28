@echo off
setlocal
rem Double-click to start everything, PC and phone. Run it again to restart.
rem The steps are in tools\restart-all.ps1. Keep this file ASCII: cmd misreads UTF-8 Korean text.
set "PSModulePath="
title hawsanMate
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0tools\restart-all.ps1"
set "launcher_exit=%errorlevel%"
echo.
pause
exit /b %launcher_exit%
