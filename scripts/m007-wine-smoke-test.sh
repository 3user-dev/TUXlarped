#!/data/data/com.termux/files/usr/bin/bash
# TUXlarped M007 — first Wine-on-Box64 smoke test.
# Usage: bash m007-wine-smoke-test.sh /path/to/box64 /path/to/extracted/rootfs
set -Eeuo pipefail

BOX64_BIN="${1:-}"
ROOTFS="${2:-}"

if [[ -z "$BOX64_BIN" || -z "$ROOTFS" ]]; then
  echo "Usage: $0 /absolute/path/to/box64 /absolute/path/to/extracted/rootfs"
  exit 2
fi
if [[ ! -x "$BOX64_BIN" ]]; then
  echo "ERROR: Box64 binary is missing or not executable: $BOX64_BIN"
  exit 2
fi
if [[ ! -d "$ROOTFS" ]]; then
  echo "ERROR: RootFS directory does not exist: $ROOTFS"
  exit 2
fi

ROOTFS="$(cd "$ROOTFS" && pwd)"
WINE="$ROOTFS/opt/tux-wine/bin/wine"
if [[ ! -f "$WINE" ]]; then
  echo "ERROR: Wine loader not found: $WINE"
  echo "Check that the M004.2 guest-rootfs.tar.zst was fully extracted."
  exit 3
fi

echo "=== TUXlarped M007 preflight ==="
echo "Box64: $BOX64_BIN"
"$BOX64_BIN" --version || true
echo "RootFS: $ROOTFS"
echo "Wine: $WINE"

echo
echo "=== Guest loader checks ==="
INTERP="$(readelf -l "$WINE" 2>/dev/null | sed -n 's/.*Requesting program interpreter: \(.*\)]/\1/p' | head -n1 || true)"
if [[ -n "$INTERP" ]]; then
  echo "Wine ELF interpreter: $INTERP"
  if [[ -e "$ROOTFS$INTERP" ]]; then
    echo "Interpreter present: $ROOTFS$INTERP"
  else
    echo "WARNING: interpreter path not found at $ROOTFS$INTERP"
  fi
else
  echo "WARNING: readelf could not identify Wine ELF interpreter."
fi

for d in \
  "$ROOTFS/lib/x86_64-linux-gnu" \
  "$ROOTFS/usr/lib/x86_64-linux-gnu" \
  "$ROOTFS/opt/tux-wine/lib" \
  "$ROOTFS/opt/tux-wine/lib64"; do
  [[ ! -d "$d" ]] || echo "Library directory: $d"
done

echo
echo "=== Attempting Wine version check through Box64 ==="
export BOX64_LD_LIBRARY_PATH="$ROOTFS/lib/x86_64-linux-gnu:$ROOTFS/usr/lib/x86_64-linux-gnu:$ROOTFS/lib64:$ROOTFS/usr/lib64:$ROOTFS/opt/tux-wine/lib:$ROOTFS/opt/tux-wine/lib64"
export BOX64_PATH="$ROOTFS/opt/tux-wine/bin:$ROOTFS/usr/bin:$ROOTFS/bin"
export WINEPREFIX="${WINEPREFIX:-$HOME/.local/share/tuxlarped/prefixes/hatred}"
mkdir -p "$WINEPREFIX"

echo "BOX64_LD_LIBRARY_PATH=$BOX64_LD_LIBRARY_PATH"
echo "WINEPREFIX=$WINEPREFIX"
set +e
"$BOX64_BIN" "$WINE" --version 2>&1 | tee "$HOME/tuxlarped-m007-wine.log"
status=${PIPESTATUS[0]}
set -e

if [[ $status -eq 0 ]]; then
  echo
  echo "PASS: Wine responded through Box64."
  echo "This confirms only the Wine version smoke test, not graphics or Hatred compatibility."
else
  echo
  echo "FAIL: Wine did not complete the Box64 smoke test (exit $status)."
  echo "Log saved to: $HOME/tuxlarped-m007-wine.log"
  echo "Send that log and the Box64 version output for the next diagnosis."
  exit "$status"
fi
