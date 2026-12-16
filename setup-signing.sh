#!/usr/bin/env bash
# Run once on the owner's trusted machine. The keystore never enters the checkout.
set -euo pipefail
umask 077
repo=gulp-tech/AI
dir="$HOME/.novaai-signing"
key="$dir/release.p12"
command -v keytool >/dev/null
secrets=$(gh secret list -R "$repo")
if grep -q '^NOVA_SIGNING_KEY[[:space:]]' <<<"$secrets"; then echo 'Key already configured; refusing replacement.'; exit 1; fi
mkdir -p "$dir"
if [[ ! -e $key ]]; then
  keytool -genkeypair -storetype PKCS12 -alias nova -keyalg RSA -keysize 3072 -validity 10000 -dname CN=NovaAI -storepass android -keypass android -keystore "$key"
fi
keytool -list -keystore "$key" -storepass android -alias nova
base64 <"$key" | tr -d '\n' | gh secret set NOVA_SIGNING_KEY -R "$repo"
echo "Signing configured. Keep an encrypted offline backup of $key. Do not share the file."
