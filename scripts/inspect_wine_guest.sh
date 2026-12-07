#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail

ARCHIVE="${1:-$HOME/storage/downloads/TUXlarped-wine-glibc-x86_64.zip}"
WORK="${TMPDIR:-$HOME}/tux-wine-inspect"

command -v sha256sum >/dev/null
command -v tar >/dev/null
command -v zstd >/dev/null || {
  echo "Missing zstd. Install with: pkg install zstd"
  exit 1
}

mkdir -p "$WORK"
unzip -o "$ARCHIVE" -d "$WORK"
PAYLOAD="$WORK/TUXlarped-wine-glibc-x86_64"
cd "$PAYLOAD"
sha256sum -c SHA256SUMS
zstd -t guest-rootfs.tar.zst
tar --zstd -tf guest-rootfs.tar.zst | grep -m 5 -E '^(lib/ld-linux-x86-64.so.2|lib/x86_64-linux-gnu/ld-linux-x86-64.so.2|opt/tux-wine/bin/wine)$' || true
echo
cat build-info.txt
echo
echo "Archive integrity passed. This does NOT yet prove Box64 can run Wine on Android."
