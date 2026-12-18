import { existsSync, writeFileSync } from "node:fs"
import { dirname, join } from "node:path"
import { fileURLToPath } from "node:url"

export const root = join(dirname(fileURLToPath(import.meta.url)), "..")
const API = "https://api.elevenlabs.io/v1"

if (existsSync(join(root, ".env"))) process.loadEnvFile(join(root, ".env"))

function key() {
  const value = process.env.ELEVENLABS_API_KEY
  if (!value) throw new Error("ELEVENLABS_API_KEY is not set. Add it to video/.env (see .env.example).")
  return value
}

async function request(path, init = {}) {
  const response = await fetch(`${API}${path}`, {
    ...init,
    headers: { "xi-api-key": key(), "content-type": "application/json", ...init.headers },
  })
  if (!response.ok) throw new Error(`ElevenLabs ${response.status} on ${path.split("?")[0]}: ${(await response.text()).slice(0, 300)}`)
  return response
}

export const json = async (path, init) => (await request(path, init)).json()

export async function save(path, body, file) {
  const response = await request(path, { method: "POST", body: JSON.stringify(body) })
  writeFileSync(file, Buffer.from(await response.arrayBuffer()))
}

export async function ensureVoice({ id, owner, name }) {
  if (!owner) return id
  const { voices } = await json("/voices?show_legacy=false")
  const label = `Eyeshine ${name}`
  const owned = voices.find((item) => item.voice_id === id || item.name === label || item.name.endsWith(` ${name}`))
  if (owned) return owned.voice_id
  const added = await json(`/voices/add/${owner}/${id}`, { method: "POST", body: JSON.stringify({ new_name: label }) })
  return added.voice_id
}

export function words(alignment) {
  const list = []
  let current = null
  alignment.characters.forEach((character, index) => {
    const start = alignment.character_start_times_seconds[index]
    const end = alignment.character_end_times_seconds[index]
    if (/\s/.test(character)) {
      if (current) list.push(current)
      current = null
      return
    }
    if (!current) current = { text: "", start, end }
    current.text += character
    current.end = end
  })
  if (current) list.push(current)
  return list
}
