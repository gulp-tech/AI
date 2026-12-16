#!/usr/bin/env bash
set -euo pipefail
export PATH="$ANDROID_HOME/build-tools/35.0.0:$PATH"
code=$(sed -n 's/.*android:versionCode="\([0-9]*\)".*/\1/p' AndroidManifest.xml)
version=$(sed -n 's/.*android:versionName="\([0-9.]*\)".*/\1/p' AndroidManifest.xml)
[[ $code =~ ^[1-9][0-9]{0,8}$ && -n $version ]]
repo=gulp-tech/AI
if [[ $code == 18 ]]; then
  last=$(gh api "repos/$repo/releases?per_page=100" --jq '[.[] | select(.draft==false and .prerelease==false)][0].tag_name // ""')
else
  last=$(gh api "repos/$repo/releases/latest" --jq .tag_name)
fi
if [[ -n $last ]]; then
  [[ $last =~ ^android-[1-9][0-9]{0,8}$ && $code -gt ${last#android-} ]]
fi
fingerprint(){ apksigner verify --print-certs "$1" | awk '/Signer #1 certificate SHA-256 digest:/ {print $NF}'; }
if [[ $code == 18 && -z $last ]]; then
  notes='Preview: first public update channel. The first stable build will install separately.'
  pkg=channelpreview
else
  pkg=stable
  notes='Stable Android release. Updates require confirmation in Android.'
  if [[ -n ${NOVA_SIGNING_KEY:-} ]]; then
    umask 077
    key=$(mktemp); trap 'rm -f "$key"' EXIT
    printf %s "$NOVA_SIGNING_KEY" | base64 -d > "$key"
    unset NOVA_SIGNING_KEY
    apksigner sign --ks "$key" --ks-key-alias nova --ks-pass pass:android --out NovaAI.apk aligned.apk
  elif [[ -n ${NOVA_SIGNING_SEED:-} ]]; then
    umask 077
    dir=$(mktemp -d); trap 'rm -rf "$dir"' EXIT
    python3 -I signing.py "$dir"
    unset NOVA_SIGNING_SEED
    apksigner sign --key "$dir/key.der" --cert "$dir/cert.der" --out NovaAI.apk aligned.apk
    rm -f "$dir/key.der"
  elif [[ ! -f ${NOVA_LOCAL_KEY:-} ]]; then
    echo '::error::Set the repository secret NOVA_SIGNING_SEED, then re-run this job. Refusing ephemeral release.' >&2; exit 1
  else
    apksigner sign --ks "$NOVA_LOCAL_KEY" --ks-key-alias nova --out NovaAI.apk aligned.apk
  fi
  if [[ -n $last && $last != android-18 ]]; then
    mkdir previous
    gh release download "$last" -R "$repo" -p NovaAI.apk -D previous
    [[ $(fingerprint previous/NovaAI.apk) == "$(fingerprint NovaAI.apk)" ]] || { echo 'Signing certificate changed!' >&2; exit 1; }
  fi
fi
aapt dump badging NovaAI.apk > badging.txt
grep -F "package: name='tech.gulp.nova.$pkg' versionCode='$code'" badging.txt
cert=$(fingerprint NovaAI.apk)
[[ $cert =~ ^[a-f0-9]{64}$ ]]
sha256sum NovaAI.apk > SHA256SUMS
gh release create "android-$code" --latest -R "$repo" NovaAI.apk SHA256SUMS --target "$GITHUB_SHA" --title "NovaAI $version" --notes "$notes Android 9+ ARM64 / x86_64. Certificate SHA-256: $cert"
