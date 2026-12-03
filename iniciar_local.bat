@echo off
setlocal
title Master Martini - Eureka, Identidad, Contenido y Gateway (local)
powershell.exe -NoLogo -NoProfile -ExecutionPolicy Bypass -File "%~dp0iniciar_local.ps1"
set "resultado=%errorlevel%"
pause
exit /b %resultado%
