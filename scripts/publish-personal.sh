#!/usr/bin/env bash
# Publish only an already signed APK, then make the new tag visible to clients.
set -euo pipefail
cd "$(dirname "$0")/.."
version=${1:?Indica la versión numérica}
[[ "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]
name="Brisa-Personal-$version.apk"
apk="app/build/outputs/apk/release/$name"
repo=JuanMber/Brisa
tools="${ANDROID_HOME:?Define ANDROID_HOME}/build-tools/35.0.0"
test "$(git remote get-url origin)" = "https://github.com/$repo.git"
git fetch origin main distribucion
test "$(git rev-parse HEAD)" = "$(git rev-parse origin/main)"
test -z "$(git status --porcelain)"
"$tools/apksigner" verify --print-certs "$apk" | grep -Fx 'Signer #1 certificate SHA-256 digest: d47cf1bc46a71cc407d72e2fb9424fcfba539f35c4d347f2430a6fba9936fef0'
info=$("$tools/aapt" dump badging "$apk")
grep "^package: name='es.brisa.personal' " <<< "$info" | grep -F "versionName='$version'"
parent=$(git rev-parse origin/distribucion)
blob=$(git hash-object -w "$apk")
if git cat-file -e "$parent:$name" 2>/dev/null; then
    test "$(git rev-parse "$parent:$name")" = "$blob"
    commit=$parent
else
    tree=$( { git ls-tree "$parent"; printf '100644 blob %s\t%s\n' "$blob" "$name"; } | git mktree)
    commit=$(git commit-tree "$tree" -p "$parent" -m "Brisa Personal $version")
    git push origin "$commit:refs/heads/distribucion"
fi
test "$(gh api "repos/$repo/contents/$name?ref=distribucion" --jq .sha)" = "$blob"
notes="**[Descargar Brisa Personal $version](https://github.com/$repo/raw/$commit/$name)**

En Android abre el APK y pulsa Actualizar. No desinstales Brisa Personal. Desde 0.1.4 las actualizaciones públicas se consultan en Ajustes → Actualizaciones sin cuenta ni token.

La antigua Brisa de pruebas se mantiene separada. Los ZIP de Source code solo contienen el proyecto."
gh release create "v$version" --repo "$repo" --target "$(git rev-parse HEAD)" --title "Brisa Personal $version" --notes "$notes"
