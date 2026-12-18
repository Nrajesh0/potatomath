#!/usr/bin/env bash
set -euo pipefail
export LC_ALL=C
tools="$ANDROID_HOME/build-tools/36.0.0"
apk=app/build/outputs/apk/developer/app-developer.apk
bundle=app/build/outputs/bundle/release/app-release.aab
[[ "$CODE" =~ ^[1-9][0-9]*$ && "$VERSION" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]

check_variant() {
  local variant=$1 package=$2 developer=$3
  local config="app/build/generated/source/buildConfig/$variant/com/example/BuildConfig.java"
  local mapping="app/build/outputs/mapping/$variant/mapping.txt"
  grep -Fq "DEVELOPER_FEATURES = $developer;" "$config"
  grep -Fq "APPLICATION_ID = \"$package\";" "$config"
  grep -Fq "VERSION_CODE = $CODE;" "$config"
  grep -Fq "VERSION_NAME = \"$VERSION\";" "$config"
  grep -Fq "com.example.cloud.UserCloudBackup -> com.example.cloud.UserCloudBackup:" "$mapping"
}
check_variant developer com.byrj.potato.dev true
check_variant release com.byrj.potato false
badging=$("$tools/aapt2" dump badging "$apk")
[[ "$badging" != *"application-debuggable"* ]]
[[ "$badging" == "package: name='com.byrj.potato.dev' versionCode='$CODE' versionName='$VERSION' "* ]]
developer=$("$tools/apksigner" verify --print-certs "$apk" | awk '/certificate SHA-256 digest:/ {print $NF}')
verification=$(jarsigner -verify "$bundle")
grep -Fxq 'jar verified.' <<< "$verification"
upload=$(keytool -printcert -jarfile "$bundle" | awk '/SHA256:/ {print $NF}' | tr -d ':' | tr 'A-F' 'a-f')

# SHA-256 of the public v1.1.26 developer and Play upload certificates.
# An approved key change requires a separate review of upgrade compatibility.
expected_dev=e5f63f0789d7d567e75ae41969045c17afa4680f951d7f6aa03f6fdb7a30e59d
expected_upload=6b3e9c1d48575999d3dd2f986ef8302a9f419bfbd3b9ab2afaa76c675b5310c7
if [[ "${1:-}" == synthetic ]]; then
  [[ "$GITHUB_WORKFLOW" == "Closed testing checks" ]]
  expected_dev=$(keytool -exportcert -keystore debug.keystore -alias androiddebugkey -storepass android | keytool -printcert |
    awk '/SHA256:/ {print $NF}' | tr -d ':' | tr 'A-F' 'a-f')
  expected_upload=$expected_dev
fi
[[ "$developer" =~ ^[0-9a-f]{64}$ && "$developer" == "$expected_dev" ]] ||
  { echo "Developer signing certificate mismatch" >&2; exit 1; }
[[ "$upload" =~ ^[0-9a-f]{64}$ && "$upload" == "$expected_upload" ]] ||
  { echo "Play upload certificate mismatch" >&2; exit 1; }
