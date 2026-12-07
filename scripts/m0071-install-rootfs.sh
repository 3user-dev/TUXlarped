#!/data/data/com.termux/files/usr/bin/bash
set -Eeuo pipefail

# Usage:
# bash scripts/m0071-install-rootfs.sh /path/to/TUXlarped-debian12-amd64-rootfs.tar.zst /path/to/TUXlarped-wine-x86_64.zip /path/to/box64

ROOTFS_ARCHIVE="${1:-}"
WINE_ARCHIVE="${2:-}"
BOX64_BIN="${3:-}"

for f in "$ROOTFS_ARCHIVE" "$WINE_ARCHIVE" "$BOX64_BIN"; do
  [[ -n "$f" && -e "$f" ]] || { echo "Missing input: $f"; echo "Usage: $0 ROOTFS.tar.zst WINE.zip /absolute/path/to/box64"; exit 2; }
done
[[ -x "$BOX64_BIN" ]] || { echo "Box64 is not executable: $BOX64_BIN"; exit 2; }

pkg install -y zstd unzip tar binutils
BASE="$HOME/tuxlarped"
ROOTFS="$BASE/rootfs"
TMP="$BASE/tmp"
mkdir -p "$BASE" "$TMP"
if [[ -e "$ROOTFS" ]]; then
  echo "Existing RootFS found at $ROOTFS; refusing to overwrite it."
  echo "Move it aside manually if you intentionally want a clean reinstall."
  exit 3
fi
mkdir -p "$ROOTFS"
echo "[1/4] Extracting Debian amd64 glibc RootFS..."
zstd -dc "$ROOTFS_ARCHIVE" | tar -xf - -C "$ROOTFS"

echo "[2/4] Unpacking nested Wine archive..."
OUTER="$TMP/wine-outer"
INNER="$TMP/wine-inner.zip"
mkdir -p "$OUTER"
unzip -oq "$WINE_ARCHIVE" -d "$OUTER"
NESTED="$(find "$OUTER" -type f -name 'TUXlarped-wine-x86_64.zip' -print -quit)"
[[ -n "$NESTED" ]] || { echo "Nested Wine archive not found"; exit 4; }
cp "$NESTED" "$INNER"

echo "[3/4] Installing Wine into RootFS..."
mkdir -p "$ROOTFS/opt/tuxlarped"
unzip -oq "$INNER" -d "$TMP/wine-payload"
WINE_DIR="$(find "$TMP/wine-payload" -mindepth 1 -maxdepth 1 -type d -name 'TUXlarped-wine-x86_64' -print -quit)"
[[ -n "$WINE_DIR" ]] || { echo "Wine payload directory not found"; exit 4; }
mv "$WINE_DIR" "$ROOTFS/opt/tuxlarped/wine"

echo "[4/4] Checking loader and Wine through Box64..."
test -e "$ROOTFS/lib64/ld-linux-x86-64.so.2"
test -e "$ROOTFS/lib/x86_64-linux-gnu/libc.so.6"
WINE="$ROOTFS/opt/tuxlarped/wine/bin/wine"
test -x "$WINE"
export BOX64_LD_LIBRARY_PATH="$ROOTFS/lib/x86_64-linux-gnu:$ROOTFS/usr/lib/x86_64-linux-gnu:$ROOTFS/lib64:$ROOTFS/usr/lib64:$ROOTFS/opt/tuxlarped/wine/lib"
export BOX64_PATH="$ROOTFS/opt/tuxlarped/wine/bin:$ROOTFS/usr/bin:$ROOTFS/bin"
export BOX64_LOG=1
export WINEPREFIX="$BASE/prefixes/hatred"
mkdir -p "$WINEPREFIX"

printf '%s\n' "$BOX64_BIN" > "$BASE/box64-path.txt"
printf '%s\n' "$ROOTFS" > "$BASE/rootfs-path.txt"
printf '%s\n' "$WINEPREFIX" > "$BASE/hatred-prefix-path.txt"

echo "Starting Wine version smoke test..."
"$BOX64_BIN" "$WINE" --version 2>&1 | tee "$BASE/m0071-wine-test.log"
echo
echo "If Wine printed its version above, M007.1 smoke test passed."
echo "RootFS: $ROOTFS"
echo "Wine: $WINE"
echo "Prefix: $WINEPREFIX"
