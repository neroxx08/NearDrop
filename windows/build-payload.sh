#!/usr/bin/env bash
# NearDrop for Windows: build the payload used by the NSIS installer.
#
#   windows/build-payload.sh
#
# Output (windows/payload/):
#   python/   Python 3.12 embeddable (amd64) + the runtime packages (wheels for win_amd64)
#   app/      neardropd, neardropctl, airdrop/, neardrop_win.py, icon.ico, licences
#   redist/   NekoDrop 3.7.4 installer (AirDrop radio, separate GPL-2.0 program), licences
#
# Environment:
#   NEARDROP_WIN_ENTRY=path   use another tray entry script (build tests); default windows/neardrop_win.py
#   ALLOW_MISSING_AIRDROP=1   dry run before pc/airdrop exists
#   NEARDROP_WIN_PAYLOAD=dir  payload folder (default windows/payload)
#   NEARDROP_WIN_CACHE=dir    download/venv cache (default windows/build/cache)
set -euo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT="$(cd "$HERE/.." && pwd)"
PAYLOAD="${NEARDROP_WIN_PAYLOAD:-$HERE/payload}"
CACHE="${NEARDROP_WIN_CACHE:-$HERE/build/cache}"
APP="$PAYLOAD/app"
PY="$PAYLOAD/python"
REDIST="$PAYLOAD/redist"
mkdir -p "$PAYLOAD" "$CACHE"

step() { printf '==> %s\n' "$*"; }
fail() { printf 'error: %s\n' "$*" >&2; exit 1; }

sha256_of() { sha256sum "$1" | awk '{print $1}'; }

# --- Python 3.12 embeddable --------------------------------------------------
PY_VERSION=3.12.10
PY_URL="https://www.python.org/ftp/python/$PY_VERSION/python-$PY_VERSION-embed-amd64.zip"
PY_SHA256=4acbed6dd1c744b0376e3b1cf57ce906f9dc9e95e68824584c8099a63025a3c3
PY_ZIP="$CACHE/python-$PY_VERSION-embed-amd64.zip"

if [ ! -f "$PY/python.exe" ]; then
  step "Fetching Python $PY_VERSION embeddable (amd64)"
  if [ ! -f "$PY_ZIP" ] || [ "$(sha256_of "$PY_ZIP")" != "$PY_SHA256" ]; then
    curl -fsSL --retry 3 -o "$PY_ZIP.part" "$PY_URL"
    mv "$PY_ZIP.part" "$PY_ZIP"
  fi
  [ "$(sha256_of "$PY_ZIP")" = "$PY_SHA256" ] || fail "Python embeddable zip: bad SHA-256"
  rm -rf "$PY"
  mkdir -p "$PY"
  unzip -q "$PY_ZIP" -d "$PY"
  chmod 0644 "$PY"/*.zip "$PY"/*.dll "$PY"/*._pth 2>/dev/null || true
  # ._pth replaces sys.path in the embedded distribution: add site-packages and the
  # app folder (..\app) so neardrop_win.py can import airdrop and the wheels.
  cat > "$PY/python312._pth" <<'EOF'
python312.zip
.
Lib\site-packages
..\app
import site
EOF
fi
[ -f "$PY/python.exe" ] && [ -f "$PY/pythonw.exe" ] || fail "Python embeddable is incomplete in $PY"

# --- Windows wheels (resolved and unpacked on Linux) -------------------------
# Pinned so two builds ship the same bytes. Markers of the build host can pull a few
# extra pure-Python distributions (Xlib, cffi, pycparser); they are small and harmless.
WHEELS=(
  "aiohttp==3.14.5"
  "aiohappyeyeballs==2.7.1"
  "aiosignal==1.4.0"
  "attrs==26.1.0"
  "frozenlist==1.8.0"
  "multidict==7.3.0"
  "propcache==0.5.4"
  "yarl==1.25.1"
  "idna==3.22"
  "typing_extensions==4.16.0"
  "cryptography==51.0.1"
  "zeroconf==0.154.1"
  "ifaddr==0.2.0"
  "pystray==0.19.5"
  "Pillow==13.0.0"
  "six==1.17.0"
  "winrt-runtime==4.2.1"
  "winrt-Windows.Devices.Bluetooth.Advertisement==4!10.0.28000.3231"
  "winrt-Windows.Foundation==4!10.0.28000.3231"
  "winrt-Windows.Foundation.Collections==4!10.0.28000.3231"
  "winrt-Windows.Storage.Streams==4!10.0.28000.3231"
)
WHEEL_STAMP="$CACHE/wheels-${#WHEELS[@]}.stamp"
if [ ! -f "$PAYLOAD/.wheels-ok" ] || [ ! -f "$WHEEL_STAMP" ]; then
  step "Installing Windows wheels into python/Lib/site-packages"
  rm -rf "$PY/Lib/site-packages"
  mkdir -p "$PY/Lib/site-packages"
  python3 -m pip install --quiet --no-compile --disable-pip-version-check \
    --target "$PY/Lib/site-packages" \
    --platform win_amd64 --implementation cp --python-version 3.12 --abi cp312 \
    --only-binary=:all: "${WHEELS[@]}"
  # Drop build-host leftovers: console scripts, bytecode, pip's bookkeeping files.
  rm -rf "$PY/Lib/site-packages/bin"
  find "$PY/Lib/site-packages" -name '__pycache__' -type d -prune -exec rm -rf {} +
  find "$PY/Lib/site-packages" \( -name 'RECORD' -o -name 'INSTALLER' -o -name 'REQUESTED' \
    -o -name 'direct_url.json' \) -delete
  if find "$PY/Lib/site-packages" -name '*.so' | grep -q .; then
    fail "Linux shared objects found in the Windows site-packages"
  fi
  touch "$PAYLOAD/.wheels-ok"
  touch "$WHEEL_STAMP"
fi
[ -d "$PY/Lib/site-packages/aiohttp" ] || fail "aiohttp missing from the Windows site-packages"
[ -d "$PY/Lib/site-packages/PIL" ] || fail "Pillow missing from the Windows site-packages"
[ -d "$PY/Lib/site-packages/pystray" ] || fail "pystray missing from the Windows site-packages"

# --- Application files -------------------------------------------------------
step "Copying NearDrop app files"
rm -rf "$APP"
mkdir -p "$APP"
[ -f "$ROOT/pc/neardropd" ] || fail "pc/neardropd is missing"
[ -f "$ROOT/pc/neardropctl" ] || fail "pc/neardropctl is missing"
install -m 0644 "$ROOT/pc/neardropd" "$APP/neardropd"
install -m 0644 "$ROOT/pc/neardropctl" "$APP/neardropctl"

if [ -d "$ROOT/pc/airdrop" ]; then
  mkdir -p "$APP/airdrop"
  (cd "$ROOT/pc/airdrop" && find . -name '__pycache__' -prune -o -type f -name '*.py' -print \
    | while IFS= read -r f; do install -D -m 0644 "$f" "$APP/airdrop/${f#./}"; done)
  [ -f "$APP/airdrop/__init__.py" ] || fail "pc/airdrop/__init__.py is missing"
  echo "    airdrop/: $(find "$APP/airdrop" -name '*.py' | wc -l) files"
elif [ "${ALLOW_MISSING_AIRDROP:-0}" = "1" ]; then
  echo "    warning: pc/airdrop is missing (dry run); the AirDrop engine will not be in this payload"
else
  fail "pc/airdrop is missing (set ALLOW_MISSING_AIRDROP=1 only for a dry run)"
fi

if [ -n "${NEARDROP_WIN_ENTRY:-}" ]; then
  [ -f "$NEARDROP_WIN_ENTRY" ] || fail "NEARDROP_WIN_ENTRY does not exist: $NEARDROP_WIN_ENTRY"
  install -m 0644 "$NEARDROP_WIN_ENTRY" "$APP/neardrop_win.py"
  echo "    tray entry: $NEARDROP_WIN_ENTRY (override)"
elif [ -f "$HERE/neardrop_win.py" ]; then
  install -m 0644 "$HERE/neardrop_win.py" "$APP/neardrop_win.py"
  echo "    tray entry: windows/neardrop_win.py"
else
  fail "windows/neardrop_win.py is missing (or pass NEARDROP_WIN_ENTRY for a build test)"
fi

[ -f "$ROOT/LICENSE" ] || fail "LICENSE is missing"
install -m 0644 "$ROOT/LICENSE" "$APP/LICENSE-GPL-3.0.txt"
if [ -f "$ROOT/THIRD_PARTY_NOTICES.md" ]; then
  install -m 0644 "$ROOT/THIRD_PARTY_NOTICES.md" "$APP/THIRD_PARTY_NOTICES.txt"
fi

# --- Icon (.ico generated from the NearDrop launcher icon) -------------------
ICON_SRC="$ROOT/pc/dms-plugin/NearDrop/NearDropIcon.png"
ICON_VENV="$CACHE/iconvenv"
if [ ! -f "$ICON_VENV/bin/python" ]; then
  step "Preparing a build venv for Pillow (icon conversion)"
  python3 -m venv "$ICON_VENV"
  "$ICON_VENV/bin/pip" install --quiet --disable-pip-version-check 'Pillow>=10'
fi
[ -f "$ICON_SRC" ] || fail "icon source not found: $ICON_SRC"
"$ICON_VENV/bin/python" - "$ICON_SRC" "$APP/icon.ico" <<'PY'
import sys
from PIL import Image
src, dst = sys.argv[1], sys.argv[2]
img = Image.open(src).convert("RGBA")
side = max(img.size)
canvas = Image.new("RGBA", (side, side), (0, 0, 0, 0))
canvas.paste(img, ((side - img.width) // 2, (side - img.height) // 2))
canvas.save(dst, format="ICO", sizes=[(s, s) for s in (16, 24, 32, 48, 64, 128, 256)])
print(f"    icon.ico: {canvas.width}px source, 7 sizes")
PY

# --- NekoDrop (AirDrop radio, separate GPL-2.0 program) ----------------------
NEKO_VERSION=3.7.4
NEKO_URL="https://github.com/zheznanohana/nekodrop/releases/download/v$NEKO_VERSION/nekodrop-$NEKO_VERSION-setup.exe"
NEKO_SHA256=99b15668db1e8c1e053a3535b5aa1220339a360a198637bcbd29639019e5ac9a
NEKO_LICENSE_URL="https://raw.githubusercontent.com/zheznanohana/nekodrop/main/LICENSE"
NEKO_FILE="$REDIST/nekodrop-$NEKO_VERSION-setup.exe"

step "Preparing NekoDrop $NEKO_VERSION (bundled AirDrop radio installer)"
mkdir -p "$REDIST"
if [ ! -f "$NEKO_FILE" ] || [ "$(sha256_of "$NEKO_FILE")" != "$NEKO_SHA256" ]; then
  curl -fsSL --retry 3 -o "$NEKO_FILE.part" "$NEKO_URL"
  mv "$NEKO_FILE.part" "$NEKO_FILE"
fi
[ "$(sha256_of "$NEKO_FILE")" = "$NEKO_SHA256" ] || fail "NekoDrop setup: bad SHA-256"
if [ ! -s "$REDIST/nekodrop-LICENSE.txt" ]; then
  curl -fsSL --retry 3 -o "$REDIST/nekodrop-LICENSE.txt" "$NEKO_LICENSE_URL"
fi
grep -q 'GNU GENERAL PUBLIC LICENSE' "$REDIST/nekodrop-LICENSE.txt" \
  || fail "NekoDrop licence text looks wrong"
cat > "$REDIST/README.txt" <<'EOF'
NekoDrop - the AirDrop radio for NearDrop on Windows
====================================================

NearDrop speaks AirDrop itself. Apple's AirDrop needs AWDL, a Wi-Fi link that
Windows' own Wi-Fi driver cannot speak. On Windows, NearDrop asks the service
of NekoDrop (https://github.com/zheznanohana/nekodrop) to bring up the AWDL
interface; NearDrop contains none of NekoDrop's code.

NekoDrop is a separate program under the GNU General Public License v2.0
(see nekodrop-LICENSE.txt). Its source code is at:
  https://github.com/zheznanohana/nekodrop

The NearDrop installer installs NekoDrop 3.7.4 only when its "AirDrop radio"
component is selected. AirDrop in NearDrop also needs NekoDrop to allow its
AirDrop radio: open NekoDrop, choose "On demand" (or "Concurrent") as AirDrop
mode, and turn its own "Allow receiving" off so iPhones list this PC once.

Supported Wi-Fi cards: see
  https://github.com/zheznanohana/nekodrop/blob/main/docs/COMPATIBILITY.md

Uninstalling NearDrop leaves NekoDrop installed; remove it from Windows
Settings > Apps if you no longer want it.
EOF

# --- Summary ------------------------------------------------------------------
printf '\nPayload ready: %s\n' "$PAYLOAD"
for part in python app redist; do
  printf '  %-7s %s  (%s files)\n' "$part/" "$(du -sh "$PAYLOAD/$part" | awk '{print $1}')" \
    "$(find "$PAYLOAD/$part" -type f | wc -l)"
done
printf '  total   %s\n' "$(du -sh "$PAYLOAD" | awk '{print $1}')"
