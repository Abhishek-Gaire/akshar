#!/usr/bin/env bash
# Copyright (C) 2026 The Akshar Contributors
# SPDX-License-Identifier: Apache-2.0
#
# One-shot setup for the self-hosted Akshar F-Droid repository signing key.
# Generates a dedicated PKCS12 keystore and writes all four GitHub Actions secrets
# directly with `gh secret set` (values are piped, never printed or copy/pasted).
#
# Requirements: gh (logged in with admin access to the repo), keytool (any JDK or
# Android Studio), openssl. Works on macOS and Linux.
#
# Usage: bash tools/fdroid/setup_repo_key.sh [owner/repo]
set -euo pipefail

REPO="${1:-Rajsitaula/akshar}"
ALIAS="akshar-fdroid-repo"
OUT_DIR="${AKSHAR_FDROID_KEY_DIR:-$HOME/akshar-fdroid-signing}"
KEYSTORE="$OUT_DIR/akshar-fdroid-repo.p12"
PASSFILE="$OUT_DIR/akshar-fdroid-repo.password.txt"

find_keytool() {
  if command -v keytool >/dev/null 2>&1 && keytool -help >/dev/null 2>&1; then
    command -v keytool; return
  fi
  for c in \
    "/Applications/Android Studio.app/Contents/jbr/Contents/Home/bin/keytool" \
    "$HOME/Applications/Android Studio.app/Contents/jbr/Contents/Home/bin/keytool" \
    "/opt/android-studio/jbr/bin/keytool" \
    "${JAVA_HOME:-/nonexistent}/bin/keytool"; do
    [ -x "$c" ] && { echo "$c"; return; }
  done
  return 1
}

KEYTOOL="$(find_keytool)" || { echo "ERROR: keytool not found. Install a JDK (e.g. 'brew install openjdk') or Android Studio." >&2; exit 1; }
command -v gh >/dev/null || { echo "ERROR: GitHub CLI 'gh' not found (macOS: brew install gh; then gh auth login)." >&2; exit 1; }
command -v openssl >/dev/null || { echo "ERROR: openssl not found." >&2; exit 1; }
gh auth status >/dev/null 2>&1 || { echo "ERROR: run 'gh auth login' first." >&2; exit 1; }

if [ -e "$KEYSTORE" ]; then
  echo "Existing keystore found at $KEYSTORE - reusing it (not regenerating)."
  [ -s "$PASSFILE" ] || { echo "ERROR: $PASSFILE missing; cannot reuse keystore without its password." >&2; exit 1; }
else
  mkdir -p "$OUT_DIR"; chmod 700 "$OUT_DIR"
  # Alphanumeric only: no shell/YAML quoting surprises.
  openssl rand -base64 48 | tr -dc 'A-Za-z0-9' | head -c 40 > "$PASSFILE"
  chmod 600 "$PASSFILE"
  STOREPASS="$(cat "$PASSFILE")" "$KEYTOOL" -genkeypair -v \
    -keystore "$KEYSTORE" -storetype PKCS12 \
    -storepass:env STOREPASS \
    -alias "$ALIAS" -keyalg RSA -keysize 4096 -sigalg SHA256withRSA -validity 10000 \
    -dname "CN=Akshar F-Droid Repository, O=Akshar, C=NP" >/dev/null
  chmod 600 "$KEYSTORE"
fi

# Self-check before touching GitHub: the password must open the keystore and the alias must exist.
STOREPASS="$(cat "$PASSFILE")" "$KEYTOOL" -list -keystore "$KEYSTORE" -storepass:env STOREPASS -alias "$ALIAS" >/dev/null \
  || { echo "ERROR: local keystore self-check failed." >&2; exit 1; }

base64 < "$KEYSTORE" | tr -d '\n' | gh secret set FDROID_REPO_KEYSTORE_BASE64 -R "$REPO"
gh secret set FDROID_REPO_KEYSTORE_PASSWORD -R "$REPO" < "$PASSFILE"
gh secret set FDROID_REPO_KEY_PASSWORD -R "$REPO" < "$PASSFILE"   # PKCS12: same as store password
printf '%s' "$ALIAS" | gh secret set FDROID_REPO_KEY_ALIAS -R "$REPO"

FP="$(STOREPASS="$(cat "$PASSFILE")" "$KEYTOOL" -list -v -keystore "$KEYSTORE" -storepass:env STOREPASS -alias "$ALIAS" | awk -F': ' '/SHA256:/{print $2; exit}')"
cat <<EOF

Done. All four F-Droid secrets are set on $REPO.
  Repo signing fingerprint (SHA-256): $FP

IMPORTANT: back up these two files to your password manager NOW. If lost, every user
must remove and re-add the F-Droid repo:
  $KEYSTORE
  $PASSFILE

Next: gh workflow run fdroid-repo.yml -R $REPO --ref main
EOF
