import { execFileSync } from "node:child_process"
import { createHash } from "node:crypto"
import { existsSync, mkdirSync, readFileSync, writeFileSync } from "node:fs"
import { join } from "node:path"

import { ensureVoice, json, root, words } from "./eleven.mjs"

const script = JSON.parse(readFileSync(join(root, "script.json"), "utf8"))
const raw = join(root, ".tts")
const out = join(root, "assets/voice")
mkdirSync(raw, { recursive: true })
mkdirSync(out, { recursive: true })

const round = (value) => Math.round(value * 100) / 100
const seconds = (file) => Number(execFileSync("ffprobe", ["-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", file]).toString().trim())
const text = script.segments.map((segment) => segment.text).join("\n\n")

async function take(voice, settings, body, name) {
  const id = await ensureVoice(voice)
  const key = createHash("sha1").update([script.model, id, JSON.stringify(settings), body].join("\u0000")).digest("hex").slice(0, 12)
  const mp3 = join(raw, `${name}.mp3`)
  const meta = join(raw, `${name}.json`)
  if (existsSync(meta) && JSON.parse(readFileSync(meta, "utf8")).key === key && existsSync(mp3)) return JSON.parse(readFileSync(meta, "utf8")).words
  const result = await json(`/text-to-speech/${id}/with-timestamps?output_format=mp3_44100_128`, { method: "POST", body: JSON.stringify({ text: body, model_id: script.model, voice_settings: settings, apply_text_normalization: "auto" }) })
  writeFileSync(mp3, Buffer.from(result.audio_base64, "base64"))
  const list = words(result.alignment ?? result.normalized_alignment)
  writeFileSync(meta, JSON.stringify({ key, words: list }, null, 2))
  console.log(`spoke ${name}`)
  return list
}

const spoken = await take(script.voice, script.voice.settings, text, "narration")
const PAUSE = { hook: 0.3, cases: 0.3, spots: 0.4, apps: 0.9, reveal: 0.4, phones: 0.9, radio: 0.9, dark: 0.3, lens: 0.3, unplug: 0.5, summary: 0.6, found: 1.0 }
const file = join(out, "narration.wav")
const clean = join(raw, "narration.wav")
execFileSync("ffmpeg", ["-y", "-loglevel", "error", "-i", join(raw, "narration.mp3"), "-af", "highpass=f=70,acompressor=threshold=-20dB:ratio=2.5:attack=8:release=120,loudnorm=I=-16:TP=-1.5", "-ar", "48000", "-ac", "1", clean])

let index = 0
const parts = script.segments.map(({ id, text: line }) => {
  const count = line.split(/\s+/).filter(Boolean).length
  const list = spoken.slice(index, index + count)
  index += count
  return { id, list }
})
if (index !== spoken.length) throw new Error(`script has ${index} words but the take has ${spoken.length}`)

const total = seconds(clean)
const quiet = []
const log = execFileSync("sh", ["-c", `ffmpeg -i "${clean}" -af silencedetect=n=-40dB:d=0.06 -f null - 2>&1`], { encoding: "utf8" })
for (const match of log.matchAll(/silence_start: ([\d.]+)[\s\S]*?silence_end: ([\d.]+)/g)) quiet.push([Number(match[1]), Number(match[2])])
const cuts = parts.map((part, i) => {
  if (i + 1 >= parts.length) return total
  const after = part.list.at(-1).start
  const before = parts[i + 1].list[0].start + 0.1
  const gap = quiet.filter(([a, b]) => (a + b) / 2 > after && (a + b) / 2 < before).sort((x, y) => y[1] - y[0] - (x[1] - x[0]))[0]
  return gap ? (gap[0] + gap[1]) / 2 : null
})
for (const [i, cut] of cuts.entries()) if (cut === null) console.log(`no silence after ${parts[i].id}, keeping it joined`)
const segments = {}
const pieces = []
let shift = 0
let from = 0
parts.forEach(({ id, list }, i) => {
  segments[id] = { start: round(list[0].start + shift), end: round(list.at(-1).end + shift), words: list.map((word) => ({ text: word.text, start: round(word.start + shift), end: round(word.end + shift) })) }
  if (cuts[i] === null) return
  const pause = i + 1 < parts.length ? PAUSE[id] ?? 0 : 0
  pieces.push({ from, to: cuts[i], pause })
  from = cuts[i]
  shift += pause
})
const filter = pieces.map(({ from, to, pause }, i) => `[0]atrim=${from.toFixed(3)}:${to.toFixed(3)},asetpts=N/SR/TB,afade=t=in:d=0.015,afade=t=out:st=${Math.max(0, to - from - 0.015).toFixed(3)}:d=0.015,apad=pad_dur=${pause}[p${i}]`).join(";")
execFileSync("ffmpeg", ["-y", "-loglevel", "error", "-i", clean, "-filter_complex", `${filter};${pieces.map((_, i) => `[p${i}]`).join("")}concat=n=${pieces.length}:v=0:a=1[out]`, "-map", "[out]", "-ar", "48000", "-ac", "1", file])
writeFileSync(join(root, "voice.json"), JSON.stringify({ duration: round(seconds(file)), segments }, null, 2) + "\n")
for (const [id, { start, end }] of Object.entries(segments)) console.log(`${id.padEnd(8)} ${start.toFixed(2)} → ${end.toFixed(2)}`)

const sample = script.segments.slice(0, 2).map((segment) => segment.text).join("\n\n")
for (const voice of script.alternatives ?? []) {
  const name = `sample-${voice.name.toLowerCase().replace(/\W+/g, "-")}`
  await take(voice, script.voice.settings, sample, name)
  execFileSync("cp", [join(raw, `${name}.mp3`), join(root, "renders", `${name}.mp3`)])
}
