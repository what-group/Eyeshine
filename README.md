<p align="center">
  <img src="docs/logo.svg" width="128" height="128" alt="Eyeshine logo: a glowing amber camera aperture with a white glint">
</p>

<h1 align="center">Eyeshine</h1>

<p align="center">
  <strong>Check for hidden cameras wherever you need privacy, using only your phone.</strong><br>
  Hotel and hostel rooms, PGs, washrooms, trial and changing rooms.<br>
  Runs entirely on the device: no account, no server, nothing uploaded.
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

![A phone charger with a hidden lens, next to a clock, a mirror, a power strip and a smoke detector](docs/hiding-spots.svg)

## What it checks

- **Radio check:** listens for the Wi-Fi and Bluetooth signals small cameras send out.
- **Infrared check:** with the lights off, looks for the tiny IR lights some cameras use to see in the dark.
- **Lens check:** with the torch on, looks for the glint a lens gives back.
- **Unplug test:** unplug a suspect and scan again. If a signal disappears, it was probably inside that object.

At the end you get a record of what was checked and where to still look by hand. Eyeshine never calls a room safe.

![Four steps: a charger is flagged, the phone saves a scan, the charger is unplugged, and the scan shows its signal is gone](docs/how-it-works.svg)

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
| [How the app works](docs/app.md) | The six steps, the rules behind every flag, privacy, test coverage, known limits |

## License

[Apache License 2.0](LICENSE). See [NOTICE](NOTICE) for attribution.
