#!/usr/bin/env bash
# NearDrop for Windows: build NearDrop-Windows-2.0.0-beta.1-Setup.exe with NSIS.
#
#   windows/build-installer.sh
#
# Builds the payload first when needed (build-payload.sh), finds a makensis
# (PATH, or a cached nsis + nsis-common package extracted under windows/build/nsis),
# compiles installer.nsi and prints the result. Needs no root and no Windows:
# makensis runs natively on Linux.
#
# Environment:
#   NEARDROP_WIN_PAYLOAD=dir   payload folder (default windows/payload)
#   NEARDROP_WIN_OUT=file      installer to write (default build/NearDrop-Windows-2.0.0-beta.1-Setup.exe)
#   NEARDROP_WIN_ENTRY=path    tray entry used when the payload is built (tests)
#   ALLOW_MISSING_AIRDROP=1    dry run when pc/airdrop does not exist yet
#   MAKENSIS=path              use this makensis instead of looking for one
set -euo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PAYLOAD="${NEARDROP_WIN_PAYLOAD:-$HERE/payload}"
OUT="${NEARDROP_WIN_OUT:-$HERE/build/NearDrop-Windows-2.0.0-beta.1-Setup.exe}"
BUILD="${NEARDROP_WIN_CACHE:-$HERE/build}"
NSIS_ROOT="$BUILD/nsis"
NSIS_DEB_VERSION="3.10-2ubuntu2.1"
NSIS_BASE="https://archive.ubuntu.com/ubuntu/pool/universe/n/nsis"

step() { printf '==> %s\n' "$*"; }
fail() { printf 'error: %s\n' "$*" >&2; exit 1; }

# --- Payload -----------------------------------------------------------------
# Always refresh the payload from the current sources (cheap when the Python and
# wheel caches exist) so a changed neardrop_win.py / neardropd / airdrop can never
# be left out of the installer.
step "Refreshing the payload"
NEARDROP_WIN_PAYLOAD="$PAYLOAD" NEARDROP_WIN_CACHE="$BUILD/cache" \
  NEARDROP_WIN_ENTRY="${NEARDROP_WIN_ENTRY:-}" ALLOW_MISSING_AIRDROP="${ALLOW_MISSING_AIRDROP:-0}" \
  "$HERE/build-payload.sh" | sed 's/^/    /'

# --- makensis ----------------------------------------------------------------
MACHINE="$(uname -m)"
case "$MACHINE" in
  x86_64|amd64) NSIS_ARCH=amd64 ;;
  aarch64|arm64) NSIS_ARCH=arm64 ;;
  *) NSIS_ARCH=amd64 ;;
esac

ensure_makensis() {
  if [ -n "${MAKENSIS:-}" ] && [ -x "$MAKENSIS" ]; then
    return 0
  fi
  if command -v makensis >/dev/null 2>&1; then
    MAKENSIS="$(command -v makensis)"
    return 0
  fi
  local bin="$NSIS_ROOT/usr/bin/makensis"
  if [ ! -x "$bin" ] || [ ! -d "$NSIS_ROOT/usr/share/nsis/Stubs" ]; then
    step "Fetching NSIS (makensis) for Linux from the Ubuntu archive"
    local dl="$BUILD/nsis-debs"
    mkdir -p "$dl"
    local main_deb="$dl/nsis_${NSIS_DEB_VERSION}_${NSIS_ARCH}.deb"
    local common_deb="$dl/nsis-common_${NSIS_DEB_VERSION}_all.deb"
    [ -s "$main_deb" ] || curl -fsSL --retry 3 -A "Mozilla/5.0" -o "$main_deb" \
      "$NSIS_BASE/nsis_${NSIS_DEB_VERSION}_${NSIS_ARCH}.deb"
    [ -s "$common_deb" ] || curl -fsSL --retry 3 -A "Mozilla/5.0" -o "$common_deb" \
      "$NSIS_BASE/nsis-common_${NSIS_DEB_VERSION}_all.deb"
    command -v dpkg-deb >/dev/null 2>&1 || fail "dpkg-deb is needed to unpack NSIS"
    rm -rf "$NSIS_ROOT"
    mkdir -p "$NSIS_ROOT"
    dpkg-deb -x "$main_deb" "$NSIS_ROOT"
    dpkg-deb -x "$common_deb" "$NSIS_ROOT"
  fi
  [ -x "$bin" ] || fail "makensis not found after unpacking NSIS"
  MAKENSIS="$bin"
}

ensure_makensis
export NSISDIR="$NSIS_ROOT/usr/share/nsis"
if [ ! -d "$NSISDIR/Stubs" ] && [ -d /usr/share/nsis/Stubs ]; then
  export NSISDIR="/usr/share/nsis"
fi
step "Using $("$MAKENSIS" -VERSION 2>/dev/null | head -1) ($MAKENSIS)"

# --- Compile -----------------------------------------------------------------
mkdir -p "$(dirname "$OUT")"
rm -f "$OUT"
step "Compiling $(basename "$OUT")"
"$MAKENSIS" -V2 -DPAYLOAD_DIR="$PAYLOAD" -DOUT_FILE="$OUT" "$HERE/installer.nsi"

[ -s "$OUT" ] || fail "makensis did not write $OUT"
[ "$(head -c 2 "$OUT")" = "MZ" ] || fail "$OUT is not a Windows executable"
printf '\nInstaller ready: %s\n' "$OUT"
printf '  size   : %s bytes (%s)\n' "$(stat -c %s "$OUT")" "$(du -h "$OUT" | awk '{print $1}')"
printf '  sha256 : %s\n' "$(sha256sum "$OUT" | awk '{print $1}')"
