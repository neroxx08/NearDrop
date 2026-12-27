#!/usr/bin/env bash
# NearDrop Linux: builds every release asset for the current version.
#
# Usage: pc/packaging/build-linux.sh [--rebuild-vendor]
#
# Outputs (pc/packaging/dist/):
#   NearDrop-linux-<version>.tar.gz            universal installer (any distro, Python >= 3.11)
#   neardrop_<deb version>_all.deb             Debian / Ubuntu
#   neardrop-<rpm version>.noarch.rpm          Fedora / openSUSE / RHEL and friends
#   neardrop-<arch version>-any.pkg.tar.zst    Arch Linux / Manjaro / EndeavourOS
#   PKGBUILD                                   source build for Arch (same content as pc/packaging/arch/PKGBUILD)
#
# Environment:
#   REBUILD_VENDOR=1   rebuild the pure-Python vendor bundle first
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PC="$(cd "$SCRIPT_DIR/.." && pwd)"
ROOT="$(cd "$PC/.." && pwd)"
BUILD="$SCRIPT_DIR/build"
DIST="$SCRIPT_DIR/dist"
COMMON="$SCRIPT_DIR/common"

say() { printf '==> %s\n' "$*"; }
die() { printf 'error: %s\n' "$*" >&2; exit 1; }

for tool in tar gzip dpkg-deb zstd sha256sum python3; do
    command -v "$tool" >/dev/null 2>&1 || die "missing required tool: $tool"
done

# ---- version ---------------------------------------------------------------
VERSION="$(grep -m1 '^VERSION = ' "$PC/neardropd" | sed -E 's/.*"([^"]+)".*/\1/')"
[ -n "$VERSION" ] || die "cannot read VERSION from pc/neardropd"
BASE_VERSION="${VERSION%%-*}"                      # 2.0.0
PRERELEASE=""
case "$VERSION" in *-*) PRERELEASE="${VERSION#*-}" ;; esac   # beta.1
TARBALL="NearDrop-linux-$VERSION"
DEB_VERSION="$BASE_VERSION"
[ -n "$PRERELEASE" ] && DEB_VERSION="${BASE_VERSION}~${PRERELEASE}"
RPM_RELEASE="1"
[ -n "$PRERELEASE" ] && RPM_RELEASE="0.1.${PRERELEASE//./}"
ARCH_PKGVER="${BASE_VERSION}${PRERELEASE//./}"
DEB_ASSET="neardrop_${DEB_VERSION}_all.deb"
RPM_ASSET="neardrop-${BASE_VERSION}-${RPM_RELEASE}.noarch.rpm"
ARCH_ASSET="neardrop-${ARCH_PKGVER}-1-any.pkg.tar.zst"

say "NearDrop Linux packaging $VERSION"
[ -f "$PC/airdrop/__init__.py" ] || die "pc/airdrop is missing (AirDrop engine package)"
[ -f "$PC/neardropd" ] && [ -f "$PC/neardropctl" ] || die "pc/neardropd or pc/neardropctl missing"
[ -f "$PC/systemd/neardropd.service" ] || die "pc/systemd/neardropd.service missing"
[ -f "$PC/dms-plugin/NearDrop/plugin.json" ] || die "pc/dms-plugin/NearDrop/plugin.json missing"

mkdir -p "$BUILD" "$DIST"
rm -f "$DIST/$TARBALL.tar.gz" "$DIST/$DEB_ASSET" "$DIST/$RPM_ASSET" "$DIST/$ARCH_ASSET" "$DIST/PKGBUILD"

# ---- helpers ---------------------------------------------------------------
copy_clean() {  # src dest
    rm -rf "$2"
    cp -a "$1" "$2"
    find "$2" -name '__pycache__' -type d -prune -exec rm -rf {} +
    find "$2" \( -name '*.pyc' -o -name '*.pyo' \) -delete
    rm -rf "$2/bin"
}

normalize_tree() {  # dir: dirs 0755, files 0644 (executables are restored by the caller)
    find "$1" -type d -exec chmod 0755 {} +
    find "$1" -type f -exec chmod 0644 {} +
}

# ---- 1. pure-Python vendor bundle ------------------------------------------
VENDOR="$BUILD/vendor"
if [ "${1:-}" = "--rebuild-vendor" ] || [ "${REBUILD_VENDOR:-0}" = "1" ] || [ ! -f "$VENDOR/aiohttp/__init__.py" ]; then
    say "building pure-Python vendor bundle (aiohttp, zeroconf, ifaddr, attrs, idna, dbus-next)"
    "$PC/tools/vendor-deps.sh" "$VENDOR" >/dev/null
elif find "$VENDOR" -type f \( -name '*.so' -o -name '*.pyd' \) | grep -q .; then
    die "vendor bundle contains compiled modules; rebuild it with --rebuild-vendor"
fi
[ -f "$VENDOR/zeroconf/__init__.py" ] || die "vendor bundle is incomplete ($VENDOR)"
find "$VENDOR" -name '__pycache__' -type d -prune -exec rm -rf {} +

# ---- 2. universal tarball ---------------------------------------------------
say "staging universal tarball $TARBALL.tar.gz"
TAR_ROOT="$BUILD/tar"
STAGE="$TAR_ROOT/$TARBALL"
rm -rf "$TAR_ROOT"
mkdir -p "$STAGE/tools"
install -m 0755 "$PC/install.sh" "$PC/uninstall.sh" "$PC/neardropd" "$PC/neardropctl" "$STAGE/"
install -m 0644 "$PC/README.md" "$STAGE/"
[ -f "$ROOT/LICENSE" ] && install -m 0644 "$ROOT/LICENSE" "$STAGE/LICENSE-GPL-3.0.txt"
[ -f "$ROOT/THIRD_PARTY_NOTICES.md" ] && install -m 0644 "$ROOT/THIRD_PARTY_NOTICES.md" "$STAGE/THIRD_PARTY_NOTICES.md"
cp -a "$PC/systemd" "$STAGE/systemd"
cp -a "$PC/dms-plugin" "$STAGE/dms-plugin"
install -m 0755 "$PC/tools/vendor-deps.sh" "$STAGE/tools/vendor-deps.sh"
copy_clean "$PC/airdrop" "$STAGE/airdrop"
copy_clean "$VENDOR" "$STAGE/vendor"
normalize_tree "$STAGE"
chmod 0755 "$STAGE/install.sh" "$STAGE/uninstall.sh" "$STAGE/neardropd" "$STAGE/neardropctl" \
    "$STAGE/tools/vendor-deps.sh"
if find "$STAGE" -type l | grep -q .; then die "symlink in tarball staging (the updater rejects them)"; fi
(cd "$TAR_ROOT" && tar --sort=name --owner=0 --group=0 --numeric-owner \
    --mtime='UTC 2026-12-27 00:00:00' -cf - "$TARBALL" | gzip -n -9 > "$DIST/$TARBALL.tar.gz")

# ---- 3. distribution package tree (/usr layout) -----------------------------
say "staging /usr tree for distribution packages"
PG="$BUILD/pkgroot"
rm -rf "$PG"
install -d -m 0755 "$PG/usr/lib/neardrop" "$PG/usr/lib/neardrop/dms-plugin" \
    "$PG/usr/bin" "$PG/usr/lib/systemd/user" "$PG/usr/share/doc/neardrop"
install -m 0755 "$PC/neardropd" "$PC/neardropctl" "$PG/usr/lib/neardrop/"
copy_clean "$PC/airdrop" "$PG/usr/lib/neardrop/airdrop"
copy_clean "$VENDOR" "$PG/usr/lib/neardrop/vendor"
copy_clean "$PC/dms-plugin/NearDrop" "$PG/usr/lib/neardrop/dms-plugin/NearDrop"
install -m 0755 "$COMMON/neardropd.launcher" "$PG/usr/bin/neardropd"
install -m 0755 "$COMMON/neardropctl.launcher" "$PG/usr/bin/neardropctl"
install -m 0755 "$COMMON/neardrop-widget-install" "$PG/usr/bin/neardrop-widget-install"
install -m 0644 "$COMMON/neardropd.service" "$PG/usr/lib/systemd/user/neardropd.service"
install -m 0644 "$COMMON/copyright" "$PG/usr/share/doc/neardrop/copyright"
install -m 0644 "$PC/README.md" "$PG/usr/share/doc/neardrop/README.md"
[ -f "$ROOT/LICENSE" ] && install -m 0644 "$ROOT/LICENSE" "$PG/usr/share/doc/neardrop/LICENSE-GPL-3.0.txt"
[ -f "$ROOT/THIRD_PARTY_NOTICES.md" ] && install -m 0644 "$ROOT/THIRD_PARTY_NOTICES.md" "$PG/usr/share/doc/neardrop/THIRD_PARTY_NOTICES.md"
normalize_tree "$PG"
chmod 0755 "$PG/usr/lib/neardrop/neardropd" "$PG/usr/lib/neardrop/neardropctl" \
    "$PG/usr/bin/neardropd" "$PG/usr/bin/neardropctl" "$PG/usr/bin/neardrop-widget-install"

# ---- 4. Debian / Ubuntu (.deb) ----------------------------------------------
say "building $DEB_ASSET"
DEB="$BUILD/deb"
rm -rf "$DEB"
cp -a "$PG" "$DEB"
mkdir -p "$DEB/DEBIAN"
SIZE_KB="$(du -sk "$DEB/usr" | cut -f1)"
sed -e "s/@VERSION@/$DEB_VERSION/" -e "s/@SIZE@/$SIZE_KB/" "$COMMON/deb.control" > "$DEB/DEBIAN/control"
install -m 0755 "$COMMON/postinst" "$DEB/DEBIAN/postinst"
install -m 0755 "$COMMON/prerm" "$DEB/DEBIAN/prerm"
install -m 0755 "$COMMON/postrm" "$DEB/DEBIAN/postrm"
(cd "$DEB" && find usr -type f -print0 | sort -z | xargs -0 md5sum > DEBIAN/md5sums)
chmod 0644 "$DEB/DEBIAN/control" "$DEB/DEBIAN/md5sums"
dpkg-deb --build --root-owner-group "$DEB" "$DIST/$DEB_ASSET" >/dev/null

# ---- 5. RPM (Fedora, openSUSE, RHEL...) -------------------------------------
say "building $RPM_ASSET"
RPM_TOOLS="$BUILD/rpm-tools"
"$SCRIPT_DIR/ensure-rpm-tools.sh" "$RPM_TOOLS" >/dev/null
RPM_CLEAN_LD=""
RPM_CONFIG_ARGS=()
if command -v rpmbuild >/dev/null 2>&1 && command -v rpm >/dev/null 2>&1; then
    RPMBUILD_BIN="$(command -v rpmbuild)"
elif [ -x "$RPM_TOOLS/usr/bin/rpmbuild" ] && [ -x "$RPM_TOOLS/usr/bin/rpm" ]; then
    # rpm from the extracted packages was compiled for /usr/lib/rpm: point it
    # at its own configuration and macro files.
    RPMBUILD_BIN="$RPM_TOOLS/usr/bin/rpmbuild"
    RPM_CLEAN_LD="$(ls -d "$RPM_TOOLS"/usr/lib/*-linux-gnu* 2>/dev/null | head -1 || true)"
    RPM_CONFIG_ARGS=(--rcfile "$RPM_TOOLS/usr/lib/rpm/rpmrc" --macros "$RPM_TOOLS/usr/lib/rpm/macros")
else
    die "rpmbuild is not available"
fi
run_rpm() {
    if [ -n "$RPM_CLEAN_LD" ]; then
        RPM_CONFIGDIR="$RPM_TOOLS/usr/lib/rpm" \
            LD_LIBRARY_PATH="$RPM_CLEAN_LD${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}" "$@"
    else
        "$@"
    fi
}
TOP="$BUILD/rpmbuild"
rm -rf "$TOP"
mkdir -p "$TOP/BUILD" "$TOP/RPMS" "$TOP/SOURCES" "$TOP/SPECS" "$TOP/SRPMS" "$TOP/BUILDROOT"
cp "$SCRIPT_DIR/rpm/neardrop.spec" "$TOP/SPECS/neardrop.spec"
if ! run_rpm "$RPMBUILD_BIN" -bb \
        "${RPM_CONFIG_ARGS[@]}" \
        --define "_topdir $TOP" \
        --define "ver $BASE_VERSION" \
        --define "rel $RPM_RELEASE" \
        --define "pkgroot $PG" \
        "$TOP/SPECS/neardrop.spec" > "$BUILD/rpm.log" 2>&1; then
    tail -40 "$BUILD/rpm.log" >&2
    die "rpmbuild failed (see $BUILD/rpm.log)"
fi
RPM_OUT="$TOP/RPMS/noarch/neardrop-${BASE_VERSION}-${RPM_RELEASE}.noarch.rpm"
[ -f "$RPM_OUT" ] || die "rpmbuild did not produce $RPM_OUT"
cp "$RPM_OUT" "$DIST/$RPM_ASSET"

# ---- 6. Arch Linux (.pkg.tar.zst + PKGBUILD) --------------------------------
say "building $ARCH_ASSET"
ARCH_DIR="$BUILD/arch"
rm -rf "$ARCH_DIR"
mkdir -p "$ARCH_DIR"
cp -a "$PG/usr" "$ARCH_DIR/usr"
ARCH_SIZE="$(du -sb "$ARCH_DIR/usr" | cut -f1)"
cat > "$ARCH_DIR/.PKGINFO" <<PKGINFO
# Generated by pc/packaging/build-linux.sh
pkgname = neardrop
pkgbase = neardrop
pkgver = $ARCH_PKGVER
pkgrel = 1
pkgdesc = AirDrop-style file sharing between Android and your PC, with AirDrop for iPhone, iPad and Mac (beta)
url = https://github.com/neroxx08/NearDrop
builddate = 1798416000
packager = NearDrop contributors
size = $ARCH_SIZE
arch = any
license = GPL-3.0-or-later
depend = python>=3.11
optdepend = owly: AirDrop radio for supported Wi-Fi cards (Linux)
optdepend = openssl: generate the AirDrop TLS certificate without python-cryptography
optdepend = curl: online updates
optdepend = dms: DMS/Dux 2.x bar widget
PKGINFO
tar --zstd --sort=name --owner=0 --group=0 --numeric-owner \
    -cf "$DIST/$ARCH_ASSET" -C "$ARCH_DIR" .PKGINFO usr
cp "$SCRIPT_DIR/arch/PKGBUILD" "$DIST/PKGBUILD"

# ---- 7. summary --------------------------------------------------------------
echo
say "built assets in $DIST"
for f in "$DIST/$TARBALL.tar.gz" "$DIST/$DEB_ASSET" "$DIST/$RPM_ASSET" "$DIST/$ARCH_ASSET"; do
    printf '  %-48s %8s bytes  sha256 %s\n' "$(basename "$f")" "$(stat -c %s "$f")" "$(sha256sum "$f" | cut -d' ' -f1)"
done
