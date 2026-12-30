#!/usr/bin/env bash
set -euo pipefail

SRC_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
INSTALL_DIR="${HOME}/.local/share/veloce-browser"
BIN_DIR="${HOME}/.local/bin"
APP_DIR="${HOME}/.local/share/applications"
ICON_DIR="${HOME}/.local/share/icons/hicolor/256x256/apps"

echo "Instalando Veloce Browser v1.2 (Mozilla Gecko 153 ESR — 0% Chromium)..."

mkdir -p "$INSTALL_DIR" "$BIN_DIR" "$APP_DIR" "$ICON_DIR"

# Preserve existing user profile if upgrading
if [ -d "$INSTALL_DIR/data" ]; then
  mv "$INSTALL_DIR/data" "/tmp/veloce-linux-data-backup.$$"
fi

rm -rf "$INSTALL_DIR/runtime" "$INSTALL_DIR/bin" "$INSTALL_DIR/extension" "$INSTALL_DIR/sync"
cp -a "$SRC_DIR/." "$INSTALL_DIR/"

if [ -d "/tmp/veloce-linux-data-backup.$$" ]; then
  rm -rf "$INSTALL_DIR/data"
  mv "/tmp/veloce-linux-data-backup.$$" "$INSTALL_DIR/data"
fi

chmod +x "$INSTALL_DIR/veloce-browser" "$INSTALL_DIR/bin/veloce-native-host" "$INSTALL_DIR/runtime/firefox" "$INSTALL_DIR/uninstall.sh"
ln -sf "$INSTALL_DIR/veloce-browser" "$BIN_DIR/veloce-browser"
cp "$INSTALL_DIR/veloce.png" "$ICON_DIR/veloce-browser.png"

cat > "$APP_DIR/veloce-browser.desktop" <<EOF
[Desktop Entry]
Version=1.0
Name=Veloce Browser
GenericName=Navegador Web
Comment=Navegador rápido, privado y seguro (Mozilla Gecko — 0% Chromium)
Exec=$INSTALL_DIR/veloce-browser %u
Icon=$ICON_DIR/veloce-browser.png
Terminal=false
Type=Application
Categories=Network;WebBrowser;
MimeType=text/html;text/xml;application/xhtml+xml;x-scheme-handler/http;x-scheme-handler/https;
StartupNotify=true
StartupWMClass=veloce-browser
EOF

command -v update-desktop-database >/dev/null 2>&1 && update-desktop-database "$APP_DIR" || true

echo ""
echo "¡Listo! Veloce Browser quedó instalado en: $INSTALL_DIR"
echo "Puedes abrirlo desde el menú de aplicaciones (Veloce Browser) o ejecutando:"
echo "  $INSTALL_DIR/veloce-browser"
