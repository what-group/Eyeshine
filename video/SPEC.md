# Spec

GOAL: in under two minutes a judge believes hidden cameras are a real problem, follows Eyeshine's four checks on one charger, knows it runs on almost any Android phone and does more on better ones, and remembers that it never calls a room safe.
OUTPUT: HyperFrames, 1920 x 1080, 30 fps, 110.1 s.
TIME: one continuous narration take is the clock. `tools/voice.mjs` cuts it at its breaths and adds short pauses; scenes start 0.3 s before their paragraph and time every move to words through `film.clock(scene).word()`.

LOOK: a front-on hostel room in hand-written SVG (`art/scene.mjs`), named the way Qwen-SVG names parts: `g-switchboard`, `g-charger`, `g-clock`, `g-tube`, `g-mirror` and so on, shared shapes as `r-*` reused with `<use>`, flat fills with one hard shade per object from a single top light, flat contact shadows, a partly transparent mirror highlight, corner radii of 6, 10, 16 and 20, coordinates on a 10 px grid. Night is a darkness layer `rgba(6,9,18,.9)` over the lit room with a warm, dim torch hole that the timeline moves; the window and moonlight sit above it. Ground `#07090d`. Yellow `#ecb71c` only for the lens glint, rings, the app and one number per beat. Type: Saira Expanded 800 for numbers, the wordmark is drawn from its glyph outlines, Saira 500 for labels, 28 px minimum.

DIAGRAMS: a cutaway of a charger camera (pinhole lens, camera board, Wi-Fi chip, microSD card, working USB port) whose shell fades to reveal the board, and a phone whose back opens on a better camera, a gyroscope and an AI chip. Each callout arrives on its own word.

LIGHTS: the app asks before each step that needs it. Lights off is a prompt, the switch's rocker and red dot flipping, the tube light and the room fading over 1.2 s on power2.inOut while lux falls 212 to 3 in step, then Dark enough, then a scan line across the finder before the infrared point is marked. The lights come back the same way before the unplug test.

PARTS AS CODE, after Qwen-SVG (arXiv:2612.15631), where every element has its own meaning and its own animation: the charger body is its own layer and lifts 89 px off its socket on expo.out instead of crossfading; the clock's second hand is an SVG line that ticks once a second on the film's clock; the smoke detector's LED switches on for 0.14 s every 2 s, a hard on/off rather than a fade; the wordmark is drawn from the font's glyph outlines, traced and then filled. The room tone and the clock ticks in the cold open are generated in code with ffmpeg.

DEPTH: phones sit in the foreground with deep shadows, and focus racks between phone and room (0 to 8 px blur). The room's camera pushes and pans on power2.inOut, 0.9 to 1.6 s, and drifts slowly while a shot holds.

TEXT RULES: on screen only names, numbers, places, dates and key terms, never the narrated sentence. No full stops on display lines, no middle dots, no dashes, straight quotes, no step numbers. Every swap hands off cleanly: the old element is gone before the new one arrives in that place.

SOUND: narration, ElevenLabs Raju. Documentary underscore from 7.1 s. Whooshes on phone and camera moves, ticks when the light lands, the switch, torch and plug on their actions, a glint on each lens.

BANNED: copying a channel's look, paper and letter tiles, the dark grid with mono telemetry labels, glow and particles, text over text, elements touching, captions of the narration, three identical cards.

QA: every 2 s of the render, plus 0.3, 3.6, 13.6, 24, 34.3, 42.9, 53.5, 62.6, 70.7, 78.5, 85.9, 93.6, 100.3 and 109.8 s.
