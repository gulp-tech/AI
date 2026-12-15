#!/usr/bin/env bash
# Run on a trusted Linux build machine. Never send signing keys to GitHub.
set -euo pipefail
umask 077
repo=gulp-tech/NovaAI-Updates
key=$(realpath -e "${1:?Pass the persistent signing keystore path}")
[[ $(gh api "repos/$repo" --jq .visibility) == public ]] || { echo 'Expected a public, initialized release repository' >&2; exit 1; }
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
git archive HEAD | tar -x -C "$tmp"
cd "$tmp"
export PATH="${ANDROID_HOME:?}/build-tools/35.0.0:$PATH"
sed -i 's/tech.gulp.nova.forge/tech.gulp.nova.stable/g' AndroidManifest.xml
bash native.sh
LITE=1 bash build.sh
# Only re-sign the aligned unsigned payload, not the ephemeral test package.
apksigner sign --ks "$key" --ks-key-alias nova --out NovaAI.apk aligned.apk
fingerprint(){ apksigner verify --print-certs "$1" | awk '/Signer #1 certificate SHA-256 digest:/ {print $NF}'; }
cert=$(fingerprint NovaAI.apk)
[[ $cert =~ ^[a-f0-9]{64}$ ]]
code=$(aapt dump badging NovaAI.apk | sed -n "s/^package: name='tech.gulp.nova.stable' versionCode='\([0-9]*\)'.*/\1/p")
[[ $code =~ ^[1-9][0-9]{0,8}$ ]]
last=$(gh api "repos/$repo/releases?per_page=100" --jq '[.[] | select(.draft==false and .prerelease==false)][0].tag_name // ""')
if [[ -n $last ]]; then
  [[ $last =~ ^android-[1-9][0-9]{0,8}$ && $code -gt ${last#android-} ]]
  mkdir previous
  gh release download "$last" -R "$repo" -p NovaAI.apk -D previous
  [[ $(fingerprint previous/NovaAI.apk) == "$cert" ]] || { echo 'Signing certificate changed!' >&2; exit 1; }
fi
sha256sum NovaAI.apk > SHA256SUMS
gh release create "android-$code" -R "$repo" NovaAI.apk SHA256SUMS --title "NovaAI · Android $code" --notes "Android 9+ ARM64 / x86_64. Models downloaded separately. Certificate SHA-256: $cert"
