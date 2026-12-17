# Eyeshine

![A phone charger with a hidden lens, next to a clock, a mirror, a power strip and a smoke detector](docs/hiding-spots.svg)

Eyeshine helps you check a hotel or hostel room for hidden cameras, using only your phone. It's our entry for the Open Innovation track of the iQOO Builders Cup (India Edition). This repo holds the Android app and the pitch deck.

## The idea

Hidden cameras often sit inside ordinary things, like a phone charger or a clock. Most camera-finder apps get it wrong, so Eyeshine walks you through a short check:

- It listens for the Wi-Fi and Bluetooth signals that small cameras send out.
- With the lights off, the phone's camera looks for the tiny infrared lights some cameras use to see in the dark.
- With the torch on, it looks for the glint a lens gives back.

## The unplug test

![Four steps: a charger is flagged, the phone saves a scan, the charger is unplugged, and the scan shows its signal is gone](docs/how-it-works.svg)

If something looks suspicious, unplug it and scan again. When a signal disappears, the device was probably inside that object.

At the end you get a list of what was checked and where you should still look by hand. Eyeshine never calls a room safe.

## Repo layout

```
app/            Android app (Kotlin, Compose)
gradle/, *.gradle.kts, gradlew   Gradle build for the app
docs/           drawings used in this README
pitch-deck/     Typst pitch deck, art scripts and built PDF
mise.toml       pinned tools and tasks for the deck
```

## Build and run the app

- **Android Studio 2025.1.4 or newer:** open the repo root and run the `app` configuration.
- **Command line:** Gradle 8.13 needs JDK 17–21. The `java` on this machine's PATH is JDK 26,
  so point `JAVA_HOME` at Android Studio's JDK first:

  ```bash
  export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"
  ./gradlew assembleDebug             # app/build/outputs/apk/debug/app-debug.apk
  ./gradlew testDebugUnitTest         # JVM tests (rules, parsers, guardrail, geometry)
  ./gradlew connectedDebugAndroidTest # OpenCV vision tests on a device or emulator
  ./gradlew assembleRelease -Peyeshine.abis=arm64-v8a   # smaller phone-only APK
  ```

The toolchain is pinned on purpose. AGP 8.13 is the newest version Android Studio 2025.1.4
can open. Every AndroidX version is the newest that still compiles against API 36: core 1.19+
and Compose 1.12+ need API 37 and AGP 9.1. The VS Code Java extension tries to "fix" Gradle
8.13 on JDK 26 by rewriting the wrapper to Gradle 9.6+, which AGP 8.x can't run on.
`.vscode/settings.json` points it at Android Studio's JDK 21 so it leaves the wrapper alone.

## The six steps

| Step | What happens | Code |
|---|---|---|
| 01 Pick the room | Hotel, hostel/PG, trial room or washroom, each with its own hiding spots and plug-in suspects | `model/RoomCatalog.kt`, `res/values/strings.xml` |
| 02 Radio check | Wi-Fi scan, Bluetooth LE scan, and mDNS + WS-Discovery (ONVIF) + SSDP on the room's Wi-Fi (~30 s) | `radio/` |
| 03 Lights off | IR check starts only once the light sensor reads ≤10 lux for 2 s. "This room can't go dark" is recorded in the summary | `ui/sweep/CameraCheck.kt` (`LightsGate`) |
| 04 Lens check | Torch blinks (400 ms on/off); points that shine only with the torch on and stay fixed in the room are marked | `vision/` |
| 05 Unplug test | Flag an object, save a scan, unplug it and wait 30–60 s, scan again, see what's gone | `rules/RulesEngine.unplug`, `ui/sweep/UnplugStep.kt` |
| 06 Summary | What ran and what didn't (and why), findings, hand-check list, PDF with time and place | `ui/sweep/SummaryStep.kt`, `report/PdfReport.kt` |

## Fixed rules decide what to flag

`rules/RulesEngine.kt` makes every decision. The language model only words the explanation.

| Rule | Flag ("look closer") when | Otherwise |
|---|---|---|
| Wi-Fi hotspot | Camera-like SSID **or** camera-maker MAC prefix, **and** signal ≥ −60 dBm | Weak or loose match → "worth a look" note |
| Bluetooth | Camera-like name, camera-maker company ID (e.g. Hikvision 0x0E25) or MAC prefix, and max RSSI ≥ −70 dBm | Note |
| Room Wi-Fi | ONVIF ProbeMatch, video mDNS service (`_rtsp._tcp`, …), HomeKit camera category, camera-like SSDP/mDNS name | Listed only |
| Infrared | Small bright point, in view ≥ 1.2 s in ≥ 60 % of frames, in the dark | — |
| Lens | Bright in ≥ 3 torch-on cycles, dark in ≥ ⅔ of torch-off checks, phone moved ≥ 1.5° | Light sources (lit with torch off) are dropped |
| Unplug | A device seen before (Wi-Fi ≥ −80 dBm) is missing from a *fresh* second scan | "Nothing disappeared" note, with its caveat |

Data behind the rules:

- `assets/camera_oui.tsv`: 218 camera-maker MAC prefixes from the IEEE registry (via
  Wireshark's `manuf`, December 2026). Regenerate it when the registry changes.
- `radio/CameraSignatures.kt`: SSID and name patterns, Bluetooth SIG company IDs and mDNS types.

Points are tracked as world directions (rotation-vector sensor), so a mark stays on the right
spot as you pan. The phone buzzes when you point back at one, and coverage is counted in 10°
slices.

## Language model

On phones with about 6 GB RAM and a 64-bit CPU, LiteRT-LM (`litertlm-android` 0.20.1) runs a
`.litertlm` model on the GPU, falling back to the CPU. It explains each finding in the phone's
language. Every answer passes `explain/Guardrail.kt`, which rejects "safe", "clear", "no
cameras", "nothing to worry about" and the Hindi equivalents. A rejected or failed answer falls
back to the fixed sentence. A unit test also checks that every fixed sentence, in English and
Hindi, passes the same guardrail.

The app never downloads anything. Add a model in either of two ways:

- **Language model → Import a .litertlm model** (copies it into private storage).
- `adb push model.litertlm /sdcard/Android/data/app.eyeshine/files/models/`

Pick a multilingual model if explanations should come out in Hindi or other Indian languages.

## Privacy

- **No servers.** The app never contacts a server. `INTERNET` is only there because Android
  requires it for any socket, including the local multicast discovery sockets.
- **No port scans or connections.** It sends multicast discovery queries (mDNS, WS-Discovery,
  SSDP) and reads the replies. It never port-scans and never connects to devices.
- **Data stays on the phone.** Sweeps live in a private Room database. Backup and
  device-transfer are disabled (`data_extraction_rules.xml`). PDFs leave only when the user
  shares them.
- **Refusing a permission never stops a sweep.** The summary lists which checks didn't run and
  why.

## What's verified, and what still needs real hardware

Verified:

- **Unit tests:** 36 JVM tests cover the rules engine, the unplug diff, the mDNS codec, the
  WS-Discovery and SSDP parsers, the guardrail (both languages), the scan budget, geometry and
  coverage.
- **Device tests:** 6 instrumented tests run OpenCV and the IR/lens rules on synthetic frames:
  - a steady point is marked,
  - flicker and lamps are not,
  - a torch-only glint is marked while the phone turns,
  - a light that stays on with the torch off is not.
- **Emulator walkthrough (API 36):** the full flow from first run to PDF. The real Wi-Fi scan
  found the emulator's access point, and the real mDNS browse found its `_adb._tcp` service.
  The PDF record was saved.

Still needs a real phone:

- Bluetooth results (the emulator has no Bluetooth devices).
- Torch blinking and the lens check (the emulator has no torch).
- IR sensitivity in a dark room.
- The language model (the emulator has 2 GB RAM).

Thresholds such as −60 dBm, 10 lux, 1.2 s and blob sizes are reasoned defaults that need tuning
against real cameras.

## Known limits

The app can't find:

- wired cameras without infrared LEDs,
- cameras on a network you haven't joined,
- 940 nm "no-glow" infrared.

Main-camera IR-cut filters also weaken infrared, so the IR check offers the front camera, which
often sees infrared better.

Other gaps in the current build:

- **Android 17 local network permission:** the app targets API 36, so on Android 17 it runs
  under the implicit `ACCESS_LOCAL_NETWORK` grant. It still declares the permission, requests it
  on API 37+, and reports EPERM failures as "permission refused".
- **NPU:** not used yet. The deck's NPU path needs SoC-specific model builds; the app uses GPU,
  then CPU.
- **Hindi:** covers the safety-critical text (limits, findings, summary, what to do if a camera
  is found) and needs a native-speaker review. Other text falls back to English.

## App code layout

```
app/src/main/java/app/eyeshine/
  model/       data types, room catalog
  radio/       Wi-Fi + BLE scanners, scan budget, OUI table, signatures
  radio/lan/   mDNS codec, WS-Discovery, SSDP, LAN discovery
  rules/       the rules engine
  vision/      OpenCV detector, IR/lens engine, CameraX rig, geometry
  sensors/     light, motion, orientation, coverage map, haptics, location
  explain/     fixed sentences, LiteRT-LM, guardrail, text-to-speech
  report/      PDF record
  data/        Room database, repository, preferences
  ui/          Compose screens (onboarding, home, six sweep steps, help, model)
```

## Build the deck

Every tool is pinned with [mise](https://mise.jdx.dev).

```bash
mise install
mise run deck:build
```

The PDF lands in `pitch-deck/build/eyeshine-pitch.pdf`. Other tasks: `deck:watch` rebuilds on save, `deck:art` redraws the drawings (needs Google Chrome), and `deck:team` redraws the team portraits.
