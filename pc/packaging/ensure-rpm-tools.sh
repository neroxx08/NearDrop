#!/usr/bin/env bash
# Ensures rpmbuild and rpm are usable without root.
#
# Usage: pc/packaging/ensure-rpm-tools.sh <tools-dir>
#
# 1. Uses system rpmbuild when it is on PATH.
# 2. Reuses <tools-dir>/usr/bin/rpmbuild when a previous run extracted it.
# 3. Otherwise downloads the Ubuntu/Debian rpm packages and their missing
#    dependencies with apt-get (user-writable lists, no root needed) and
#    extracts them into <tools-dir>.
set -euo pipefail

OUT="${1:-$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/build/rpm-tools}"
OUT_ABS="$(mkdir -p "$OUT" && cd "$OUT" && pwd)"

if command -v rpmbuild >/dev/null 2>&1 && command -v rpm >/dev/null 2>&1; then
    echo "using system rpm/rpmbuild"
    exit 0
fi
if [ -x "$OUT_ABS/usr/bin/rpmbuild" ] && [ -x "$OUT_ABS/usr/bin/rpm" ]; then
    echo "using extracted rpm/rpmbuild in $OUT_ABS"
    exit 0
fi
if ! command -v apt-get >/dev/null 2>&1; then
    echo "error: rpmbuild is not installed and apt-get is not available to fetch it" >&2
    exit 1
fi

echo "==> fetching rpm/rpmbuild packages (no root, extracted into $OUT_ABS)"
LISTS="$OUT_ABS/apt/lists"
CACHE="$OUT_ABS/apt/cache"
DEBS="$OUT_ABS/apt/debs"
rm -rf "$OUT_ABS/apt"
mkdir -p "$LISTS/partial" "$CACHE/archives/partial" "$DEBS"

APT=(apt-get -o "Dir::State::lists=$LISTS" -o "Dir::Cache=$CACHE" -o "Dir::Cache::archives=$CACHE/archives" -o Debug::NoLocking=1 -o Acquire::Retries=3)
"${APT[@]}" update >/dev/null
if ! apt-cache -o "Dir::State::lists=$LISTS" -o "Dir::Cache=$CACHE" show rpm >/dev/null 2>&1; then
    echo "error: package 'rpm' not found in the APT lists" >&2
    exit 1
fi
# Packages rpm needs that this machine does not have (simulated install).
mapfile -t PKGS < <("${APT[@]}" -s install rpm | sed -n 's/^Inst \([^ ]*\) .*/\1/p')
if [ "${#PKGS[@]}" -eq 0 ]; then
    echo "error: apt-get simulated no installable rpm package" >&2
    exit 1
fi
(cd "$DEBS" && "${APT[@]}" download "${PKGS[@]}" >/dev/null 2>&1) || {
    echo "error: could not download rpm packages" >&2
    exit 1
}
for f in "$DEBS"/*.deb; do
    dpkg-deb -x "$f" "$OUT_ABS"
done
rm -rf "$OUT_ABS/apt"

if [ ! -x "$OUT_ABS/usr/bin/rpmbuild" ] || [ ! -x "$OUT_ABS/usr/bin/rpm" ]; then
    echo "error: rpmbuild/rpm missing after extraction" >&2
    exit 1
fi
LIBDIR="$(ls -d "$OUT_ABS"/usr/lib/*-linux-gnu* 2>/dev/null | head -1 || true)"
if [ -n "$LIBDIR" ]; then
    LD_LIBRARY_PATH="$LIBDIR${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}" \
        "$OUT_ABS/usr/bin/rpmbuild" --version
else
    "$OUT_ABS/usr/bin/rpmbuild" --version
fi
echo "rpm/rpmbuild ready in $OUT_ABS"
