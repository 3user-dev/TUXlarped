#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail

if ! command -v git >/dev/null 2>&1; then
  echo "Git is missing. Run: pkg install git"
  exit 1
fi

if [ ! -f README.md ] || [ ! -d runtime-core ]; then
  echo "Run this script from the TUXlarped bundle root."
  exit 1
fi

read -r -p "GitHub repository HTTPS URL (https://github.com/USER/TUXlarped.git): " REPO_URL
if [[ ! "$REPO_URL" =~ ^https://github\.com/[^/]+/[^/]+(\.git)?$ ]]; then
  echo "That does not look like a GitHub HTTPS repository URL."
  exit 1
fi

if [ ! -d .git ]; then
  git init
fi

git add .
git status --short
read -r -p "Commit these files and push to main? [y/N] " CONFIRM
if [[ "$CONFIRM" != "y" && "$CONFIRM" != "Y" ]]; then
  echo "Cancelled. No commit or push was made."
  exit 0
fi

git config user.name >/dev/null 2>&1 || {
  read -r -p "Git author name: " GIT_NAME
  git config user.name "$GIT_NAME"
}
git config user.email >/dev/null 2>&1 || {
  read -r -p "Git author email: " GIT_EMAIL
  git config user.email "$GIT_EMAIL"
}

git commit -m "Import TUXlarped runtime workspace" || {
  echo "Nothing new to commit, or commit failed."
}
git branch -M main
if git remote get-url origin >/dev/null 2>&1; then
  git remote set-url origin "$REPO_URL"
else
  git remote add origin "$REPO_URL"
fi

git push -u origin main
echo "Push complete."
