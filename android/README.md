# Veloce Browser (Android • GeckoView)

Navegador web nativo para Android construido en **Kotlin**, **Jetpack Compose (Material 3 / Material You)** y **Mozilla GeckoView**, diseñado para ser rápido, privado, seguro y cómodo de usar con una sola mano.

## Características principales

- **Motor Mozilla GeckoView (Firefox Engine)**: independiente de Chromium, con protección contra rastreo mejorada (ETP estricto), aislamiento de cookies de terceros y Safe Browsing.
- **Escudo Veloce integrado (`veloce_shield` WebExtension)**:
  - Bloqueo de anuncios, rastreadores, píxeles y scripts de telemetría a nivel de red (`webRequestBlocking`) + ocultación cosmética por CSS.
  - **Listas de filtros personalizables tipo EasyList / uBlock**: paquetes activables (Anuncios, Rastreadores, Redes Sociales, Avisos de Cookies), reglas personalizadas (`||dominio^`, `@@||sitio^`, `##.selector`), lista blanca por sitio e importación desde URL.
  - **Modo oscuro forzado inteligente** para páginas claras, preservando colores naturales de fotos, videos y SVG.
  - **Modo lector sin distracciones** con ajuste de tamaño de fuente y temas (Oscuro, Sepia, Claro).
  - **Traductor integrado de páginas web**: traduce en vivo conservando el diseño original (Español, Inglés, Portugués, Francés, Alemán, Italiano) con botón de restaurar idioma original.
- **Pestañas múltiples + Modo Incógnito blindado**:
  - Sesiones aisladas con `usePrivateMode(true)`, sin guardar historial ni cookies persistentes.
  - **Bloqueo biométrico (huella / rostro / PIN)** automático al salir de la app y **`FLAG_SECURE`** para impedir capturas de pantalla y vistas previas en apps recientes.
- **Seguridad avanzada**:
  - **HTTPS-Only** (forzar conexiones cifradas).
  - Bloqueo de ventanas emergentes (**pop-ups**) no solicitadas.
  - Botón de **borrado rápido (Incinerar)** que cierra todas las pestañas y limpia cookies, caché, almacenamiento web e historial en un toque.
  - Opción de borrado automático al salir de la app.
- **Productividad y herramientas versátiles**:
  - **Gestos táctiles en la barra inferior**: desliza a izquierda/derecha para cambiar de pestaña con vibración háptica y hacia arriba para abrir el selector de pestañas.
  - **Picture-in-Picture (PiP)** para videos (activación manual desde el menú y automática al salir desde pantalla completa).
  - **Vista dividida (Split View)** con dos sesiones independientes de GeckoView (vertical en retrato, horizontal en paisaje).
  - **Escáner de códigos QR offline** con CameraX + ZXing (sin dependencias de Google Play Services).
  - **Buscar en la página**, **marcadores, historial, gestor de descargas** (Room + `DownloadManager`), **modo escritorio** y **accesos rápidos (Speed Dial)** personalizables.
- **Interfaz ergonómica para una mano**: barra de direcciones inferior, menú rápido por cuadrícula, tema Material You (colores dinámicos en Android 12+) y tema oscuro violeta exclusivo para incógnito.

## Compilación

```bash
./gradlew testDebugUnitTest assembleDebug
```

Los APK generados se guardan en `app/build/outputs/apk/debug/`:
- `app-arm64-v8a-debug.apk` (recomendado para la mayoría de teléfonos Android modernos)
- `app-armeabi-v7a-debug.apk` (dispositivos ARM de 32 bits)
- `app-x86_64-debug.apk` (emuladores x86_64)
- `app-universal-debug.apk` (compatible con todas las arquitecturas)
