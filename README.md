# Eyeshine

![A phone charger with a hidden lens, next to a clock, a mirror, a power strip and a smoke detector](docs/hiding-spots.svg)

Eyeshine helps you check a hotel or hostel room for hidden cameras, using only your phone. It's our entry for the iQOO Builders Cup, and for now this repo holds the pitch deck.

## The idea

Hidden cameras often sit inside ordinary things, like a phone charger or a clock. Most camera-finder apps get it wrong, so Eyeshine walks you through a short check:

- It listens for the Wi-Fi and Bluetooth signals that small cameras send out.
- With the lights off, the phone's camera looks for the tiny infrared lights some cameras use to see in the dark.
- With the torch on, it looks for the glint a lens gives back.

## The unplug test

![Four steps: a charger is flagged, the phone saves a scan, the charger is unplugged, and the scan shows its signal is gone](docs/how-it-works.svg)

If something looks suspicious, unplug it and scan again. When a signal disappears, the device was probably inside that object.

At the end you get a list of what was checked and where you should still look by hand. Eyeshine never calls a room safe.

## Build the deck

Every tool is pinned with [mise](https://mise.jdx.dev).

```bash
mise install
mise run deck:build
```

The PDF lands in `pitch-deck/build/eyeshine-pitch.pdf`. Other tasks: `deck:watch` rebuilds on save, `deck:art` redraws the drawings (needs Google Chrome), and `deck:team` redraws the team portraits.

To add an app later, give it its own folder, add its tools to `mise.toml`, and name its tasks `<folder>:<task>`.
