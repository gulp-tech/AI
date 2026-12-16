#!/usr/bin/env bash
# Run on a trusted Linux build machine. Never send signing keys to GitHub.
set -euo pipefail
umask 077
repo=gulp-tech/AI
export GITHUB_SHA=$(git rev-parse HEAD)
key=$(realpath -e "${1:?Pass the persistent signing keystore path}")
[[ $(gh api "repos/$repo" --jq .visibility) == public ]] || { echo 'Expected a public, initialized release repository' >&2; exit 1; }
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
git archive HEAD | tar -x -C "$tmp"
cd "$tmp"
export PATH="${ANDROID_HOME:?}/build-tools/35.0.0:$PATH"
sed -i 's/tech.gulp.nova.forge/tech.gulp.nova.stable/g' AndroidManifest.xml
if grep -q 'versionCode="18"' AndroidManifest.xml; then echo "Increment versionCode before stable release"; exit 1; fi
bash native.sh
LITE=1 bash build.sh
NOVA_LOCAL_KEY="$key" bash channel.sh
