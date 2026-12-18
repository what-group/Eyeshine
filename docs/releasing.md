# Releasing

## CI

`.github/workflows/ci.yml` runs on every push to `main`, every pull request, and by hand from the **Actions** tab. It runs `app:sdk`, `app:lint`, `app:test` and `app:build` on Ubuntu, with the same mise tools you use locally. The debug APK is kept for 14 days as the `eyeshine-debug-apk` artifact. When a step fails, the lint and test reports are uploaded as `app-reports`.

The device tests need a phone, so they aren't in CI. Run `mise run app:device-test` before you cut a release.

## How signing works

Android refuses to install an app that isn't signed, and it only installs an **update** over an existing install when both are signed with the **same key**. So every Eyeshine release must be signed with one key, kept safe for as long as the app exists.

| Term | What it is | Eyeshine's |
|---|---|---|
| **Signing key** | A private key and its certificate. The certificate (your name, organisation, expiry) is public and anyone can read it from the APK | One RSA 4096-bit key, valid for about 27 years |
| **Keystore** | The file the key lives in, protected by a password. keytool makes PKCS12 files, usually named `.jks` or `.p12` | `~/eyeshine-release.jks` on the machine that created it. Never in the repo: `*.jks` and `*.keystore` are git-ignored |
| **Alias** | The name of the key inside the keystore, since one file can hold several | `eyeshine` |
| **Keystore password** | Unlocks the keystore file. It's what you typed at keytool's `Enter keystore password:` prompt | Only you know it. Keep it in a password manager |
| **Key password** | Unlocks the key itself. In a PKCS12 keystore it's always the same as the keystore password | Same as the keystore password |

The **debug key** is different: Android Studio and Gradle make one per machine automatically, in `~/.android/debug.keystore`. Debug builds from two machines can't update each other, which is why releases never use it.

## Set up the release key (once)

Skip this if `~/eyeshine-release.jks` exists and the four secrets are set; check with `gh secret list`.

### 1. Make the keystore

```bash
mise exec -- keytool -genkeypair -v -keystore ~/eyeshine-release.jks -alias eyeshine -keyalg RSA -keysize 4096 -validity 10000
```

keytool asks for:

1. **A keystore password**, twice. At least 6 characters; use a long random one from a password manager. Nothing shows as you type.
2. **Name, organisational unit, organisation, city, state, country code.** These go into the public certificate. A name such as `Eyeshine` is enough; press Enter to skip the rest.
3. **Confirmation.** Type `yes`.

It doesn't ask for a key password, because PKCS12 uses the keystore password for both.

### 2. Back it up

Save the `.jks` file and its password together in a password manager, or another place two people on the team can reach. **If the key or its password is lost, no new release can update an existing install.** Everyone would have to uninstall Eyeshine, losing their saved sweeps, and install again.

### 3. Add the GitHub secrets

GitHub Actions can't read files from your machine, so the keystore goes in as text (base64), with three more secrets beside it. Run these from the repo:

| Secret | What to put in it | Command |
|---|---|---|
| `EYESHINE_KEYSTORE_BASE64` | The `.jks` file, base64-encoded | `base64 -i ~/eyeshine-release.jks \| gh secret set EYESHINE_KEYSTORE_BASE64` |
| `EYESHINE_KEYSTORE_PASSWORD` | The keystore password from step 1 | `gh secret set EYESHINE_KEYSTORE_PASSWORD` |
| `EYESHINE_KEY_ALIAS` | `eyeshine` | `gh secret set EYESHINE_KEY_ALIAS --body eyeshine` |
| `EYESHINE_KEY_PASSWORD` | The **same** keystore password again | `gh secret set EYESHINE_KEY_PASSWORD` |

`gh` asks for the passwords with a hidden prompt, so they never land in your shell history. On Linux, use `base64 -w0 ~/eyeshine-release.jks` in the first command. Secrets can be replaced but never read back, even by admins; to change one, run its command again.

### 4. Test the secrets

```bash
gh workflow run release.yml --ref main
```

```bash
gh run watch
```

Or open **Actions → Release → Run workflow**. A manual run is a **Test signing** run: it checks the keystore, password and alias, builds the release APK, signs it, checks the signature, and keeps the signed APK as the `eyeshine-signed-apk` artifact for 7 days. It publishes nothing.

## Cut a release

1. In `app/build.gradle.kts`, raise `versionCode` by one and set `versionName`, for example `0.3.0`.
2. Commit, push to `main`, and wait for CI to pass.
3. Tag the commit and push the tag:

   ```bash
   git tag v0.3.0 && git push origin v0.3.0
   ```

The tag starts `.github/workflows/release.yml`. It checks that the tag matches `versionName`, runs the same checks as a test run, and publishes a GitHub Release with `eyeshine-v0.3.0-arm64.apk`, a `SHA256SUMS` file and release notes generated from the commits since the last release. The release job never restores caches, so nothing from another workflow can end up in a release.

## When a release fails

The workflow stops with one of these messages:

| Message | Fix |
|---|---|
| `Tag vX doesn't match versionName` | Delete the tag (`git push origin :vX` and `git tag -d vX`), fix `versionName`, commit, and tag again |
| `Missing repository secrets: …` | Set the secrets it names (step 3) |
| `EYESHINE_KEYSTORE_BASE64 isn't valid base64` | Set it again with the `base64 -i` command, piping the file rather than pasting |
| `Can't open the keystore` | The keystore password is wrong, or the base64 secret isn't the `.jks` file. Set both again |
| `The keystore has no key named "…"` | Set `EYESHINE_KEY_ALIAS` to one of the names the message lists |
| `This keystore is PKCS12, so the key password is the keystore password` | Set `EYESHINE_KEY_PASSWORD` to the keystore password |
| `The release APK is signed with a debug key` | The signing variables didn't reach Gradle. Check the workflow's **Build the release APK** step |

## Sign a local build

Set these four variables, then run `mise run app:release`:

| Variable | Value |
|---|---|
| `EYESHINE_KEYSTORE` | Path to the `.jks` file |
| `EYESHINE_KEYSTORE_PASSWORD` | The keystore password |
| `EYESHINE_KEY_ALIAS` | `eyeshine` |
| `EYESHINE_KEY_PASSWORD` | The keystore password |

Without them, `app:release` signs with your debug key, which is fine for testing on your own phone.
