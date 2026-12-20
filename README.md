<p align="center">
  <img src="docs/design/logo.svg" width="128" height="128" alt="Eyeshine logo: a half-lidded eye with a glint in its pupil, on orange">
</p>

<h1 align="center">Eyeshine</h1>

<p align="center">
  <strong>Check any room for hidden cameras, using only your phone.</strong><br>
  Hotel and hostel rooms, PGs, washrooms, trial and changing rooms, anywhere.<br>
  The checks run on your phone, and no account is needed. <a href="docs/app.md#privacy">What goes online</a>.
</p>

<p align="center">
  <a href="https://github.com/what-group/Eyeshine/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/what-group/Eyeshine/ci.yml?branch=main&label=CI&logo=githubactions&logoColor=white" alt="CI status"></a>
  <a href="https://github.com/what-group/Eyeshine/releases/latest"><img src="https://img.shields.io/github/v/release/what-group/Eyeshine?label=release&color=F05A0A" alt="Latest release"></a>
  <img src="https://img.shields.io/badge/Android-12%2B-3DDC84?logo=android&logoColor=white" alt="Android 12 or newer">
  <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin and Jetpack Compose">
  <a href="LICENSE"><img src="https://img.shields.io/github/license/what-group/Eyeshine?color=C77DFF" alt="Apache 2.0 license"></a>
</p>

<p align="center">
  <a href="https://github.com/what-group/Eyeshine/releases/latest"><strong>Download the APK</strong></a> ·
  <a href="docs/app.md">How it works</a> ·
  <a href="docs/setup.md">Build it</a>
</p>

## What it checks

- **Scan:** Wi-Fi and Bluetooth devices that look like cameras, cameras on the Wi-Fi you joined (ONVIF, RTSP, camera web pages), and cheap camera chips right next to you
- **Is it in this room?** Step outside for a moment and Eyeshine compares the signals
- **Trackers and microphones:** AirTags, SmartTags, Tiles and other Bluetooth tags (flagged when they're away from their owner), wireless microphones and voice recorders, and smart speakers on the Wi-Fi
- **Camera:** lens shine with the torch, and night-vision lights in the dark, picked for you from the light sensor. A small on-phone AI boxes the places cameras are often hidden, and tapping one starts the close look there
- **Power cut and What’s inside?** See what goes quiet when you switch something off, and find batteries or motors hidden inside objects
- **Hidden tones:** the microphone listens for steady sounds too high to hear, which some tracking beacons and gadgets give off. Nothing is recorded
- **Report:** a PDF to share with the police or a helpline, previewed first

It never says a room is safe. It shows you where to look.

## Why "Eyeshine"

Eyeshine is the glow you see when light hits an animal's eyes in the dark. A hidden camera's lens shines back at a light the same way, and that's one of the signs the app looks for.

## Quick start

Needs [mise](https://mise.jdx.dev) and a phone on Android 12 or newer with USB debugging on.

```bash
mise trust && mise install
mise run app:sdk
mise run app:install
```

`mise run app:test` runs the unit tests and `mise tasks` lists the rest.

## Docs

| Guide | What's in it |
|---|---|
| [Setup](docs/setup.md) | Installing the tools, every task, running on a phone, the language model, pinned versions |
| [Android Studio](docs/android-studio.md) | Opening the project in Studio, the emulator, editor settings |
| [Releasing](docs/releasing.md) | CI, the release key and its passwords, the GitHub secrets, cutting a release |
| [Troubleshooting](docs/troubleshooting.md) | Common build, install and device errors |
| [How the app works](docs/app.md) | The screens, the rules behind every flag, the language model, privacy, known limits |

## Report a problem

In the app, open **Settings → Report a problem**, or tap **Post on GitHub** after a crash. It opens a [prefilled issue](https://github.com/what-group/Eyeshine/issues/new/choose) with the app version and phone model, never your location, photos or results.

## Made by

[What Group](https://github.com/what-group).

## License

[Apache License 2.0](LICENSE), © 2026 What Group. See [NOTICE](NOTICE) for attribution.
