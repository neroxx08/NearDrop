#!/usr/bin/env bash
# NearDrop for Linux (DMS / Dux 2.x): installer and manager.
#
# Usage:
#   ./install.sh                 open the interactive menu
#   ./install.sh install         install or update everything
#   ./install.sh update          update files, plugin and restart the service
#   ./install.sh status          versions of the source, installed files and service
#   ./install.sh doctor          full check (versions, service, plugin, AirDrop, firewall...)
#   ./install.sh restart         restart neardropd
#   ./install.sh logs            show the last service logs
#   ./install.sh plugin          reinstall the DMS plugin only
#   ./install.sh firewall        open ports 8787/tcp, 8787/udp and AirDrop 8771/tcp (firewalld or ufw)
#   ./install.sh uninstall       remove NearDrop (keeps config and received files)
#
# Environment overrides (for tests): NEARDROP_BIN_DIR, NEARDROP_PLUGIN_DIR,
# NEARDROP_LIB_DIR, NEARDROP_PORT, XDG_DATA_HOME, XDG_CONFIG_HOME.

set -u

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SERVICE_NAME="neardropd"
PORT_TCP=8787
PORT_UDP=8787
PORT_AIRDROP=8771
PLUGIN_FILES="plugin.json NearDropIcon.png NearDropSparkles.qml NearDropPill.qml NearDropWidget.qml NearDropPopout.qml NearDropSendTab.qml NearDropReceiveTab.qml NearDropDeviceTab.qml NearDropSettingsTab.qml NearDropSettings.qml assets/NearDropLogo.png assets/NearDropLogoDark.png"

BIN_DIR="${NEARDROP_BIN_DIR:-$HOME/.local/bin}"
CONFIG_HOME="${XDG_CONFIG_HOME:-$HOME/.config}"
UNIT_DIR="$CONFIG_HOME/systemd/user"
DMS2_PLUGIN_DIR="$CONFIG_HOME/dms/plugins/NearDrop"
DMS1_PLUGIN_DIR="$CONFIG_HOME/DankMaterialShell/plugins/NearDrop"
NEARDROP_CONFIG_DIR="${NEARDROP_CONFIG_DIR:-$CONFIG_HOME/neardrop}"
DATA_HOME="${XDG_DATA_HOME:-$HOME/.local/share}"
LIB_DIR="${NEARDROP_LIB_DIR:-$DATA_HOME/neardrop}"
LEGACY_UI_DIR="$DATA_HOME/neardrop/ui"
ICON_DIR="$DATA_HOME/icons/hicolor/scalable/apps"
APPS_DIR="$DATA_HOME/applications"
SERVICE_MENU_DIR="$DATA_HOME/kio/servicemenus"
NAUTILUS_SCRIPTS_DIR="$DATA_HOME/nautilus/scripts"
NEMO_ACTIONS_DIR="$DATA_HOME/nemo/actions"

if [ -t 1 ]; then
    C_RESET=$'\033[0m'
    C_BOLD=$'\033[1m'
    C_GREEN=$'\033[32m'
    C_YELLOW=$'\033[33m'
    C_RED=$'\033[31m'
    C_BLUE=$'\033[34m'
else
    C_RESET=""
    C_BOLD=""
    C_GREEN=""
    C_YELLOW=""
    C_RED=""
    C_BLUE=""
fi

step() { printf '%s==>%s %s\n' "$C_BLUE$C_BOLD" "$C_RESET" "$*"; }
ok()   { printf '  %s[ OK ]%s %s\n' "$C_GREEN" "$C_RESET" "$*"; }
warn() { printf '  %s[WARN]%s %s\n' "$C_YELLOW" "$C_RESET" "$*"; }
fail() { printf '  %s[FAIL]%s %s\n' "$C_RED" "$C_RESET" "$*"; }
info() { printf '  %s[info]%s %s\n' "$C_BLUE" "$C_RESET" "$*"; }

pause() {
    if [ -t 0 ]; then
        read -r -p "Press Enter to continue... " _ || true
    fi
}

# ---------------------------------------------------------------------------
# Version helpers
# ---------------------------------------------------------------------------

# Version of the files in this folder (what Update will install).
source_version() {
    grep -m1 '^VERSION = ' "$SCRIPT_DIR/neardropd" 2>/dev/null | sed -E 's/.*"([^"]+)".*/\1/'
}

# Version of the installed binary, read from the file (safe: never runs it).
installed_version() {
    grep -m1 '^VERSION = ' "$BIN_DIR/neardropd" 2>/dev/null | sed -E 's/.*"([^"]+)".*/\1/'
}

installed_ctl_version() {
    grep -m1 '^VERSION = ' "$BIN_DIR/neardropctl" 2>/dev/null | sed -E 's/.*"([^"]+)".*/\1/'
}

config_port() {
    if [ -n "${NEARDROP_PORT:-}" ]; then
        echo "$NEARDROP_PORT"
        return
    fi
    local port
    port="$(python3 - "$NEARDROP_CONFIG_DIR/config.json" <<'EOF' 2>/dev/null
import json, sys
try:
    print(int(json.load(open(sys.argv[1])).get("port", 8787)))
except Exception:
    print(8787)
EOF
)"
    echo "${port:-8787}"
}

# Version answered by the running service (empty when it does not answer).
service_version() {
    command -v curl >/dev/null 2>&1 || return 0
    curl -s --max-time 1 "http://127.0.0.1:$(config_port)/v1/admin/status" 2>/dev/null | python3 -c '
import json, sys
try:
    print(json.load(sys.stdin).get("version", ""))
except Exception:
    pass
' 2>/dev/null
}

service_json() {
    command -v curl >/dev/null 2>&1 || return 0
    curl -s --max-time 1 "http://127.0.0.1:$(config_port)/v1/admin/status" 2>/dev/null
}

# AirDrop radio probe (fresh check, can take a few seconds with slow radios).
airdrop_setup_json() {
    command -v curl >/dev/null 2>&1 || return 0
    curl -s --max-time 20 "http://127.0.0.1:$(config_port)/v1/admin/airdrop?check=1" 2>/dev/null
}

service_active() {
    command -v systemctl >/dev/null 2>&1 || return 1
    systemctl --user is-active --quiet "$SERVICE_NAME.service" 2>/dev/null
}

plugin_version() {
    [ -f "$1/plugin.json" ] || return 0
    grep -m1 '"version"' "$1/plugin.json" 2>/dev/null | sed -E 's/.*"version"[[:space:]]*:[[:space:]]*"([^"]+)".*/\1/'
}

# Folder where the Dux 2.x / DMS 2.x plugin must go.
plugin_targets() {
    if [ -n "${NEARDROP_PLUGIN_DIR:-}" ]; then
        echo "$NEARDROP_PLUGIN_DIR"
        return
    fi
    echo "$DMS2_PLUGIN_DIR"
}

require_sources() {
    local missing=0 f name
    for f in \
        "$SCRIPT_DIR/neardropd" \
        "$SCRIPT_DIR/neardropctl" \
        "$SCRIPT_DIR/systemd/neardropd.service"; do
        if [ ! -f "$f" ]; then
            fail "Missing file: $f"
            missing=1
        fi
    done
    if [ ! -f "$SCRIPT_DIR/airdrop/__init__.py" ]; then
        fail "Missing file: $SCRIPT_DIR/airdrop/__init__.py"
        missing=1
    fi
    for name in $PLUGIN_FILES; do
        if [ ! -f "$SCRIPT_DIR/dms-plugin/NearDrop/$name" ]; then
            fail "Missing file: $SCRIPT_DIR/dms-plugin/NearDrop/$name"
            missing=1
        fi
    done
    [ "$missing" -eq 0 ]
}

# ---------------------------------------------------------------------------
# Actions
# ---------------------------------------------------------------------------

remove_legacy_install() {
    # SimpleDrop 0.2.x used another service name and took the same port 8787.
    local found=0
    if command -v systemctl >/dev/null 2>&1 && systemctl --user disable --now simpledropd.service >/dev/null 2>&1; then
        found=1
    fi
    if [ -f "$UNIT_DIR/simpledropd.service" ] || [ -f "$BIN_DIR/simpledropd" ] || [ -f "$BIN_DIR/simpledropctl" ]; then
        found=1
    fi
    if [ -d "$CONFIG_HOME/dms/plugins/SimpleDrop" ] || [ -d "$CONFIG_HOME/DankMaterialShell/plugins/SimpleDrop" ]; then
        found=1
    fi
    if [ "$found" -eq 0 ]; then
        return 0
    fi
    step "Removing the old SimpleDrop install (old service, binaries and plugin)"
    if command -v pkill >/dev/null 2>&1; then
        pkill -f "$BIN_DIR/simpledropd" >/dev/null 2>&1 || true
    fi
    rm -f "$UNIT_DIR/simpledropd.service" "$BIN_DIR/simpledropd" "$BIN_DIR/simpledropctl"
    rm -rf "$CONFIG_HOME/dms/plugins/SimpleDrop" "$CONFIG_HOME/DankMaterialShell/plugins/SimpleDrop"
    if command -v systemctl >/dev/null 2>&1; then
        systemctl --user daemon-reload >/dev/null 2>&1 || true
    fi
    ok "Old SimpleDrop service, binaries and DMS plugin removed (old config and received files are kept)."
}

install_binaries() {
    install -d -m 0755 "$BIN_DIR"
    install -m 0755 "$SCRIPT_DIR/neardropd" "$BIN_DIR/neardropd"
    install -m 0755 "$SCRIPT_DIR/neardropctl" "$BIN_DIR/neardropctl"
    # 1.0.1 removed the separate GTK settings app; 1.0.3 removes the fullscreen overlay.
    rm -f "$BIN_DIR/neardrop-app" "$BIN_DIR/neardrop-ui" "$BIN_DIR/neardrop-overlay"
    install -d -m 0755 "$UNIT_DIR"
    # Use the real binary folder (NEARDROP_BIN_DIR or ~/.local/bin) in the unit.
    local unit_tmp
    unit_tmp="$(mktemp)"
    sed "s|ExecStart=%h/.local/bin/neardropd|ExecStart=$BIN_DIR/neardropd|" \
        "$SCRIPT_DIR/systemd/neardropd.service" > "$unit_tmp"
    install -m 0644 "$unit_tmp" "$UNIT_DIR/$SERVICE_NAME.service"
    rm -f "$unit_tmp"
    ok "Programs installed in $BIN_DIR (neardropd, neardropctl)"
    ok "Systemd unit installed in $UNIT_DIR/$SERVICE_NAME.service"
    install_airdrop || return 1
}

# AirDrop engine (pc/airdrop) and its pure-Python packages (vendor/: aiohttp,
# zeroconf, dbus-next, ...). The daemon adds $LIB_DIR and $LIB_DIR/vendor to
# sys.path. Without vendor/ (git checkout), tools/vendor-deps.sh builds it once.
install_airdrop() {
    if [ ! -f "$SCRIPT_DIR/airdrop/__init__.py" ]; then
        warn "AirDrop engine missing from this folder (airdrop/): AirDrop stays off."
        return 0
    fi
    install -d -m 0755 "$LIB_DIR"
    rm -rf "$LIB_DIR/airdrop.new"
    install -d -m 0755 "$LIB_DIR/airdrop.new"
    find "$SCRIPT_DIR/airdrop" -maxdepth 1 -type f -name '*.py' \
        -exec install -m 0644 {} "$LIB_DIR/airdrop.new/" \;
    rm -rf "$LIB_DIR/airdrop"
    mv "$LIB_DIR/airdrop.new" "$LIB_DIR/airdrop"
    ok "AirDrop engine installed in $LIB_DIR/airdrop"
    if [ -d "$SCRIPT_DIR/vendor/aiohttp" ]; then
        rm -rf "$LIB_DIR/vendor.new"
        cp -R "$SCRIPT_DIR/vendor" "$LIB_DIR/vendor.new"
        rm -rf "$LIB_DIR/vendor"
        mv "$LIB_DIR/vendor.new" "$LIB_DIR/vendor"
        ok "AirDrop Python packages installed in $LIB_DIR/vendor"
    elif [ -d "$LIB_DIR/vendor/aiohttp" ]; then
        ok "AirDrop Python packages already in $LIB_DIR/vendor"
    elif [ -x "$SCRIPT_DIR/tools/vendor-deps.sh" ] && command -v python3 >/dev/null 2>&1; then
        step "Downloading AirDrop Python packages (aiohttp, zeroconf, dbus-next) into $LIB_DIR/vendor"
        if "$SCRIPT_DIR/tools/vendor-deps.sh" "$LIB_DIR/vendor"; then
            ok "AirDrop Python packages installed in $LIB_DIR/vendor"
        else
            warn "Could not build $LIB_DIR/vendor. AirDrop stays off; Android transfers still work."
        fi
    else
        warn "AirDrop Python packages missing (aiohttp, zeroconf). Install python3-aiohttp python3-zeroconf or use the release tarball."
    fi
}

install_ui() {
    # Remove the old browser web UI, the separate GTK settings app, the old overlay and its menu entry.
    rm -rf "$LEGACY_UI_DIR"
    rm -f "$BIN_DIR/neardrop-app" "$BIN_DIR/neardrop-ui" "$BIN_DIR/neardrop-overlay" "$APPS_DIR/neardrop.desktop" "$ICON_DIR/neardrop.svg"
    # 1.2 only supports Dux 2.x / DMS 2.x: drop the old 1.x plugin copy if present.
    rm -rf "$DMS1_PLUGIN_DIR"
    if command -v update-desktop-database >/dev/null 2>&1; then
        update-desktop-database -q "$APPS_DIR" >/dev/null 2>&1 || true
    fi
    if command -v gtk-update-icon-cache >/dev/null 2>&1; then
        gtk-update-icon-cache -f -t "$DATA_HOME/icons/hicolor" >/dev/null 2>&1 || true
    fi
    ok "All PC controls and receive animation live in the NearDrop DMS widget"
}

install_file_manager_menus() {
    # Dolphin (KDE): right-click -> Send with NearDrop
    install -d -m 0755 "$SERVICE_MENU_DIR"
    cat > "$SERVICE_MENU_DIR/neardrop-send.desktop" <<EOF
[Desktop Entry]
Type=Service
X-KDE-ServiceTypes=KonqPopupMenu/Plugin
MimeType=all/allfiles;inode/directory;
Actions=neardropSend;
X-KDE-Priority=TopLevel

[Desktop Action neardropSend]
Name=Send with NearDrop
Icon=send
Exec="$BIN_DIR/neardropctl" send %F
EOF
    ok "Dolphin menu installed: Send with NearDrop"
    # Nautilus / Files: right-click -> Scripts -> Send with NearDrop
    install -d -m 0755 "$NAUTILUS_SCRIPTS_DIR"
    cat > "$NAUTILUS_SCRIPTS_DIR/Send with NearDrop" <<EOF
#!/usr/bin/env bash
exec "$BIN_DIR/neardropctl" send "\$@"
EOF
    chmod 0755 "$NAUTILUS_SCRIPTS_DIR/Send with NearDrop"
    ok "Files (Nautilus) script installed: Send with NearDrop"
    # Nemo: right-click -> Send with NearDrop
    install -d -m 0755 "$NEMO_ACTIONS_DIR"
    cat > "$NEMO_ACTIONS_DIR/neardrop.nemo_action" <<EOF
[Nemo Action]
Name=Send with NearDrop
Comment=Send files or folders to a nearby device
Exec="$BIN_DIR/neardropctl" send %F
Icon-Name=send
Selection=Any
Extensions=any;
EOF
    ok "Nemo action installed: Send with NearDrop"
}

remove_file_manager_menus() {
    rm -f "$SERVICE_MENU_DIR/neardrop-send.desktop" \
        "$NAUTILUS_SCRIPTS_DIR/Send with NearDrop" \
        "$NEMO_ACTIONS_DIR/neardrop.nemo_action"
}

install_plugin() {
    local dir parent tmp name src
    while IFS= read -r dir; do
        [ -n "$dir" ] || continue
        parent="$(dirname "$dir")"
        install -d -m 0755 "$parent"
        tmp="$parent/.NearDrop.new.$$"
        rm -rf "$tmp"
        install -d -m 0755 "$tmp"
        for name in $PLUGIN_FILES; do
            src="$SCRIPT_DIR/dms-plugin/NearDrop/$name"
            if [ ! -f "$src" ]; then
                fail "Missing plugin file: $src"
                rm -rf "$tmp"
                return 1
            fi
            if ! install -D -m 0644 "$src" "$tmp/$name"; then
                fail "Could not copy $name"
                rm -rf "$tmp"
                return 1
            fi
        done
        # Verify the complete new plugin before swapping it in.
        for name in $PLUGIN_FILES; do
            if ! cmp -s "$SCRIPT_DIR/dms-plugin/NearDrop/$name" "$tmp/$name"; then
                fail "Plugin copy check failed for $name"
                rm -rf "$tmp"
                return 1
            fi
        done
        if [ "$(plugin_version "$tmp")" != "$(source_version)" ]; then
            fail "Plugin version check failed (expected $(source_version))"
            rm -rf "$tmp"
            return 1
        fi
        # Swap the folder in two quick moves (no window without a plugin folder) and keep
        # the old copy until the new one is in place, so a failure can be rolled back.
        old="$parent/.NearDrop.old.$$"
        rm -rf "$old"
        if [ -d "$dir" ]; then
            if ! mv "$dir" "$old"; then
                fail "Could not move the old plugin away from $dir"
                rm -rf "$tmp"
                return 1
            fi
        fi
        if ! mv "$tmp" "$dir"; then
            fail "Could not move the new plugin into $dir"
            [ -d "$old" ] && mv "$old" "$dir"
            rm -rf "$tmp"
            return 1
        fi
        rm -rf "$old"
        ok "DMS plugin $(source_version) installed in $dir"
    done < <(plugin_targets)
}

mark_plugin_reloaded() {
    # Tells the new neardropd service that the running shell already reloaded the plugin,
    # so its post-update safety reload can be skipped.
    mkdir -p "$NEARDROP_CONFIG_DIR" 2>/dev/null || return 0
    printf '%s\n' "$(source_version)" > "$NEARDROP_CONFIG_DIR/plugin.reloaded" 2>/dev/null || true
}

reload_dms_plugin() {
    if ! command -v dms >/dev/null 2>&1; then
        return 0
    fi
    # Reload the plugin in the running shell. Command names differ between DMS versions.
    # Each call gets a timeout so a busy shell can never block the update until the wrapper
    # kills it before it writes its result marker.
    local args
    for args in \
        "ipc call plugins reload nearDrop" \
        "ipc plugin-scan reload nearDrop" \
        "ipc call plugin-scan reload nearDrop" \
        "ipc plugin-scan rescan nearDrop"; do
        if command -v timeout >/dev/null 2>&1; then
            if timeout 8 dms $args >/dev/null 2>&1; then
                info "DMS plugin reloaded"
                mark_plugin_reloaded
                return 0
            fi
        elif dms $args >/dev/null 2>&1; then
            info "DMS plugin reloaded"
            mark_plugin_reloaded
            return 0
        fi
    done
    warn "Could not reload the DMS plugin automatically. Run: dms ipc call plugins reload nearDrop"
    return 0
}

ufw_active() {
    command -v ufw >/dev/null 2>&1 || return 1
    if [ -r /etc/ufw/ufw.conf ] && grep -qi '^ENABLED=yes' /etc/ufw/ufw.conf; then
        return 0
    fi
    if command -v systemctl >/dev/null 2>&1 && systemctl is-active --quiet ufw 2>/dev/null; then
        return 0
    fi
    return 1
}

setup_firewall() {
    local handled=0 need=0 ufw_status=""
    # In the automatic update the installer runs without a terminal: never let sudo wait
    # for a password, use non-interactive sudo there. A manual ./install.sh can still ask.
    local sudo_cmd="sudo"
    if [ ! -t 0 ]; then
        sudo_cmd="sudo -n"
    fi
    if command -v firewall-cmd >/dev/null 2>&1 && firewall-cmd --state >/dev/null 2>&1; then
        handled=1
        if firewall-cmd --query-port="$PORT_TCP/tcp" >/dev/null 2>&1 \
            && firewall-cmd --query-port="$PORT_UDP/udp" >/dev/null 2>&1 \
            && firewall-cmd --query-port="$PORT_AIRDROP/tcp" >/dev/null 2>&1; then
            ok "firewalld: ports $PORT_TCP/tcp, $PORT_UDP/udp and $PORT_AIRDROP/tcp (AirDrop) are already open"
        else
            step "Opening ports $PORT_TCP/tcp, $PORT_UDP/udp and $PORT_AIRDROP/tcp in firewalld (sudo may ask your password)"
            if $sudo_cmd firewall-cmd --permanent --add-port="$PORT_TCP/tcp" --add-port="$PORT_UDP/udp" --add-port="$PORT_AIRDROP/tcp" >/dev/null 2>&1; then
                $sudo_cmd firewall-cmd --reload >/dev/null 2>&1 || true
                ok "firewalld: ports opened"
            else
                warn "Could not open the firewalld ports. Run:"
                warn "  sudo firewall-cmd --permanent --add-port=$PORT_TCP/tcp --add-port=$PORT_UDP/udp --add-port=$PORT_AIRDROP/tcp && sudo firewall-cmd --reload"
            fi
        fi
    fi
    if ufw_active; then
        handled=1
        ufw_status="$(ufw status 2>/dev/null || sudo -n ufw status 2>/dev/null || true)"
        if [ -n "$ufw_status" ]; then
            echo "$ufw_status" | grep -qE "^$PORT_TCP/tcp[[:space:]]+ALLOW" || need=1
            echo "$ufw_status" | grep -qE "^$PORT_UDP/udp[[:space:]]+ALLOW" || need=1
            echo "$ufw_status" | grep -qE "^$PORT_AIRDROP/tcp[[:space:]]+ALLOW" || need=1
        else
            need=1
        fi
        if [ "$need" -eq 0 ]; then
            ok "ufw: ports $PORT_TCP/tcp, $PORT_UDP/udp and $PORT_AIRDROP/tcp (AirDrop) are already open"
        else
            step "Opening ports $PORT_TCP/tcp, $PORT_UDP/udp and $PORT_AIRDROP/tcp in ufw (sudo may ask your password)"
            if $sudo_cmd ufw allow "$PORT_TCP/tcp" >/dev/null 2>&1 && $sudo_cmd ufw allow "$PORT_UDP/udp" >/dev/null 2>&1 && $sudo_cmd ufw allow "$PORT_AIRDROP/tcp" >/dev/null 2>&1; then
                ok "ufw: ports opened"
            else
                warn "Could not open the ufw ports. Run:"
                warn "  sudo ufw allow $PORT_TCP/tcp && sudo ufw allow $PORT_UDP/udp && sudo ufw allow $PORT_AIRDROP/tcp"
            fi
        fi
    fi
    if [ "$handled" -eq 0 ]; then
        info "No active firewalld or ufw found, nothing to open."
    fi
}

restart_service() {
    if ! command -v systemctl >/dev/null 2>&1; then
        warn "systemctl not found: start the service yourself with: $BIN_DIR/neardropd &"
        return 0
    fi
    local expected seen="" i
    expected="$(source_version)"
    systemctl --user daemon-reload >/dev/null 2>&1 || true
    systemctl --user enable "$SERVICE_NAME.service" >/dev/null 2>&1 || true
    if systemctl --user is-active --quiet "$SERVICE_NAME.service" 2>/dev/null; then
        systemctl --user restart "$SERVICE_NAME.service" >/dev/null 2>&1
    else
        systemctl --user start "$SERVICE_NAME.service" >/dev/null 2>&1
    fi
    for i in 1 2 3 4 5 6 7 8 9 10; do
        sleep 0.4
        seen="$(service_version)"
        [ -n "$seen" ] && break
    done
    if [ -n "$seen" ] && [ "$seen" = "$expected" ]; then
        ok "Service running: NearDrop $seen"
        return 0
    elif [ -n "$seen" ]; then
        warn "The service answers with version $seen but the installed files are $expected."
        warn "An older neardropd is probably still running. Check:"
        warn "  ps -eo pid,args | grep '[n]eardropd'"
        warn "  systemctl --user status $SERVICE_NAME"
        return 1
    else
        warn "The service did not answer yet on port $(config_port). Check the logs:"
        warn "  journalctl --user -u $SERVICE_NAME -n 40 --no-pager"
        return 1
    fi
}

print_after_install() {
    local version
    version="$(source_version)"
    echo
    ok "NearDrop $version is ready."
    echo "  Check versions : neardropctl status   (or: ./install.sh status)"
    echo "  Trusted list   : neardropctl trusted  /  blocked: neardropctl blocked"
    echo "  Send from files: right-click a file or folder -> Send with NearDrop"
    echo "  Service logs   : journalctl --user -u $SERVICE_NAME -f"
    echo "  Open NearDrop  : DMS bar widget (click the NearDrop pill)"
    echo "  DMS plugin     : DMS Settings -> Plugins -> Scan for Plugins, enable NearDrop"
    echo "  AirDrop (beta) : neardropctl airdrop status   (needs Owly radio: https://github.com/t4t5/owly#install)"
    echo "  Send to iPhone : neardropctl airdrop on 15   then   neardropctl nearby"
    echo
    echo "NearDrop 1.2 uses trusted devices (Allow once / Always trust / Block); old paired devices were reset."
    echo "NearDrop $(source_version) ships Android (android-v), Linux (linux-v) and Windows (windows-v) beta releases (protocol compatible)."
}

action_install() {
    require_sources || return 1
    remove_legacy_install
    step "Installing NearDrop $(source_version) from $SCRIPT_DIR"
    install_binaries || return 1
    install_ui
    install_file_manager_menus
    install_plugin || return 1
    setup_firewall
    restart_service || return 1
    reload_dms_plugin
    print_after_install
}

action_update() {
    require_sources || return 1
    local old
    old="$(installed_version)"
    remove_legacy_install
    step "Updating NearDrop: ${old:-not installed} -> $(source_version)"
    install_binaries || return 1
    install_ui
    install_file_manager_menus
    install_plugin || return 1
    setup_firewall
    restart_service || return 1
    reload_dms_plugin
    ok "Your settings and received files were kept."
    print_after_install
}

action_restart() {
    step "Restarting $SERVICE_NAME"
    restart_service
}

action_plugin() {
    require_sources || return 1
    step "Reinstalling the DMS plugin"
    install_plugin || return 1
    reload_dms_plugin
    ok "If DMS does not show NearDrop: DMS Settings -> Plugins -> Scan for Plugins."
}

action_firewall() {
    setup_firewall
}

action_logs() {
    if ! command -v journalctl >/dev/null 2>&1; then
        warn "journalctl not found."
        return 0
    fi
    step "Last 60 lines of the $SERVICE_NAME service log"
    journalctl --user -u "$SERVICE_NAME" -n 60 --no-pager 2>&1 || \
        warn "No logs found for $SERVICE_NAME."
}

action_status() {
    local src inst ctl svc running plugin_ok
    src="$(source_version)"
    inst="$(installed_version)"
    ctl="$(installed_ctl_version)"
    svc="$(service_version)"
    echo "${C_BOLD}NearDrop versions${C_RESET}"
    echo "  Installer folder : ${src:-unknown}  ($SCRIPT_DIR)"
    echo "  Installed files  : ${inst:-not installed}  ($BIN_DIR/neardropd)"
    echo "  neardropctl    : ${ctl:-not installed}"
    if service_active; then
        running="running"
    else
        running="systemd unit not active"
    fi
    echo "  Running service  : ${svc:-no answer}  ($running)"
    plugin_ok=0
    while IFS= read -r dir; do
        [ -n "$dir" ] || continue
        plugin_ok=1
        echo "  DMS plugin       : $(plugin_version "$dir" || echo missing)  ($dir)"
    done < <(plugin_targets)
    [ "$plugin_ok" -eq 1 ] || echo "  DMS plugin       : not found"
    if [ -f "$LIB_DIR/airdrop/__init__.py" ]; then
        echo "  AirDrop engine   : installed  ($LIB_DIR/airdrop)"
    else
        echo "  AirDrop engine   : not found"
    fi
    echo
    if [ -n "$svc" ] && [ -n "$src" ] && [ "$svc" != "$src" ]; then
        warn "The running service ($svc) is not the version in this folder ($src)."
        warn "Run: ./install.sh update"
    elif [ -n "$svc" ] && [ "$svc" = "$src" ]; then
        ok "Running service matches this folder ($src)."
    fi
    echo
    if [ -n "$svc" ] && command -v curl >/dev/null 2>&1; then
        step "Service status"
        echo "  Trusted   : $(service_json | python3 -c 'import json,sys
try: print(len(json.load(sys.stdin).get("trusted") or []))
except Exception: pass' 2>/dev/null)"
        echo "  Blocked   : $(service_json | python3 -c 'import json,sys
try: print(len(json.load(sys.stdin).get("blocked") or []))
except Exception: pass' 2>/dev/null)"
        echo "  See all details with: neardropctl status"
    fi
}

action_doctor() {
    local problems=0 src inst svc dir pv
    src="$(source_version)"
    step "NearDrop full check"
    echo "  Folder: $SCRIPT_DIR (source version ${src:-?})"
    echo

    require_sources || problems=$((problems + 1))

    inst="$(installed_version)"
    if [ -n "$inst" ]; then
        if [ "$inst" = "$src" ]; then
            ok "Installed binary version: $inst"
        else
            warn "Installed binary version: $inst (folder has $src) -> run: ./install.sh update"
            problems=$((problems + 1))
        fi
    else
        fail "neardropd is not installed in $BIN_DIR"
        problems=$((problems + 1))
    fi

    if [ -f "$UNIT_DIR/$SERVICE_NAME.service" ]; then
        ok "Systemd unit found: $UNIT_DIR/$SERVICE_NAME.service"
    else
        fail "Systemd unit missing: run ./install.sh install"
        problems=$((problems + 1))
    fi

    if service_active; then
        svc="$(service_version)"
        if [ -n "$svc" ] && [ "$svc" = "$src" ]; then
            ok "Service is running with version $svc"
        elif [ -n "$svc" ]; then
            fail "Service answers with version $svc but $src is installed -> ./install.sh update or restart the old process"
            problems=$((problems + 1))
        else
            warn "Service unit is active but does not answer on port $(config_port)"
            problems=$((problems + 1))
        fi
    else
        svc="$(service_version)"
        if [ -n "$svc" ]; then
            fail "A neardropd answers on port $(config_port) (version $svc) without the systemd unit: stop this old process with 'pkill -f neardropd' then ./install.sh restart"
        else
            fail "Service is not running: ./install.sh restart"
        fi
        problems=$((problems + 1))
    fi

    if [ -n "$svc" ]; then
        if [ -n "$LEGACY_UI_DIR" ] && [ -d "$LEGACY_UI_DIR" ]; then
            warn "Old browser web UI still present in $LEGACY_UI_DIR -> ./install.sh update removes it"
            problems=$((problems + 1))
        fi
    fi

    while IFS= read -r dir; do
        [ -n "$dir" ] || continue
        pv="$(plugin_version "$dir")"
        if [ -z "$pv" ]; then
            fail "DMS plugin missing in $dir -> ./install.sh plugin"
            problems=$((problems + 1))
        elif [ "$pv" = "$src" ]; then
            local incomplete=0 fname
            for fname in $PLUGIN_FILES; do
                [ -f "$dir/$fname" ] || incomplete=1
            done
            if [ "$incomplete" -eq 0 ]; then
                ok "DMS plugin $pv in $dir"
            else
                warn "DMS plugin $pv in $dir is incomplete -> ./install.sh plugin"
                problems=$((problems + 1))
            fi
        else
            warn "DMS plugin $pv in $dir (folder has $src) -> ./install.sh plugin"
            problems=$((problems + 1))
        fi
    done < <(plugin_targets)

    if [ -f "$LIB_DIR/airdrop/__init__.py" ]; then
        ok "AirDrop engine found in $LIB_DIR/airdrop"
        if [ -d "$LIB_DIR/vendor/aiohttp" ] || python3 -c 'import aiohttp' >/dev/null 2>&1; then
            ok "AirDrop Python packages found"
        else
            warn "AirDrop Python packages missing (aiohttp) -> ./install.sh update"
            problems=$((problems + 1))
        fi
    else
        warn "AirDrop engine missing in $LIB_DIR/airdrop -> ./install.sh update"
        problems=$((problems + 1))
    fi
    if [ -n "$svc" ]; then
        local air_json air_line air_ready air_state air_card air_say air_url
        air_json="$(airdrop_setup_json)"
        if [ -n "$air_json" ]; then
            air_line="$(printf '%s' "$air_json" | python3 -c '
import json, sys
try:
    d = json.load(sys.stdin).get("airdrop") or {}
    s = d.get("setup") or {}
    print("\x1f".join([("1" if s.get("ready") else "0"), str(d.get("state") or "off"), str(s.get("card") or ""), str(s.get("say") or ""), str(s.get("url") or "")]))
except Exception:
    pass' 2>/dev/null)"
            if [ -n "$air_line" ]; then
                IFS=$'\x1f' read -r air_ready air_state air_card air_say air_url <<< "$air_line"
                if [ "$air_ready" = "1" ]; then
                    ok "AirDrop radio ready${air_card:+ ($air_card)}; AirDrop is $air_state"
                else
                    info "AirDrop radio not ready: ${air_say:-unknown reason}"
                    if [ -n "$air_url" ]; then
                        info "  AirDrop setup: $air_url"
                    else
                        info "  AirDrop on Linux needs Owly (owlyd): https://github.com/t4t5/owly#install"
                    fi
                fi
            else
                info "AirDrop radio status not readable"
            fi
        else
            warn "AirDrop status not available from the service"
        fi
    fi

    if command -v firewall-cmd >/dev/null 2>&1 && firewall-cmd --state >/dev/null 2>&1; then
        if firewall-cmd --query-port="$PORT_TCP/tcp" >/dev/null 2>&1 \
            && firewall-cmd --query-port="$PORT_UDP/udp" >/dev/null 2>&1 \
            && firewall-cmd --query-port="$PORT_AIRDROP/tcp" >/dev/null 2>&1; then
            ok "firewalld: ports $PORT_TCP/tcp, $PORT_UDP/udp and $PORT_AIRDROP/tcp open"
        else
            warn "firewalld: ports $PORT_TCP/tcp, $PORT_UDP/udp and $PORT_AIRDROP/tcp are not all open -> ./install.sh firewall"
            problems=$((problems + 1))
        fi
    else
        info "firewalld not active: no firewalld rule needed"
    fi
    if ufw_active; then
        local ufw_status
        ufw_status="$(ufw status 2>/dev/null || sudo -n ufw status 2>/dev/null || true)"
        if [ -n "$ufw_status" ]; then
            if echo "$ufw_status" | grep -qE "^$PORT_TCP/tcp[[:space:]]+ALLOW" \
                && echo "$ufw_status" | grep -qE "^$PORT_UDP/udp[[:space:]]+ALLOW" \
                && echo "$ufw_status" | grep -qE "^$PORT_AIRDROP/tcp[[:space:]]+ALLOW"; then
                ok "ufw: ports $PORT_TCP/tcp, $PORT_UDP/udp and $PORT_AIRDROP/tcp open"
            else
                warn "ufw: ports $PORT_TCP/tcp, $PORT_UDP/udp and $PORT_AIRDROP/tcp may be closed -> ./install.sh firewall"
                problems=$((problems + 1))
            fi
        else
            info "ufw is active: rules need root -> ./install.sh firewall or: sudo ufw allow $PORT_TCP/tcp && sudo ufw allow $PORT_UDP/udp && sudo ufw allow $PORT_AIRDROP/tcp"
        fi
    else
        info "ufw not active: no ufw rule needed"
    fi

    echo
    if [ "$problems" -eq 0 ]; then
        ok "Everything looks good."
        return 0
    fi
    warn "$problems point(s) to fix (see above)."
    return 1
}

action_uninstall() {
    step "Uninstalling NearDrop"
    if command -v systemctl >/dev/null 2>&1; then
        systemctl --user disable --now "$SERVICE_NAME.service" >/dev/null 2>&1 || true
    fi
    rm -f "$UNIT_DIR/$SERVICE_NAME.service" "$BIN_DIR/neardropd" "$BIN_DIR/neardropctl" "$BIN_DIR/neardrop-ui" "$BIN_DIR/neardrop-app" "$BIN_DIR/neardrop-overlay"
    rm -rf "$LEGACY_UI_DIR"
    rm -rf "$LIB_DIR/airdrop" "$LIB_DIR/vendor" "$LIB_DIR/airdrop.new" "$LIB_DIR/vendor.new"
    rmdir "$LIB_DIR" 2>/dev/null || true
    rm -f "$ICON_DIR/neardrop.svg" "$APPS_DIR/neardrop.desktop"
    remove_file_manager_menus
    if command -v systemctl >/dev/null 2>&1; then
        systemctl --user daemon-reload >/dev/null 2>&1 || true
    fi
    while IFS= read -r dir; do
        [ -n "$dir" ] || continue
        rm -rf "$dir"
    done < <(plugin_targets)
    rm -rf "$DMS1_PLUGIN_DIR"
    ok "Programs, AirDrop engine, service, DMS plugin and file manager menus removed."
    info "Config kept: $NEARDROP_CONFIG_DIR"
    info "Received files kept: ~/Pictures/NearDrop"
    info "AirDrop radio (Owly / owlyd) kept: remove it yourself if you no longer need it (https://github.com/t4t5/owly)."
    info "Firewall rule kept: remove it with: sudo firewall-cmd --permanent --remove-port=$PORT_TCP/tcp --remove-port=$PORT_UDP/udp --remove-port=$PORT_AIRDROP/tcp && sudo firewall-cmd --reload (or: sudo ufw delete allow $PORT_TCP/tcp && sudo ufw delete allow $PORT_UDP/udp && sudo ufw delete allow $PORT_AIRDROP/tcp)"
}

# ---------------------------------------------------------------------------
# Menu / CLI
# ---------------------------------------------------------------------------

show_usage() {
    cat <<EOF
NearDrop installer and manager (source version $(source_version))

Usage: ./install.sh [action]

  install     install or update everything (programs, service, DMS plugin)
  update      update to the version in this folder and restart the service
  status      show the version of this folder, the installed files and the running service
  doctor      full check: versions, service, plugin, AirDrop radio, firewall (firewalld or ufw)
  restart     restart the neardropd service
  logs        show the last 60 lines of service logs
  plugin      reinstall the DMS plugin only
  firewall    open ports $PORT_TCP/tcp, $PORT_UDP/udp and AirDrop $PORT_AIRDROP/tcp (firewalld or ufw)
  uninstall   remove NearDrop (keeps config and received files)
  version     print the version of this folder
  help        show this help

Without arguments, an interactive menu opens.
EOF
}

show_menu() {
    local inst
    inst="$(installed_version)"
    echo
    echo "${C_BOLD}=== NearDrop manager ===${C_RESET}  (this folder: $(source_version), installed: ${inst:-none})"
    echo "  1) Install / update   -> NearDrop $(source_version) (keeps settings and files)"
    echo "  2) Status and versions"
    echo "  3) Full check (doctor)"
    echo "  4) Restart the service"
    echo "  5) Show service logs"
    echo "  6) Reinstall the DMS plugin"
    echo "  7) Open the firewall (8787 tcp/udp, 8771 tcp AirDrop)"
    echo "  8) Uninstall (keeps settings and files)"
    echo "  9) Quit"
}

interactive_menu() {
    local choice confirm
    while true; do
        show_menu
        printf "\nChoose an action [1-9]: "
        IFS= read -r choice || exit 0
        echo
        case "$choice" in
            1) action_update; pause ;;
            2) action_status; pause ;;
            3) action_doctor; pause ;;
            4) action_restart; pause ;;
            5) action_logs; pause ;;
            6) action_plugin; pause ;;
            7) action_firewall; pause ;;
            8)
                read -r -p "Remove NearDrop (settings and received files are kept)? [y/N] " confirm
                case "$confirm" in
                    y|Y|yes|YES) action_uninstall ;;
                    *) echo "Cancelled." ;;
                esac
                pause
                ;;
            9|q|Q) exit 0 ;;
            *) echo "Invalid choice: $choice"; pause ;;
        esac
    done
}

main() {
    case "${1:-}" in
        install) action_install ;;
        update|upgrade) action_update ;;
        status) action_status ;;
        doctor|check) action_doctor ;;
        restart) action_restart ;;
        logs|log) action_logs ;;
        plugin|reload-plugin) action_plugin ;;
        firewall) action_firewall ;;
        uninstall|remove) action_uninstall ;;
        menu) interactive_menu ;;
        version|--version|-V) echo "NearDrop $(source_version)" ;;
        help|--help|-h) show_usage ;;
        "")
            if [ -t 0 ]; then
                interactive_menu
            else
                action_install
            fi
            ;;
        *) show_usage; exit 2 ;;
    esac
}

main "$@"
