window.film = Object.assign(window.film || {}, {
  clock(scene) {
    const start = film.starts[scene]
    const words = Object.values(film.voice.segments).flatMap((segment) => segment.words)
    const clean = (text) => text.toLowerCase().replace(/[^a-z0-9'-]/g, "")
    return {
      word(text, after = start) {
        const found = words.find((word) => word.start >= after - 0.01 && clean(word.text) === text)
        if (!found) throw new Error(`no word ${text} after ${after}`)
        return found.start - start
      },
    }
  },
  life(tl, scene, rooms, duration) {
    const start = film.starts[scene]
    const hand = (second) => {
      const angle = ((second % 60) / 60) * Math.PI * 2
      return { x2: 3350 + Math.sin(angle) * 60, y2: 1192 - Math.cos(angle) * 60 }
    }
    rooms.forEach((room) => {
      const line = `#${room}-g-clock-second`
      tl.set(line, { attr: hand(Math.floor(start) + 17) }, 0)
      for (let second = Math.ceil(start); second < start + duration; second += 1) {
        tl.set(line, { attr: hand(second + 17.12) }, second - start)
        tl.set(line, { attr: hand(second + 17) }, second - start + 0.05)
      }
      for (let second = Math.ceil(start / 2) * 2; second < start + duration; second += 2) {
        tl.set(`#${room}-g-led`, { opacity: 1 }, second - start)
        tl.set(`#${room}-g-led`, { opacity: 0 }, second - start + 0.14)
      }
    })
  },
  lights(tl, room, on, at, duration = 1.1) {
    const rocker = `#${room}-g-rocker`
    const [from, to] = on ? [1110, 1060] : [1060, 1110]
    tl.to(rocker, { attr: { y: from + (on ? 4 : -4) }, duration: 0.08, ease: "power1.out" }, at - 0.08)
    tl.to(rocker, { attr: { y: to + (on ? -3 : 3) }, duration: 0.06, ease: "power2.in" }, at)
    tl.to(rocker, { attr: { y: to }, duration: 0.12, ease: "power2.out" }, at + 0.06)
    tl.set(`#${room}-g-switch-dot`, { opacity: on ? 1 : 0 }, at + 0.03)
    const lamp = `#${room}-g-tube-lamp`
    const glow = `#${room}-g-tube-glow`
    const dark = `#${room}-room .dark`
    if (on) {
      ;[[0.1, 1], [0.16, 0], [0.3, 1], [0.38, 0.15], [0.52, 1]].forEach(([t, level]) => {
        tl.set(glow, { opacity: 0.35 * level }, at + t)
        tl.set(lamp, { attr: { fill: level > 0.5 ? "#f6f9fb" : "#8e979e" } }, at + t)
        tl.set(dark, { opacity: 1 - level * 0.75 }, at + t)
      })
      tl.to(dark, { opacity: 0, duration: duration * 0.5, ease: "power2.out" }, at + 0.55)
    } else {
      tl.to(glow, { opacity: 0, duration: 0.25, ease: "power2.in" }, at + 0.05)
      tl.to(lamp, { attr: { fill: "#8e979e" }, duration: 0.25 }, at + 0.05)
      tl.to(dark, { opacity: 1, duration, ease: "power2.inOut" }, at + 0.05)
    }
  },
  state(tl, room, on) {
    tl.set(`#${room}-g-rocker`, { attr: { y: on ? 1060 : 1110 } }, 0)
    tl.set(`#${room}-g-switch-dot`, { opacity: on ? 1 : 0 }, 0)
    tl.set(`#${room}-g-tube-glow`, { opacity: on ? 0.35 : 0 }, 0)
    tl.set(`#${room}-g-tube-lamp`, { attr: { fill: on ? "#f4f8fb" : "#8e979e" } }, 0)
    tl.set(`#${room}-room .dark`, { opacity: on ? 0 : 1 }, 0)
  },
  glyphs(tl, svg, at, gap = 0.07) {
    const paths = svg.querySelectorAll("path")
    paths.forEach((path, index) => {
      const length = path.getTotalLength()
      tl.fromTo(path, { strokeDasharray: length, strokeDashoffset: length }, { strokeDashoffset: 0, duration: 0.6, ease: "power2.inOut" }, at + index * gap)
      tl.fromTo(path, { fillOpacity: 0 }, { fillOpacity: 1, duration: 0.35, ease: "power1.out" }, at + 0.45 + index * gap)
    })
  },
  view: ([x, y], s) => ({ x: 960 - x * s, y: 540 - y * s, scale: s }),
  shot(tl, room, keys) {
    tl.set(room, film.view(keys[0].at, keys[0].s), 0)
    keys.slice(1).forEach((key) => tl.to(room, { ...film.view(key.at, key.s), duration: key.d ?? 1.2, ease: key.ease ?? "power2.inOut" }, key.t))
  },
  light(tl, room, keys) {
    tl.set(room, { "--lx": `${keys[0].at[0]}px`, "--ly": `${keys[0].at[1]}px`, "--lr": `${keys[0].r}px` }, 0)
    keys.slice(1).forEach((key) => {
      const duration = key.d ?? 0.8
      tl.to(room, { "--lx": `${key.at[0]}px`, duration, ease: key.ease ?? "sine.inOut" }, key.t)
      tl.to(room, { "--ly": `${key.at[1]}px`, duration, ease: key.arc ?? "power1.out" }, key.t)
      tl.to(room, { "--lr": `${key.r}px`, duration, ease: "power2.inOut" }, key.t)
    })
  },
  sparkle(tl, target, at) {
    tl.fromTo(target, { opacity: 0, scale: 0.2, rotation: -45 }, { opacity: 1, scale: 1.3, rotation: 0, duration: 0.22, ease: "power2.out" }, at)
    tl.to(target, { scale: 1, duration: 0.3, ease: "back.out(2)" }, at + 0.22)
  },
  cable(room, x, y) {
    const [ex, ey] = film.cableEnd
    const fx = 2710 + x
    const fy = 1176 + y
    const el = document.getElementById(`${room}-g-cable`)
    if (el) el.setAttribute("d", `M${fx} ${fy} C${fx} ${fy + 60} ${ex + (fx > ex ? 60 : -60)} ${ey} ${ex} ${ey}`)
  },
  focus(tl, target, at, blur, duration = 0.5) {
    tl.to(target, { filter: `blur(${blur}px)`, duration, ease: "power2.inOut" }, at)
  },
  pin(element, point, view, [dx, dy] = [0, 0]) {
    const el = typeof element === "string" ? document.querySelector(element) : element
    el.style.left = `${point[0] * view.scale + view.x + dx}px`
    el.style.top = `${point[1] * view.scale + view.y + dy}px`
  },
  place(element, point, size) {
    const el = typeof element === "string" ? document.querySelector(element) : element
    el.style.left = `${point[0] - size / 2}px`
    el.style.top = `${point[1] - size / 2}px`
    el.style.width = `${size}px`
    el.style.height = `${size}px`
  },
  blurIn(tl, target, at, duration = 0.35) {
    tl.fromTo(target, { opacity: 0, filter: "blur(10px)" }, { opacity: 1, filter: "blur(0px)", duration, ease: "power2.out" }, at)
  },
  blurOut(tl, target, at, duration = 0.2) {
    tl.to(target, { opacity: 0, filter: "blur(8px)", duration, ease: "power2.in" }, at)
  },
  words(tl, target, at, gap = 0.08) {
    tl.fromTo(target, { opacity: 0, filter: "blur(6px)" }, { opacity: 1, filter: "blur(0px)", duration: 0.16, ease: "power2.out", stagger: gap }, at)
  },
  wipe(tl, target, at, duration = 0.5) {
    tl.fromTo(target, { clipPath: "inset(0% 100% 0% 0%)" }, { clipPath: "inset(0% 0% 0% 0%)", duration, ease: "power3.out" }, at)
  },
  rise(tl, target, at, from = 1100, duration = 0.8) {
    tl.fromTo(target, { y: from, rotation: 4 }, { y: 0, rotation: 0, duration, ease: "expo.out" }, at)
  },
  sink(tl, target, at, to = 1100, duration = 0.55) {
    tl.to(target, { y: -18, duration: 0.12, ease: "power1.out" }, at)
    tl.to(target, { y: to, rotation: -3, duration: duration - 0.08, ease: "power3.in" }, at + 0.12)
  },
  pop(tl, target, at) {
    tl.fromTo(target, { opacity: 0, scale: 0.6 }, { opacity: 1, scale: 1, duration: 0.4, ease: "back.out(1.8)" }, at)
  },
  show(tl, target, at, duration = 0.3) {
    tl.fromTo(target, { opacity: 0 }, { opacity: 1, duration, ease: "power1.out" }, at)
  },
  hide(tl, target, at, duration = 0.25) {
    tl.to(target, { opacity: 0, duration, ease: "power1.in" }, at)
  },
  draw(tl, path, at, duration = 0.8) {
    const length = path.getTotalLength()
    tl.fromTo(path, { strokeDasharray: length, strokeDashoffset: length }, { strokeDashoffset: 0, duration, ease: "power2.inOut" }, at)
  },
  count(tl, target, from, to, at, duration, format = (value) => String(Math.round(value))) {
    const state = { value: from }
    target.textContent = format(from)
    tl.to(state, { value: to, duration, ease: "power2.out", onUpdate: () => { target.textContent = format(state.value) } }, at)
  },
})
