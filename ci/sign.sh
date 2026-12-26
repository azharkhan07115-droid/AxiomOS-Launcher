#!/usr/bin/env bash
set -euo pipefail
umask 077
dir="$(mktemp -d)"
trap 'rm -rf "$dir"' EXIT
mkdir -p out
export VITREO_STORE_FILE="$dir/launcher.p12"
if [[ -n "$VITREO_KEYSTORE_BASE64" ]]; then
  printf '%s' "$VITREO_KEYSTORE_BASE64" | base64 -d > "$VITREO_STORE_FILE"
else
  [[ -z "$VITREO_STORE_PASSWORD$VITREO_KEY_ALIAS$VITREO_KEY_PASSWORD" ]] || exit 1
  versions=$(gh release list --limit 100 --json tagName --jq '.[].tagName')
  if grep -q '^axiomos-v' <<< "$versions"; then
    echo "Restore your existing release key in the four signing secrets before updating."
    exit 1
  fi
  pass=$(openssl rand -hex 32)
  echo "::add-mask::$pass"
  export VITREO_STORE_PASSWORD="$pass" VITREO_KEY_PASSWORD="$pass" VITREO_KEY_ALIAS=axiomos
  keytool -genkeypair -alias axiomos -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=AxiomOs Launcher' -storetype PKCS12 -keystore "$VITREO_STORE_FILE" -storepass:env VITREO_STORE_PASSWORD
  printf '%s' "$pass" > "$dir/password.txt"
  tar -C "$dir" -cf - launcher.p12 password.txt | openssl cms -encrypt -binary -aes-256-cbc -outform DER -out out/AxiomOs-signing.cms signing/recovery.crt
  openssl cms -cmsout -inform DER -in out/AxiomOs-signing.cms -noout
fi
unset GH_TOKEN VITREO_KEYSTORE_BASE64
./gradlew --no-daemon --console=plain :app:assembleRelease
cp app/build/outputs/apk/release/*.apk out/AxiomOs-Launcher.apk
cd out
bt="$ANDROID_HOME/build-tools/35.0.0"
"$bt/apksigner" verify --verbose --print-certs AxiomOs-Launcher.apk | tee certificate.txt
"$bt/aapt2" dump badging AxiomOs-Launcher.apk > "$dir/meta"
grep "^package: name='com.axiomos.launcher'" "$dir/meta" | tee package.txt
if grep -Eq 'application-debuggable|android.permission.(INTERNET|REQUEST_INSTALL_PACKAGES|UPDATE_PACKAGES_WITHOUT_USER_ACTION)' "$dir/meta"; then exit 1; fi
for abi in armeabi-v7a arm64-v8a x86_64; do
  unzip -p AxiomOs-Launcher.apk "lib/$abi/libaxiom_render.so" > "$dir/check.so"
  readelf -lW "$dir/check.so" | awk '/LOAD/{count++;if ($NF!="0x4000") exit 1}END{if(!count)exit 1}'
done
sha256sum AxiomOs-Launcher.apk > SHA256SUMS
