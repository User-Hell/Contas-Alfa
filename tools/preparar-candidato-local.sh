#!/usr/bin/env bash
# Gerar em uma cópia isolada, com a chave oficial montada fora do repositório.
# Nenhum acesso ao dispositivo, envio de artefato ou criação de tag.
set -euo pipefail
umask 077
cd "$(dirname "$0")/.."
: "${ANDROID_HOME:?Defina ANDROID_HOME}"
: "${ARCANUM_KEYSTORE:?Informe o caminho absoluto para o PKCS12 oficial}"
: "${ARCANUM_KEYSTORE_PASSWORD:?Injete a senha pelo ambiente seguro}"
previous=${1:?Informe o caminho do APK oficial anterior}
[[ -s "$previous" && "$ARCANUM_KEYSTORE" == /* && -f "$ARCANUM_KEYSTORE" ]]
[[ -z "$(git status --porcelain --untracked-files=normal)" ]] || {
    echo "Use uma cópia limpa do commit escolhido." >&2
    exit 1
}
tools="$ANDROID_HOME/build-tools/35.0.0"
certificate=ebd9917f49d9dec5780d09c083c852f34680fe58034b4e7620942c836970be91
verify_signer() {
    local fingerprints
    fingerprints=$("$tools/apksigner" verify --print-certs "$1" |
        sed -n 's/^Signer #[0-9]* certificate SHA-256 digest: //p')
    [[ "$fingerprints" == "$certificate" ]]
}
manifest() {
    "$tools/aapt" dump badging "$1" |
        sed -n "s/^package: name='\([^']*\)' versionCode='\([^']*\)' versionName='\([^']*\)'.*/\1 \2 \3/p"
}
verify_signer "$previous"
read -r package old_code old_name < <(manifest "$previous")
[[ "$package" == br.com.contasalfa && "$old_code" =~ ^[1-9][0-9]*$ && "$old_name" == 0.20.8 ]]
sha=$(git rev-parse HEAD)
code=$((old_code + 1))
name="0.20.8-candidato-${sha:0:10}"
gradle --no-daemon --no-build-cache -Parcanum.ciTestSigning=false \
    -Parcanum.preview=false -Parcanum.registrationTest=false -Parcanum.testBuildType=release \
    -Parcanum.versionCode="$code" -Parcanum.versionName="$name" \
    :app:testDebugUnitTest :app:assembleRelease :app:assembleReleaseAndroidTest
candidate=app/build/outputs/apk/release/app-release.apk
tests=app/build/outputs/apk/androidTest/release/app-release-androidTest.apk
verify_signer "$candidate"
verify_signer "$tests"
[[ "$(manifest "$candidate")" == "$package $code $name" ]]
printf 'Commit %s\n%s %s → %s %s\n' "$sha" "$old_name" "$old_code" "$name" "$code"
sha256sum "$previous" "$candidate" "$tests"
