#!/usr/bin/env bash
set -euo pipefail
[[ "$GITHUB_REF" == refs/heads/main ]]
[[ "$VERSION" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]
tag="v$VERSION"
apk="Potato-Math-$VERSION-developer.apk"
bundle="Potato-Math-$VERSION-play.aab"
test -s staged/app-developer.apk
test -s staged/app-release.aab
cp staged/app-developer.apk "$apk"
cp staged/app-release.aab "$bundle"

refs=$(gh api "repos/$GITHUB_REPOSITORY/git/matching-refs/tags/$tag" --jq '.[].ref')
if grep -Fxq "refs/tags/$tag" <<< "$refs"; then
  echo "::error::Release tag already exists. Refusing to overwrite it."
  exit 1
fi
head=$(gh api "repos/$GITHUB_REPOSITORY/git/ref/heads/main" --jq .object.sha)
[[ "$head" == "$GITHUB_SHA" ]] || { echo "::error::Superseded main revision."; exit 1; }
gh release create "$tag" "$apk" "$bundle" --repo "$GITHUB_REPOSITORY" --target "$GITHUB_SHA" \
  --latest --title "Potato Math $VERSION" \
  --notes "Developer APK for testing. The Play AAB requires a separate Play Console submission."
