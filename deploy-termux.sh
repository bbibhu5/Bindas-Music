#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail

REPO_NAME="Bindas-Music"

echo "=========================================="
echo "  Bindas Music — Termux GitHub Deployer"
echo "  Author: Bhupati Sahu (Bindas B)"
echo "=========================================="

if ! command -v git >/dev/null 2>&1; then
  pkg install -y git
fi

if ! command -v gh >/dev/null 2>&1; then
  pkg install -y gh
fi

if ! gh auth status >/dev/null 2>&1; then
  echo "[!] GitHub CLI is not authenticated. Run: gh auth login"
  exit 1
fi

GH_USER=$(gh api user -q .login)
echo "[+] Logged into GitHub as: ${GH_USER}"

if [ -z "$(git config --global user.name || true)" ]; then
  git config --global user.name "Bhupati Sahu (Bindas B)"
fi
if [ -z "$(git config --global user.email || true)" ]; then
  git config --global user.email "${GH_USER}@users.noreply.github.com"
fi

if [ ! -d ".git" ]; then
  git init -b main
fi

git add -A
if ! git diff --cached --quiet; then
  git commit -m "Release v1.1.0: Unified Phone+Android Auto, Animated Liquid Glass UI, Signed APK CI"
else
  echo "[*] No new changes to commit."
fi

if gh repo view "${GH_USER}/${REPO_NAME}" >/dev/null 2>&1; then
  echo "[*] Repository ${GH_USER}/${REPO_NAME} already exists. Pushing to main..."
  git remote remove origin 2>/dev/null || true
  git remote add origin "https://github.com/${GH_USER}/${REPO_NAME}.git"
  git push -u origin main --force
else
  echo "[*] Creating public repository ${GH_USER}/${REPO_NAME} and pushing..."
  gh repo create "${REPO_NAME}" --public --source=. --remote=origin --push     --description "Bindas Music — Ad-Free Animated Liquid Glass Material 3 Expressive Hi-Res Audio Player for Phone & Android Auto"
fi

echo ""
echo "=========================================="
echo "  Deployed! Signed APK building now..."
echo "  Repo:     https://github.com/${GH_USER}/${REPO_NAME}"
echo "  Releases: https://github.com/${GH_USER}/${REPO_NAME}/releases"
echo "  Actions:  https://github.com/${GH_USER}/${REPO_NAME}/actions"
echo "=========================================="
echo "Open the Releases link in ~2-3 minutes to install Bindas-Music-v1.1.0-signed.apk."
