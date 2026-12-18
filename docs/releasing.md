# Releasing

## The pipeline

One workflow, `.github/workflows/ci.yml`, builds every change and publishes releases. It runs on Ubuntu with the same mise tools you use locally, in two jobs:

| Job | Runs on | What it does |
|---|---|---|
| **Lint, test and build** | Every push to `main`, every pull request, every `v*` tag, and by hand | `app:sdk`, `app:lint`, `app:test` and `app:build`. Keeps the debug APK for 14 days as `eyeshine-debug-apk`, and the lint and test reports as `app-reports` when a step fails |
| **Sign and publish** | `v*` tags, and by hand with **test signing** ticked | Starts only after the first job passes. Checks the signing secrets, builds the arm64 release APK with the release key, checks the signature, and publishes a GitHub Release. A manual run is a **Test signing** run that keeps the signed APK as `eyeshine-signed-apk` for 7 days and publishes nothing |

The second job is the only one allowed to write to the repo, and it never restores caches, so nothing from a pull request can end up in a release. Dependabot opens a pull request each week when a GitHub Action used here has a new version.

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
gh workflow run ci.yml --ref main -f test-signing=true
```

```bash
gh run watch
```

Or open **Actions → CI → Run workflow** and tick **test signing**. It checks the keystore, password and alias, builds and signs the release APK, checks the signature, and keeps the signed APK as `eyeshine-signed-apk` for 7 days. It publishes nothing.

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

From an up-to-date `main` with nothing uncommitted:

```bash
mise run release patch
```

Use `minor` or `major` instead of `patch` as the table below says. The task:

1. Lists the commits since the last release and runs the unit tests.
2. Asks you to confirm, for example `Release v0.2.1 (versionCode 2 -> 3)`.
3. Sets `versionName` and raises `versionCode` by one in `app/build.gradle.kts`, commits `Release v0.2.1`, and tags it.
4. Pushes the commit and the tag together, so CI never sees one without the other.

CI then lints, tests and builds the tag, and the **Sign and publish** job publishes a GitHub Release with `eyeshine-v0.2.1-arm64.apk`, a `SHA256SUMS` file and release notes generated from the commits since the last release. It stops if the tag doesn't match `versionName`, so a tag pushed by hand has to match too.

## Which version to bump

Versions follow [Semantic Versioning](https://semver.org): `major.minor.patch`. `versionCode` goes up by one on every release whatever you bump, because Android only installs an update with a higher `versionCode`.

| Bump | When | Example |
|---|---|---|
| `patch` | Fixes that don't change what the app does: a crash, wrong wording, a translation, a tuned threshold, a dependency update | 0.2.0 → 0.2.1 |
| `minor` | Something new a user can see: a new check, room type, language or screen; a new permission; raising the minimum Android version while the app is still 0.x | 0.2.1 → 0.3.0 |
| `major` | A change that can break things for existing users: saved sweeps that no longer open, a removed check, raising the minimum Android version after 1.0 | 0.3.0 → 1.0.0 |

While the version starts with `0`, the app is in early development and `minor` covers anything larger than a fix. Release `1.0.0` when the checks have been tuned against real cameras and you're ready to promise stable behaviour.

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
