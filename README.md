# Veloce Browser (Android & Windows — 0% Chromium)

**Veloce Browser** es un navegador web rápido, privado, seguro y versátil basado **100% en Mozilla Gecko** (GeckoView en Android y Gecko 153 ESR en Windows — cero Chromium), con sincronización en la nube vía Firebase Auth y Cloud Firestore.

## Estructura del repositorio

- [`android/`](android/) — App nativa de Android en Kotlin, Jetpack Compose (Material 3 / Material You) y Mozilla GeckoView 138.
- [`windows/`](windows/) — Versión portable de Windows 64 bits con lanzador y host nativo en Go, 5 diseños intercambiables (Vertical/Zen, Clásico, Barra Inferior, Minimalista Flotante y Compacto 1 Línea), 5 temas visuales y WebExtension integrada.
- [`android/firestore.rules`](android/firestore.rules) — Reglas de seguridad por usuario para sincronización en Cloud Firestore.
- [`.github/workflows/build-and-sign.yml`](.github/workflows/build-and-sign.yml) — Integración continua, pruebas unitarias y firma Authenticode automática para Windows.

## Características destacadas

- **Escudo Veloce integrado**: AdBlock en red + filtros cosméticos, 4 paquetes EasyList/EasyPrivacy/Social/Cookies, reglas personalizadas (`||dominio^`, `@@||sitio^`, `##.selector`), lista blanca por sitio e importación desde URL.
- **Privacidad estricta**: ETP estricto, HTTPS-Only, bloqueo de pop-ups, modo incógnito real (con bloqueo biométrico + `FLAG_SECURE` en Android) y botón de borrado rápido (**Incinerar**).
- **Productividad**: 5 diseños intercambiables en Windows, barra inferior con gestos táctiles en Android, Vista Dividida, Modo Oscuro Web inteligente, Modo Lector, Traductor integrado (6 idiomas), Picture-in-Picture y escáner QR offline en Android.
- **Sincronización Windows ↔ Android**: Inicio de sesión con Google para sincronizar marcadores, historial normal, accesos rápidos, filtros y ajustes (nunca incógnito).

## Seguridad y Firma de Código

Consulta [`SECURITY.md`](SECURITY.md) y [`CODE_SIGNING.md`](CODE_SIGNING.md) para información sobre verificación de firmas digitales Authenticode, hashes `SHA256SUMS.txt` y firma pública con **SignPath Foundation** o certificados CA comerciales.

## Licencia

Distribuido bajo licencia **Mozilla Public License 2.0 (MPL-2.0)**. Consulta [`LICENSE`](LICENSE).
