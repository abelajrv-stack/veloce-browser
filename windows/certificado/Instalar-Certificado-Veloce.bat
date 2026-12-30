@echo off
title Instalar Certificado de Veloce Browser
echo ==========================================================
echo   INSTALADOR DE CERTIFICADO - VELOCE BROWSER (WINDOWS)
echo ==========================================================
echo.
echo Este script instala el certificado publico de Veloce Browser
echo en los almacenes de confianza de este equipo para que Windows
echo verifique la firma digital sin advertencias.
echo.
echo Huella SHA-1: 13CD134A132B060288ADE674D7415B9C0BFD026F
echo.

net session >nul 2>&1
if %errorlevel% neq 0 (
    echo Solicitando permisos de Administrador...
    powershell -NoProfile -Command "Start-Process -FilePath '%~f0' -Verb RunAs"
    exit /b
)

set "CERT_FILE=%~dp0VeloceBrowser-CodeSign.cer"
if not exist "%CERT_FILE%" (
    echo ERROR: No se encontro %CERT_FILE%
    pause
    exit /b 1
)

certutil -addstore -f Root "%CERT_FILE%"
certutil -addstore -f TrustedPublisher "%CERT_FILE%"

echo.
echo Listo! Certificado de Veloce Browser instalado correctamente.
echo Puedes desinstalarlo en cualquier momento con Desinstalar-Certificado-Veloce.bat
echo.
pause
