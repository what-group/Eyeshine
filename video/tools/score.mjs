import { execFileSync } from "node:child_process"
import { readFileSync, writeFileSync } from "node:fs"
import { join } from "node:path"
import { fileURLToPath } from "node:url"

import { root } from "./eleven.mjs"
import { AT, CABLE_END, MOVED } from "../art/scene.mjs"

const voice = JSON.parse(readFileSync(join(root, "voice.json"), "utf8"))
const anchors = AT
const LEAD = 0.3
const HOLD = 3.6
const round = (value) => Math.round(value * 100) / 100
const ids = Object.keys(voice.segments)

export const STARTS = Object.fromEntries(ids.map((id, index) => [id, index ? round(voice.segments[id].start - LEAD) : 0]))
export const DURATION = round(voice.segments.end.end + HOLD)
const SCENES = ids.map((id, index) => ({ id, start: STARTS[id], duration: round((STARTS[ids[index + 1]] ?? DURATION) - STARTS[id]) }))

const words = ids.flatMap((id) => voice.segments[id].words.map((word) => ({ ...word, id })))
const clean = (text) => text.toLowerCase().replace(/[^a-z0-9'-]/g, "")
const word = (id, text) => {
  const found = voice.segments[id].words.find((item) => clean(item.text) === text)
  if (!found) throw new Error(`no word ${text} in ${id}`)
  return found.start
}

export const MUSIC_START = STARTS.cases
export const MUSIC = [
  { until: STARTS.reveal, styles: ["documentary underscore", "curious", "soft felt piano", "muted pizzicato strings", "light clock-tick percussion", "warm sub bass", "104 bpm"], text: "[Intro]\nA curious, slightly uneasy documentary underscore. Felt piano motif, plucked strings, a ticking pulse." },
  { until: STARTS.found, styles: ["documentary underscore", "warm", "hopeful", "felt piano", "plucked strings", "soft kick and shaker groove", "104 bpm"], text: "[Main]\nThe groove opens up and gets warmer and more confident, steady under a talking narrator, never busy." },
  { until: DURATION + 0.5, styles: ["documentary underscore", "warm", "resolving", "felt piano", "104 bpm"], text: "[Outro]\nDrops back to the piano motif and ends on a warm, held chord." },
]

const SFX = [
  ...[0, 1, 2, 3, 4, 5, 6].map((second) => ["clock", second, 0.12]),
  ["whoosh-b", word("hook", "camera") - 0.1, 0.35],
  ["glint", word("hook", "charger") + 0.05, 0.55],
  ["whoosh-a", STARTS.cases + 0.05, 0.35],
  ["pop", word("cases", "ten"), 0.45],
  ["pop", word("cases", "thousand"), 0.45],
  ["whoosh-b", word("cases", "hyderabad") - 0.2, 0.35],
  ["tick", word("spots", "clock"), 0.35], ["tick", word("spots", "mirror"), 0.35], ["tick", word("spots", "smoke"), 0.35],
  ["pop", word("spots", "missed"), 0.45],
  ["whoosh-a", STARTS.apps + 0.05, 0.35],
  ["whoosh-b", word("apps", "exactly") - 0.2, 0.35],
  ["pop", word("apps", "one"), 0.5],
  ["glint", STARTS.reveal + 0.25, 0.5],
  ["tick", word("reveal", "walks"), 0.3],
  ["whoosh-a", STARTS.phones + 0.1, 0.35],
  ["pop", word("phones", "nine"), 0.45],
  ["tick", word("phones", "camera"), 0.3], ["tick", word("phones", "gyroscope"), 0.3], ["tick", word("phones", "chip"), 0.3],
  ["whoosh-b", STARTS.radio + 0.05, 0.35],
  ["tick", word("radio", "cheap"), 0.3], ["tick", word("radio", "wi-fi"), 0.3], ["tick", word("radio", "hotspot"), 0.3],
  ["pop", word("radio", "flags"), 0.5],
  ["switch", word("dark", "off"), 0.65],
  ["pop", word("dark", "infrared"), 0.45],
  ["torch", word("lens", "torch") + 0.15, 0.6],
  ["glint", word("lens", "glints"), 0.6],
  ["switch", STARTS.unplug + 0.05, 0.5],
  ["unplug", word("unplug", "unplug"), 0.7],
  ["pop", word("unplug", "vanishes"), 0.45],
  ["whoosh-a", STARTS.summary + 0.05, 0.35],
  ["tick", word("summary", "record"), 0.3], ["tick", word("summary", "hand"), 0.3],
  ["glint", word("found", "camera"), 0.45],
  ["pop", word("found", "photo"), 0.45],
  ["pop", word("found", "call"), 0.5],
  ["riser", STARTS.end + LEAD - 2.3, 0.45],
  ["glint", STARTS.end + LEAD, 0.45],
]

const seconds = (value) => String(round(value))
const probe = (file) => Number(execFileSync("ffprobe", ["-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", file]).toString())

function html() {
  const lengths = JSON.parse(readFileSync(join(root, "assets/sfx/lengths.json"), "utf8"))
  const scenes = SCENES.map(({ id, start, duration }, index) => `      <div id="${id}" data-composition-id="${id}" data-composition-src="compositions/${id}.html" data-start="${seconds(start)}" data-duration="${seconds(duration)}" data-track-index="0" data-track-kind="graphics" data-width="1920" data-height="1080" style="z-index: ${index + 1}"></div>`)
  const music = Math.min(probe(join(root, "assets/music/score.mp3")), DURATION - MUSIC_START)
  const lanes = []
  const effects = [...SFX].sort((a, b) => a[1] - b[1]).map(([name, start, volume], index) => {
    let lane = lanes.findIndex((end) => end <= start)
    if (lane === -1) lane = lanes.push(0) - 1
    lanes[lane] = start + lengths[name]
    return `      <audio id="sfx-${String(index).padStart(2, "0")}-${name}" class="clip" src="assets/sfx/${name}.${name === "clock" ? "wav" : "mp3"}" data-start="${seconds(Math.max(0, start))}" data-duration="${seconds(lengths[name])}" data-volume="${volume}" data-track-index="${4 + lane}"></audio>`
  })
  return `<!doctype html>
<html lang="en">
  <head>
    <meta charset="UTF-8" />
    <meta name="viewport" content="width=1920, height=1080" />
    <title>Eyeshine</title>
    <script src="https://cdn.jsdelivr.net/npm/gsap@3.15.0/dist/gsap.min.js"></script>
    <link rel="stylesheet" href="assets/film.css" />
    <script>window.film = { starts: ${JSON.stringify(STARTS)}, durations: ${JSON.stringify(Object.fromEntries(SCENES.map((scene) => [scene.id, scene.duration])))}, anchors: ${JSON.stringify(anchors)}, moved: ${JSON.stringify(MOVED)}, cableEnd: ${JSON.stringify(CABLE_END)}, voice: ${JSON.stringify(voice)} }</script>
    <script src="assets/film.js"></script>
  </head>
  <body>
    <div id="root" data-composition-id="main" data-start="0" data-duration="${seconds(DURATION)}" data-width="1920" data-height="1080">
${scenes.join("\n")}
      <audio id="narration" class="clip" src="assets/voice/narration.wav" data-start="0" data-duration="${seconds(voice.duration)}" data-volume="1" data-track-index="1"></audio>
      <audio id="room-tone" class="clip" src="assets/sfx/room.wav" data-start="0" data-duration="${seconds(DURATION)}" data-volume="1" data-fade-out="2" data-track-index="2"></audio>
      <audio id="music" class="clip" src="assets/music/score.mp3" data-start="${seconds(MUSIC_START)}" data-duration="${seconds(music)}" data-volume="0.2" data-fade-in="0.3" data-fade-out="2.5" data-track-index="3"></audio>
${effects.join("\n")}
    </div>
    <script>
      window.__timelines["main"] = gsap.timeline({ paused: true });
    </script>
  </body>
</html>
`
}

function captions() {
  const stamp = (value) => {
    const ms = Math.round(value * 1000)
    const pad = (number, size = 2) => String(number).padStart(size, "0")
    return `${pad(Math.floor(ms / 3600000))}:${pad(Math.floor(ms / 60000) % 60)}:${pad(Math.floor(ms / 1000) % 60)},${pad(ms % 1000, 3)}`
  }
  const cues = []
  let group = []
  const flush = () => {
    if (group.length) cues.push({ start: group[0].start, end: group.at(-1).end, text: group.map((item) => item.text).join(" ") })
    group = []
  }
  for (const item of words) {
    if (group.length && group[0].id !== item.id) flush()
    group.push(item)
    if ((/[.,?]$/.test(item.text) && group.length >= 4) || /[.?]$/.test(item.text) || group.length >= 9) flush()
  }
  flush()
  return cues.map((cue, index) => `${index + 1}\n${stamp(cue.start)} --> ${stamp(cue.end + 0.2)}\n${cue.text.replace("one-one-two", "112").replace("Android ten", "Android 10")}\n`).join("\n")
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  writeFileSync(join(root, "index.html"), html())
  writeFileSync(join(root, "captions.srt"), captions())
  for (const { id, start, duration } of SCENES) console.log(`${id.padEnd(8)} ${start.toFixed(2).padStart(6)}  +${duration.toFixed(2)}`)
  console.log(`total ${DURATION}s`)
}
