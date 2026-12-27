#!/usr/bin/env bash
# NearDrop Linux: builds the pure-Python AirDrop dependency bundle.
#
# Usage: pc/tools/vendor-deps.sh <outdir>
#
# The bundle is used by the universal tarball, the .deb, the .rpm and the Arch
# package, so every distribution with Python >= 3.11 can run AirDrop without
# installing pip packages. It is pure Python: no .so/.pyd files, so one bundle
# fits every architecture and every Python >= 3.11.
#
# Contents: aiohttp and its helpers (built without C extensions), zeroconf
# (built without its optional C extension, needs ifaddr), dbus-next (pure
# Python D-Bus fallback for owlyd when dbus-fast is not installed), attrs,
# idna and typing_extensions.
set -euo pipefail

OUT="${1:-}"
if [ -z "$OUT" ]; then
    echo "usage: $0 <outdir>" >&2
    exit 2
fi
if [ -z "${PYTHON:-}" ]; then
    if command -v python3 >/dev/null 2>&1; then PYTHON=python3; else PYTHON=python; fi
fi

mkdir -p "$(dirname "$OUT")"
OUT="$(cd "$(dirname "$OUT")" && pwd)/$(basename "$OUT")"

AIOHTTP_VERSION="${AIOHTTP_VERSION:-3.14.5}"
MULTIDICT_VERSION="${MULTIDICT_VERSION:-7.1.0}"
YARL_VERSION="${YARL_VERSION:-1.25.1}"
FROZENLIST_VERSION="${FROZENLIST_VERSION:-1.8.0}"
PROPCACHE_VERSION="${PROPCACHE_VERSION:-0.5.4}"
AIOSIGNAL_VERSION="${AIOSIGNAL_VERSION:-1.4.0}"
AIOHAPPYEYEBALLS_VERSION="${AIOHAPPYEYEBALLS_VERSION:-2.7.1}"
ZEROCONF_VERSION="${ZEROCONF_VERSION:-0.154.1}"
ATTRS_VERSION="${ATTRS_VERSION:-26.1.0}"
IDNA_VERSION="${IDNA_VERSION:-3.22}"
IFADDR_VERSION="${IFADDR_VERSION:-0.2.0}"
TYPING_EXTENSIONS_VERSION="${TYPING_EXTENSIONS_VERSION:-4.16.0}"
DBUS_NEXT_VERSION="${DBUS_NEXT_VERSION:-0.2.3}"

TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
"$PYTHON" -m venv "$TMP/venv"
PIP="$TMP/venv/bin/pip"

rm -rf "$OUT"
mkdir -p "$OUT"

# Pure-Python builds of the packages that ship optional compiled parts.
export AIOHTTP_NO_EXTENSIONS=1
export MULTIDICT_NO_EXTENSIONS=1
export YARL_NO_EXTENSIONS=1
export FROZENLIST_NO_EXTENSIONS=1
export PROPCACHE_NO_EXTENSIONS=1
export ZEROCONF_NO_EXTENSIONS=1
"$PIP" install --quiet --disable-pip-version-check --no-deps --no-compile \
    --target "$OUT" --no-binary aiohttp,multidict,yarl,frozenlist,propcache,zeroconf \
    "aiohttp==$AIOHTTP_VERSION" \
    "multidict==$MULTIDICT_VERSION" \
    "yarl==$YARL_VERSION" \
    "frozenlist==$FROZENLIST_VERSION" \
    "propcache==$PROPCACHE_VERSION" \
    "aiosignal==$AIOSIGNAL_VERSION" \
    "aiohappyeyeballs==$AIOHAPPYEYEBALLS_VERSION" \
    "zeroconf==$ZEROCONF_VERSION"

# Already pure-Python wheels (no build step, one wheel for every platform).
"$PIP" install --quiet --disable-pip-version-check --no-deps --no-compile \
    --only-binary=:all: --platform any --target "$OUT" \
    "attrs==$ATTRS_VERSION" \
    "idna==$IDNA_VERSION" \
    "ifaddr==$IFADDR_VERSION" \
    "typing_extensions==$TYPING_EXTENSIONS_VERSION" \
    "dbus-next==$DBUS_NEXT_VERSION"

# Drop caches, scripts and pip bookkeeping files; keep licenses in dist-info.
find "$OUT" -name '__pycache__' -type d -prune -exec rm -rf {} +
find "$OUT" \( -name '*.pyc' -o -name '*.pyo' \) -delete
rm -rf "$OUT/bin"
find "$OUT" -name 'direct_url.json' -delete
find "$OUT" -maxdepth 2 \( -name RECORD -o -name INSTALLER -o -name REQUESTED \) -delete

if find "$OUT" -type f \( -name '*.so' -o -name '*.pyd' -o -name '*.dylib' \) | grep -q .; then
    echo "error: compiled module found in $OUT, the bundle must stay pure Python" >&2
    find "$OUT" -type f \( -name '*.so' -o -name '*.pyd' -o -name '*.dylib' \) | head >&2
    exit 1
fi

PYTHONDONTWRITEBYTECODE=1 PYTHONPATH="$OUT" "$PYTHON" - <<'PY'
import aiohttp
import ifaddr
import zeroconf
from zeroconf import DNSNsec, DNSOutgoing, IPVersion, ServiceStateChange, const  # noqa: F401
from zeroconf.asyncio import AsyncServiceBrowser, AsyncServiceInfo, AsyncZeroconf  # noqa: F401
import attr
import idna
import typing_extensions
import dbus_next
from dbus_next.aio import MessageBus  # noqa: F401
from importlib import metadata
print("vendor ok: aiohttp %s, zeroconf %s, dbus-next %s" % (
    aiohttp.__version__, zeroconf.__version__, metadata.version("dbus-next")))
PY

find "$OUT" -name '__pycache__' -type d -prune -exec rm -rf {} +
echo "vendor bundle ready in $OUT ($(du -sh "$OUT" | cut -f1))"
