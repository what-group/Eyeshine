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

Skip this if the four secrets are already set and a test run passes; check with `gh secret list`.

### 1. Make the key and set the secrets

```bash
mise run app:release-key
```

It asks for:

1. **A keystore password**, twice. At least 12 characters; generate a long random one in your password manager and paste it. Nothing shows as you type. If the two entries differ, it stops without changing anything.
2. **A name for the certificate**, such as `Eyeshine`. It's public: anyone can read it from the APK.

Then it makes `~/eyeshine-release.jks` (readable only by you), checks the password opens it, and sets all four GitHub secrets from that single entry:

| Secret | Value |
|---|---|
| `EYESHINE_KEYSTORE_BASE64` | The `.jks` file as base64 text, since GitHub secrets can only hold text |
| `EYESHINE_KEYSTORE_PASSWORD` | The password you typed |
| `EYESHINE_KEY_ALIAS` | `eyeshine` |
| `EYESHINE_KEY_PASSWORD` | The same password, since PKCS12 uses one password for the file and the key |

It refuses to run if `~/eyeshine-release.jks` already exists, so it can't replace a key by accident. Secrets can be replaced but never read back, even by admins.

### 2. Back it up

Save `~/eyeshine-release.jks` and its password together in your password manager, or another place two people on the team can reach. **If the key or its password is lost, no new release can update an existing install.** Everyone would have to uninstall Eyeshine, losing their saved sweeps, and install again.

### 3. Test the secrets

```bash
gh workflow run release.yml --ref main
```

```bash
gh run watch
```

Or open **Actions → Release → Run workflow**. A manual run is a **Test signing** run: it checks the keystore, password and alias, builds the release APK, signs it, checks the signature, and keeps the signed APK as the `eyeshine-signed-apk` artifact for 7 days. It publishes nothing.

### Start over

If the password is lost before any release has been published, move the old keystore away and run the task again:

```bash
mv ~/eyeshine-release.jks ~/eyeshine-release.jks.old
```

```bash
mise run app:release-key
```

After a release has been published, don't replace the key: users of that release couldn't update.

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
| `Missing repository secrets: …` | Run `mise run app:release-key`, or set the secrets it names |
| `EYESHINE_KEYSTORE_BASE64 isn't valid base64` | Set it again by piping the file: `base64 -i ~/eyeshine-release.jks \| gh secret set EYESHINE_KEYSTORE_BASE64` |
| `Can't open the keystore` with `keystore password was incorrect` | `EYESHINE_KEYSTORE_PASSWORD` doesn't match the keystore. If you still know the password, set both password secrets again; if not, [start over](#start-over) |
| `Can't open the keystore` with another error | The base64 secret isn't the `.jks` file. The log prints the decoded file's size and fingerprint; compare with `wc -c` and `shasum -a 256` on your keystore |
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
