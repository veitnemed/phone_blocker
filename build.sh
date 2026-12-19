#!/usr/bin/env bash
# Dependency-free build using the platform SDK tools.
set -euo pipefail
umask 077
cd "$(dirname "$0")"
sdk="${ANDROID_HOME:?Set ANDROID_HOME to your Android SDK}"
bt="$sdk/build-tools/35.0.0"
api="$sdk/platforms/android-35/android.jar"
src=app/src/main
keys="${PB_KEYS:-$PWD/build/private}"
mkdir -p build "$keys"
out=$(mktemp -d "$PWD/build/compile-XXXXXXXX")
mkdir "$out"/{gen,classes,dex}
"$bt/aapt2" compile --dir "$src/res" -o "$out/res.zip"
"$bt/aapt2" link --manifest "$src/AndroidManifest.xml" -I "$api" \
    -o "$out/base.apk" --java "$out/gen" "$out/res.zip"
mapfile -d '' -t sources < <(find "$out/gen" "$src/java" -name '*.java' -print0)
javac -encoding UTF-8 -source 8 -target 8 -Xlint:-options -g:source,lines \
    -bootclasspath "$api:$bt/core-lambda-stubs.jar" -d "$out/classes" "${sources[@]}"
jar cf "$out/code.jar" -C "$out/classes" .
"$bt/d8" --release --min-api 26 --lib "$api" --output "$out/dex" "$out/code.jar"
(cd "$out/dex" && zip -q -0 ../base.apk classes.dex)
"$bt/zipalign" -f 4 "$out/base.apk" "$out/aligned.apk"
if [[ ! -e "$keys/pb.p12" && ! -e "$keys/sign.pass" ]]; then
    openssl rand -hex 32 > "$keys/sign.pass"
    keytool -genkeypair -alias pb -dname "CN=Phone Blocker" -keyalg RSA -keysize 3072 \
        -keystore "$keys/pb.p12" -storetype PKCS12 -storepass:file "$keys/sign.pass" -validity 12000
fi
"$bt/apksigner" sign --ks "$keys/pb.p12" --ks-pass "file:$keys/sign.pass" \
    --out build/phone_blocker.apk "$out/aligned.apk"
"$bt/apksigner" verify --verbose build/phone_blocker.apk
sha256sum build/phone_blocker.apk
