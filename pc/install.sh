#!/usr/bin/env bash
# NearDrop for Fedora (Niri + DMS): installer and manager.
#
# Usage:
#   ./install.sh                 open the interactive menu
#   ./install.sh install         install or update everything
#   ./install.sh update          update files, plugin and restart the service
#   ./install.sh status          versions of the source, installed files and service
#   ./install.sh doctor          full check (versions, service, plugin, firewall...)
#   ./install.sh restart         restart neardropd
#   ./install.sh logs            show the last service logs
#   ./install.sh ui              open the NearDrop PC settings window (native window)
#   ./install.sh plugin          reinstall the DMS plugin only
#   ./install.sh firewall        open ports 8787/tcp and 8787/udp in firewalld
#   ./install.sh uninstall       remove NearDrop (keeps config and received files)
#
# Environment overrides (for tests): NEARDROP_BIN_DIR, NEARDROP_PLUGIN_DIR,
# NEARDROP_PORT, XDG_DATA_HOME, XDG_CONFIG_HOME.

set -u

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SERVICE_NAME="neardropd"
PORT_TCP=8787
PORT_UDP=8787

BIN_DIR="${NEARDROP_BIN_DIR:-$HOME/.local/bin}"
CONFIG_HOME="${XDG_CONFIG_HOME:-$HOME/.config}"
UNIT_DIR="$CONFIG_HOME/systemd/user"
DMS2_PLUGIN_DIR="$CONFIG_HOME/dms/plugins/NearDrop"
DMS1_PLUGIN_DIR="$CONFIG_HOME/DankMaterialShell/plugins/NearDrop"
NEARDROP_CONFIG_DIR="${NEARDROP_CONFIG_DIR:-$CONFIG_HOME/neardrop}"
DATA_HOME="${XDG_DATA_HOME:-$HOME/.local/share}"
LEGACY_UI_DIR="$DATA_HOME/neardrop/ui"
ICON_DIR="$DATA_HOME/icons/hicolor/scalable/apps"
APPS_DIR="$DATA_HOME/applications"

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

service_active() {
    command -v systemctl >/dev/null 2>&1 || return 1
    systemctl --user is-active --quiet "$SERVICE_NAME.service" 2>/dev/null
}

plugin_version() {
    [ -f "$1/plugin.json" ] || return 0
    grep -m1 '"version"' "$1/plugin.json" 2>/dev/null | sed -E 's/.*"version"[[:space:]]*:[[:space:]]*"([^"]+)".*/\1/'
}

# Folders where the DMS plugin must go.
plugin_targets() {
    if [ -n "${NEARDROP_PLUGIN_DIR:-}" ]; then
        echo "$NEARDROP_PLUGIN_DIR"
        return
    fi
    local found=0
    if [ -d "$CONFIG_HOME/dms" ]; then
        echo "$DMS2_PLUGIN_DIR"
        found=1
    fi
    if [ -d "$CONFIG_HOME/DankMaterialShell" ]; then
        echo "$DMS1_PLUGIN_DIR"
        found=1
    fi
    if [ "$found" -eq 0 ]; then
        # No DMS folder yet: current DMS 2.x layout.
        echo "$DMS2_PLUGIN_DIR"
    fi
}

require_sources() {
    local missing=0 f
    for f in \
        "$SCRIPT_DIR/neardropd" \
        "$SCRIPT_DIR/neardropctl" \
        "$SCRIPT_DIR/neardrop-ui" \
        "$SCRIPT_DIR/neardrop-app" \
        "$SCRIPT_DIR/neardrop-overlay" \
        "$SCRIPT_DIR/systemd/neardropd.service" \
        "$SCRIPT_DIR/assets/neardrop.svg" \
        "$SCRIPT_DIR/assets/neardrop.desktop" \
        "$SCRIPT_DIR/dms-plugin/NearDrop/plugin.json" \
        "$SCRIPT_DIR/dms-plugin/NearDrop/NearDropWidget.qml" \
        "$SCRIPT_DIR/dms-plugin/NearDrop/NearDropSettings.qml"; do
        if [ ! -f "$f" ]; then
            fail "Missing file: $f"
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

gtk_available() {
    python3 -c 'import gi; gi.require_version("Gtk", "3.0"); from gi.repository import Gtk; import cairo' >/dev/null 2>&1
}

layer_shell_available() {
    python3 -c 'import gi; gi.require_version("GtkLayerShell", "0.1"); from gi.repository import GtkLayerShell' >/dev/null 2>&1
}

ensure_layer_shell() {
    if layer_shell_available; then
        ok "Layer shell ready (borderless dimmed receive overlay on Wayland)"
        return 0
    fi
    if [ "${NEARDROP_LAYER_SHELL_AUTO_INSTALL:-1}" != "0" ]; then
        if command -v apt-get >/dev/null 2>&1; then
            run_pkg_install apt-get install -y gir1.2-gtklayershell-0.1 >/dev/null 2>&1 || true
        elif command -v dnf >/dev/null 2>&1; then
            run_pkg_install dnf install -y gtk-layer-shell >/dev/null 2>&1 || true
        elif command -v pacman >/dev/null 2>&1; then
            run_pkg_install pacman -S --noconfirm gtk-layer-shell >/dev/null 2>&1 || true
        elif command -v zypper >/dev/null 2>&1; then
            run_pkg_install zypper install -y typelib-1_0-GtkLayerShell-0_1 >/dev/null 2>&1 || true
        fi
    fi
    if layer_shell_available; then
        ok "Layer shell installed (borderless dimmed receive overlay on Wayland)"
    else
        info "gtk-layer-shell not installed: the receive overlay works as a fullscreen window. Install gtk-layer-shell for a borderless dimmed overlay."
    fi
    return 0
}

run_pkg_install() {
    if [ "$(id -u)" = "0" ]; then
        "$@"
    elif command -v sudo >/dev/null 2>&1; then
        sudo "$@"
    else
        return 1
    fi
}

ensure_gtk_deps() {
    if gtk_available; then
        ok "GTK3 + PyGObject ready for the PC app"
        return 0
    fi
    if [ "${NEARDROP_GTK_AUTO_INSTALL:-1}" = "0" ]; then
        warn "GTK3 / PyGObject missing; the PC app window will not start."
        warn "Install python3-gi, python3-gi-cairo and gir1.2-gtk-3.0 (Debian/Ubuntu) or python3-gobject, gtk3 and python3-cairo (Fedora)."
        return 1
    fi
    local hint=""
    if command -v apt-get >/dev/null 2>&1; then
        step "Installing the PC app dependencies: python3-gi python3-gi-cairo gir1.2-gtk-3.0"
        hint="sudo apt-get install -y python3-gi python3-gi-cairo gir1.2-gtk-3.0"
        if run_pkg_install apt-get update -qq >/dev/null 2>&1 \
            && run_pkg_install apt-get install -y python3-gi python3-gi-cairo gir1.2-gtk-3.0 >/dev/null 2>&1 \
            && gtk_available; then
            ok "GTK3 + PyGObject installed"
            return 0
        fi
    elif command -v dnf >/dev/null 2>&1; then
        step "Installing the PC app dependencies: python3-gobject gtk3 python3-cairo"
        hint="sudo dnf install -y python3-gobject gtk3 python3-cairo"
        if run_pkg_install dnf install -y python3-gobject gtk3 python3-cairo >/dev/null 2>&1 && gtk_available; then
            ok "GTK3 + PyGObject installed"
            return 0
        fi
    elif command -v pacman >/dev/null 2>&1; then
        step "Installing the PC app dependencies: python-gobject gtk3 python-cairo"
        hint="sudo pacman -S --noconfirm python-gobject gtk3 python-cairo"
        if run_pkg_install pacman -S --noconfirm python-gobject gtk3 python-cairo >/dev/null 2>&1 && gtk_available; then
            ok "GTK3 + PyGObject installed"
            return 0
        fi
    elif command -v zypper >/dev/null 2>&1; then
        step "Installing the PC app dependencies: python3-gobject gtk3 python3-cairo"
        hint="sudo zypper install -y python3-gobject python3-gobject-Gdk python3-cairo typelib-1_0-Gtk-3_0"
        if run_pkg_install zypper install -y python3-gobject python3-gobject-Gdk python3-cairo typelib-1_0-Gtk-3_0 >/dev/null 2>&1 && gtk_available; then
            ok "GTK3 + PyGObject installed"
            return 0
        fi
    else
        hint="install GTK3 and PyGObject (python3-gi, gir1.2-gtk-3.0) with your package manager"
    fi
    warn "GTK3 / PyGObject could not be installed automatically; the PC app window will not start."
    warn "Install them with: $hint"
    warn "Then run: ./install.sh update"
    return 1
}

install_binaries() {
    install -d -m 0755 "$BIN_DIR"
    install -m 0755 "$SCRIPT_DIR/neardropd" "$BIN_DIR/neardropd"
    install -m 0755 "$SCRIPT_DIR/neardropctl" "$BIN_DIR/neardropctl"
    install -m 0755 "$SCRIPT_DIR/neardrop-ui" "$BIN_DIR/neardrop-ui"
    install -m 0755 "$SCRIPT_DIR/neardrop-app" "$BIN_DIR/neardrop-app"
    install -m 0755 "$SCRIPT_DIR/neardrop-overlay" "$BIN_DIR/neardrop-overlay"
    install -d -m 0755 "$UNIT_DIR"
    install -m 0644 "$SCRIPT_DIR/systemd/neardropd.service" "$UNIT_DIR/$SERVICE_NAME.service"
    ok "Programs installed in $BIN_DIR (neardropd, neardropctl, neardrop-ui, neardrop-app, neardrop-overlay)"
    ok "Systemd unit installed in $UNIT_DIR/$SERVICE_NAME.service"
}

install_ui() {
    # Remove the old browser web UI files installed by 0.7.0 and older.
    rm -rf "$LEGACY_UI_DIR"
    ok "Native PC settings window installed: $BIN_DIR/neardrop-app (GTK3)"
    ok "Receive overlay installed: $BIN_DIR/neardrop-overlay (GTK3, borderless on Wayland)"
    install -d -m 0755 "$ICON_DIR" "$APPS_DIR"
    install -m 0644 "$SCRIPT_DIR/assets/neardrop.svg" "$ICON_DIR/neardrop.svg"
    sed "s|^Exec=.*|Exec=$BIN_DIR/neardrop-ui|" "$SCRIPT_DIR/assets/neardrop.desktop" > "$APPS_DIR/neardrop.desktop"
    chmod 0644 "$APPS_DIR/neardrop.desktop"
    if command -v update-desktop-database >/dev/null 2>&1; then
        update-desktop-database -q "$APPS_DIR" >/dev/null 2>&1 || true
    fi
    if command -v gtk-update-icon-cache >/dev/null 2>&1; then
        gtk-update-icon-cache -f -t "$DATA_HOME/icons/hicolor" >/dev/null 2>&1 || true
    fi
    ok "Menu entry installed: NearDrop (icon + ~/.local/share/applications/neardrop.desktop)"
}

install_plugin() {
    local dir
    while IFS= read -r dir; do
        [ -n "$dir" ] || continue
        install -d -m 0755 "$dir"
        install -m 0644 "$SCRIPT_DIR/dms-plugin/NearDrop/plugin.json" "$dir/plugin.json"
        install -m 0644 "$SCRIPT_DIR/dms-plugin/NearDrop/NearDropWidget.qml" "$dir/NearDropWidget.qml"
        install -m 0644 "$SCRIPT_DIR/dms-plugin/NearDrop/NearDropSettings.qml" "$dir/NearDropSettings.qml"
        ok "DMS plugin installed in $dir"
    done < <(plugin_targets)
}

reload_dms_plugin() {
    if ! command -v dms >/dev/null 2>&1; then
        return 0
    fi
    # Best effort: command names depend on the DMS version.
    dms ipc call plugins reload nearDrop >/dev/null 2>&1 \
        || dms ipc call plugin-scan reload nearDrop >/dev/null 2>&1 \
        || dms ipc call plugins scan >/dev/null 2>&1 \
        || true
}

setup_firewall() {
    if ! command -v firewall-cmd >/dev/null 2>&1; then
        info "firewalld not found, nothing to open."
        return 0
    fi
    if ! firewall-cmd --state >/dev/null 2>&1; then
        info "firewalld is not running, nothing to open."
        return 0
    fi
    if firewall-cmd --query-port="$PORT_TCP/tcp" >/dev/null 2>&1 \
        && firewall-cmd --query-port="$PORT_UDP/udp" >/dev/null 2>&1; then
        ok "Firewall ports $PORT_TCP/tcp and $PORT_UDP/udp are already open"
        return 0
    fi
    step "Opening ports $PORT_TCP/tcp and $PORT_UDP/udp in firewalld (sudo may ask your password)"
    if sudo firewall-cmd --permanent --add-port="$PORT_TCP/tcp" --add-port="$PORT_UDP/udp" >/dev/null 2>&1; then
        sudo firewall-cmd --reload >/dev/null 2>&1 || true
        ok "Firewall ports opened"
    else
        warn "Could not open the firewall ports. Run:"
        warn "  sudo firewall-cmd --permanent --add-port=$PORT_TCP/tcp --add-port=$PORT_UDP/udp && sudo firewall-cmd --reload"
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
    elif [ -n "$seen" ]; then
        warn "The service answers with version $seen but the installed files are $expected."
        warn "An older neardropd is probably still running. Check:"
        warn "  ps -eo pid,args | grep '[s]impledropd'"
        warn "  systemctl --user status $SERVICE_NAME"
    else
        warn "The service did not answer yet on port $(config_port). Check the logs:"
        warn "  journalctl --user -u $SERVICE_NAME -n 40 --no-pager"
    fi
}

print_after_install() {
    local version code
    version="$(source_version)"
    echo
    ok "NearDrop $version is ready."
    echo "  Check versions : neardropctl status   (or: ./install.sh status)"
    echo "  Pair code      : neardropctl code"
    echo "  Service logs   : journalctl --user -u $SERVICE_NAME -f"
    echo "  Open PC settings: neardrop-ui   (native window; or: ./install.sh ui)"
    echo "  DMS plugin     : DMS Settings -> Plugins -> Scan for Plugins, enable NearDrop"
    code="$(service_json | python3 -c '
import json, sys
try:
    d = json.load(sys.stdin)
    print(d.get("code", ""))
except Exception:
    pass
' 2>/dev/null)"
    if [ -n "$code" ]; then
        echo "  Current code   : $code"
    fi
    echo
    echo "NearDrop $(source_version) ships separate Android (android-v) and Linux (linux-v) releases (protocol compatible)."
}

action_install() {
    require_sources || return 1
    remove_legacy_install
    step "Installing NearDrop $(source_version) from $SCRIPT_DIR"
    ensure_gtk_deps || true
    ensure_layer_shell || true
    install_binaries || return 1
    install_ui
    install_plugin
    setup_firewall
    restart_service
    reload_dms_plugin
    print_after_install
}

action_update() {
    require_sources || return 1
    local old
    old="$(installed_version)"
    remove_legacy_install
    step "Updating NearDrop: ${old:-not installed} -> $(source_version)"
    ensure_gtk_deps || true
    ensure_layer_shell || true
    install_binaries || return 1
    install_ui
    install_plugin
    setup_firewall
    restart_service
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
    install_plugin
    reload_dms_plugin
    ok "If DMS does not show NearDrop: DMS Settings -> Plugins -> Scan for Plugins."
}

action_ui() {
    local launcher="$BIN_DIR/neardrop-ui"
    if [ ! -x "$launcher" ]; then
        launcher="$SCRIPT_DIR/neardrop-ui"
    fi
    if [ ! -x "$launcher" ]; then
        warn "neardrop-ui not found: run ./install.sh install first."
        return 1
    fi
    if ! gtk_available; then
        warn "GTK3 / PyGObject are missing: run ./install.sh update to install them."
        return 1
    fi
    step "Opening the NearDrop PC settings"
    NEARDROP_PORT="$(config_port)" NEARDROP_CONFIG_DIR="$NEARDROP_CONFIG_DIR" "$launcher" || \
        warn "Could not open the PC app. Check that GTK3 and PyGObject are installed (python3-gi, gir1.2-gtk-3.0)."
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
    if [ -x "$BIN_DIR/neardrop-app" ]; then
        echo "  PC settings      : installed  ($BIN_DIR/neardrop-app, native GTK3)"
    else
        echo "  PC settings      : not installed"
    fi
    if [ -x "$BIN_DIR/neardrop-overlay" ]; then
        echo "  Overlay          : installed  ($BIN_DIR/neardrop-overlay)"
    else
        echo "  Overlay          : not installed"
    fi
    if gtk_available; then
        echo "  GTK3 / PyGObject : ready"
    else
        echo "  GTK3 / PyGObject : missing (PC settings window cannot start)"
    fi
    if layer_shell_available; then
        echo "  Layer shell      : ready (borderless dimmed overlay)"
    else
        echo "  Layer shell      : not installed (overlay falls back to a fullscreen window)"
    fi
    if [ -x "$BIN_DIR/neardrop-ui" ]; then
        echo "  Launcher         : $BIN_DIR/neardrop-ui"
    else
        echo "  Launcher         : not installed"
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
        echo "  Pair code : $(service_json | python3 -c 'import json,sys
try: print(json.load(sys.stdin).get("code",""))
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

    if [ -x "$BIN_DIR/neardrop-app" ]; then
        ok "Native PC settings window found: $BIN_DIR/neardrop-app"
    else
        fail "PC settings window missing: $BIN_DIR/neardrop-app -> ./install.sh update"
        problems=$((problems + 1))
    fi
    if [ -x "$BIN_DIR/neardrop-overlay" ]; then
        ok "Receive overlay found: $BIN_DIR/neardrop-overlay"
    else
        fail "Receive overlay missing: $BIN_DIR/neardrop-overlay -> ./install.sh update"
        problems=$((problems + 1))
    fi
    if gtk_available; then
        ok "GTK3 + PyGObject ready"
    else
        fail "GTK3 / PyGObject missing -> ./install.sh update (installs python3-gi, python3-gi-cairo, gir1.2-gtk-3.0 or Fedora equivalents)"
        problems=$((problems + 1))
    fi
    if layer_shell_available; then
        ok "gtk-layer-shell ready (borderless dimmed overlay on Wayland)"
    else
        warn "gtk-layer-shell not installed: the overlay falls back to a fullscreen window (install gtk-layer-shell)"
    fi
    if [ -x "$BIN_DIR/neardrop-ui" ]; then
        ok "Launcher found: $BIN_DIR/neardrop-ui"
    else
        fail "Launcher missing: $BIN_DIR/neardrop-ui -> ./install.sh update"
        problems=$((problems + 1))
    fi
    if [ -f "$APPS_DIR/neardrop.desktop" ] && [ -f "$ICON_DIR/neardrop.svg" ]; then
        ok "Menu entry and icon installed (applications/neardrop.desktop, hicolor neardrop.svg)"
    else
        warn "Menu entry or icon missing -> ./install.sh update"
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
            if [ -f "$dir/NearDropSettings.qml" ]; then
                ok "DMS plugin $pv in $dir"
            else
                warn "DMS plugin $pv in $dir has no NearDropSettings.qml -> ./install.sh plugin"
                problems=$((problems + 1))
            fi
        else
            warn "DMS plugin $pv in $dir (folder has $src) -> ./install.sh plugin"
            problems=$((problems + 1))
        fi
    done < <(plugin_targets)

    if command -v firewall-cmd >/dev/null 2>&1 && firewall-cmd --state >/dev/null 2>&1; then
        if firewall-cmd --query-port="$PORT_TCP/tcp" >/dev/null 2>&1 \
            && firewall-cmd --query-port="$PORT_UDP/udp" >/dev/null 2>&1; then
            ok "firewalld: ports $PORT_TCP/tcp and $PORT_UDP/udp open"
        else
            warn "firewalld: ports $PORT_TCP/tcp and $PORT_UDP/udp are closed -> ./install.sh firewall"
            problems=$((problems + 1))
        fi
    else
        ok "firewalld not active: no port rule needed"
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
    rm -f "$ICON_DIR/neardrop.svg" "$APPS_DIR/neardrop.desktop"
    if command -v systemctl >/dev/null 2>&1; then
        systemctl --user daemon-reload >/dev/null 2>&1 || true
    fi
    while IFS= read -r dir; do
        [ -n "$dir" ] || continue
        rm -rf "$dir"
    done < <(plugin_targets)
    ok "Programs, service and DMS plugin removed."
    info "Config kept: $NEARDROP_CONFIG_DIR"
    info "Received files kept: ~/Pictures/NearDrop"
    info "Firewall rule kept: remove it with: sudo firewall-cmd --permanent --remove-port=$PORT_TCP/tcp --remove-port=$PORT_UDP/udp && sudo firewall-cmd --reload"
}

# ---------------------------------------------------------------------------
# Menu / CLI
# ---------------------------------------------------------------------------

show_usage() {
    cat <<EOF
NearDrop installer and manager (source version $(source_version))

Usage: ./install.sh [action]

  install     install or update everything (programs, PC settings, overlay, service, DMS plugin)
  update      update to the version in this folder and restart the service
  ui          open the NearDrop PC settings window (native GTK3 window)
  status      show the version of this folder, the installed files and the running service
  doctor      full check: versions, service, PC settings, overlay, GTK3, plugin, firewall
  restart     restart the neardropd service
  logs        show the last 60 lines of service logs
  plugin      reinstall the DMS plugin only
  firewall    open ports $PORT_TCP/tcp and $PORT_UDP/udp in firewalld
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
    echo "  6) Open the NearDrop PC settings window"
    echo "  7) Reinstall the DMS plugin"
    echo "  8) Open the firewall (8787 tcp/udp)"
    echo "  9) Uninstall (keeps settings and files)"
    echo " 10) Quit"
}

interactive_menu() {
    local choice confirm
    while true; do
        show_menu
        printf "\nChoose an action [1-10]: "
        IFS= read -r choice || exit 0
        echo
        case "$choice" in
            1) action_update; pause ;;
            2) action_status; pause ;;
            3) action_doctor; pause ;;
            4) action_restart; pause ;;
            5) action_logs; pause ;;
            6) action_ui; pause ;;
            7) action_plugin; pause ;;
            8) action_firewall; pause ;;
            9)
                read -r -p "Remove NearDrop (settings and received files are kept)? [y/N] " confirm
                case "$confirm" in
                    y|Y|yes|YES) action_uninstall ;;
                    *) echo "Cancelled." ;;
                esac
                pause
                ;;
            10|q|Q) exit 0 ;;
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
        ui|app|open) action_ui ;;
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
