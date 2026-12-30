# Guía de Firma Digital y Certificados — Veloce Browser (Windows)

## 1. Certificado incluido en compilaciones locales (autofirmado)
Las compilaciones locales portables incluyen `VeloceBrowser.exe` y `bin/veloce-native-host.exe` firmados con **Authenticode SHA-256 + sello de tiempo RFC 3161 (DigiCert)**.
- En **tus propios PCs**, ejecuta `certificado/Instalar-Certificado-Veloce.bat` para confiar en el certificado público (`VeloceBrowser-CodeSign.cer`) y eliminar las alertas de editor desconocido.
- Para verificar integridad en PowerShell:
  ```powershell
  Get-FileHash VeloceBrowser.exe -Algorithm SHA256
  Get-AuthenticodeSignature VeloceBrowser.exe
  ```

## 2. Cómo obtener un certificado público GRATUITO (sin alertas en ningún PC) con SignPath Foundation
[SignPath Foundation](https://signpath.org/) ofrece certificados de firma de código reconocidos por Microsoft de forma gratuita para proyectos Open Source en GitHub:

1. Asegúrate de que este repositorio sea **público**, tenga licencia **MPL-2.0** (`LICENSE`) y política de seguridad (`SECURITY.md`) — *ya incluidos*.
2. Solicita una cuenta gratuita en https://signpath.org/ indicando la URL de este repositorio y el workflow `.github/workflows/build-and-sign.yml`.
3. Una vez aprobada, añade el secreto `SIGNPATH_API_TOKEN` en **Settings → Secrets and variables → Actions** de este repositorio y activa el paso de SignPath en el workflow.

## 3. Cómo conectar un certificado CA comercial (Certum, Sectigo, DigiCert, Trusted Signing)
Si adquieres un certificado comercial `.pfx` (por ejemplo Certum Open Source Code Signing):
1. Convierte tu `.pfx` a Base64:
   ```powershell
   [Convert]::ToBase64String([IO.File]::ReadAllBytes("mi-certificado.pfx")) | Set-Clipboard
   ```
2. En GitHub ve a **Settings → Secrets and variables → Actions** y crea dos secretos:
   - `WIN_CERT_PFX_BASE64`: contenido Base64 de tu `.pfx`
   - `WIN_CERT_PASSWORD`: contraseña de tu `.pfx`
3. Cada vez que hagas push de un tag `v*` (por ejemplo `v1.2.0`), `.github/workflows/build-and-sign.yml` compilará, probará y firmará automáticamente `VeloceBrowser.exe` y `veloce-native-host.exe` con sello de tiempo DigiCert y generará `SHA256SUMS.txt`.
