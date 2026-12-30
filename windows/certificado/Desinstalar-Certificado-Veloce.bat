@echo off
title Desinstalar Certificado de Veloce Browser
echo ==========================================================
echo   DESINSTALADOR DE CERTIFICADO - VELOCE BROWSER
echo ==========================================================
echo.

net session >nul 2>&1
if %errorlevel% neq 0 (
    echo Solicitando permisos de Administrador...
    powershell -NoProfile -Command "Start-Process -FilePath '%~f0' -Verb RunAs"
    exit /b
)

certutil -delstore Root 13CD134A132B060288ADE674D7415B9C0BFD026F
certutil -delstore TrustedPublisher 13CD134A132B060288ADE674D7415B9C0BFD026F

echo.
echo Certificado de Veloce Browser eliminado de este equipo.
echo.
pause
