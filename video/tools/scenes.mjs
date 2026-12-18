import { writeFileSync } from "node:fs"
import { join } from "node:path"

import { chargerDiagram, phoneDiagram } from "../art/diagrams.mjs"
import { glowSvg, roomSvg } from "../art/scene.mjs"
import { root } from "./eleven.mjs"

const EYE_APP = '<svg viewBox="-10 -10 320 188"><path d="M0 84 Q150 -70.6 300 84 Q150 238.6 0 84 Z" style="fill:none;stroke:var(--yellow);stroke-width:16;stroke-linejoin:round"/><circle cx="150" cy="84" r="40" style="fill:var(--yellow)"/><circle cx="136.6" cy="70.6" r="10" style="fill:var(--board0)"/></svg>'
const HEAD = `<div class="app-head">${EYE_APP} Eyeshine</div>`
const SWITCH = '<svg viewBox="0 0 54 54"><rect x="9" y="3" width="36" height="48" rx="6" style="fill:none;stroke:var(--yellow);stroke-width:4"/><rect x="16" y="10" width="22" height="16" rx="3" style="fill:var(--yellow)"/></svg>'
const TORCH = '<svg viewBox="0 0 54 54"><path d="M18 6 h18 l-3 14 h-12 z M21 20 h12 v28 h-12 z" style="fill:none;stroke:var(--yellow);stroke-width:4;stroke-linejoin:round"/></svg>'
const PLUG = '<svg viewBox="0 0 54 54"><rect x="12" y="20" width="30" height="26" rx="6" style="fill:none;stroke:var(--yellow);stroke-width:4"/><path d="M20 20 v-12 M34 20 v-12" style="stroke:var(--yellow);stroke-width:4"/></svg>'

const eyeMark = (id) => `<svg viewBox="-10 -10 320 188"><path id="${id}-lid" d="M0 84 Q150 -70.6 300 84 Q150 238.6 0 84 Z" style="fill:none;stroke:var(--cream);stroke-width:12;stroke-linejoin:round"/><circle id="${id}-iris" cx="150" cy="84" r="40" style="fill:var(--yellow)"/><circle cx="136.6" cy="70.6" r="10" style="fill:var(--void)"/></svg>`

import { readFileSync } from "node:fs"
const wordmark = JSON.parse(readFileSync(join(root, "assets/wordmark.json"), "utf8"))
const glyphs = (id, width) => {
  const h = wordmark.box.capHeight
  const paths = wordmark.letters.map((l) => `<path transform="translate(${l.x} 0) scale(1 -1)" d="${l.d}"/>`).join("")
  return `<svg id="${id}" class="wordmark" role="img" aria-label="Eyeshine" style="width:${width}px" viewBox="-20 ${-h - 20} ${wordmark.box.width + 40} ${h + 40}">${paths}</svg>`
}

const room = (id, extra = "") => `<div id="${id}-room" class="room">
  ${roomSvg(`${id}-`)}
  <div class="dark"></div>
  <div class="pool"></div>
  ${glowSvg(`${id}-`)}
  ${extra}
</div>`

const phone = (id, body) => `<div id="${id}-phone" class="phone"><div class="notch"></div><div class="screen">${HEAD}${body}</div></div>`

function scene(id, css, markup, script) {
  const rooms = [id, `${id}f`].filter((name) => markup.includes(`id="${name}-room"`))
  const html = `<template>
  <style>
    #root { position: absolute; inset: 0; overflow: hidden; }
${css}
  </style>
  <div id="root" data-composition-id="${id}" data-width="1920" data-height="1080" data-layout-allow-overflow data-layout-allow-overlap>
    <div class="void"></div>
${markup}
    <div class="vignette" data-layout-ignore></div>
  </div>
  <script>
    const tl = gsap.timeline({ paused: true })
    const { word } = film.clock("${id}")
    const A = film.anchors
${rooms.length ? `    film.life(tl, "${id}", ${JSON.stringify(rooms)}, film.durations.${id})\n` : ""}${script}
    window.__timelines["${id}"] = tl
  </script>
</template>
`
  writeFileSync(join(root, "compositions", `${id}.html`), html)
}

const CHARGER_AT = "[A.charger[0] + film.moved[0], A.charger[1] + film.moved[1]]"
const LENS_AT = "[A.lens[0] + film.moved[0], A.lens[1] + film.moved[1]]"
const moveCharger = (id) => `    tl.set(["#${id}-g-charger", "#${id}-g-glint-move"], { x: film.moved[0], y: film.moved[1] }, 0)\n    film.cable("${id}", film.moved[0], film.moved[1])`

scene("hook", `    #hook-hand { left: 700px; top: 80px; width: 540px; height: 1040px; }
    #hook-place { left: 160px; top: 860px; opacity: 0; }
    #hook-ring { opacity: 0; }`,
`    ${room("hook", '<div id="hook-ring" class="ring on-room"></div>')}
    <div id="hook-hand" class="hand"><img id="hook-page" class="page" src="assets/clips/telangana-today.png" alt="Telangana Today: Hidden cameras fixed on mobile charger found in women's hostel in Ameenpur" /></div>
    <div id="hook-place" class="label">Ameenpur, Telangana<small>March 2025</small></div>`,
`    film.state(tl, "hook", false)
    film.place("#hook-ring", A.charger, 240)
    film.shot(tl, "#hook-room", [{ at: [1920, 1100], s: 0.55 }, { t: word("camera") - 0.1, d: 1.6, at: A.charger, s: 1.5 }])
    film.light(tl, "#hook-room", [{ at: A.charger, r: 0 }, { t: word("phone") - 0.3, d: 0.8, at: A.charger, r: 460 }])
    tl.set("#hook-room", { filter: "blur(8px)" }, 0)
    film.focus(tl, "#hook-room", word("camera") - 0.2, 0, 0.8)
    tl.fromTo("#hook-page", { y: 0 }, { y: -40, duration: 3, ease: "sine.inOut" }, 0)
    film.sink(tl, "#hook-hand", word("camera") - 0.15)
    film.sparkle(tl, "#hook-g-glint", word("charger"))
    film.pop(tl, "#hook-ring", word("charger") + 0.25)
    film.blurIn(tl, "#hook-place", 0.4)`)

scene("cases", `    #cases-hand { left: 260px; top: 80px; width: 540px; height: 1040px; }
    #cases-k { left: 940px; top: 220px; opacity: 0; }
    #cases-a, #cases-b { position: absolute; left: 940px; top: 360px; opacity: 0; }
    #cases-a .big, #cases-b .big { font-size: 210px; }
    #cases-a .say, #cases-b .say { margin-top: 24px; }
    #cases-h { left: 160px; top: 860px; opacity: 0; }`,
`    ${room("cases")}
    <div id="cases-hand" class="hand"><img id="cases-page" class="page" src="assets/clips/asianet.png" alt="Asianet News: Spy camera found in Tata Electronics women's hostel bathroom" /></div>
    <div id="cases-k" class="label">Krishnagiri, Tamil Nadu<small>November 2025</small></div>
    <div id="cases-a"><div class="big">10</div><div class="say">police teams</div></div>
    <div id="cases-b"><div class="big hl">6,000+</div><div class="say">women</div></div>
    <div id="cases-h" class="label">Shamshabad, Hyderabad</div>`,
`    const hyd = word("hyderabad")
    film.state(tl, "cases", false)
    tl.set("#cases-g-glint", { opacity: 1 }, 0)
    tl.to("#cases-g-glint", { opacity: 0, duration: 0.4 }, 0.3)
    film.shot(tl, "#cases-room", [{ at: A.charger, s: 1.5 }, { t: 0.1, d: 1.4, at: [1920, 1100], s: 0.55 }, { t: hyd, d: 3.6, at: [1920, 1080], s: 0.6, ease: "sine.inOut" }])
    film.light(tl, "#cases-room", [{ at: A.charger, r: 460 }, { t: 0.1, d: 0.7, at: A.charger, r: 0 }, { t: hyd + 0.1, d: 0.01, at: A.bed, r: 0 }, { t: hyd + 0.15, d: 0.6, at: A.bed, r: 620 }, { t: hyd + 0.8, d: 1.4, at: A.mirror, r: 600 }, { t: hyd + 2.2, d: 1.2, at: A.desk, r: 640 }])
    film.focus(tl, "#cases-room", 0.1, 8, 0.6)
    film.rise(tl, "#cases-hand", 0.05)
    tl.fromTo("#cases-page", { y: 0 }, { y: -40, duration: 4, ease: "sine.inOut" }, 0.8)
    film.blurIn(tl, "#cases-k", word("krishnagiri"))
    film.blurIn(tl, "#cases-a", word("ten") - 0.05)
    film.blurOut(tl, "#cases-a", word("thousand") - 0.3)
    film.blurIn(tl, "#cases-b", word("thousand") - 0.05)
    film.blurOut(tl, ["#cases-b", "#cases-k"], hyd - 0.3)
    film.sink(tl, "#cases-hand", hyd - 0.25)
    film.focus(tl, "#cases-room", hyd - 0.1, 0, 0.7)
    film.blurIn(tl, "#cases-h", hyd + 0.4)`)

scene("spots", `    #spots-panel { opacity: 0; background: rgba(7, 9, 13, 0.86); }
    #spots-panel .diagram { left: 190px; top: 100px; width: 1420px; }
    #spots-stat { position: absolute; left: 160px; top: 300px; opacity: 0; }
    #spots-stat .big { font-size: 200px; }
    #spots-stat .say { margin-top: 26px; }
    #spots-stat .note { position: static; margin-top: 18px; }
    #spots-room .ring { opacity: 0; }`,
`    ${room("spots", '<div id="spots-r0" class="ring dash on-room"></div><div id="spots-r1" class="ring dash on-room"></div><div id="spots-r2" class="ring dash on-room"></div>')}
    <div id="spots-panel" class="panel">${chargerDiagram("spots-d-")}</div>
    <div id="spots-stat"><div class="big">2 in 3</div><div class="say">missed by eye</div><div class="note">UCL study, SOUPS 2026</div></div>`,
`    const study = word("study")
    film.state(tl, "spots", false)
    ;[[A.clock, 300], [A.mirror, 520], [A.smoke, 300]].forEach(([point, size], index) => film.place(\`#spots-r\${index}\`, point, size))
    film.shot(tl, "#spots-room", [{ at: [1920, 1080], s: 0.6 }, { t: word("ordinary") - 0.2, d: 1.2, at: [2400, 900], s: 0.75 }, { t: word("smoke") - 0.4, d: 1.0, at: [1900, 700], s: 0.7 }, { t: study - 0.2, d: 1.4, at: [2175, 640], s: 0.62 }])
    film.light(tl, "#spots-room", [{ at: A.desk, r: 640 }, { t: word("clock") - 0.3, d: 0.6, at: A.clock, r: 420 }, { t: word("mirror") - 0.3, d: 0.6, at: A.mirror, r: 560 }, { t: word("smoke") - 0.3, d: 0.7, at: A.smoke, r: 420 }, { t: study - 0.1, d: 0.7, at: A.smoke, r: 0 }])
    film.show(tl, "#spots-panel", 0.05, 0.4)
    tl.to("#spots-d-g-shell", { x: 16, duration: 0.12, ease: "power1.out" }, word("cameras") - 0.12)
    tl.to("#spots-d-g-shell", { x: -420, rotation: -8, opacity: 0, duration: 0.6, ease: "power3.inOut" }, word("cameras"))
    ;["lens", "board", "wifi", "sd", "usb"].forEach((name, index) => film.blurIn(tl, \`#spots-d-g-label-\${name}\`, word("cameras") + 0.3 + index * 0.2, 0.3))
    film.hide(tl, "#spots-panel", word("clock") - 0.5, 0.4)
    ;["#spots-r0", "#spots-r1", "#spots-r2"].forEach((ring, index) => film.pop(tl, ring, study + index * 0.15))
    tl.to("#spots-r0", { borderColor: "#ecb71c", borderStyle: "solid", duration: 0.2 }, word("missed"))
    tl.to(["#spots-r1", "#spots-r2"], { opacity: 0.45, duration: 0.2 }, word("missed"))
    tl.to("#spots-room", { opacity: 0.14, filter: "blur(4px)", duration: 0.5, ease: "power2.inOut" }, word("two") - 0.4)
    film.blurIn(tl, "#spots-stat", word("two") - 0.1)`)

const DOTS = Array.from({ length: 20 }, (_, i) => `<i id="apps-d${i}"></i>`).join("")
scene("apps", `    #apps-hand { left: 220px; top: 80px; width: 540px; height: 1040px; background: #f4f5f7; }
    #apps-ui { position: absolute; inset: 0; padding: 90px 40px; font-family: "Saira", sans-serif; color: #1d2330; }
    #apps-ui .t { font-size: 36px; font-weight: 600; }
    #apps-ui .dial { width: 300px; height: 300px; margin: 70px auto 50px; border-radius: 50%; border: 14px solid #d5d9e0; position: relative; }
    #apps-sweep { position: absolute; inset: -14px; border-radius: 50%; border: 14px solid transparent; border-top-color: #5b7cfa; }
    #apps-res { font-size: 44px; font-weight: 600; text-align: center; opacity: 0; }
    #apps-eff { position: absolute; left: 0; top: 0; width: 100%; opacity: 0; }
    #apps-stat { position: absolute; left: 160px; top: 250px; opacity: 0; }
    #apps-stat .big { font-size: 220px; }
    #apps-stat .say { margin-top: 26px; }
    #apps-stat .note { position: static; margin-top: 18px; }
    #apps-dots { position: absolute; left: 164px; top: 800px; display: flex; gap: 22px; }
    #apps-dots i { width: 44px; height: 44px; border-radius: 50%; border: 4px solid var(--cream3); }`,
`    ${room("apps")}
    <div id="apps-hand" class="hand"><div id="apps-ui"><div class="t">Camera detector</div><div class="dial"><div id="apps-sweep"></div></div><div id="apps-res">No camera found</div></div><img id="apps-eff" class="page" src="assets/clips/eff.png" alt="EFF: We tested 20 apps that claim to find hidden cameras" /></div>
    <div id="apps-stat"><div class="big">1 of 20</div><div class="say">apps found both cameras</div><div class="note">EFF test, December 2026</div></div>
    <div id="apps-dots">${DOTS}</div>`,
`    const ex = word("exactly")
    film.state(tl, "apps", false)
    tl.set("#apps-room", { opacity: 0.14, filter: "blur(4px)" }, 0)
    tl.to("#apps-room", { opacity: 1, filter: "blur(0px)", duration: 0.7, ease: "power2.inOut" }, 0.1)
    film.shot(tl, "#apps-room", [{ at: [2175, 640], s: 0.62 }, { t: 0.1, d: 1.4, at: [2360, 1100], s: 1.1 }])
    film.light(tl, "#apps-room", [{ at: A.smoke, r: 0 }, { t: 0.6, d: 0.8, at: A.charger, r: 420 }, { t: ex - 0.3, d: 0.5, at: A.charger, r: 0 }])
    film.sparkle(tl, "#apps-g-glint", 1.2)
    film.rise(tl, "#apps-hand", 0.05)
    tl.fromTo("#apps-sweep", { rotation: 0 }, { rotation: 720, duration: 0.9, ease: "power1.inOut" }, 0.2)
    film.blurIn(tl, "#apps-res", 1.0)
    film.hide(tl, "#apps-ui", word("eff") - 0.3, 0.2)
    film.show(tl, "#apps-eff", word("eff") - 0.05, 0.25)
    tl.fromTo("#apps-eff", { y: 0 }, { y: -60, duration: 3, ease: "sine.inOut" }, word("eff"))
    film.sink(tl, "#apps-hand", ex - 0.25)
    tl.to("#apps-room", { opacity: 0.14, filter: "blur(4px)", duration: 0.5 }, ex - 0.2)
    tl.fromTo("#apps-dots i", { opacity: 0, scale: 0.5 }, { opacity: 1, scale: 1, duration: 0.2, ease: "back.out(2)", stagger: 0.015 }, ex + 0.32)
    tl.to("#apps-dots i:not(#apps-d12)", { opacity: 0.35, duration: 0.25 }, Math.max(word("one"), ex + 0.85))
    tl.to("#apps-d12", { backgroundColor: "#ecb71c", borderColor: "#ecb71c", duration: 0.2 }, Math.max(word("one"), ex + 0.85))
    film.blurIn(tl, "#apps-stat", word("one") + 0.05)`)

scene("reveal", `    #reveal-eye { position: absolute; left: 160px; top: 240px; width: 300px; height: 176px; }
    #reveal-eye svg { width: 100%; height: 100%; overflow: visible; }
    #reveal-word { left: 160px; top: 500px; }
    #reveal-steps { position: absolute; left: 164px; top: 740px; display: flex; gap: 30px; font-size: 40px; }
    #reveal-steps span { opacity: 0; }
    #reveal-steps em { font-style: normal; color: var(--cream3); }
    #reveal-off { position: absolute; left: 164px; top: 830px; opacity: 0; }`,
`    <div id="reveal-eye">${eyeMark("reveal")}</div>
    ${glyphs("reveal-word", 1150)}
    <div id="reveal-steps" class="say"><span>Listen</span><span><em>→</em></span><span>Lights off</span><span><em>→</em></span><span>Torch</span><span><em>→</em></span><span>Unplug</span></div>
    <div id="reveal-off" class="label hl">Works offline</div>`,
`    film.pop(tl, "#reveal-iris", 0.25)
    film.draw(tl, document.getElementById("reveal-lid"), 0.45, 0.8)
    film.glyphs(tl, document.getElementById("reveal-word"), word("eyeshine") - 0.15)
    film.words(tl, "#reveal-steps span", word("walks") - 0.05, 0.12)
    tl.to("#reveal-steps span:not(:has(em))", { color: "#ecb71c", duration: 0.2, stagger: 0.28 }, word("step") - 0.05)
    tl.to("#reveal-steps span:not(:has(em))", { color: "#c9bba2", duration: 0.3, stagger: 0.28 }, word("step") + 0.35)
    film.blurIn(tl, "#reveal-off", word("offline") - 0.05)`)

const PHONES = [[124, 250, "Android 10"], [132, 272, "11"], [140, 292, "13"], [150, 312, "15"], [166, 340, "17"]]
let left = 0
const row = PHONES.map(([w, h, name], i) => {
  const html = `<div id="phones-p${i}" class="p" style="left:${left}px;width:${w}px;height:${h}px"><i></i><span>${name}</span></div>`
  left += w + 44
  return html
}).join("")
scene("phones", `    #phones-row { position: absolute; left: 160px; top: 0; height: 1080px; }
    #phones-row .p { position: absolute; bottom: 400px; border-radius: 24px; background: linear-gradient(160deg, #3a3f48, #16181d); box-shadow: 0 0 0 2px #4a505b, 0 30px 50px rgba(0, 0, 0, 0.6); }
    #phones-row .p i { position: absolute; inset: 8px; border-radius: 18px; background: linear-gradient(160deg, #1d2430 0%, #0a0c10 60%); }
    #phones-row .p span { position: absolute; left: 50%; top: calc(100% + 26px); transform: translateX(-50%); white-space: nowrap; font-family: "Saira", sans-serif; font-size: 30px; color: var(--cream3); }
    #phones-stat { position: absolute; left: 1120px; top: 300px; width: 640px; opacity: 0; }
    #phones-stat .big { font-size: 200px; }
    #phones-stat .say { margin-top: 26px; }
    #phones-stat .note { position: static; margin-top: 18px; }
    #phones-panel { opacity: 0; }
    #phones-panel .diagram { left: 230px; top: 90px; width: 1400px; }
    #phones-rest { left: 1150px; top: 940px; opacity: 0; }`,
`    <div id="phones-row">${row}</div>
    <div id="phones-stat"><div class="big">88%</div><div class="say">Android 11+</div><div class="note">Google, October 2026</div></div>
    <div id="phones-panel" class="panel">${phoneDiagram("phones-d-")}</div>
    <div id="phones-rest" class="note">Without them, every check still runs</div>`,
`    const got = word("got")
    tl.fromTo("#phones-row .p", { opacity: 0, y: 60 }, { opacity: 1, y: 0, duration: 0.6, ease: "expo.out", stagger: 0.12 }, word("android") - 0.2)
    film.blurIn(tl, "#phones-stat", word("nine") - 0.1)
    film.blurOut(tl, "#phones-stat", got - 0.4)
    tl.to("#phones-row", { opacity: 0, filter: "blur(6px)", duration: 0.4, ease: "power2.in" }, got - 0.4)
    film.blurIn(tl, "#phones-panel", got - 0.05, 0.45)
    tl.to("#phones-d-g-back", { y: -10, duration: 0.1, ease: "power1.out" }, word("camera") - 0.1)
    tl.to("#phones-d-g-back", { y: 420, opacity: 0, duration: 0.55, ease: "power3.in" }, word("camera"))
    film.blurIn(tl, "#phones-d-g-label-camera", word("camera") - 0.05)
    film.blurIn(tl, "#phones-d-g-label-gyro", word("gyroscope") - 0.05)
    film.blurIn(tl, "#phones-d-g-label-npu", word("chip") - 0.05)
    film.blurIn(tl, "#phones-rest", word("uses") - 0.1)`)

scene("radio", `    #radio-phone { left: 180px; top: 84px; }
    #radio-waves { position: absolute; left: 0; top: 0; width: 3840px; height: 2160px; overflow: visible; }
    #radio-waves ellipse { fill: none; stroke: var(--yellow); stroke-width: 6; opacity: 0; }
    #radio-flag { opacity: 0; }
    #radio-note { margin-top: auto; opacity: 0; }`,
`    ${room("radio", '<svg id="radio-waves" viewBox="0 0 3840 2160"><ellipse id="radio-w0" cx="2712" cy="1110" rx="60" ry="60"/><ellipse id="radio-w1" cx="2712" cy="1110" rx="60" ry="60"/><ellipse id="radio-w2" cx="2712" cy="1110" rx="60" ry="60"/></svg>')}
    ${phone("radio", `<div class="app-title">Radio check</div><div class="app-sub">Wi-Fi and Bluetooth</div><div class="bar-ui"><i id="radio-bar"></i></div><div class="rows"><div class="row head"><span>Device</span><span>Type</span><span>dBm</span></div><div id="radio-r0" class="row"><span>Guest-5G</span><span class="dim-t">AP</span><span class="dim-t">−61</span></div><div id="radio-r1" class="row"><span>TV-204</span><span class="dim-t">BLE</span><span class="dim-t">−66</span></div><div id="radio-cam-row" class="row"><span>CAM-7F21</span><span style="display:grid;justify-items:end" data-layout-allow-overlap><span id="radio-ap" class="dim-t" style="grid-area:1/1">AP</span><span id="radio-flag" class="flag" style="grid-area:1/1" data-layout-ignore>FLAG</span></span><span>−38</span></div></div><div id="radio-note" class="app-sub">Camera-like name</div>`)}`,
`    film.state(tl, "radio", true)
    tl.fromTo("#radio-room", { opacity: 0 }, { opacity: 1, duration: 0.6, ease: "power2.out" }, 0)
    film.shot(tl, "#radio-room", [{ at: [2600, 1060], s: 1.0 }, { t: 0, d: 8.7, at: [2560, 1080], s: 1.1, ease: "sine.inOut" }])
    tl.set("#radio-room", { filter: "blur(3px)" }, 0)
    film.rise(tl, "#radio-phone", 0)
    film.focus(tl, "#radio-room", word("cheap") - 0.2, 0, 0.5)
    film.focus(tl, "#radio-phone", word("cheap") - 0.2, 2, 0.5)
    film.focus(tl, "#radio-phone", word("flags") - 0.4, 0, 0.4)
    film.focus(tl, "#radio-room", word("flags") - 0.4, 3, 0.4)
    tl.fromTo("#radio-bar", { scaleX: 0 }, { scaleX: 1, duration: 8, ease: "none" }, 0.3)
    film.wipe(tl, "#radio-r0", word("cheap"), 0.35)
    film.wipe(tl, "#radio-r1", word("wi-fi"), 0.35)
    film.wipe(tl, "#radio-cam-row", word("hotspot"), 0.35)
    tl.to("#radio-cam-row", { borderColor: "#ecb71c", backgroundColor: "rgba(236,183,28,0.14)", duration: 0.25 }, word("flags"))
    film.hide(tl, "#radio-ap", word("flags"), 0.1)
    film.pop(tl, "#radio-flag", word("flags"))
    film.blurIn(tl, "#radio-note", word("camera-like"))
    ;[0, 1, 2].forEach((index) => {
      for (let start = word("cheap") + index * 0.6; start < 8.4; start += 1.8) {
        tl.fromTo("#radio-w" + index, { attr: { rx: 80, ry: 80 }, opacity: 0.85 }, { attr: { rx: 640, ry: 640 }, opacity: 0, duration: 1.8, ease: "power1.out", immediateRender: false }, start)
      }
    })`)

scene("dark", `    #dark-phone { left: 180px; top: 84px; }
    #dark-prompt { opacity: 0; }
    #dark-lux { display: flex; align-items: baseline; gap: 14px; opacity: 0; }
    #dark-lux .n { font-family: "Saira Expanded", sans-serif; font-weight: 800; font-size: 96px; color: var(--text); }
    #dark-status { position: relative; height: 38px; }
    #dark-ok, #dark-scan { position: absolute; opacity: 0; }
    #dark-ok, #dark-scan { color: var(--yellow); }
    #dark-finder { height: 300px; opacity: 0; }
    #dark-finder .marker { left: 158px; top: 112px; opacity: 0; }
    #dark-finder .scanline { top: 0; }
    .dark-ir { opacity: 0; }
    #dark-ring { opacity: 0; }`,
`    ${room("dark", '<div id="dark-ir" class="irdot dark-ir on-room"></div><div id="dark-ring" class="ring on-room"></div>')}
    ${phone("dark", `<div class="app-title">Lights off</div><div id="dark-prompt" class="prompt">${SWITCH}Turn off the lights</div><div id="dark-lux"><span id="dark-value" class="n">212</span><span class="app-sub">lux</span></div><div id="dark-status" class="app-sub"><span id="dark-ok">Dark enough</span><span id="dark-scan">Scanning for infrared</span></div><div id="dark-finder" class="finder">${room("darkf", '<div id="darkf-ir" class="irdot dark-ir on-room"></div>')}<div class="scanline"></div><div class="marker"></div></div>`)}`,
`    const off = word("off")
    film.state(tl, "dark", true)
    film.state(tl, "darkf", true)
    film.place("#dark-ir", A.lens, 18)
    film.place("#darkf-ir", A.lens, 8)
    film.place("#dark-ring", A.lens, 120)
    tl.set("#darkf-room", { x: 196 - A.lens[0] * 1.6, y: 150 - A.lens[1] * 1.6, scale: 1.6 }, 0)
    film.shot(tl, "#dark-room", [{ at: [2560, 1080], s: 1.1 }, { t: 0.2, d: 1.2, at: [2560, 1100], s: 1.3 }, { t: word("camera") - 0.2, d: 2.4, at: [2650, 1100], s: 1.6, ease: "sine.inOut" }])
    tl.set("#dark-room", { filter: "blur(2px)" }, 0)
    film.focus(tl, "#dark-room", 0.2, 0, 0.6)
    film.blurIn(tl, "#dark-prompt", 0.15, 0.35)
    film.lights(tl, "dark", false, off - 0.05, 1.2)
    film.lights(tl, "darkf", false, off - 0.05, 1.2)
    tl.to("#dark-prompt", { opacity: 0.4, borderColor: "#2c2c2e", duration: 0.4, ease: "power2.inOut" }, off + 0.4)
    film.blurIn(tl, "#dark-lux", off + 0.55, 0.3)
    film.count(tl, document.getElementById("dark-value"), 212, 3, off, 1.3)
    film.show(tl, "#dark-ok", word("dark"), 0.2)
    film.hide(tl, "#dark-ok", word("camera") - 0.1, 0.15)
    film.show(tl, "#dark-scan", word("camera"), 0.2)
    film.blurIn(tl, "#dark-finder", word("camera") - 0.05)
    film.focus(tl, "#dark-room", word("camera") - 0.05, 2, 0.4)
    tl.fromTo("#dark-finder .scanline", { y: 0, opacity: 1 }, { y: 296, duration: 1.1, ease: "sine.inOut" }, word("camera") + 0.2)
    tl.to("#dark-finder .scanline", { opacity: 0, duration: 0.2 }, word("camera") + 1.3)
    film.show(tl, ".dark-ir", word("tiny"), 0.3)
    film.focus(tl, "#dark-room", word("tiny") - 0.1, 0, 0.4)
    film.pop(tl, ["#dark-finder .marker", "#dark-ring"], word("infrared"))`)

scene("lens", `    #lens-phone { left: 180px; top: 84px; }
    #lens-prompt { opacity: 1; }
    #lens-finder { height: 420px; }
    #lens-finder .marker { left: 158px; top: 172px; opacity: 0; }
    #lens-tag { opacity: 0; color: var(--yellow); }
    #lens-ring { opacity: 0; }`,
`    ${room("lens", '<div id="lens-ring" class="ring on-room"></div>')}
    ${phone("lens", `<div class="app-title">Lens check</div><div id="lens-prompt" class="prompt">${TORCH}<span id="lens-p1">Torch on</span></div><div id="lens-finder" class="finder">${room("lensf")}<div class="marker"></div></div><div id="lens-tag" class="app-sub">Lens-like glint</div>`)}`,
`    film.state(tl, "lens", false)
    film.state(tl, "lensf", false)
    film.place("#lens-ring", A.lens, 120)
    const sweep = word("sweep")
    const path = [{ at: A.lens, r: 0 }, { t: word("torch") + 0.15, d: 0.4, at: A.bed, r: 620, ease: "power2.out" }, { t: sweep - 0.1, d: 1.5, at: A.strip, r: 600, arc: "power2.in" }, { t: sweep + 1.4, d: 1.6, at: A.desk, r: 600, arc: "power2.out" }, { t: word("glints") - 0.6, d: 0.6, at: A.charger, r: 480 }]
    film.light(tl, "#lens-room", path)
    film.light(tl, "#lensf-room", path)
    film.shot(tl, "#lens-room", [{ at: [2650, 1100], s: 1.6 }, { t: word("torch"), d: 1.2, at: [1500, 1400], s: 0.7 }, { t: sweep + 1.4, d: 1.6, at: [2500, 1200], s: 0.9 }, { t: word("glints") - 0.6, d: 0.9, at: [2560, 1100], s: 1.4 }])
    const crop = (point, s) => ({ x: 196 - point[0] * s, y: 210 - point[1] * s, scale: s })
    tl.set("#lensf-room", crop(A.bed, 0.8), 0)
    tl.to("#lensf-room", { ...crop(A.strip, 0.9), duration: 1.5, ease: "sine.inOut" }, sweep - 0.1)
    tl.to("#lensf-room", { ...crop(A.desk, 1.1), duration: 1.6, ease: "sine.inOut" }, sweep + 1.4)
    tl.to("#lensf-room", { ...crop(A.lens, 1.6), duration: 0.6, ease: "power2.inOut" }, word("glints") - 0.6)
    film.sparkle(tl, ["#lens-g-glint", "#lensf-g-glint"], word("glints") - 0.05)
    film.pop(tl, ["#lens-finder .marker", "#lens-ring"], word("glints"))
    film.blurIn(tl, "#lens-tag", word("stays"))`)

scene("unplug", `    #unplug-phone { left: 180px; top: 84px; }
    #unplug-sub { position: relative; height: 38px; }
    #unplug-again, #unplug-gone, #unplug-dash, #unplug-ring { opacity: 0; }
    #unplug-cam-row { border-color: var(--yellow); background: rgba(236, 183, 28, 0.14); }
    #unplug-gone { color: var(--yellow); font-family: "Saira Expanded", sans-serif; font-weight: 800; font-size: 22px; letter-spacing: 0.1em; }`,
`    ${room("unplug", '<div id="unplug-ring" class="ring on-room"></div>')}
    ${phone("unplug", `<div class="app-title">Unplug test</div><div id="unplug-prompt" class="prompt">${PLUG}Unplug it and scan again</div><div id="unplug-sub" class="app-sub"><span id="unplug-saved" style="position:absolute">First scan saved</span><span id="unplug-again" style="position:absolute">Second scan</span></div><div class="bar-ui"><i id="unplug-bar"></i></div><div class="rows"><div class="row head"><span>Device</span><span>Type</span><span>dBm</span></div><div id="unplug-cam-row" class="row"><span id="unplug-name">CAM-7F21</span><span style="display:grid;justify-items:end" data-layout-allow-overlap><span id="unplug-flag" class="flag" style="grid-area:1/1" data-layout-ignore>FLAG</span><span id="unplug-gone" style="grid-area:1/1" data-layout-ignore>GONE</span></span><span style="display:grid;justify-items:end" data-layout-allow-overlap><span id="unplug-dbm" style="grid-area:1/1">−38</span><span id="unplug-dash" style="grid-area:1/1">−</span></span></div><div class="row"><span>Guest-5G</span><span class="dim-t">AP</span><span class="dim-t">−61</span></div><div class="row"><span>TV-204</span><span class="dim-t">BLE</span><span class="dim-t">−66</span></div></div>`)}`,
`    film.state(tl, "unplug", false)
    film.place("#unplug-ring", ${CHARGER_AT}, 280)
    film.light(tl, "#unplug-room", [{ at: A.charger, r: 480 }, { t: 0.2, d: 0.9, at: A.charger, r: 0 }])
    tl.set("#unplug-g-glint", { opacity: 1 }, 0)
    tl.to("#unplug-g-glint", { opacity: 0, duration: 0.5 }, 0.3)
    film.lights(tl, "unplug", true, 0.15, 0.9)
    film.shot(tl, "#unplug-room", [{ at: [2560, 1100], s: 1.4 }, { t: 0.2, d: 1.2, at: [2700, 1200], s: 1.15 }])
    const pull = word("unplug") - 0.15
    const follow = () => film.cable("unplug", gsap.getProperty("#unplug-g-charger", "x"), gsap.getProperty("#unplug-g-charger", "y"))
    tl.set("#unplug-g-charger", { transformOrigin: "50% 100%" }, 0)
    tl.to("#unplug-g-charger", { scaleY: 0.95, scaleX: 1.03, y: -4, duration: 0.12, ease: "power1.out" }, pull)
    tl.to("#unplug-g-charger", { scaleY: 1.06, scaleX: 0.97, y: 34, duration: 0.16, ease: "power2.out", onUpdate: follow }, pull + 0.12)
    tl.to("#unplug-g-charger", { x: film.moved[0] * 0.5, duration: 0.3, ease: "sine.out", onUpdate: follow }, pull + 0.28)
    tl.to("#unplug-g-charger", { y: -60, scaleY: 1, scaleX: 1, duration: 0.3, ease: "power2.out" }, pull + 0.28)
    tl.to("#unplug-g-charger", { x: film.moved[0], duration: 0.3, ease: "sine.in", onUpdate: follow }, pull + 0.58)
    tl.to("#unplug-g-charger", { y: film.moved[1], duration: 0.3, ease: "power2.in", onUpdate: follow }, pull + 0.58)
    tl.to("#unplug-g-charger", { scaleY: 0.88, scaleX: 1.08, duration: 0.07, ease: "power1.out" }, pull + 0.88)
    tl.to("#unplug-g-charger", { scaleY: 1, scaleX: 1, duration: 0.35, ease: "elastic.out(1, 0.45)" }, pull + 0.95)
    tl.set("#unplug-g-glint-move", { x: film.moved[0], y: film.moved[1] }, pull + 0.95)
    film.hide(tl, "#unplug-saved", word("scan") - 0.05, 0.1)
    film.show(tl, "#unplug-again", word("scan"), 0.2)
    tl.fromTo("#unplug-bar", { scaleX: 1 }, { scaleX: 0, duration: 0.15 }, word("scan") - 0.1)
    tl.to("#unplug-bar", { scaleX: 1, duration: 1.2, ease: "none" }, word("scan") + 0.05)
    tl.to("#unplug-cam-row", { borderColor: "#4a4a4d", borderStyle: "dashed", backgroundColor: "rgba(0,0,0,0)", duration: 0.25 }, word("vanishes"))
    tl.to("#unplug-name", { color: "#8a8986", duration: 0.25 }, word("vanishes"))
    film.hide(tl, ["#unplug-flag", "#unplug-dbm"], word("vanishes"), 0.1)
    film.pop(tl, "#unplug-gone", word("vanishes"))
    film.show(tl, "#unplug-dash", word("vanishes"), 0.2)
    film.pop(tl, "#unplug-ring", word("know") - 0.05)`)

scene("summary", `    #summary-phone { left: 1380px; top: 84px; }
    #summary-phone .line { display: flex; justify-content: space-between; align-items: center; height: 58px; flex-shrink: 0; padding: 0 4px; border-bottom: 1px solid var(--rim); font-family: "Saira", sans-serif; font-weight: 500; font-size: 30px; color: var(--text); }
    #summary-phone .line b { font-weight: 500; color: var(--yellow); }
    #summary-phone .line.byhand { height: auto; padding: 10px 4px; line-height: 1.3; }
    #summary-phone .hdr { font-family: "Saira", sans-serif; font-weight: 600; font-size: 28px; color: var(--text3); margin-top: 12px; opacity: 0; }
    #summary-room .ring { opacity: 0; }
    #summary-flag, #summary-hand { opacity: 0; text-shadow: 0 0 12px var(--void), 0 0 4px var(--void); }`,
`    ${room("summary", '<div id="summary-r0" class="ring on-room"></div><div id="summary-r1" class="ring dash on-room"></div><div id="summary-r2" class="ring dash on-room"></div>')}
    <div id="summary-flag" class="label">Flagged</div>
    <div id="summary-hand" class="label">Check by hand</div>
    ${phone("summary", '<div class="app-title">Room record</div><div class="app-sub">Hotel room, saved as PDF</div><div class="hdr" id="summary-h0">Checked</div><div class="line"><span>Radio scan</span><b>1 flagged</b></div><div class="line"><span>Infrared</span><b>1 point</b></div><div class="line"><span>Lens</span><b>1 glint</b></div><div class="line"><span>Unplug test</span><b>1 gone</b></div><div class="hdr" id="summary-h1">Check by hand</div><div class="line byhand"><span>Smoke detector, mirror, clock</span></div>')}`,
`    const end = film.view([2230, 1080], 0.56)
    film.state(tl, "summary", true)
${moveCharger("summary")}
    ;[[${CHARGER_AT}, 260], [A.mirror, 560], [A.clock, 300]].forEach(([point, size], index) => film.place(\`#summary-r\${index}\`, point, size))
    film.pin("#summary-flag", ${CHARGER_AT}, end, [-240, -20])
    film.pin("#summary-hand", A.mirror, end, [-110, 250])
    film.shot(tl, "#summary-room", [{ at: [2700, 1200], s: 1.15 }, { t: 0.05, d: 1.5, at: [2230, 1080], s: 0.56 }, { t: 1.6, d: 6.2, at: [2225, 1075], s: 0.57, ease: "sine.inOut" }])
    film.rise(tl, "#summary-phone", 0.1)
    film.show(tl, "#summary-h0", word("record") - 0.1, 0.2)
    gsap.utils.toArray("#summary-phone .line:not(.byhand)").forEach((line, index) => film.wipe(tl, line, word("record") + index * 0.2, 0.35))
    film.pop(tl, "#summary-r0", word("checked") - 0.1)
    film.blurIn(tl, "#summary-flag", word("checked"))
    film.show(tl, "#summary-h1", word("where") - 0.05, 0.2)
    film.wipe(tl, "#summary-phone .line.byhand", word("look"), 0.4)
    ;["#summary-r1", "#summary-r2"].forEach((ring, index) => film.pop(tl, ring, word("look") + index * 0.18))
    film.blurIn(tl, "#summary-hand", word("hand"))`)

scene("found", `    #found-ring, #found-flash { opacity: 0; }
    #found-flash { position: absolute; inset: 0; background: #fff8ea; }
    #found-stat { position: absolute; left: 160px; top: 260px; opacity: 0; }
    #found-stat .big { font-size: 260px; }
    #found-stat .note { position: static; margin-top: 30px; font-size: 32px; line-height: 1.5; color: var(--cream2); }`,
`    ${room("found", '<div id="found-ring" class="ring on-room"></div>')}
    <div id="found-flash"></div>
    <div id="found-stat"><div class="big hl">112</div><div class="note">Women helpline 181<br />Cyber crime helpline 1930</div></div>`,
`    film.state(tl, "found", true)
${moveCharger("found")}
    film.place("#found-ring", ${LENS_AT}, 120)
    const lens = ${LENS_AT}
    film.shot(tl, "#found-room", [{ at: [2225, 1075], s: 0.57 }, { t: 0, d: 1.6, at: lens, s: 1.7, ease: "power3.inOut" }, { t: word("call") - 0.3, d: 1.6, at: [lens[0] - 360, lens[1]], s: 1.7, ease: "power2.inOut" }])
    tl.to("#found-room .dark", { opacity: 0.55, duration: 1.2 }, 0.3)
    film.light(tl, "#found-room", [{ at: lens, r: 0 }, { t: 0.3, d: 1.2, at: lens, r: 520 }])
    film.sparkle(tl, "#found-g-glint", word("camera") - 0.1)
    film.pop(tl, "#found-ring", word("camera"))
    tl.fromTo("#found-flash", { opacity: 0 }, { opacity: 0.85, duration: 0.05, ease: "none" }, word("photo"))
    tl.to("#found-flash", { opacity: 0, duration: 0.35, ease: "power2.out" }, word("photo") + 0.06)
    tl.to("#found-room", { opacity: 0.5, duration: 0.6 }, word("call") - 0.3)
    film.blurIn(tl, "#found-stat", word("call") - 0.15)`)

scene("end", `    #end-eye { position: absolute; left: 160px; top: 150px; width: 210px; height: 123px; }
    #end-eye svg { width: 100%; height: 100%; overflow: visible; }
    #end-word { left: 160px; top: 340px; }
    #end-line { position: absolute; left: 160px; top: 500px; width: 760px; opacity: 0; }
    #end-cup { left: 160px; top: 690px; opacity: 0; }
    #end-team { position: absolute; left: 160px; top: 820px; display: flex; gap: 44px; font-family: "Saira", sans-serif; font-size: 30px; color: var(--cream2); }
    #end-room { opacity: 0; }`,
`    ${room("end")}
    <div id="end-eye">${eyeMark("end")}</div>
    ${glyphs("end-word", 740)}
    <div id="end-line" class="say">Use your phone to check a room for hidden cameras</div>
    <div id="end-cup" class="label">iQOO Builders Cup<small>Open Innovation track</small></div>
    <div id="end-team"><span>Anish Shobith P S</span><span>Santhsim Virile Dsouza</span><span>Shawn Wren Saldanha</span></div>`,
`    film.state(tl, "end", false)
    tl.set("#end-room", { x: 1020, y: 300, scale: 0.22 }, 0)
    film.show(tl, "#end-room", 0.8, 0.8)
    tl.to("#end-room", { x: 1000, y: 290, scale: 0.225, duration: 6, ease: "sine.inOut" }, 0.8)
    film.light(tl, "#end-room", [{ at: A.charger, r: 0 }, { t: 1, d: 1, at: A.charger, r: 700 }])
    film.sparkle(tl, "#end-g-glint", 1.6)
    film.pop(tl, "#end-iris", 0.1)
    film.draw(tl, document.getElementById("end-lid"), 0.25, 0.7)
    film.glyphs(tl, document.getElementById("end-word"), 0.3, 0.05)
    film.blurIn(tl, "#end-line", 1.2)
    film.blurIn(tl, "#end-cup", 1.9)
    film.words(tl, "#end-team span", 2.4, 0.15)`)

console.log("13 scenes written")
