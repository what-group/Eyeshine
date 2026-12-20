# How the app works

The screens, the rules behind every flag, what has been tested and what the app can't find. Kotlin paths are relative to `app/src/main/java/app/eyeshine/`, and `res/` and `assets/` are under `app/src/main/`. To build the app, see [Setup](setup.md).

## Screens

There are no steps and no room types. One live room record is kept for up to 12 hours, so closing the app loses nothing. Every check runs on its own, in any order.

| Screen | What it does | Code |
|---|---|---|
| Splash and welcome | The logo animation (`res/raw/lottie_splash.json`), three points, then the full terms of use (`ui/welcome/TermsGate.kt`), which must be accepted before anything else works. Raising `Prefs.TERMS_VERSION` asks everyone again | `ui/welcome/` |
| Check tab | **Scan** runs Wi-Fi, Bluetooth LE and the room's Wi-Fi (mDNS, WS-Discovery/ONVIF, SSDP, then the camera-port check) for about 25 s. Results are grouped as **Look here** and **Worth a look**. Two or more results of one sort, such as lens shines, share a card that opens (`ui/shared/FindingGroups.kt`). **Is it in this room?** compares signals inside and just outside the door. **More checks** lists the other checks with their status, and **Share report** and **Start over** close the room | `ui/scan/`, `ui/room/RoomViewModel.kt` |
| Camera tab | Picks **Lens** (torch blinks, lens glints get a ring) or **Night** (infrared points in the dark) from the light sensor, and goes back to Lens if the camera finds the room lit. One chip switches by hand. **Look closer** first asks which of the 14 hiding places the room has (the ones the AI boxed are ticked), then walks through those, zoomed in. **PRO** opens the camera controls; the speaker button mutes reading aloud | `ui/camera/`, `vision/` |
| Power cut | Starts listening at once. Switch one thing off at the wall and it listens again by itself. If a signal went quiet, switch the thing back on: only a signal that comes back is flagged. Naming the thing is optional. A magnetic reading as it switches off catches wired cameras | `ui/tools/UnplugTool.kt`, `ui/tools/MagnetTool.kt` |
| What’s inside? | Move the phone over an object; it beeps faster near batteries, magnets and motors | `ui/tools/MagnetTool.kt` |
| Look around, paper tube, found a camera | A drawn room with 14 places to check by hand, the paper-tube trick with the torch, and what to do and who to call (112, 181, 1930) | `ui/tools/PlacesTool.kt`, `ui/tools/TubeSheet.kt`, `ui/help/FoundScreen.kt` |
| Report | A PDF in the app’s own look, previewed before sharing: when and where, what to look at with photos and times, the checks, help numbers and the room. Addresses and signal numbers come last, for the police | `report/PdfReport.kt`, `ui/shared/ReportPreview.kt` |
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

The app turns with the phone. Sensor readings are turned to match the screen (`sensors/ScreenRotation.kt`), so camera marks stay on the right spot, and nothing restarts when the phone is turned.

| Extra | Needs | Without it |
|---|---|---|
| Pro camera controls | Camera2 manual sensor (FULL/LEVEL_3) for long exposures and hand-set ISO and shutter; noise reduction mode OFF | Night check uses auto-exposure at the slowest frame rate; PRO offers brightness, focus and zoom where the camera has them |
| Gyroscope map | Gyroscope + rotation vector | No direction map; close-look angles are timed instead of measured |
| Compass | Magnetometer | Magnetic scan and magnetic unplug check are skipped, and the summary says why |
| Telephoto lens | A rear lens ≥ 1.8× the main camera's focal length | Close looks use 2× digital zoom (or none) |
| Strong vibration | Vibrator with amplitude control | Simple buzz |
| Evidence photos | The camera can run preview + analysis + still capture together | Only the small crop of each mark |

On a phone with a multi-camera, the close look reads which physical lens is active
(`LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID`) and labels the zoom "optical" or "digital".

### Camera controls: Auto, and by hand

Each camera check sets the camera up the best way the phone allows (`vision/CameraControls.kt`,
`CapturePlan.of`), so the same code does the right thing on any phone:

- **Lens check:** auto-exposure meters the room with the torch off, waits until it has settled
  (not a fixed delay), then locks so the blinking can't make it swing. If the picture stays washed
  out with the torch off (locked while the phone faced something dark, then turned to a lit room),
  it meters and locks again.
- **Night check:** a 1/10 s exposure at ISO 3200 where ISO and shutter can be set by hand (back
  camera); elsewhere auto-exposure at the slowest frame rate the camera offers, so it can expose
  longer. Where the lens can be focused by hand, focus is fixed at about 1.5 m: autofocus finds
  nothing in the dark, and from there the depth of field reaches the far wall.

**PRO** on the camera picture opens a chip for each control the camera has, and a curved dial for
the one picked (drag sideways; one tick and buzz per step; TalkBack can set it too). **A** hands a
control back to Auto, and **All** resets them all. A Galaxy A14 5G gets brightness (±2 EV), focus
and zoom; ISO and shutter appear only with manual sensor control, aperture only on the few phones
with more than one. Every change clears the points being followed, so a jump in brightness can't
look like a glint. Tapping the picture away from the AI boxes focuses there.

The room's light level comes from the exposure the camera reports (`CaptureResult` exposure time,
ISO and aperture, as EV at ISO 100) plus how bright the picture came out, so it reads the same with
auto-exposure, exposure set by hand, and any lens. Phones that report no exposure fall back to the
picture's brightness.

### Phones that hide their back camera

Some Android builds, often custom ones, number the back camera 20 or higher and leave it off the list apps get, so it looks as if the phone has only a front camera. The camera still opens when asked for by number. When no back camera is listed, `vision/HiddenCameras.kt` looks through the numbers, picks the one with a light, and adds it to what CameraX knows. It uses a CameraX class meant for the library itself, so check it when you update CameraX.

## Fixed rules decide what to flag

`rules/RulesEngine.kt` makes every decision. The language model only words the explanation.

| Rule | Flag ("look closer") when | Otherwise |
|---|---|---|
| Wi-Fi hotspot | Camera-like SSID **or** camera-maker MAC prefix, **and** signal ≥ −60 dBm | Weak or loose match → "worth a look" note |
| Bluetooth | Camera-like name, camera-maker company ID (e.g. Hikvision 0x0E25) or MAC prefix, and max RSSI ≥ −70 dBm | Note |
| Wi-Fi or Bluetooth chip | A cheap-camera chip maker (Espressif, Tuya, Beken, Bilian, HiSilicon, Ingenic) **and** signal ≥ −55 dBm. A hidden Wi-Fi name is noted too | Further away → note |
| Room Wi-Fi | ONVIF ProbeMatch, video mDNS service (`_rtsp._tcp`, …), HomeKit camera category, camera-like SSDP/mDNS name, an RTSP reply on 554/8554, or a camera-like web page title on 80/8080/8000 | Listed only |
| Step out | Signal inside minus signal just outside the door ≥ 8 dB, or gone outside → in this room; ≤ 3 dB → probably outside | In between → not sure |
| Infrared | The room is dark: below EV 2 (lit rooms measured EV 4–6.8), or, with a fixed long exposure, a picture averaging ≤ 110. Small bright point, in view ≥ 1.2 s in ≥ 60 % of frames | Lit room → "Too bright for night mode" and nothing marked; picked automatically → back to the lens check |
| Lens | Bright in ≥ 3 torch-on cycles, dark in ≥ ⅔ of torch-off checks, phone moved ≥ 1.5°. "Dark" is read at the spot: it lost more than 30 (of 255) of its torch-on brightness | Light sources (still bright with the torch off, even if no longer a neat point) are dropped. Washed-out and too-busy torch-off frames don't count |
| Close look | Same lens rule; the mark is labelled with the spot being checked. Only the places ticked for this room. An angle counts after 3 s held steady, and the next one only after the phone turns ≥ 8° | — |
| Power cut | A device seen before (Wi-Fi ≥ −80 dBm) is missing from a *fresh* second scan, **and** is back in a third one after the thing is switched on again | Gone but not checked, or not back → "worth a look" note. Nothing gone → note, with its caveat |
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

`vision/SpotDetector.kt` runs an 11 MB D-FINE-S model (`assets/models/hiding_spots.onnx`,
trained on Objects365, from `onnx-community/dfine_s_obj365-ONNX`, the 8-bit export of
`ustc-community/dfine-small-obj365`, Apache 2.0) with ONNX Runtime on the CPU.
`vision/SpotWatcher.kt` turns a camera frame upright into a 416×416 picture, runs the model on its
own thread, never more than about three times a second, and steadies the boxes. Each box is named
after a place in the close look, and tapping it starts the close look there. The boxes never make a
finding.

The same model also knows cameras in plain sight, and things that have one: cameras, security
cameras, laptops, phones and tablets (`cameras` in `hiding_spots.json`, named in
`R.array.cameras_short`). They get an `alarm` box, come before any place, and are named above the
picture. The box goes around the whole laptop or phone, not its lens. A close-up that shows only the
lens isn't recognised, because the model needs to see the object.

So a lit room doesn't bury the picture, the overlay is grouped (`vision/SpotGroups.kt`): boxes of
one place that mostly cover each other merge, each place gets one short label with how many the
model sees ("Lamp ×5", from `R.array.spots_short`), and at most 4 places with 3 boxes each are drawn,
the most confident first; a label that would sit on another moves down or is left out. Each kind of place has its own
color (`vision/GroupColors.kt`), which it keeps while it's on screen. The thin
rings for bright points show only points still being weighed (seen over a couple of torch blinks
and not ruled out as a light, or for a few frames at night), at most 5.

`assets/models/hiding_spots.json` maps the model's classes to 12 of the 14 places: clocks, chargers,
sockets and extension boards, TVs, lamps, AC and fans, mirrors, picture frames, plants and
decorations, hangers, shelves, and Wi-Fi routers. Objects365 has no class for smoke detectors or for
holes in a wall, so those two are still found by eye. A model trained on them only needs a new
`.onnx` file with the same inputs and outputs, and a new map.

The weights are published under Apache 2.0, but the Objects365 pictures they were trained on have
their own terms, which some sites list as research-only. Check that before charging for the app, or
train on pictures you have the rights to. Ultralytics' YOLO models are AGPL, which doesn't fit this
app's Apache 2.0 licence.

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

The rules decide every flag. A language model only words the explanation, and every answer passes `explain/Guardrail.kt`, which rejects "safe", "clear", "no cameras", "nothing to worry about" and the Hindi equivalents. It can only read English and Hindi, so the model is asked to write in one of those (`explain/AppLanguage.kt`), and an answer in any other script is rejected. A rejected or failed answer falls back to the fixed sentence.

Every kind of result is explained soon after it appears. Results from the camera wait until the camera closes, so the two don't compete for the phone. If no model is set up, the Check tab offers it under the results.

Settings → **Smart explanations** offers:

1. **Gemini Nano**, built into some phones, through ML Kit's Prompt API (`com.google.mlkit:genai-prompt` 1.0.0, `explain/NanoExplainer.kt`). It is off until the person says they are 18 or older and turns it on. ML Kit's start-up provider is removed from the manifest, so ML Kit doesn't start, or send Google anything, before that.
2. **A downloaded model**, for phones set to English, run by LiteRT-LM on the GPU, then the CPU. The app picks one for the phone (`explain/ModelCatalog.kt`) and downloads it from Hugging Face with progress, resume and a SHA-256 check (`explain/ModelDownloader.kt`):
   - Qwen3 0.6B, 4-bit, 343 MB, for phones under 7 GB of RAM
   - Qwen3 1.7B, 4-bit, 977 MB, for phones with 7 GB or more

   Both are Apache 2.0 and need no account. Phones need a 64-bit CPU and 6 GB of RAM (Android reports 5 GB or more), checked before the download is offered (`DeviceCapabilities.languageModelCapable`). With Qwen3 0.6B loaded the app holds about 1.5 GB. On a 4 GB Galaxy A14 5G, which reports 3.6 GB, Android closed the app for memory at 1.1 GB while it was on screen: a low-memory kill, which no crash handler sees. A phone that fails the check gets plain sentences and no download button, and a model it downloaded before is only offered for removal.
3. **Fixed sentences** everywhere else, and on phones set to Hindi without Gemini Nano: on a Redmi Note 8 Pro, Qwen3 0.6B took about 12 s in English but ran out of time in Hindi.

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

- **Results aren't uploaded.** There is no account and no Eyeshine server. Photos, results, the location stamp and the PDF stay on the phone until the user shares them.
- **GitHub.** The app checks the releases API for a new version once a day (Settings → Updates turns this off). Links to GitHub open in the browser.
- **Google.** Only if the person turns on Gemini Nano. It runs on the phone, through ML Kit and Android's AICore, and Google [says](https://developers.google.com/ml-kit/terms) the input and output aren't sent to its servers. ML Kit does [send Google usage data](https://developers.google.com/ml-kit/android-data-disclosure): phone maker and model, Android version, app name and version, language, speed, input and output size, errors and an ID for the installation.
- **Hugging Face.** The Qwen3 model is downloaded from huggingface.co only when the user taps **Download**. After that it runs without the internet.
- **The phone's own services.** Location comes from Android, and read aloud uses the voice engine set on the phone. If it has none, as on some phones without Google’s apps, the app says so and links to one, and it opens the setup of a voice that isn’t ready yet (`ui/shared/VoiceDialog.kt`). A voice the person installed works without picking it in the phone’s settings first (`explain/Speaker.kt`). Either can go online, depending on the phone and its settings.
- **Updates.** Release builds download a newer `eyeshine-vX.Y.Z-arm64.apk` on Wi-Fi, check it against the SHA-256 GitHub publishes, and install it with `PackageInstaller` when the user leaves the app (`update/`). Android asks once; after that Eyeshine is its own installer and later updates go through without a prompt. Debug builds are signed with a different key, so they never update themselves: Settings opens the release page instead.
- **Local network.** It sends multicast discovery queries (mDNS, WS-Discovery, SSDP) and then the camera-port check above, only to devices that announced themselves. It never sweeps the network, but whoever runs the Wi-Fi could notice these messages.
- **Data stays on the phone.** The room record lives in a private database, and backup and device transfer are off (`data_extraction_rules.xml`). **Start over** deletes the results, photos and PDF. A room older than 12 hours is deleted the next time the app opens. PDFs leave only when the user shares them.
- **Crash reports.** A crash is saved on the phone (`report/CrashLog.kt`). On the next start the app shows it and offers **Copy** and **Post on GitHub**, which opens a prefilled issue form (`.github/ISSUE_TEMPLATE/crash.yml`). It holds the app version, phone model, Android version and the error trace, and nothing else. Nothing is sent unless the user posts it.
- **Refusing a permission never stops a check.** Each one is asked only when a check needs it.
- **Microphone.** Only the listening check uses it, after the user taps **Start listening**.
  Sound is analysed in memory in blocks of 4096 samples (about 85 ms) and dropped; nothing is
  recorded or saved (`sensors/UltrasoundListener.kt`).

## What's verified, and what still needs real hardware

- **On a Redmi Note 8 Pro (Android 16), 20 December 2026:** the terms page, the scan, both camera checks on the back camera with the torch, the front camera, the hiding-place boxes in a real room, Power cut up to the result, the report, landscape, and the Qwen3 0.6B download with its explanations in English were run on the phone, and the 10 device tests pass there. The vision model takes about 0.37 s a picture. The lens and night checks haven't been tried on a real hidden camera yet. Gemini Nano, the step-out test and switching a thing back on in Power cut haven't been run on a phone.
- **On a Galaxy A14 5G (4 GB, Android 14), 20 December 2026:** with Qwen3 0.6B downloaded, Android closed the app for memory while it was on screen (`adb shell dumpsys activity exit-info app.eyeshine`: reason LOW_MEMORY, importance 100, 1.1 GB; it held 1.6 GB with the model loaded). With the 6 GB check, Smart explanations shows plain sentences with no download button, **Try an explanation** gives the fixed sentence without loading a model, a model downloaded before can be removed, and What this phone can do shows the AI off.
- **The camera checks in a bright café, on the same Galaxy A14 5G, 20 December 2026** (lamps and big
  windows, EV 4–6.8). Before: night mode, switched on by the light sensor (which faces the person,
  not the room), marked 142 lamps, window frames and reflections in about 40 s, because
  auto-exposure held the picture at 100–109 and the "too bright" test needed over 110. The lens
  check marked a lamp bulb and laptop keys; in a logged case a spot read 253 with the torch on and
  254 with it off, but counted as gone because it no longer passed as a neat point. Exposure had
  also locked while the phone faced the table, washing the room out. After: night mode made no
  marks and said "too bright" on 555 of 578
  frames, and when it had switched on by itself it handed back to the lens check in 1.6 s; the lens
  check made no marks and dropped 112 lights as still bright with the torch off. The 15 device
  tests pass on the phone, and PRO showed brightness, focus and zoom there.
- **On the Redmi Note 8 Pro (6 GB, Android 16), same café, 20 December 2026:** the 15 device tests
  pass; Smart explanations offers the Qwen3 0.6B download (the phone reports 5.9 GB). Every camera
  is FULL with manual sensor control, so PRO offers brightness (−4 to +2 EV), ISO and shutter; the
  lens check runs on the hidden back camera 21. Night mode, switched on by the light sensor, said
  "too bright" and handed back to the lens check, which put rings on no lamp. With the grouped
  overlay, five lamps read "Lamp ×5" once, beside "TV" and "AC or fan", where six full-length lamp
  labels had piled up before.

Verified:

- **Unit tests:** 127 JVM tests cover the rules engine, the unplug diff, the magnetic rules
  (change, wobble, turned phone, re-calibration, no gyroscope), the close-look guide and its list
  of places, the mDNS codec, the WS-Discovery and SSDP parsers, the guardrail (both languages), the
  scan budget, geometry, coverage, which model a phone's memory allows, light levels from the
  exposure, the camera controls each phone gets, and how the hiding-spot boxes are grouped.
- **Device tests:** 12 of the 16 instrumented tests run OpenCV and the IR/lens rules on synthetic frames:
  - a steady point is marked,
  - flicker and lamps are not,
  - nothing is marked while the lights are on, by the picture or by auto-exposure's settings,
  - a dark room is still checked when auto-exposure runs out,
  - a torch-only glint is marked while the phone turns, in the dark and in a lit room,
  - a light that stays on with the torch off is not, even when it dims slightly and stops standing out,
  - a washed-out picture marks nothing and asks to meter again.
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
