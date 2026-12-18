# Troubleshooting

## Build

| Problem | Fix |
|---|---|
| `SDK location not found` | mise isn't active in this shell. Run `mise install` in the repo and check `echo $ANDROID_HOME`, or [set the SDK in Android Studio](android-studio.md#open-the-project) |
| `Failed to find target with hash string 'android-36'` or `… licences have not been accepted` | Run `mise run app:sdk` |
| `Unsupported class file major version` or Gradle refuses to start | Gradle is on a JDK newer than 21. Check `java -version` in the terminal, or **Gradle JDK** in Android Studio |
| Android Studio times out downloading `gradle-8.14.9-bin.zip` | Under **Settings → Build Tools → Gradle**, set **Distribution** to **Local installation** and use the `gradle-8.14.9` folder inside `mise where gradle` |
| `Warning: SDK processing. This version only understands SDK XML versions up to 3` | Harmless. Google's SDK servers now publish version 4 package files, and AGP 8.13 predates them. It goes away with a newer AGP |

## Phone

| Problem | Fix |
|---|---|
| `adb` not found after `app:sdk` | Open a new terminal, or `cd` out of the repo and back in, so mise adds `platform-tools` to `PATH` |
| `adb devices` shows `unauthorized` | Unlock the phone and accept the USB debugging prompt. If it never appears, revoke USB debugging authorisations in Developer options and plug in again |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | The installed Eyeshine is signed with a different key: a debug build from another machine, or a release build. Run `adb uninstall app.eyeshine` (this deletes its saved sweeps), then install again |
| `adb uninstall` prints `DELETE_FAILED_INTERNAL_ERROR` | Some custom ROMs print this even when the uninstall worked. Check with `adb shell pm list packages app.eyeshine`: no output means it's gone |

## Releases

See the error table in [Releasing](releasing.md#when-a-release-fails).
