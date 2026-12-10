#!/data/data/com.termux/files/usr/bin/bash
# Проверяет целостность zip-архивов артефактов, скачанных из GitHub Actions.
# Использование: bash verify-m005-artifacts.sh [каталог, по умолчанию ~/storage/downloads]
set -euo pipefail
DIR="${1:-$HOME/storage/downloads}"
missing=0
for name in \
  TUXlarped-box64-android-arm64 \
  TUXlarped-wine-glibc-x86_64 \
  TUXlarped-dxvk-win64 \
  TUXlarped-turnip-arm64
do
  f="$DIR/$name.zip"
  if [ ! -f "$f" ]; then
    echo "MISSING: $f"
    missing=1
    continue
  fi
  unzip -tq "$f" >/dev/null
  echo "OK: $(basename "$f") ($(du -h "$f" | cut -f1))"
done
[ "$missing" -eq 0 ] || { echo "Не все архивы найдены (turnip пока не обязателен)."; exit 2; }
echo "Все архивы проходят проверку zip. Это не доказывает совместимость на устройстве."
