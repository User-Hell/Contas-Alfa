#!/usr/bin/env bash
set -euo pipefail
[[ "$GITHUB_REPOSITORY" == User-Hell/Contas-Alfa && "$GITHUB_REF" == refs/heads/ui/arcanum-evolucao-visual ]]
[[ "$(git rev-parse HEAD)" == "$GITHUB_SHA" ]]
apk=Preview-Arcanum.apk
tag=preview-arcanum-ui-01
repo="repos/$GITHUB_REPOSITORY"
sha256sum -c "$RUNNER_TEMP/checksum"
digest=$(cut -d' ' -f1 "$RUNNER_TEMP/checksum")
refs=$(gh api "$repo/git/matching-refs/tags/$tag" --jq 'length')
[[ "$refs" == 0 ]]
latest=$(gh api "$repo/releases/latest" --jq .tag_name)
# Atomic create. Never update or delete an existing tag, release or asset.
gh api --method POST "$repo/git/refs" -f ref="refs/tags/$tag" -f sha="$GITHUB_SHA" --jq .object.sha
gh release create "$tag" "$apk" --verify-tag --prerelease --latest=false --title "Preview Arcanum" \
  --notes "Versão de avaliação isolada (br.com.contasalfa.preview). Assinatura temporária. Não substitui o Arcanum oficial. Use dados fictícios. Commit $GITHUB_SHA. SHA-256 $digest"
gh api "$repo/releases/tags/$tag" > "$RUNNER_TEMP/release"
jq -e '.prerelease and (.draft|not) and .name=="Preview Arcanum" and (.assets|length==1) and .assets[0].name=="Preview-Arcanum.apk"' "$RUNNER_TEMP/release"
[[ "$(gh api "$repo/releases/latest" --jq .tag_name)" == "$latest" ]]
mkdir "$RUNNER_TEMP/published"
gh release download "$tag" -p "$apk" -D "$RUNNER_TEMP/published"
(cd "$RUNNER_TEMP/published" && sha256sum -c "$RUNNER_TEMP/checksum")
jq -r '.assets[0].browser_download_url' "$RUNNER_TEMP/release"
