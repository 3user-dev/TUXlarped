#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail
DIR="${1:-$HOME/storage/downloads}"
for f in \
  "$DIR/TUXlarped-wine-glibc-x86_64.zip" \
  "$DIR/TUXlarped-dxvk-x64.zip" \
  "$DIR/TUXlarped-turnip-arm64.zip"
do
  if [ ! -f "$f" ]; then
    echo "MISSING: $f"
    exit 2
  fi
  echo "Found: $(basename "$f") ($(du -h "$f" | cut -f1))"
  unzip -t "$f" >/dev/null
done
echo "All three downloaded archives pass ZIP integrity checks."
echo "This does not prove device runtime compatibility."
