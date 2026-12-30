#!/usr/bin/env bash
set -euo pipefail

rm -rf "${HOME}/.local/share/veloce-browser"
rm -f "${HOME}/.local/bin/veloce-browser"
rm -f "${HOME}/.local/share/applications/veloce-browser.desktop"
rm -f "${HOME}/.local/share/icons/hicolor/256x256/apps/veloce-browser.png"
rm -f "${HOME}/.mozilla/native-messaging-hosts/veloce_desktop.json"

command -v update-desktop-database >/dev/null 2>&1 && update-desktop-database "${HOME}/.local/share/applications" || true

echo "Veloce Browser ha sido desinstalado limpiamente."
