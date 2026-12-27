#!/usr/bin/env bash
# Removes the NearDrop service, the AirDrop engine, the DMS plugin and the file manager menus
# for the current user. Keeps the config and the received files.
set -euo pipefail

systemctl --user disable --now neardropd.service 2>/dev/null || true
DATA_HOME="${XDG_DATA_HOME:-$HOME/.local/share}"
rm -f "$HOME/.local/bin/neardropd" "$HOME/.local/bin/neardropctl" "$HOME/.local/bin/neardrop-ui" \
    "$HOME/.local/bin/neardrop-app" "$HOME/.local/bin/neardrop-overlay" \
    "$HOME/.config/systemd/user/neardropd.service" \
    "$DATA_HOME/applications/neardrop.desktop" \
    "$DATA_HOME/icons/hicolor/scalable/apps/neardrop.svg" \
    "$DATA_HOME/kio/servicemenus/neardrop-send.desktop" \
    "$DATA_HOME/nautilus/scripts/Send with NearDrop" \
    "$DATA_HOME/nemo/actions/neardrop.nemo_action"
rm -rf "$DATA_HOME/neardrop/ui" "$DATA_HOME/neardrop/airdrop" "$DATA_HOME/neardrop/vendor" \
    "$DATA_HOME/neardrop/airdrop.new" "$DATA_HOME/neardrop/vendor.new"
rmdir "$DATA_HOME/neardrop" 2>/dev/null || true
rm -rf "$HOME/.config/dms/plugins/NearDrop" \
    "$HOME/.config/DankMaterialShell/plugins/NearDrop"
systemctl --user daemon-reload
echo "NearDrop removed. Config is kept in ~/.config/neardrop, files in ~/Pictures/NearDrop."
