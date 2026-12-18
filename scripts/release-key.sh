#!/usr/bin/env bash
set -euo pipefail

keystore="${EYESHINE_KEYSTORE_OUT:-$HOME/eyeshine-release.jks}"
alias_name="eyeshine"
repo=$(gh repo view --json nameWithOwner --jq .nameWithOwner)

if [ -e "$keystore" ]; then
  echo "$keystore already exists. Move it away first if you really want a new key." >&2
  exit 1
fi

echo "This makes the release signing key for $repo and sets its four GitHub secrets."
echo "Use a long password and save it in your password manager now. It can't be recovered."
echo

read -rsp "Keystore password (at least 12 characters): " password; echo
read -rsp "Same password again: " again; echo
if [ "$password" != "$again" ]; then
  echo "The two passwords don't match. Nothing was changed." >&2
  exit 1
fi
if [ "${#password}" -lt 12 ]; then
  echo "The password is shorter than 12 characters. Nothing was changed." >&2
  exit 1
fi

read -rp "Name in the public certificate [Eyeshine]: " name
name="${name:-Eyeshine}"
name="${name//[,=+<>#;\"\\]/}"

export EYESHINE_NEW_PASSWORD="$password"
keytool -genkeypair -keystore "$keystore" -alias "$alias_name" -keyalg RSA -keysize 4096 -validity 10000 \
  -dname "CN=$name" -storepass:env EYESHINE_NEW_PASSWORD -keypass:env EYESHINE_NEW_PASSWORD -noprompt
chmod 600 "$keystore"
keytool -list -keystore "$keystore" -alias "$alias_name" -storepass:env EYESHINE_NEW_PASSWORD > /dev/null
echo "Made $keystore and checked the password opens it."

base64 < "$keystore" | tr -d '\n' | gh secret set EYESHINE_KEYSTORE_BASE64 --repo "$repo"
printf '%s' "$password" | gh secret set EYESHINE_KEYSTORE_PASSWORD --repo "$repo"
printf '%s' "$password" | gh secret set EYESHINE_KEY_PASSWORD --repo "$repo"
gh secret set EYESHINE_KEY_ALIAS --repo "$repo" --body "$alias_name"
unset EYESHINE_NEW_PASSWORD password again

echo
echo "Done. Now:"
echo "  1. Save $keystore and its password together in your password manager."
echo "  2. Test the secrets: gh workflow run ci.yml --ref main -f test-signing=true && gh run watch"
