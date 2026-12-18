# Eyeshine film

A 1:50 demo film for the iQOO Builders Cup, rendered with [HyperFrames](https://hyperframes.heygen.com). It happens in one hostel room at night, lit only by a torch and phone screens, and follows one charger from a news report through every Eyeshine check. The narration, music and sound effects come from ElevenLabs, the room and the product diagrams are hand-written SVG in the style of the Qwen-SVG paper, and one continuous voice take drives the picture.

## How it fits together

| Path | Contents |
| --- | --- |
| `script.json` | The narration, one paragraph per scene, the ElevenLabs voice and two alternatives |
| `voice.json` | Every word's time in the take, written by `tools/voice.mjs` |
| `tools/score.mjs` | Places the scenes, voice lines, music and sounds, writes `index.html` and `captions.srt` |
| `tools/sound.mjs` | The music plan and the sound effect prompts |
| `compositions/` | One file per scene |
| `assets/film.css`, `assets/film.js` | The deck's colours and type, and the shared motion |
| `art/scene.mjs` | The hostel room as hand-written SVG, one `g-*` group per object (switchboard, charger, clock, tube light, mirror, bed and more), plus the night glow layer and every object's position |
| `art/diagrams.mjs` | The cutaway of a charger camera and the opened-up phone, with a `g-label-*` callout per part |
| `art/wordmark.py` | Writes the EYESHINE glyph outlines from Saira Expanded ExtraBold to `assets/wordmark.json`, run with any Python that has fontTools |
| `tools/scenes.mjs` | Writes all 13 scene files, so the camera, light and focus carry across every cut |
| `assets/clips` | Phone-width captures of the Telangana Today, Asianet and EFF pages |

## Make it

Put an ElevenLabs key in `video/.env` (see `.env.example`), then from the repository root:

```bash
mise run video:voice
mise run video:sound
mise run video:render
```

`video:voice` only calls ElevenLabs again when the script or voice changes, and writes 15 s samples of the alternative voices to `renders/`. `video:sound` keeps files that already exist, so delete one to make it again. `video:preview` opens the film in the HyperFrames preview, `video:check` lints it and `video:scenes` rewrites the scene files.

The film lands in `video/renders/eyeshine.mp4`, with `captions.srt` beside it for YouTube.
