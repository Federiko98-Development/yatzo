#!/usr/bin/env bash
# Creates the APK signing key and stores it in the GitHub Actions secrets.
# Run it once, then back up the folder: without this key installed apps can
# never be updated.
set -euo pipefail

# The GitHub repository of this checkout: a fork gets its own key.
repo="$(cd "$(dirname "$0")" && gh repo view --json nameWithOwner --jq .nameWithOwner)"
dir="${1:-$HOME/yatzo-signing}"
file="$dir/yatzo.keystore"

if [[ -e "$file" ]]; then
  echo "$file already exists, nothing done" >&2
  exit 1
fi
mkdir -p "$dir"
chmod 700 "$dir"
umask 077
openssl rand -base64 30 | tr -d '\n' > "$dir/password.txt"

keytool -genkeypair -keystore "$file" -alias yatzo -storetype PKCS12 \
  -keyalg RSA -keysize 4096 -validity 20000 -dname "CN=Yatzo" \
  -storepass:file "$dir/password.txt"

base64 -w0 "$file" | gh secret set YATZO_KEYSTORE_BASE64 --repo "$repo"
gh secret set YATZO_KEYSTORE_PASSWORD --repo "$repo" < "$dir/password.txt"

echo
echo "Done. Back up $dir somewhere safe."
echo "Add this fingerprint to the YATZO_ANDROID_CERT_SHA256 variable of the server:"
keytool -list -v -keystore "$file" -storepass:file "$dir/password.txt" | sed -n 's/.*SHA256: //p'
