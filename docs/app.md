# How the app works

The screens, the rules behind every flag, what has been tested and what the app can't find. Kotlin paths are relative to `app/src/main/java/app/eyeshine/`, and `res/` and `assets/` are under `app/src/main/`. To build the app, see [Setup](setup.md).

## Screens

There are no steps and no room types. One live room record is kept for up to 12 hours, so closing the app loses nothing. Every check runs on its own, in any order.

| Screen | What it does | Code |
|---|---|---|
| Splash and welcome | The logo animation (`res/raw/lottie_splash.json`), three points, and the terms of use, which must be accepted once | `ui/welcome/` |
| Check tab | **Scan** runs Wi-Fi, Bluetooth LE and the room's Wi-Fi (mDNS, WS-Discovery/ONVIF, SSDP, then the camera-port check) for about 25 s. Results are grouped as **Look here** and **Worth a look**. **Is it in this room?** compares signals inside and just outside the door. **More checks** lists the other checks with their status, and **Share report** and **Start over** close the room | `ui/scan/`, `ui/room/RoomViewModel.kt` |
| Camera tab | Picks **Lens** (torch blinks, lens glints get a ring) or **Night** (infrared points in the dark) from the light sensor. One chip switches by hand. Close look walks through the common hiding places, zoomed in | `ui/camera/`, `vision/` |
| Power cut | Listen, switch an object off at the wall, listen again. A magnetic reading as it switches off catches wired cameras | `ui/tools/UnplugTool.kt`, `ui/tools/MagnetTool.kt` |
| What’s inside? | Move the phone over an object; it beeps faster near batteries, magnets and motors | `ui/tools/MagnetTool.kt` |
| Look around, paper tube, found a camera | A drawn room with 14 places to check by hand, the paper-tube trick with the torch, and what to do and who to call (112, 181, 1930) | `ui/tools/PlacesTool.kt`, `ui/tools/TubeSheet.kt`, `ui/help/FoundScreen.kt` |
| Report | A PDF with the time and place, previewed in the app before sharing | `report/PdfReport.kt`, `ui/shared/ReportPreview.kt` |
| Settings | Sound and feel, appearance, smart explanations, what this phone can do, permissions, limits, report a problem, terms, about | `ui/settings/` |

The design system is Compose Unstyled (behaviour and accessibility) with shadcn's neutral tokens (`ui/theme/Theme.kt`). Animations are our own Lottie files in `res/raw/`, recoloured from the theme at runtime, and shown as a still frame when the phone's animations are off.

## Supported phones

Eyeshine needs **Android 12 (API 31) or newer**. In Google's October 2026 figures, that covers 77.8% of active Android devices:

| Minimum | Share of active devices that can install it |
|---|---|
| Android 10 (API 29) | 94.0% |
| Android 11 (API 30) | 88.3% |
| **Android 12 (API 31)** | **77.8%** |
| Android 13 (API 33) | 68.2% |
| Android 14 (API 34) | 56.4% |

Source: Android Studio distribution data for devices that reached the Play Store in a seven-day window, as reported by [heise](https://www.heise.de/en/news/Android-version-distribution-in-October-2026-Android-16-leads-11504842.html) and [Android Authority](https://www.androidauthority.com/android-distribution-numbers-october-2026-3729798/).

Android 12 is where the platform gives the checks what they rely on:

- **Bluetooth scans** have their own "Nearby devices" permission and don't need location. Android 10 and 11 tie them to location, so a user who refuses location loses the Bluetooth check too.
- **The fused location provider** and current-location requests, for the time and place in the PDF record.
- **The vibrator manager** and the chip details (`SOC_MODEL`, media performance class) behind **What this phone can do**.

Supporting Android 10 and 11 would mean a second, weaker path for these checks, tested on hardware the team doesn't have. Dropping them keeps every promise the app makes true on every phone that can install it. Raise the minimum again with a `minor` release while the app is 0.x (see [Releasing](releasing.md#which-version-to-bump)).

## Old and new phones

The same APK runs on any Android 12+ phone. `capability/DeviceCapabilities.kt` checks the
phone each time the app starts, and every extra switches itself on or off. **What this phone
can do** (on the home screen) lists each one as On or Off:

| Extra | Needs | Without it |
|---|---|---|
| Pro camera controls | Camera2 manual sensor (FULL/LEVEL_3) for long exposures; noise reduction mode OFF | IR check uses normal exposure |
| Gyroscope map | Gyroscope + rotation vector | No direction map; close-look angles are timed instead of measured |
| Compass | Magnetometer | Magnetic scan and magnetic unplug check are skipped, and the summary says why |
| Telephoto lens | A rear lens ≥ 1.8× the main camera's focal length | Close looks use 2× digital zoom (or none) |
| Strong vibration | Vibrator with amplitude control | Simple buzz |
| Evidence photos | The camera can run preview + analysis + still capture together | Only the small crop of each mark |

On a phone with a multi-camera, the close look reads which physical lens is active
(`LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID`) and labels the zoom "optical" or "digital".

## Fixed rules decide what to flag

`rules/RulesEngine.kt` makes every decision. The language model only words the explanation.

| Rule | Flag ("look closer") when | Otherwise |
|---|---|---|
| Wi-Fi hotspot | Camera-like SSID **or** camera-maker MAC prefix, **and** signal ≥ −60 dBm | Weak or loose match → "worth a look" note |
| Bluetooth | Camera-like name, camera-maker company ID (e.g. Hikvision 0x0E25) or MAC prefix, and max RSSI ≥ −70 dBm | Note |
| Wi-Fi or Bluetooth chip | A cheap-camera chip maker (Espressif, Tuya, Beken, Bilian, HiSilicon, Ingenic) **and** signal ≥ −55 dBm. A hidden Wi-Fi name is noted too | Further away → note |
| Room Wi-Fi | ONVIF ProbeMatch, video mDNS service (`_rtsp._tcp`, …), HomeKit camera category, camera-like SSDP/mDNS name, an RTSP reply on 554/8554, or a camera-like web page title on 80/8080/8000 | Listed only |
| Step out | Signal inside minus signal just outside the door ≥ 8 dB, or gone outside → in this room; ≤ 3 dB → probably outside | In between → not sure |
| Infrared | Small bright point, in view ≥ 1.2 s in ≥ 60 % of frames, in the dark | — |
| Lens | Bright in ≥ 3 torch-on cycles, dark in ≥ ⅔ of torch-off checks, phone moved ≥ 1.5° | Light sources (lit with torch off) are dropped |
| Close look | Same lens rule; the mark is labelled with the spot being checked. An angle counts after 3 s held steady, and the next one only after the phone turns ≥ 8° | — |
| Unplug | A device seen before (Wi-Fi ≥ −80 dBm) is missing from a *fresh* second scan | "Nothing disappeared" note, with its caveat |
| Magnetic unplug | Field next to the object changes ≥ 2 µT (vector, gyroscope phones) or ≥ 3 µT (strength only) when switched off, phone turned < 2° and tilted < 3°, **and** the user said nothing was connected | Change on an object in use (clock, lamp) → note. Phone moved → not compared |
| Magnetic scan | — (metal and magnets move the reading too) | Change ≥ 20 µT from the open-air reading → "worth a look" note; 8–20 µT shown as "some change" |
| Tracker | A Bluetooth location tag that is away from its owner, or doesn't say (Tile, Chipolo, Pebblebee, iTAG), with max RSSI ≥ −70 dBm | Near its owner, weaker, or AirPods (always "away" when paired with Android) → note |
| Microphone | A wireless microphone or voice-recorder name (DJI Mic, RØDE Wireless GO, Hollyland Lark, "recorder"…) with max RSSI ≥ −70 dBm. A camera match wins over a microphone match | Smart speakers by Bluetooth name, or on the room Wi-Fi by name/model or `_amzn-wplay._tcp` → note |
| Hidden tones | — (plenty of electronics whine this high) | A narrow peak 17–21.5 kHz, ≥ 18 dB above the band's median, in ≥ 60 % of blocks for ≥ 2 s → note |

Data behind the rules:

- `assets/camera_oui.tsv`: 218 camera-maker prefixes plus 439 prefixes of chip makers used in
  cheap cameras and smart plugs, from the IEEE registry via Wireshark's vendor table
  (December 2026). Regenerate the chip rows with `tshark -G manuf`. Realtek is left out on
  purpose: its chips are in most laptops and routers.
- `radio/lan/PortProbe.kt`: the camera-port check. It runs only on devices that announced
  themselves during discovery (at most 24), sends one RTSP `OPTIONS` to 554 and 8554 and one
  `GET /` to 80, 8080 and 8000, with a 300 ms connect timeout.
- `radio/CameraSignatures.kt`: SSID and name patterns, Bluetooth SIG company IDs and mDNS types.
- `radio/TrackerSignatures.kt`: location-tag advertisements, following the IETF DULT accessory
  draft and the open-source AirGuard detector (seemoo-lab, Apache 2.0). Apple Find My is
  manufacturer data 0x004C type 0x12 (length 0x19 once away from the owner; status bits 4–5 say
  AirTag, other Find My tag or AirPods); Google Find My Device is service data 0xFEAA frame
  0x40/0x41; Samsung SmartTag is service data 0xFD5A; DULT is 0xFCB2; Tile 0xFEED, Chipolo
  0xFE33, Pebblebee 0xFA25.
- `radio/MicSignatures.kt`: wireless-microphone, recorder and smart-speaker names. A phone only
  notices a microphone that sends something out; one that only records sends nothing.

### Hiding spots in the lens check

`vision/SpotDetector.kt` runs a 3.7 MB YOLOX-Nano model (`assets/models/hiding_spots.onnx`,
COCO-trained, Megvii's release 0.1.1rc0, Apache 2.0) through OpenCV's DNN module, which the
app already ships, so the only cost is the model file. `vision/SpotWatcher.kt` turns a camera
frame upright into a 416×416 picture about three times a second, runs the model on its own
thread and steadies the boxes. Each box is named after a place in the close look, and tapping
it starts the close look there. The boxes never make a finding.

COCO only knows 4 of the 14 places: clocks, TVs, plants and decorations (vases, teddy bears),
and books for shelves. `assets/models/hiding_spots.json` maps the model's classes to places, so
a model trained on all 14 (smoke detectors, chargers, sockets, vents…) only needs a new
`.onnx` file and a new map: train YOLOX-Nano on the custom classes and export it with the
YOLOX repository's `tools/export_onnx.py`. Ultralytics' YOLO models are AGPL, which doesn't fit
this app's Apache 2.0 licence.

Points are tracked as world directions (rotation-vector sensor), so a mark stays on the right
spot as you pan. The phone buzzes when you point back at one, and coverage is counted in 10°
slices.

Every new mark also gets a full-resolution photo when the camera can take one. For the lens
check the torch is held on for the photo, so the glint shows. Each finding card has
**Open photo**, and the PDF includes a scaled-down copy.

## Magnetic checks

A wired camera has no radio, and without infrared LEDs nothing glows, but it still uses power.
Current makes a magnetic field, and every phone compass can measure it within a few
centimetres (`sensors/Magnetometer.kt`).

- **Magnetic unplug check** (step 05, before unplugging): the phone rests against the object
  and stays still. It reads the field for 3 s, beeps twice for the user to switch the object off
  at the wall, then reads again. The phone's turn is measured with the gyroscope-only game
  rotation vector, because the compass-based one would read a changing field as a turn. If
  Android re-calibrates the compass between the readings (its estimate of the phone's own
  magnetism moves), the raw readings are compared instead.
- **Magnetic scan** (step 05, second tab): a 2 s reading in open air, then the phone moves over
  an object. The beeping speeds up as the reading moves away from the open-air value.

Feedback is sound, not vibration: the vibration motor holds a magnet that would disturb the
readings. A battery, speaker, motor, steel screw or metal shelf also moves the reading, so the
magnetic scan only ever adds "worth a look" notes.

## Language model

The rules decide every flag. A language model only words the explanation, in the phone's language, and every answer passes `explain/Guardrail.kt`, which rejects "safe", "clear", "no cameras", "nothing to worry about" and the Hindi equivalents. A rejected or failed answer falls back to the fixed sentence.

Settings → **Smart explanations** offers, in this order:

1. **Gemini Nano**, built into supported phones, through ML Kit's Prompt API (`com.google.mlkit:genai-prompt` 1.0.0, `explain/NanoExplainer.kt`). Android downloads and updates it.
2. **A downloaded model**, run by LiteRT-LM on the GPU, then the CPU. The app picks one for the phone (`explain/ModelCatalog.kt`) and downloads it from Hugging Face with progress, resume and a SHA-256 check (`explain/ModelDownloader.kt`):
   - Qwen3 0.6B, 4-bit, 343 MB, for phones under 7 GB of RAM
   - Qwen3 1.7B, 4-bit, 977 MB, for phones with 7 GB or more

   Both are Apache 2.0 and need no account. Phones need a 64-bit CPU and about 3.5 GB of RAM.
3. **Fixed sentences** everywhere else.

Some phones' GPU drivers crash in native code while the model loads, which closes the whole
app with no Java exception to catch. `explain/LlmExplainer.kt` writes the backend it's loading
on to disk first (`Prefs.llmLoading`, a synchronous write); if that mark is still there at the
next load, the app died there, so that backend is skipped until the app is updated. Settings
says so and offers **Try the AI again**. When both backends have crashed, scans stop asking for
explanations, so a scan can't take the app down again. The download belongs to
`ModelDownloader`, not the screen: a second tap can't start a second download into the same
file, **Cancel** closes the connection at once (even after leaving the screen), and a file left
complete but unchecked is checked instead of re-requested.

## Privacy

- **Nothing is uploaded.** No account, no analytics. The app goes online to check GitHub's releases API for a new version once a day (Settings → Updates), when the user taps **Download** for the AI model (huggingface.co), and when they open a GitHub link in the browser.
- **Updates.** Release builds download a newer `eyeshine-vX.Y.Z-arm64.apk` on Wi-Fi, check it against the SHA-256 GitHub publishes, and install it with `PackageInstaller` when the user leaves the app (`update/`). Android asks once; after that Eyeshine is its own installer and later updates go through without a prompt. Debug builds are signed with a different key, so they never update themselves: Settings opens the release page instead.
- **Local network.** It sends multicast discovery queries (mDNS, WS-Discovery, SSDP) and then the camera-port check above, only to devices that announced themselves. It never sweeps the network.
- **Data stays on the phone.** The room record lives in a private database, and backup and device transfer are off (`data_extraction_rules.xml`). **Start over** deletes the results, photos and PDF. PDFs leave only when the user shares them.
- **Crash reports.** A crash is saved on the phone (`report/CrashLog.kt`). On the next start the app shows it and offers **Copy** and **Post on GitHub**, which opens a prefilled issue form (`.github/ISSUE_TEMPLATE/crash.yml`). It holds the app version, phone model, Android version and the error trace, and nothing else. Nothing is sent unless the user posts it.
- **Refusing a permission never stops a check.** Each one is asked only when a check needs it.
- **Microphone.** Only the listening check uses it, after the user taps **Start listening**.
  Sound is analysed in memory in blocks of 4096 samples (about 85 ms) and dropped; nothing is
  recorded or saved (`sensors/UltrasoundListener.kt`).

## What's verified, and what still needs real hardware

- **Redesign on a Redmi Note 8 Pro (Android 16):** the splash, Check tab, scan, camera tab,
  settings, light and dark themes and Share report were run on the phone. Its ROM lets apps open
  only the front camera, so the camera tab switches to it and says so. The step-out test, the
  unplug and magnet flows, the model download and Gemini Nano still need a run on a phone that
  supports them.

Verified:

- **Unit tests:** 52 JVM tests cover the rules engine, the unplug diff, the magnetic rules
  (change, wobble, turned phone, re-calibration, no gyroscope), the close-look guide, the mDNS
  codec, the WS-Discovery and SSDP parsers, the guardrail (both languages), the scan budget,
  geometry and coverage.
- **Device tests:** 6 instrumented tests run OpenCV and the IR/lens rules on synthetic frames:
  - a steady point is marked,
  - flicker and lamps are not,
  - a torch-only glint is marked while the phone turns,
  - a light that stays on with the torch off is not.
- **Emulator walkthrough (API 36):** the full flow from first run to PDF. The real Wi-Fi scan
  found the emulator's access point, and the real mDNS browse found its `_adb._tcp` service.
  The PDF record was saved.

- **Emulator run of 0.2.0 (API 36):** "What this phone can do" switched each extra on or off
  by itself (compass on, telephoto off, noise reduction off available, 1.2 MP photos), and the
  IR check ran with the new camera setup. With the emulator's magnetic field moved by hand,
  the magnetic scan read +31.3 µT ("strong reading"). The lens step fell back to the tube trick
  on a phone without a torch. The magnetic unplug check is covered by the unit tests above; its
  emulator run wasn't finished.

Still needs a real phone:

- Bluetooth results (the emulator has no Bluetooth devices).
- Torch blinking, the lens check and the close look (the emulator has no torch).
- Whether the zoom switches to the telephoto lens, and the evidence photo taken with the torch on.
- IR sensitivity in a dark room.
- Magnetic readings next to real chargers, clocks and hidden cameras.
- The language model (the emulator has 2 GB RAM).

Thresholds such as −60 dBm, 10 lux, 1.2 s, blob sizes and the magnetic 2 µT / 8 µT / 20 µT
are reasoned defaults that need tuning against real cameras.

## Known limits

The app can't find:

- wired cameras without infrared LEDs, if the lens check doesn't see the lens and the magnetic
  checks miss them (a camera on a separate power supply, or one buried in a metal object),
- cameras on a network you haven't joined,
- 940 nm "no-glow" infrared,
- bugs that use a SIM card, GPS trackers that report over the mobile network, and recorders
  that only store sound: a phone has no way to sense them,
- tones above what the phone's microphone hears. Many phones filter above about 20 kHz.

Main-camera IR-cut filters also weaken infrared, so the IR check offers the front camera, which
often sees infrared better.

Other gaps in the current build:

- **Android 17 local network permission:** the app targets API 36, so on Android 17 it runs
  under the implicit `ACCESS_LOCAL_NETWORK` grant. It still declares the permission, requests it
  on API 37+, and reports EPERM failures as "permission refused".
- **NPU:** not used yet. Using the NPU needs SoC-specific model builds; the app uses GPU,
  then CPU.
- **Hindi:** covers the safety-critical text (limits, findings, summary, what to do if a camera
  is found) and needs a native-speaker review. Other text falls back to English.

## App code layout

```
app/src/main/java/app/eyeshine/
  model/       data types, places to check
  radio/       Wi-Fi + BLE scanners, scan budget, OUI table, signatures
  radio/lan/   mDNS codec, WS-Discovery, SSDP, LAN discovery, camera-port check
  rules/       the rules engine
  vision/      OpenCV detector, IR/lens engine, CameraX rig, geometry, close-look guide
  sensors/     light, motion, orientation, compass, coverage map, haptics, beeps, torch, location
  explain/     fixed sentences, Gemini Nano, LiteRT-LM, model download, guardrail, text-to-speech
  report/      PDF record, crash log, GitHub issue links
  data/        Room database, repository, preferences
  ui/          Compose screens: welcome, check, camera, tools, settings, shared views, theme and components
```
