# Eyeshine

![A phone charger with a hidden lens, next to a clock, a mirror, a power strip and a smoke detector](docs/hiding-spots.svg)

Eyeshine helps you check a hotel or hostel room for hidden cameras, using only your phone. It runs entirely on the device: no account, no server, nothing uploaded.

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
