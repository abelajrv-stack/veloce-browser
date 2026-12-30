# Política de Seguridad — Veloce Browser

## Principios de seguridad
- **Sin Chromium ni telemetría**: Veloce utiliza Mozilla GeckoView (Android) y Mozilla Gecko ESR (Windows) con telemetría desactivada y protección estricta contra rastreo (ETP Strict).
- **Aislamiento de incógnito**: las sesiones privadas usan contextos aislados (`usePrivateMode(true)` en Android con `FLAG_SECURE` y bloqueo biométrico opcional; ventanas privadas en Windows) y **nunca** se sincronizan con la nube.
- **Reglas estrictas de Firestore**: los datos sincronizados bajo `/users/{userId}` solo son accesibles por su propietario autenticado.
- **Compilaciones verificables**: las versiones compiladas de Windows incluyen firmas Authenticode SHA-256 con sello de tiempo RFC 3161 y sumas de verificación `SHA256SUMS.txt`.

## Política de firma de código (SignPath / Code Signing Policy)
- Los artefactos de lanzamiento se compilan exclusivamente desde este repositorio público mediante GitHub Actions.
- Ninguna clave privada de firma se almacena en el repositorio ni en el código fuente.
- El equipo del proyecto revisa todo cambio antes de publicarlo en una versión firmada.

## Reporte de vulnerabilidades
Si encuentras un problema de seguridad en Veloce Browser, abre un reporte privado mediante la pestaña **Security → Advisories** de este repositorio de GitHub o crea un issue sin publicar exploits activos hasta que exista corrección.
