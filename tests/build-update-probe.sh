#!/usr/bin/env bash
# Build a disposable older debug client with an offline release feed. Both debug
# APKs use the runner's temporary signing key. Never sign this fixture for release.
set -euo pipefail
out="$PWD/app/build/outputs/apk/debug"
probe=$(mktemp -d)
git archive HEAD | tar -x -C "$probe"
cd "$probe"
version=$(sed -n "s/.*versionName '\([^']*\)'.*/\1/p" app/build.gradle)
test -n "$version"
sed -i "s/versionCode [0-9]*/versionCode 1/; s/versionName '.*'/versionName '0.0.1'/" app/build.gradle
src=app/src/main/java/es/brisa
mkdir -p app/src/debug/assets
cp "$out/app-debug.apk" app/src/debug/assets/release.apk
sed -i '/super.onCreate(savedInstanceState)/a\        UpdateSource.assets = applicationContext.assets' "$src/UpdateActivity.kt"
sed -i '/if (context.packageName != "es.brisa.personal") return/d' "$src/UpdateActivity.kt"
sed -i '/^object UpdateSource {/,$d' "$src/UpdateSource.kt"
cat >> "$src/UpdateSource.kt" <<KOTLIN
object UpdateSource {
    lateinit var assets: android.content.res.AssetManager
    fun latest(installed: String) = newerRelease("$version", installed)
    inline fun download(version: String, block: (InputStream) -> Unit) {
        assets.open("release.apk").use(block)
    }
}
KOTLIN
./gradlew assembleDebug
cp app/build/outputs/apk/debug/app-debug.apk "$out/probe.apk"
