# Setup

Every tool is pinned in `mise.toml` and installed by [mise](https://mise.jdx.dev), so nobody installs a JDK, Gradle or the Android SDK by hand. These steps work on macOS, Linux and Windows.

## 1. Install mise

```bash
brew install mise
```

On Linux, run `curl https://mise.run | sh`. On Windows, run `winget install jdx.mise`.

Hook it into your shell, so the pinned tools, `JAVA_HOME` and `ANDROID_HOME` switch on whenever you `cd` into the repo:

```bash
echo 'eval "$(mise activate zsh)"' >> ~/.zshrc
```

For bash, use `~/.bashrc` and `mise activate bash`. For PowerShell, add `mise activate pwsh | Out-String | Invoke-Expression` to your `$PROFILE`. Open a new terminal afterwards.

## 2. Install the pinned tools

```bash
git clone git@github.com:what-group/Eyeshine.git
cd Eyeshine
mise trust
mise install
```

`mise trust` is needed once, because `mise.toml` defines tasks. `mise install` fetches:

| Tool | Version | Used for |
|---|---|---|
| Java (Temurin) | 21 | Gradle and the Android build. An LTS release that Gradle 9 and AGP 9 both support |
| Gradle | 9.9.4 | The `app:*` tasks. Same version as the wrapper |
| Android SDK command-line tools | 24.0 | `android sdk`, `lint`, `keytool` (with Java). mise sets `ANDROID_HOME` to this SDK |

Check it worked:

```bash
java -version            # 21
gradle --version         # Gradle 9.9.4
echo $ANDROID_HOME       # .../mise/installs/android-sdk/24.0
```

## 3. Install the Android SDK packages

```bash
mise run app:sdk
```

This installs `platform-tools` (for `adb`) and the API 36 platform into mise's SDK. Installing a package accepts the [Android SDK licence](https://developer.android.com/studio/terms) without a prompt, so read it first if you haven't. Gradle downloads the build tools (35.0.0) on the first build. Run it once per machine, and again if you change the `android-sdk` version in `mise.toml`.

## Tasks

| Command | What it does |
|---|---|
| `mise run app:build` | Debug APK at `app/build/outputs/apk/debug/app-debug.apk` |
| `mise run app:install` | Builds and installs the debug APK on the connected phone or emulator |
| `mise run app:test` | JVM unit tests (rules, parsers, guardrail, geometry) |
| `mise run app:device-test` | OpenCV vision tests on a connected phone or emulator. Uninstalls the app afterwards |
| `mise run app:lint` | Android lint on the debug build |
| `mise run app:release` | Phone-only release APK (arm64-v8a), signed with the debug key unless the [release key](releasing.md#sign-a-local-build) is set |
| `mise run app:release-key` | Makes the release signing key and sets its GitHub secrets. See [Releasing](releasing.md#set-up-the-release-key-once) |
| `mise run app:clean` | Deletes the build output |
| `mise run build` | Same as `app:build` |
| `mise run test` | Every test that needs no device |
| `mise run upgrade` | Moves JDK 21, Gradle 9, AGP 9 and the SDK tools to their newest versions, with the Gradle wrapper. See [Pinned versions](#pinned-versions) |
| `mise run release <patch\|minor\|major>` | Bumps the version, tags it and pushes, which publishes a release. See [Releasing](releasing.md#cut-a-release) |
| `mise tasks` | Lists every task |

## Run it on your phone

Most of Eyeshine needs real hardware (torch, Bluetooth, an IR-sensitive camera, a compass), so test on a phone running Android 12 or newer.

1. Open **Settings → About phone** and tap **Build number** seven times. On vivo and iQOO phones, tap **Software version** instead.
2. In **Developer options**, turn on **USB debugging**. Some phones also need **Install via USB**.
3. Plug the phone in, allow the debugging prompt on its screen, and check that it's listed:

   ```bash
   adb devices
   ```

4. Run `mise run app:install`, then open Eyeshine on the phone.

To skip the cable, turn on **Wireless debugging** in Developer options, choose **Pair device with pairing code**, then run `adb pair <ip>:<port>` and `adb connect <ip>:<port>` with the addresses the phone shows.

## Add the on-device language model (optional)

On phones with about 6 GB of RAM and a 64-bit CPU, Eyeshine can explain each finding with a local LiteRT-LM model. The app never downloads anything, and `*.litertlm` files are git-ignored, so add a model yourself:

```bash
adb push model.litertlm /sdcard/Android/data/app.eyeshine/files/models/
```

Or use **Language model → Import a .litertlm model** in the app. Without a model, the app uses fixed sentences. Pick a multilingual model if explanations should come out in Hindi or other Indian languages.

## Pinned versions

The app's toolchain is held back on purpose:

- **AGP 9.5** builds Kotlin itself, so there's no separate Kotlin Android plugin. It needs Gradle 9.6 or newer, JDK 17 or newer, build tools 36.0.0, and an Android Studio release that supports AGP 9.5.
- **API 36** is the compile and target SDK. AndroidX libraries stay on the newest versions that compile against it: core 1.19+ and Compose 1.12+ need compileSdk 37, a separate step that also means testing on Android 17.
- **JDK 21** is the LTS release mise pins for Gradle.
- **API 31 (Android 12)** is the minimum. See [Supported phones](app.md#supported-phones).

`mise.toml` pins exact versions, so every machine and CI build with the same tools. To move up, run:

```bash
mise run upgrade
```

It moves JDK 21, Gradle 9, AGP 9 and the SDK tools 24 to the newest version in the same line, regenerates the Gradle wrapper to match (Android Studio uses the wrapper), and lists newer major versions without installing them. Build and test after it, then commit `mise.toml` and `gradle/wrapper/` together. A major move, such as Gradle 10 or AGP 10, is done by hand, and may need a newer Android Studio for everyone. Library versions, Kotlin and Compose included, live only in `gradle/libs.versions.toml`.

## Repo layout

| Path | Contents |
|---|---|
| `app/` | Android app (Kotlin, Jetpack Compose, CameraX, OpenCV, Room, LiteRT-LM) |
| `gradle/libs.versions.toml` | Every library and plugin version |
| `build.gradle.kts`, `settings.gradle.kts`, `gradlew` | Gradle build and wrapper |
| `docs/` | These guides and the drawings in the README |
| `mise.toml` | Pinned tools and every task |
| `.github/workflows/` | CI on every push and pull request, releases from tags |
| `.editorconfig` | Indentation and line endings for any editor |
