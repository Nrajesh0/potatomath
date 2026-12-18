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

for sdk in 14-robolectric-10818077-i7 16-robolectric-13921718-i7; do
  dir="$HOME/.m2/repository/$root/$sdk"
  jar="android-all-instrumented-$sdk.jar"
  mkdir -p "$dir"
  (
    cd "$dir"
    if [[ -s "$jar" && -s "$jar.sha512" ]] &&
       grep -Eq '^[A-Fa-f0-9]{128}$' "$jar.sha512" &&
       printf '%s  %s\n' "$(cat "$jar.sha512")" "$jar" | sha512sum --status --check -; then
      echo "Verified cached $sdk"
      exit 0
    fi
    download "$root/$sdk/$jar.sha512" "$jar.digest"
    read -r digest _ < "$jar.digest" || [[ -n "$digest" ]]
    [[ "$digest" =~ ^[A-Fa-f0-9]{128}$ ]]
    download "$root/$sdk/$jar" "$jar.part"
    printf '%s  %s\n' "$digest" "$jar.part" | sha512sum --check -
    mv "$jar.part" "$jar"
    printf '%s' "$digest" > "$jar.sha512"
    sha512sum "$jar"
  )
done
