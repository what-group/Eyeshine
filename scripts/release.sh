#!/usr/bin/env bash
set -euo pipefail

file="app/build.gradle.kts"
part="${1:-}"

fail() {
  echo "$1" >&2
  exit 1
}

case "$part" in
  patch | minor | major) ;;
  *) fail "Usage: mise run release <patch|minor|major>. See docs/releasing.md#which-version-to-bump." ;;
esac

[ "$(git branch --show-current)" = "main" ] || fail "Releases are cut from main."
[ -z "$(git status --porcelain)" ] || fail "Commit or stash your changes first."
git fetch --quiet --tags origin main
[ "$(git rev-parse HEAD)" = "$(git rev-parse origin/main)" ] || fail "main isn't in step with origin/main. Pull or push first."

read -r major minor patch < <(sed -nE 's/^ *versionName = "([0-9]+)\.([0-9]+)\.([0-9]+)".*/\1 \2 \3/p' "$file")
code=$(sed -nE 's/^ *versionCode = ([0-9]+).*/\1/p' "$file")
[ -n "${major:-}" ] && [ -n "$code" ] || fail "Couldn't read versionName and versionCode from $file."

case "$part" in
  patch) patch=$((patch + 1)) ;;
  minor) minor=$((minor + 1)) && patch=0 ;;
  major) major=$((major + 1)) && minor=0 && patch=0 ;;
esac
next="$major.$minor.$patch"
tag="v$next"
git rev-parse --quiet --verify "refs/tags/$tag" > /dev/null && fail "$tag already exists."

previous=$(git describe --tags --abbrev=0 2> /dev/null || true)
echo "Changes since ${previous:-the first commit}:"
git log --oneline "${previous:+$previous..}HEAD"
echo

mise run test

echo
read -rp "Release $tag (versionCode $code -> $((code + 1))): commit, tag and push? [y/N] " answer
[ "$answer" = "y" ] || fail "Nothing was changed."

sed -i.bak -E "s/^( *versionName = )\"[^\"]+\"/\1\"$next\"/; s/^( *versionCode = )[0-9]+/\1$((code + 1))/" "$file"
rm "$file.bak"
git commit --quiet -am "Release $tag"
git tag -a "$tag" -m "Eyeshine $tag"
git push --quiet --atomic origin main "$tag"

repo=$(gh repo view --json nameWithOwner --jq .nameWithOwner 2> /dev/null || echo "what-group/Eyeshine")
echo
echo "Pushed $tag. CI checks it, then publishes https://github.com/$repo/releases/tag/$tag"
