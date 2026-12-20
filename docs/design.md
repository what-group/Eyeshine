# Design

How Eyeshine should look, move and talk: the logo, colors, type, the eye, every component and the main screens. It brings the app in line with the website. Kotlin paths are relative to `app/src/main/java/app/eyeshine/`, and `res/` is under `app/src/main/`.

**Status:** built in 1.1.0. The tones and palettes are in `ui/theme/Theme.kt`, the fonts in `ui/theme/Type.kt`, the eye in `ui/components/Eye.kt` and the room in `ui/tools/RoomThings.kt`.

| | | |
|---|---|---|
| ![Home](design/screens/scan.png) | ![Listening](design/screens/listen.png) | ![Camera](design/screens/camera.png) |
| ![Power cut](design/screens/unplug.png) | ![Look around](design/screens/places.png) | ![Found a camera](design/screens/found.png) |

## The idea

**The app looks back.** Someone checking a room is worried that something is watching them. Eyeshine is the friend that watches with them. So the app has eyes: they look around while it scans, follow what you point at, and close when a place is done.

Three rules follow from that:

1. **One eye leads each screen.** It shows what the app is doing. It is never just decoration.
2. **One color fills each check.** People know where they are before they read.
3. **The eyes go quiet when it gets serious.** On **Found a camera** there are no eyes and no jokes. The report has no jokes either, and its eyes only show what was checked.

## Logo

<img src="design/logo.svg" width="112" alt="Eyeshine logo: a half-lidded eye with a glint in its pupil, on orange">

A heavy-lidded eye, looking down and to the side, with a glint in the pupil. The glint is the lens shine the app looks for.

| File | Use |
|---|---|
| [`logo.svg`](design/logo.svg) | README, store listing, About screen |
| [`logo-mono.svg`](design/logo-mono.svg) | One color, such as print or a notification. It takes the color of the text around it |
| [`android/ic_launcher_background.xml`](design/android/ic_launcher_background.xml), [`foreground`](design/android/ic_launcher_foreground.xml), [`monochrome`](design/android/ic_launcher_monochrome.xml) | Adaptive icon. Same names as the files in `res/drawable/`, so they replace them directly |

- Keep clear space of a quarter of its width on every side. Don't go below 24 dp.
- The name is set in Bagel Fat One, in sentence case: **Eyeshine**. Put it to the right of the logo, with a gap of a quarter of the logo's width.
- Don't recolor it, rotate it, add a shadow, open the lid or add a second eye.

## Color

### Tones

Five tones carry the app. Each has one job, and the job never changes.

| Tone | Hex | Job | Ink on it |
|---|---|---|---|
| `alarm` | `#FF5A36` | Found a camera, marks, the logo | 5.8:1 |
| `signal` | `#8CCBFF` | Home, scanning, Wi-Fi and Bluetooth | 10.3:1 |
| `light` | `#FFCE3A` | Torch, lens shine, places to look | 12.1:1 |
| `calm` | `#FFA9C6` | Power cut | 10.0:1 |
| `leaf` | `#35C27E` | What’s inside?, privacy | 7.8:1 |

- **Text on a tone is always ink, in both themes.** White text on `alarm` is only 3:1, and worse on the rest.
- **A tone is never text color on a light surface.** Use `destructive` or `warning` below.
- One tone per screen. Others may appear in irises and in the six check tiles.
- Color never carries the meaning alone. **Look here** and **Worth a look** keep their words and icons.

### Neutrals

| `Palette` field | Light | Dark |
|---|---|---|
| `background` | `#FFFCFA` | `#120C22` |
| `foreground` | `#1A1230` | `#F3F0F6` |
| `card`, `popover` | `#FFFCFA` | `#241A3D` |
| `primary` | `#1A1230` | `#FFFCFA` |
| `primaryForeground` | `#FFFCFA` | `#1A1230` |
| `secondary`, `muted` | `#F3F0F6` | `#241A3D` |
| `secondaryForeground` | `#1A1230` | `#F3F0F6` |
| `mutedForeground` | `#5B536E` | `#B9B0CC` |
| `border` | `#1A1230` at 12% | `#FFFCFA` at 14% |
| `input` | `#857B99` | `#7B6F95` |
| `ring` | `#1A1230` | `#FFCE3A` |
| `destructive` | `#B8320F` | `#FF8A6E` |
| `destructiveForeground` | `#FFFCFA` | `#1A1230` |
| `warning` | `#8A5200` | `#FFCE3A` |
| `glow` | `#FFCE3A` | `#FFCE3A` |
| `media`, `onMedia` | `#120C22`, `#FFFCFA` | the same |

Every text pair here is at least 4.5:1, and `input` is at least 3:1 against its surface. Measure again if you change one.

Add the tones to `Palette`, with the same values in both themes:

```kotlin
val alarm = Color(0xFFFF5A36)
val signal = Color(0xFF8CCBFF)
val light = Color(0xFFFFCE3A)
val calm = Color(0xFFFFA9C6)
val leaf = Color(0xFF35C27E)
val ink = Color(0xFF1A1230)
val eyeWhite = Color(0xFFFFFCFA)
```

### Dark theme

People use this app in dark rooms, so dark is not an afterthought.

- Screens use `background`, not a full tone. The tone moves to the eye's iris, the main button and the active tab.
- **The lights-off camera check is always dark, in every theme.** Nothing brighter than text may be on screen: light from the display washes out the infrared check. Keep `DimForNight` in `ui/camera/CameraTab.kt`.

## Type

| Role | Font | Size / line | Use |
|---|---|---|---|
| `display` | Bagel Fat One | 44 / 42 sp | One headline per screen |
| `title` | Bagel Fat One | 28 / 28 sp | Sheets, cards, big buttons' numbers |
| `heading` | Bagel Fat One | 22 / 24 sp | Section titles, place names |
| `body` | Figtree Medium | 16 / 23 sp | Everything you read |
| `bodyStrong` | Figtree Bold | 16 / 22 sp | List titles |
| `label` | Figtree Bold | 17 / 22 sp | Buttons and tabs |
| `small` | Figtree Medium | 14 / 20 sp | Supporting text. Nothing is smaller except `caption` |
| `caption` | Figtree Bold | 12 / 16 sp | Check tiles and counts |
| `mono` | System monospace | 12 / 16 sp | Addresses in the report |

- Both fonts are free under the SIL Open Font License. Put them in `res/font/` and add them to `NOTICE`.
- Bagel Fat One has one weight. Never fake a bolder one, and never set more than about eight words in it.
- Display text has a letter spacing of -0.025 em. Sentence case everywhere, never all capitals.
- **Hindi:** Bagel Fat One has no Devanagari. Use Baloo 2 ExtraBold for `display`, `title` and `heading`, and Mukta for the rest. Give Hindi lines about 20% more height.

### Eyes in words

In English headlines, "oo" becomes a pair of eyes: Scan this r**oo**m, L**oo**k around, L**oo**k there.

- Headlines only, one pair per screen. Never in buttons, lists, errors or the report.
- Each eye is 0.66 em wide and sits 0.075 em below the baseline.
- TalkBack reads the plain word. Set the headline's `contentDescription` to the full text and hide the eyes.
- In other languages, put one eye beside the headline instead.

## Shape and space

- **Spacing:** 4 dp steps. Screen edges are 20 dp. Gaps inside a group are 8 dp, between groups 24 dp.
- **Everything on a screen shares the same left edge**: headline, text, buttons and lists.
- **Corners:** buttons, tabs and list pills are fully round. Cards and tiles are 22 dp. Sheets are 32 dp at the top.
- **No shadows, and no outlines around cards.** Only buttons have an edge. Blocks of color do the separating. Drawings have a thick ink outline, about 4% of their width.
- **Wide screens** (600 dp and up: landscape phones and tablets) work like a website. One bar across the top has the name, the tabs and, in the far corner, the settings. The tone becomes a panel beside the checks, buttons are as wide as their words and sit next to each other, and text stays under 640 dp. `LocalWide` and `LocalShort` in `ui/Chrome.kt` decide. Phones held upright keep full-width buttons, for thumbs.
- **Icons:** the existing `Glyph` set, with the stroke raised from 2 to 2.75 so it holds up next to the type.

## The eye

Eyes should feel like curious toys, never like real eyes. Keep them flat and clean: a plain white ball, one flat iris color, a big pupil, a clear highlight and a bright lid. No veins, no iris texture, no skin tones, and nothing that glows red in the dark.

Characters come in pairs. A single eye is the app itself, or a lens: **a camera is the only thing that watches with one eye.**

One component draws every eye in the app. It is measured on a 100 × 100 grid:

| Part | Size | Color |
|---|---|---|
| Ring | Radius 50 | `foreground`, or `ink` on a tone |
| White | Radius 42, clips everything inside | `eyeWhite` |
| Iris | Radius 27 | A tone that contrasts with the screen |
| Pupil | Radius 17 | `ink` |
| Highlight | Radius 7, at -8, -9 from the pupil's center | `eyeWhite` |
| Lid | Slides down from above; its crease is a curve from 14, 56 to 86, 56 | Same as the ring, crease in `eyeWhite` |

The iris, pupil and highlight move together, up to 12 units from the center.

```kotlin
@Composable
fun Eye(
    iris: Color,
    modifier: Modifier = Modifier,
    open: Float = 1f,
    gaze: Offset = Offset.Zero,
    ring: Color = Tokens.colors.ink,
) {
    val c = Tokens.colors
    Canvas(modifier.aspectRatio(1f).clearAndSetSemantics { }) {
        val u = size.minDimension / 100f
        val ball = Path().apply { addOval(Rect(center, 42 * u)) }
        val crease = Path().apply {
            moveTo(14 * u, 56 * u)
            relativeQuadraticTo(36 * u, 22 * u, 72 * u, 0f)
        }
        val pupil = center + gaze * (12 * u)
        drawCircle(ring, 50 * u)
        clipPath(ball) {
            drawCircle(c.eyeWhite, 43 * u)
            drawCircle(iris, 27 * u, pupil)
            drawCircle(c.ink, 17 * u, pupil)
            drawCircle(c.eyeWhite, 7 * u, pupil + Offset(-8 * u, -9 * u))
            translate(top = -92 * u * open) {
                drawRect(ring, Offset(0f, -10 * u), Size(100 * u, 104 * u))
                drawPath(crease, c.eyeWhite, style = Stroke(7 * u, cap = StrokeCap.Round))
            }
        }
    }
}
```

### What each state means

`HeroMotion` in `ui/scan/ScanTab.kt` already picks one of four states. Each maps to the eye:

| State | Eye |
|---|---|
| `IDLE` | Open. Looks around every two seconds and blinks every five |
| `SCANNING` | Open, with rings spreading from it. Follows the phone's tilt |
| `ALERT` | Wide open, pupil small, with an `alarm` ring around it |
| `DONE` | **Still open, looking to one side.** Never a tick, a smile or a closed eye |

The last one matters. A tick tells people the room is safe, and Eyeshine never says that. An open eye says "nothing seen yet, keep looking".

A closed eye has one meaning: **you have checked this place**.

## Components

These are the composables in `ui/components/Kit.kt` and `ui/Chrome.kt`.

| Component | Design |
|---|---|
| `Button` `PRIMARY` | Ink pill, 60 dp tall, full width. `big` is 80 dp, for **Scan** only. One per screen |
| `Button` `SECONDARY` | The same pill in `background`, with an `input` edge so it never melts into the page |
| `Button` `GHOST` | No fill, but the same `input` edge, so it still looks like a button |
| `Button` `DESTRUCTIVE` | Ink pill with an icon. Reserve `alarm` for the Found screen |
| `IconButton` | 48 dp circle in `background` |
| `BottomBar` | Floating ink pill, 20 dp from the edges, with **Check** and **Camera**. The current tab is a light pill inside it |
| Check tiles (`MoreChecks`) | Three columns. Each tile has its check's tone, an icon at the top and a label at the bottom. A finished check swaps its icon for a closed eye |
| `Card` | Only on `background` screens. Filled with `muted`, 22 dp corners |
| `Sheet` | `background`, 32 dp top corners, title in `title` |
| `CheckRow` (places, list view) | A 56 dp pill with the place's name and an eye at the end. Tapping closes the eye and turns the pill ink |
| `Badge` | Solid tone with ink text: `alarm` for **Look here**, `light` for **Worth a look** |
| `Progress` | Separate rounded segments, 10 dp tall, for steps. A large number for time |
| `Switch`, `TextField` | Ink when on or focused, otherwise `input` |
| `Dialog` | A `Sheet` at the bottom, near the thumb. Title in `title`, the safe choice first |

Every target is at least 48 dp.

## Screens

| Screen | Tone | What leads | Code |
|---|---|---|---|
| Home | `signal` | "Scan this room" and the big **Scan** button. The six checks sit on a light sheet below | `ui/scan/ScanTab.kt` |
| Scanning | `signal` | The eye with rings, then the seconds left as the largest thing on screen | `ui/scan/ScanTab.kt` |
| Results | `signal` | The eye's state, then **Look here** and **Worth a look**. Results of one sort share a closed card with their count, and how many are in the room | `ui/scan/ScanTab.kt` |
| Camera, lens | `light` | What was found goes on top: "Look there", then what sparkled. The camera picture sits below in a 32 dp frame, with an `alarm` ring on the shine and an `alarm` box on a camera in plain sight. Boxes of one kind of place share a tone (`light`, `signal`, `calm` or `leaf`) and a name. One button: **Look closer** | `ui/camera/` |
| Camera, lights off | Always dark | The same layout in `background`, with nothing brighter than text | `ui/camera/` |
| Power cut | `calm` | The object drawn as a character. Its eye closes when it's switched off | `ui/tools/UnplugTool.kt` |
| What’s inside? | `leaf` | One large number, with the eye widening as it rises | `ui/tools/MagnetTool.kt` |
| Look around | `light` | A drawn room with all 14 places in it. See below | `ui/tools/PlacesTool.kt` |
| Hidden tones | `signal` | The bars, one for each slice of sound too high to hear. Its tile spans the row below the other six | `ui/tools/ListenTool.kt` |
| Found a camera | `alarm` | "Found one? Do this.", three actions, then 112 as the largest button. All of it fits without scrolling. No eyes | `ui/help/FoundScreen.kt` |
| Welcome | `signal` | Three points, then the terms | `ui/welcome/` |
| Settings | `background` | Plain list. Color only in the switches | `ui/settings/` |
| Report (PDF) | White paper, `signal` on top | The app’s fonts and tones, the checks as tiles, and the room with an eye shut for each place looked at. It may be used as evidence, so no jokes, every result has its time, and addresses and signal numbers go on a last page for the police | `report/PdfReport.kt`, `report/Paper.kt` |

### Look around

The 14 places used to be a list to scroll. Now they are a room, so people go round it the way they go round the real one.

- Each place is a thing in the room, with an eye. Tap it, or tap **Looked. Next!**, and the eye shuts.
- The next place wiggles, so nobody has to hunt for it. The main button alone gets you through all 14 with one thumb.
- Below the room: how many are done, the place's name, and one line that says what to check.
- Order: ceiling and high corners first, then the walls, then beside the bed, then the floor.
- Every thing is at least 48 dp to tap. Offer a list view for TalkBack, very large text and small screens.
- Hidden places still count. If the room has no TV, shutting its eye is enough.
- At 14 of 14: "Look at you go", then "No checklist can promise a room is safe."
- Store it in the same place as today (`room.toggleManual`), so nothing changes underneath.

The numbers in the pictures above (21 seconds, 4 Wi-Fi networks, 1 marked) are examples.

## Motion

| What | How |
|---|---|
| Blink | 160 ms, every 5 s, never two eyes on the same beat |
| Gaze | Moves to its target with a spring, no bounce, about 300 ms |
| Closing an eye when you tick a place | 160 ms ease out, with a light haptic tick |
| Scanning rings | One every second, each takes 3 s to fade |
| Press | Scale to 0.96 over 150 ms |
| Sheets | 350 ms in, 250 ms out |
| Frame rate | Draw at 30 fps while nothing is being touched, and stop when off screen. People run this with the torch on, so battery matters |
| Screen change | The new tone grows from the tile you tapped, 350 ms |
| Splash | The logo's lid opens once, 600 ms in all |

- When the phone's animations are off (`rememberReducedMotion()`), eyes are open and still, rings are drawn once, and tones cross-fade.
- Nothing flashes more than three times a second. This includes the torch's reflection on screen.
- **No vibration during the magnet checks.** The motor's magnet disturbs the reading, so use sound.
- The eye, the logo and the room are drawn with Compose. There are no animation files.

## Words

Eyeshine talks like a friend who travels a lot: warm, quick, a little cheeky, and on your side.

| Do | Example |
|---|---|
| Check in, like family would | "Reached? Look around once." |
| Set it up, then turn it | "You watch it. It shouldn't return the favour." |
| Say something useful inside the joke | "Nobody looks twice at hotel art. Look twice." |
| Use words people already say | "Power cut", not "Unplug test" |
| Be honest before anyone asks | "A good start, not an answer." |

**The joke is always on the object: the clock, the charger, the hotel art. Never on the person, and never on what happened to them.**

| Don't | Why |
|---|---|
| Guilt, pressure or countdowns | People mute it, and here it would feel cruel |
| Pet names or flirting | It's the last thing this app should do |
| Teasing lines that hide the point | Someone may be scared. They need the point first |
| "Safe", "clear", "all good", "no cameras", in any language | `explain/Guardrail.kt` blocks this for the language model. The same goes for what we write |
| Any joke on Found, errors, permissions or the report | Plain words only. The report may be evidence |

One joke per screen. If a line has to choose between funny and clear, it is clear.

### Names

| Was | Now | In Hindi |
|---|---|---|
| Lens shine | Find a lens | लेंस ढूँढें |
| Night-vision lights | Lights off | लाइट बंद |
| Unplug test | Power cut | बत्ती गुल |
| Magnet check | What's inside? | अंदर क्या है? |
| Places to check | Look around | चारों ओर देखें |
| Tube trick | Paper tube | काग़ज़ की नली |

In the report, Power cut is called the **switch-off test**. The Hindi needs a read by a native speaker.

## Accessibility

- Text is at least 4.5:1, and icons, rings and controls at least 3:1. The tables above already pass.
- Layouts hold at 200% font size. Headlines wrap, and the Home tiles become two columns.
- Eyes are hidden from TalkBack. Their state is said in words: "Checked", "Listening, 21 seconds left".
- Results and the time left are live regions, as they are now.
- Right-to-left layouts mirror, except the logo and the eyes.

## Where it comes from

The website is the living version of this design: its tones are in `src/app/globals.css`, its eye in `src/components/landing/eye.tsx` and these six screens in `src/components/landing/app-screens.tsx`, with the room in `src/components/landing/room-things.tsx`. If the two disagree, fix both.
