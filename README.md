# Eyeshine

![A phone charger with a hidden lens, next to a clock, a mirror, a power strip and a smoke detector](docs/hiding-spots.svg)

Eyeshine helps you check a hotel or hostel room for hidden cameras, using only your phone. It's our entry for the Open Innovation track of the iQOO Builders Cup (India Edition). This repo holds the Android app, the pitch deck and a short demo film.

## The idea

Hidden cameras often sit inside ordinary things, like a phone charger or a clock. Most camera-finder apps get it wrong, so Eyeshine walks you through a short check:

- It listens for the Wi-Fi and Bluetooth signals that small cameras send out.
- With the lights off, the phone's camera looks for the tiny infrared lights some cameras use to see in the dark.
- With the torch on, it looks for the glint a lens gives back.

![Four steps: a charger is flagged, the phone saves a scan, the charger is unplugged, and the scan shows its signal is gone](docs/how-it-works.svg)

If something looks suspicious, unplug it and scan again. When a signal disappears, the device was probably inside that object. At the end you get a list of what was checked and where you should still look by hand. Eyeshine never calls a room safe.

[docs/app.md](docs/app.md) covers how the app works: the six steps, the rules behind every flag, privacy, what has been tested and the known limits.

## What's in the repo

| Path | Contents |
|---|---|
| `app/` | Android app (Kotlin, Jetpack Compose, CameraX, OpenCV, Room, LiteRT-LM) |
| `gradle/libs.versions.toml` | Every library and plugin version, Kotlin and Compose included |
| `build.gradle.kts`, `settings.gradle.kts`, `gradlew` | Gradle build and wrapper |
| `docs/` | How the app works, and the drawings in this README |
| `pitch-deck/` | Typst pitch deck, art scripts and the built PDF |
| `video/` | HyperFrames demo film, voice and sound scripts |
| `mise.toml` | Pinned tools and every task for the app, the deck and the film |
| `.github/workflows/` | CI on every push and pull request, and releases from tags |
| `.editorconfig` | Indentation and line endings for any editor |

## Set up your machine

Every tool is pinned in `mise.toml` and installed by [mise](https://mise.jdx.dev), so nobody installs a JDK, Gradle or the Android SDK by hand. These steps work on macOS, Linux and Windows.

### 1. Install mise

```bash
brew install mise
```

On Linux, run `curl https://mise.run | sh`. On Windows, run `winget install jdx.mise`.

Then hook it into your shell, so the pinned tools and `JAVA_HOME` / `ANDROID_HOME` switch on whenever you `cd` into the repo:

```bash
echo 'eval "$(mise activate zsh)"' >> ~/.zshrc
```

For bash, use `~/.bashrc` and `mise activate bash`. For PowerShell, add `mise activate pwsh | Out-String | Invoke-Expression` to your `$PROFILE`. Open a new terminal afterwards.

### 2. Install the pinned tools

```bash
git clone git@github.com:what-group/Eyeshine.git
cd Eyeshine
mise trust
mise install
```

`mise trust` is needed once, because `mise.toml` defines tasks. `mise install` fetches:

| Tool | Version | Used for |
|---|---|---|
| Java (Temurin) | 21 | Gradle and the Android build. Gradle 8.13 won't run on a newer JDK |
| Gradle | 8.13 | The `app:*` tasks. Same version as the wrapper |
| Android SDK command-line tools | 24.0 | `android sdk`, `adb` (after step 3), `lint`. mise sets `ANDROID_HOME` to this SDK |
| Typst, typstyle, Python, fonttools, uv | see `mise.toml` | The pitch deck |
| Node | 24 | The deck art and the film |

Check it worked:

```bash
java -version            # 21
gradle --version         # Gradle 8.13
echo $ANDROID_HOME       # .../mise/installs/android-sdk/24.0
```

### 3. Install the Android SDK packages

```bash
mise run app:sdk
```

This installs `platform-tools` (for `adb`) and the API 36 platform into mise's SDK with the new `android sdk` command; `sdkmanager` is deprecated in these tools. Installing a package accepts the [Android SDK licence](https://developer.android.com/studio/terms) without a prompt, so read it first if you haven't. Gradle downloads the build tools (35.0.0) on the first build. Run it once per machine, and again if you change the `android-sdk` version in `mise.toml`.

## Build and run from the command line

| Command | What it does |
|---|---|
| `mise run app:build` | Debug APK at `app/build/outputs/apk/debug/app-debug.apk` |
| `mise run app:install` | Builds and installs the debug APK on the connected phone or emulator |
| `mise run app:test` | JVM unit tests (rules, parsers, guardrail, geometry) |
| `mise run app:device-test` | OpenCV vision tests on a connected phone or emulator |
| `mise run app:lint` | Android lint on the debug build |
| `mise run app:release` | Smaller phone-only release APK (arm64-v8a), signed with the debug key unless the [release key](#one-time-setup-the-release-key) is set |
| `mise run app:clean` | Deletes the build output |
| `mise run build` | Builds the app, the deck and the film |
| `mise run test` | Every test that needs no device |
| `mise tasks` | Lists every task |

### Run it on your phone

Most of Eyeshine needs real hardware (torch, Bluetooth, IR-sensitive camera, compass), so test on a phone running Android 10 or newer.

1. Open **Settings → About phone** and tap **Build number** seven times. On vivo and iQOO phones, tap **Software version** instead.
2. In **Developer options**, turn on **USB debugging**. Some phones also need **Install via USB**.
3. Plug the phone in, allow the debugging prompt on its screen, and check that it's listed:

   ```bash
   adb devices
   ```

4. Run `mise run app:install`, then open Eyeshine on the phone.

To skip the cable, turn on **Wireless debugging** in Developer options, choose **Pair device with pairing code**, then run `adb pair <ip>:<port>` and `adb connect <ip>:<port>` with the addresses the phone shows.

## Set up Android Studio

Android Studio is optional; everything above works without it. Use version 2025.1.4 or newer.

1. **Open the repo root** (`Eyeshine/`, not `app/`) with **File → Open**.
2. **Use mise's Android SDK.** Open **Settings → Languages & Frameworks → Android SDK** (on macOS, **Android Studio → Settings**). Next to **Android SDK Location**, choose **Edit** and paste the output of `mise where android-sdk`. Studio writes the path to `local.properties`, which is git-ignored. If you skip this, Studio uses its own SDK in `~/Library/Android/sdk` (macOS) or `%LOCALAPPDATA%\Android\Sdk` (Windows), which also works but is a second copy.
3. **Use JDK 21 for Gradle.** Open **Settings → Build, Execution, Deployment → Build Tools → Gradle**. Set **Gradle JDK** to the JDK at `mise where java` (**Add JDK from disk**), or to Studio's embedded JDK 21. Don't pick a JDK newer than 21.
4. **Sync** with the elephant icon, or **File → Sync Project with Gradle Files**. The first sync downloads Gradle 8.13 through the wrapper and every library in `gradle/libs.versions.toml`.
5. **Decline the AGP Upgrade Assistant.** Studio may offer to move to a newer Android Gradle Plugin or a newer Gradle. Say no: the versions are pinned on purpose (see [Pinned versions](#pinned-versions)).
6. **Run the app.** Pick the `app` configuration and your phone in the toolbar, then press **Run**. To run tests, right-click `app/src/test` (JVM) or `app/src/androidTest` (needs a device) and choose **Run Tests**.

### Emulator

Open **Device Manager → Create Virtual Device**, pick a Pixel, and install an **API 36** system image (arm64 on Apple Silicon, x86_64 on Intel and most Windows PCs). The debug build includes both ABIs.

The emulator can walk through the whole sweep and save the PDF, and its **Extended controls → Virtual sensors** can move the magnetic field by hand. It has no torch and no Bluetooth devices, and its camera doesn't see infrared, so the lens check, close look, Bluetooth results and IR check need a real phone.

### Editor settings

Use any editor. `.editorconfig` sets the formatting (4 spaces for Kotlin, Kotlin script and XML, 2 for everything else, LF line endings). Editor folders such as `.idea/`, `.vscode/` and `.zed/` are git-ignored, so keep personal settings there. If your editor runs Gradle itself, start it from a terminal inside the repo so it picks up mise's `JAVA_HOME`, or point its Java setting at `mise where java`.

## Add the on-device language model (optional)

On phones with about 6 GB of RAM and a 64-bit CPU, Eyeshine can explain each finding with a local LiteRT-LM model. The app never downloads anything, and `*.litertlm` files are git-ignored, so add a model yourself:

```bash
adb push model.litertlm /sdcard/Android/data/app.eyeshine/files/models/
```

Or use **Language model → Import a .litertlm model** in the app. Without a model, the app uses fixed sentences. Pick a multilingual model if explanations should come out in Hindi or other Indian languages.

## Pinned versions

The app's toolchain is held back on purpose:

- **AGP 8.13** is the newest Android Gradle Plugin that Android Studio 2025.1.4 can open.
- **API 36** is the compile and target SDK. Every AndroidX version is the newest that still compiles against it: core 1.19+ and Compose 1.12+ need API 37 and AGP 9.1.
- **Gradle 8.13** is what AGP 8.13 needs, and it runs only on JDK 17–21, so mise pins JDK 21.

Gradle 8.13 is pinned twice: in `mise.toml` for the tasks, and in `gradle/wrapper/gradle-wrapper.properties` for Android Studio. Change both together. Library versions, Kotlin and Compose included, live only in `gradle/libs.versions.toml`.

## CI and releases

GitHub Actions runs the same mise tasks you run locally, on Ubuntu.

**CI** (`.github/workflows/ci.yml`) runs on every push to `main`, every pull request, and by hand from the Actions tab:

- **App:** `app:sdk`, `app:lint`, `app:test` and `app:build`. The debug APK is kept for 14 days as the `eyeshine-debug-apk` artifact. When a step fails, the lint and test reports are uploaded as `app-reports`.
- **Deck and film:** `deck:build` and `video:check`. The PDF is kept as the `eyeshine-pitch` artifact.

The device tests need a phone, so they aren't in CI. Run `mise run app:device-test` before you tag a release.

**Release** (`.github/workflows/release.yml`) runs when you push a tag such as `v0.3.0`. It checks that the tag matches `versionName`, runs the unit tests, builds the arm64 release APK with the release key, checks the APK isn't signed with a debug key, builds the deck, and publishes a GitHub Release with the APK, the PDF, a `SHA256SUMS` file and generated release notes. The release job doesn't restore caches, so nothing from another workflow can end up in a release.

### One-time setup: the release key

Android only installs an update over an existing install when both are signed with the same key, so every release is signed with one key kept in the repository's secrets. Create it once, outside the repo:

```bash
mise exec -- keytool -genkeypair -v -keystore ~/eyeshine-release.jks -alias eyeshine -keyalg RSA -keysize 4096 -validity 10000
```

keytool asks for a password and a name. With its default PKCS12 format, the key password is the same as the keystore password. Then add the four secrets; `gh` asks for each value you don't pass:

```bash
base64 -i ~/eyeshine-release.jks | gh secret set EYESHINE_KEYSTORE_BASE64
```

```bash
gh secret set EYESHINE_KEYSTORE_PASSWORD
```

```bash
gh secret set EYESHINE_KEY_ALIAS --body eyeshine
```

```bash
gh secret set EYESHINE_KEY_PASSWORD
```

On Linux, use `base64 -w0 ~/eyeshine-release.jks` in the first command. Keep the `.jks` file and its password in a password manager: if the key is lost, a new release can't be installed over an old one, and everyone has to uninstall first. `*.jks` and `*.keystore` files are git-ignored.

Without the secrets, the release workflow stops and names the ones that are missing. To sign a local build with the release key, set `EYESHINE_KEYSTORE` (the path to the `.jks`), `EYESHINE_KEYSTORE_PASSWORD`, `EYESHINE_KEY_ALIAS` and `EYESHINE_KEY_PASSWORD` before `mise run app:release`.

### Cut a release

1. In `app/build.gradle.kts`, raise `versionCode` by one and set `versionName`, for example `0.3.0`.
2. Commit, push to `main`, and wait for CI to pass.
3. Tag the commit and push the tag:

   ```bash
   git tag v0.3.0 && git push origin v0.3.0
   ```

The release appears under **Releases** on GitHub a few minutes later.

## Troubleshooting

| Problem | Fix |
|---|---|
| `SDK location not found` | mise isn't active in this shell. Run `mise install` in the repo and check `echo $ANDROID_HOME`, or set the SDK in Android Studio (step 2 above) |
| `Failed to find target with hash string 'android-36'` or `… licences have not been accepted` | Run `mise run app:sdk` |
| `Unsupported class file major version` or Gradle refuses to start | Gradle is on a JDK newer than 21. Check `java -version` in the terminal, or **Gradle JDK** in Android Studio |
| Android Studio times out downloading `gradle-8.13-bin.zip` | Under **Settings → Build Tools → Gradle**, set **Distribution** to **Local installation** and use the `gradle-8.13` folder inside `mise where gradle` |
| `adb devices` shows `unauthorized` | Unlock the phone and accept the USB debugging prompt. If it never appears, revoke USB debugging authorisations in Developer options and plug in again |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | The installed Eyeshine was built on another machine, so it's signed with a different debug key. Run `adb uninstall app.eyeshine` (this deletes its saved sweeps), then install again |
| `adb uninstall` prints `DELETE_FAILED_INTERNAL_ERROR` | Some custom ROMs print this even when the uninstall worked. Check with `adb shell pm list packages app.eyeshine`: no output means it's gone |
| `adb` not found after `app:sdk` | Open a new terminal or `cd` out of the repo and back in, so mise adds `platform-tools` to `PATH` |

## Pitch deck

```bash
mise run deck:build
```

The PDF lands in `pitch-deck/build/eyeshine-pitch.pdf`. `deck:watch` rebuilds on save, `deck:png` renders every slide to PNG, and `deck:fmt` formats the Typst sources. `deck:art` redraws the drawings and needs Google Chrome. `deck:team` redraws the team portraits and needs the VoxShield repo checked out next to this one.

## Demo film

The 1:50 demo film in `video/` is voiced and scored with ElevenLabs and rendered with HyperFrames. Copy `video/.env.example` to `video/.env` and add an ElevenLabs key, then run `mise run video:render`. See [video/README.md](video/README.md) for how it fits together.
