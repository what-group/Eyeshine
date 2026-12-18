# Review

Checked with `hyperframes check` (0 errors), `hyperframes snapshot --review`, close frames on every fix, and a sheet of the finished render every 2 s, transitions included. The narration matched the script when transcribed with ElevenLabs Scribe. The render measures −14.8 LUFS integrated and −1.1 dBTP. The sound was measured, not heard.

Rules taken from earlier sessions:
- From the zerule film: no text over text or images, clean handoffs instead of crossfades, no captions of the narration, contrast checked, a background that changes with the story, and every second checked.
- From the deck and VoxShield: no headline full stops, no middle dots, no dashes, no forced threes, no "no X, no Y", no staccato fragments, nothing crammed together, no numbers that aren't needed, and no dark-grid template.

Creative calls:
- From Qwen-SVG (arXiv:2612.15631): the room's parts became separate, animatable elements (charger body, socket, second hand, LED), the wordmark is traced from real glyph outlines, and the room tone and clock ticks are made in code. The paper's own models and its cosine audio format weren't used.
- The film is one room at night, lit by a torch mask, because eyeshine is the reflection the product looks for. The room and the product diagrams are hand-written SVG with named parts, after Qwen-SVG, replacing the isometric kit.
- The news is shown on a phone in the dark, from real mobile-width captures of Telangana Today, Asianet and EFF.
- The app screens are concept screens; there is no app yet.

Fixed during review:
- The pauses between paragraphs were cut at the midpoint of ElevenLabs' word timings, which are often 0.2 s off, so most cuts clipped the end or start of a word (−11 to −35 dB at the cut). `tools/voice.mjs` now cuts only at the longest measured silence between a paragraph's last word and the next one's first (around −83 dB), and each piece was checked by transcription.
- The narration was re-voiced as one take with four lines rewritten: "Next, switch off the lights", "they hide in ordinary things, like a clock, a mirror or a smoke detector", "It walks you through checking the room properly, step by step" and "It won't tell you the room is safe, because no app honestly can". The music was regenerated to the new length.
- The room and diagrams were redrawn in one flat system (flat fills, one hard shade per object, flat contact shadows, a 10 px grid, right-angle callouts in one column) instead of gradients on everything.
- Motion follows the animation principles: anticipation on the switch, the phones and the plug; arcs on the torch and the charger; squash on the charger's landing; follow-through on the cable and the clock's second hand; a tube-light flicker as secondary action; the shell sliding off as staging.
- Lights off snapped to dark in 0.12 s with no prompt; it is now a prompt, the switch, a 1.2 s fade with the lux reading in step, and a visible scan.
- The news pages were shorter than the phone screen and left black below them; they are now 2,600 px tall crops that fill the screen while they scroll.
- The torch read as a white spotlight; the beam is now a warm, dim tint.
- The apps dots and a place label arrived while a phone was still sliding over them.
- A class name clash pushed the summary's by-hand row to the top of the phone.
- "6,000+" ran past the frame, and the found scene circled the wrong spot on the lifted charger.
- Lines on screen too briefly to read were cut down to their key terms.

Known and accepted:
- The phones scene is the darkest stretch; the older phones sit at low contrast on purpose so the newest one leads.
