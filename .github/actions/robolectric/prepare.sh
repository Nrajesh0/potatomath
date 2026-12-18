#!/usr/bin/env bash
set -euo pipefail

# Robolectric 4.16.1 uses i7 images for the API 34 UI tests and compile SDK 36.
# Let the SDK resolver select new versions after upgrades.
grep -Fxq 'robolectric = "4.16.1"' gradle/libs.versions.toml || exit 0
root=org/robolectric/android-all-instrumented

download() {
  local path="$1" destination="$2" host delay
  for delay in 0 10 30; do
    sleep "$delay"
    for host in repo.maven.apache.org repo1.maven.org; do
      if curl --fail --silent --show-error --connect-timeout 10 --max-time 150 \
          --output "$destination" "https://$host/maven2/$path"; then
        echo "Received $path from $host"
        return 0
      fi
    done
  done
  return 1
}

prepare_image() {
  local sdk="$1" digest="$2" dir jar
  dir="$HOME/.m2/repository/$root/$sdk"
  jar="android-all-instrumented-$sdk.jar"
  mkdir -p "$dir"
  (
    cd "$dir"
    if [[ -s "$jar" ]] && printf '%s  %s\n' "$digest" "$jar" | sha512sum --status --check -; then
      echo "Verified cached $sdk"
      exit 0
    fi
    download "$root/$sdk/$jar" "$jar.part"
    printf '%s  %s\n' "$digest" "$jar.part" | sha512sum --check -
    mv "$jar.part" "$jar"
  )
}

# Maven Central SHA-512 values verified by the cold GitHub Actions run 50275826874.
prepare_image 14-robolectric-10818077-i7 7cdc0b1306e7865f1acd25a363073149654caee5b8e278c5ae37ff4724185724eff39f0b0111800b521e640bb28698d9d2e655134a801569a0f07470e7b5f455
prepare_image 16-robolectric-13921718-i7 0576318b89abb0a1c9a760a61bb68ccd2d509b33164b8265d6b1fb587a4b7629e1e805b6c7f8fbefab94fc03c8db8100b1d4856a32728803c242d2677aa7ec76
