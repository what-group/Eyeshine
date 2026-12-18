# Android Studio

Android Studio is optional; every task in [Setup](setup.md) works without it. Use a release that supports AGP 9.5; the current stable release does. Finish steps 1–3 of [Setup](setup.md) first so mise's JDK and SDK exist.

## Open the project

1. **Open the repo root** (`Eyeshine/`, not `app/`) with **File → Open**.
2. **Use mise's Android SDK.** Open **Settings → Languages & Frameworks → Android SDK** (on macOS, **Android Studio → Settings**). Next to **Android SDK Location**, choose **Edit** and paste the output of `mise where android-sdk`. Studio writes the path to `local.properties`, which is git-ignored. If you skip this, Studio uses its own SDK in `~/Library/Android/sdk` (macOS) or `%LOCALAPPDATA%\Android\Sdk` (Windows), which also works but is a second copy.
3. **Use JDK 21 for Gradle.** Open **Settings → Build, Execution, Deployment → Build Tools → Gradle**. Set **Gradle JDK** to the JDK at `mise where java` (**Add JDK from disk**), or to Studio's embedded JDK 21. Don't pick a JDK newer than 21.
4. **Sync** with the elephant icon, or **File → Sync Project with Gradle Files**. The first sync downloads Gradle 9.9.4 through the wrapper and every library in `gradle/libs.versions.toml`.
5. **Use `mise run upgrade`, not the AGP Upgrade Assistant.** If Studio offers a newer Android Gradle Plugin or Gradle, decline and run `mise run upgrade` instead, which keeps `mise.toml`, the wrapper and the version catalog in step. See [Pinned versions](setup.md#pinned-versions).
6. **Run the app.** Pick the `app` configuration and your phone in the toolbar, then press **Run**. To run tests, right-click `app/src/test` (JVM) or `app/src/androidTest` (needs a device) and choose **Run Tests**.

## Emulator

Open **Device Manager → Create Virtual Device**, pick a Pixel, and install an **API 36** system image (arm64 on Apple Silicon, x86_64 on Intel and most Windows PCs). The debug build includes both ABIs.

The emulator can walk through the whole sweep and save the PDF, and **Extended controls → Virtual sensors** can move the magnetic field by hand. It has no torch and no Bluetooth devices, and its camera doesn't see infrared, so the lens check, close look, Bluetooth results and IR check need a real phone.

## Editor settings

Use any editor. `.editorconfig` sets the formatting: 4 spaces for Kotlin, Kotlin script and XML, 2 for everything else, LF line endings. Editor folders such as `.idea/`, `.vscode/` and `.zed/` are git-ignored, so keep personal settings there. If your editor runs Gradle itself, start it from a terminal inside the repo so it picks up mise's `JAVA_HOME`, or point its Java setting at `mise where java`.
