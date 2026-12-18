# Troubleshooting

## Build

| Problem | Fix |
|---|---|
| `SDK location not found` | mise isn't active in this shell. Run `mise install` in the repo and check `echo $ANDROID_HOME`, or [set the SDK in Android Studio](android-studio.md#open-the-project) |
| `Failed to find target with hash string 'android-37.2'` or `… licences have not been accepted` | Run `mise run app:sdk` |
| `Unsupported class file major version` or Gradle refuses to start | Gradle is running on a JDK it doesn't support. Use mise's JDK 21: check `java -version` in the terminal, or **Gradle JDK** in Android Studio |
| Android Studio times out downloading `gradle-9.9.4-bin.zip` | Under **Settings → Build Tools → Gradle**, set **Distribution** to **Local installation** and use the `gradle-9.9.4` folder inside `mise where gradle` |
| `The 'org.jetbrains.kotlin.android' plugin is no longer required` | AGP 9 builds Kotlin itself. Remove that plugin from the build files; keep the Compose, serialization and KSP plugins |

## Phone

| Problem | Fix |
|---|---|
| `adb` not found after `app:sdk` | Open a new terminal, or `cd` out of the repo and back in, so mise adds `platform-tools` to `PATH` |
| `adb devices` shows `unauthorized` | Unlock the phone and accept the USB debugging prompt. If it never appears, revoke USB debugging authorisations in Developer options and plug in again |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | The installed Eyeshine is signed with a different key: a debug build from another machine, or a release build. Run `adb uninstall app.eyeshine` (this deletes its saved sweeps), then install again |
| `adb uninstall` prints `DELETE_FAILED_INTERNAL_ERROR` | Some custom ROMs print this even when the uninstall worked. Check with `adb shell pm list packages app.eyeshine`: no output means it's gone |

## Releases

See the error table in [Releasing](releasing.md#when-a-release-fails).
