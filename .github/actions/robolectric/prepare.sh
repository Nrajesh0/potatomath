#!/usr/bin/env bash
set -euo pipefail

# Robolectric 4.16.1 uses i7 images for the API 34 UI tests and compile SDK 36.
# Let the SDK resolver select new versions after upgrades.
grep -Fxq 'robolectric = "4.16.1"' gradle/libs.versions.toml || exit 0
root=org/robolectric/android-all-instrumented
for sdk in 14-robolectric-10818077-i7 16-robolectric-13921718-i7; do
  dir="$HOME/.m2/repository/$root/$sdk"
  jar="android-all-instrumented-$sdk.jar"
  url="https://repo.maven.apache.org/maven2/$root/$sdk/$jar"
  mkdir -p "$dir"
  (
    cd "$dir"
    if [[ -s "$jar" && -s "$jar.sha512" ]] &&
       grep -Eq '^[A-Fa-f0-9]{128}
      echo "Verified cached $sdk"
    else
      download() {
        curl --fail --silent --show-error --connect-timeout 15 --max-time 150 \
          --retry 4 --retry-delay 10 --retry-max-time 240 --output "$2" "$1"
      }
      download "$url.sha512" "$jar.digest"
      read -r digest _ < "$jar.digest" || [[ -n "$digest" ]]
      [[ "$digest" =~ ^[A-Fa-f0-9]{128}$ ]]
      download "$url" "$jar.part"
      printf '%s  %s\n' "$digest" "$jar.part" | sha512sum --check -
      mv "$jar.part" "$jar"
      printf '%s' "$digest" > "$jar.sha512"
    fi
  )
done
 "$jar.sha512" &&
       printf '%s  %s\n' "$(cat "$jar.sha512")" "$jar" | sha512sum --status --check -; then
      echo "Verified cached $sdk"
    else
      download() {
        curl --fail --silent --show-error --connect-timeout 15 --max-time 150 \
          --retry 4 --retry-delay 10 --retry-max-time 240 --output "$2" "$1"
      }
      download "$url.sha512" "$jar.digest"
      read -r digest _ < "$jar.digest" || [[ -n "$digest" ]]
      [[ "$digest" =~ ^[A-Fa-f0-9]{128}$ ]]
      download "$url" "$jar.part"
      printf '%s  %s\n' "$digest" "$jar.part" | sha512sum --check -
      mv "$jar.part" "$jar"
      printf '%s  %s\n' "$digest" "$jar" > "$jar.sha512"
    fi
  )
done
