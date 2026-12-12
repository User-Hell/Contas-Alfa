#!/usr/bin/env bash
set -euo pipefail

tag=$1
commit=$2
candidate=$3
notes=$4
[[ "$(basename "$candidate")" == Arcanum.apk ]]
if gh release view "$tag" >/dev/null 2>&1; then
    echo "A versão $tag já existe." >&2
    exit 1
fi
sha=$(sha256sum "$candidate" | cut -d ' ' -f1)
sha256sum "$candidate" > SHA256SUMS.txt
sha256sum -c SHA256SUMS.txt
gh release create "$tag" "$candidate" SHA256SUMS.txt --target "$commit" --title "Arcanum ${tag#v}" --notes-file "$notes"
gh release view "$tag" --json assets --jq     ".assets[] | select(.name == \"Arcanum.apk\" and .state == \"uploaded\" and .digest == \"sha256:$sha\") | .url" |
    tee release-url.txt
test -s release-url.txt
gh release view "$tag" --json assets --jq '.assets[] | select(.name == "SHA256SUMS.txt" and .state == "uploaded") | .url' |
    grep -q .
