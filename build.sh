#!/usr/bin/env bash
# Build with only the JDK and stock Android SDK. Keep the signing identity local.
set -euo pipefail
cd "$(dirname "$0")"
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
tools="$sdk/build-tools/36.0.0"
android="$sdk/platforms/android-36/android.jar"
if [[ ! -x "$tools/aapt2" || ! -f "$android" ]]; then
    echo 'Set ANDROID_HOME to an SDK with Android 36 and Build Tools 36.0.0.' >&2
    exit 1
fi
if [[ -n "${JAVA_HOME:-}" ]]; then export PATH="$JAVA_HOME/bin:$PATH"; fi
src=app/src/main
mkdir -p build dist
build="$(mktemp -d "$PWD/build/apk.XXXXXX")"
trap 'rm -rf -- "$build"' EXIT
mkdir -p "$build"/{gen,classes,dex}
sed 's/<manifest /<manifest package="app.weatherfrog" android:versionCode="4" android:versionName="1.2" /' "$src/AndroidManifest.xml" > "$build/AndroidManifest.xml"
"$tools/aapt2" compile --dir "$src/res" -o "$build/res.zip"
"$tools/aapt2" link -I "$android" --manifest "$build/AndroidManifest.xml" \
    --min-sdk-version 26 --target-sdk-version 36 --java "$build/gen" \
    -A "$src/assets" -o "$build/app.apk" "$build/res.zip"
javac -encoding UTF-8 -g:none -source 8 -target 8 -Xlint:-options -bootclasspath "$android" \
    -classpath "$tools/core-lambda-stubs.jar" -d "$build/classes" \
    "$src"/java/app/weatherfrog/*.java "$build"/gen/app/weatherfrog/R.java
test -s "$build/classes/app/weatherfrog/MainActivity.class"
jar cf "$build/code.jar" -C "$build/classes" .
"$tools/d8" --release --min-api 26 --lib "$android" --output "$build/dex" "$build/code.jar"
(cd "$build/dex" && zip -X -q -0 ../app.apk classes.dex)
"$tools/zipalign" -p 4 "$build/app.apk" "$build/aligned.apk"
signing="${WEATHER_FROG_SIGNING_DIR:-$HOME/.android/weather-frog-release}"
(
    umask 077
    mkdir -p "$signing"
    if [[ ! -e "$signing/frog.p12" && ! -e "$signing/password" ]]; then
        set -C
        openssl rand -hex 32 > "$signing/password"
        keytool -genkeypair -keystore "$signing/frog.p12" -storetype PKCS12 \
            -alias weatherfrog -storepass:file "$signing/password" -keyalg RSA -keysize 3072 \
            -validity 10000 -dname 'CN=Weather Frog'
    elif [[ ! -s "$signing/frog.p12" || ! -s "$signing/password" ]]; then
        echo 'Incomplete signing identity. Restore both frog.p12 and password from your backup.' >&2
        exit 1
    fi
)
"$tools/apksigner" sign --ks "$signing/frog.p12" --ks-pass "file:$signing/password" \
    --v4-signing-enabled false --out "$build/Weather-Frog.apk" "$build/aligned.apk"
"$tools/apksigner" verify --verbose "$build/Weather-Frog.apk"
cp "$build/Weather-Frog.apk" dist/Weather-Frog.apk
(cd dist && shasum -a 256 Weather-Frog.apk > Weather-Frog.apk.sha256)
echo "Built $PWD/dist/Weather-Frog.apk"
