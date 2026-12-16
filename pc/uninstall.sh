#!/usr/bin/env bash
# Removes the NearDrop service and the DMS plugin for the current user.
# Keeps the config and the received files.
set -euo pipefail

systemctl --user disable --now neardropd.service 2>/dev/null || true
rm -f "$HOME/.local/bin/neardropd" "$HOME/.local/bin/neardropctl" \
    "$HOME/.config/systemd/user/neardropd.service"
rm -rf "$HOME/.config/dms/plugins/NearDrop" \
    "$HOME/.config/DankMaterialShell/plugins/NearDrop"
systemctl --user daemon-reload
echo "NearDrop removed. Config is kept in ~/.config/neardrop, files in ~/Pictures/NearDrop."
