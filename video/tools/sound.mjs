import { execFileSync } from "node:child_process"
import { existsSync, mkdirSync, writeFileSync } from "node:fs"
import { join } from "node:path"

import { root, save } from "./eleven.mjs"
import { DURATION, MUSIC, MUSIC_START } from "./score.mjs"

const music = join(root, "assets/music")
const sfx = join(root, "assets/sfx")
mkdirSync(music, { recursive: true })
mkdirSync(sfx, { recursive: true })

const EFFECTS = {
  tick: ["A single very soft, quiet digital UI tick, dry, no reverb", 0.5],
  pop: ["A soft muted pop, like a small badge landing on a page, warm and dry", 0.5],
  glint: ["A tiny bright glass glint shimmer, delicate and very short, dry", 0.8],
  "whoosh-a": ["A soft paper whoosh, a sheet swept quickly through the air, short", 0.7],
  "whoosh-b": ["A quick airy swish of a camera whip pan, smooth and quiet", 0.7],
  switch: ["A wall light switch clicking off in a quiet room", 0.5],
  torch: ["A small plastic click of a phone flashlight turning on", 0.5],
  unplug: ["A phone charger being pulled out of a wall socket, short plastic scrape and click", 0.8],
  riser: ["A soft cinematic reverse swell rising into one gentle low impact", 2.6],
}

const seconds = (file) => Number(execFileSync("ffprobe", ["-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", file]).toString().trim())

const score = join(music, "score.mp3")
if (!existsSync(score)) {
  let from = MUSIC_START
  const chunks = MUSIC.map(({ until, styles, text }) => {
    const chunk = { text, duration_ms: Math.round((until - from) * 1000), positive_styles: styles, negative_styles: ["vocals", "singing", "loud drums", "aggressive", "distortion", "cheesy"], context_adherence: "high" }
    from = until
    return chunk
  })
  await save("/music?output_format=mp3_44100_192", { model_id: "music_v2_5", composition_plan: { chunks } }, score)
  console.log(`music ${seconds(score).toFixed(1)}s`)
}

const ffmpeg = (args) => execFileSync("ffmpeg", ["-y", "-loglevel", "error", ...args])
const room = join(sfx, "room.wav")
ffmpeg(["-f", "lavfi", "-i", `anoisesrc=color=brown:amplitude=0.6:seed=7:duration=${DURATION + 1}`, "-af", "highpass=f=45,lowpass=f=420,volume='if(lt(t,6.6),1,if(lt(t,8.4),1-(t-6.6)/1.8*0.65,0.35))':eval=frame,loudnorm=I=-38:TP=-9", "-ar", "48000", "-ac", "1", room])
const tick = join(sfx, "clock.wav")
ffmpeg(["-f", "lavfi", "-i", "anoisesrc=color=white:amplitude=0.8:seed=3:duration=0.035", "-af", "bandpass=f=3200:width_type=h:w=1800,afade=t=out:st=0.004:d=0.03,apad=pad_dur=0.1,volume=0.9", "-ar", "48000", "-ac", "1", tick])

const lengths = {}
for (const [name, [text, duration]] of Object.entries(EFFECTS)) {
  const file = join(sfx, `${name}.mp3`)
  if (!existsSync(file)) {
    const raw = join(sfx, `${name}.raw.mp3`)
    await save("/sound-generation?output_format=mp3_44100_128", { text, model_id: "eleven_text_to_sound_v3", duration_seconds: duration, prompt_influence: 0.7 }, raw)
    execFileSync("ffmpeg", ["-y", "-loglevel", "error", "-i", raw, "-af", "silenceremove=start_periods=1:start_threshold=-50dB,loudnorm=I=-18:TP=-1.5", "-ar", "44100", file])
    execFileSync("rm", [raw])
    console.log(`sfx ${name}`)
  }
  lengths[name] = Math.round(seconds(file) * 100) / 100
}
lengths.room = Math.round(seconds(room) * 100) / 100
lengths.clock = Math.round(seconds(tick) * 100) / 100
writeFileSync(join(sfx, "lengths.json"), JSON.stringify(lengths, null, 2) + "\n")
