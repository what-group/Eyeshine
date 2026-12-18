export const ROOM = { width: 3840, height: 2160 }

export const AT = {
  lens: [2710, 1090],
  charger: [2710, 1110],
  switch: [2460, 1110],
  board: [2570, 1110],
  clock: [3350, 1190],
  mirror: [1860, 790],
  smoke: [1000, 96],
  tube: [1900, 170],
  bed: [820, 1480],
  strip: [1770, 1930],
  desk: [2900, 1320],
  window: [3300, 680],
  shelf: [760, 760],
  center: [1920, 1080],
}

export const MOVED = [430, 126]
export const CABLE_END = [2840, 1288]
const FOOT = [2710, 1176]

const C = {
  wall: "#a9bab6",
  wallShade: "#9aaca8",
  ceiling: "#dfe3e1",
  skirting: "#6c7b78",
  floor: "#8e7861",
  floorLine: "#7b6753",
  wood: "#8b5e3c",
  woodShade: "#6f4a2f",
  woodTop: "#a8764f",
  cream: "#f3f1ea",
  creamShade: "#d9d5ca",
  white: "#fbfaf7",
  hole: "#2e2c2a",
  shadow: "#1e160e",
  sky: "#0f2246",
  skyLow: "#19305e",
  moon: "#f3ecd0",
  city: "#0b1428",
  lit: "#f2c96b",
  curtain: "#8f3e3a",
  curtainShade: "#77322f",
  blanket: "#3f5c8f",
  blanketShade: "#334d7a",
  sheet: "#ece8de",
  sheetShade: "#d6d0c2",
  glass: "#8fa9b5",
  frame: "#5b4636",
  clock: "#c8473b",
  clockShade: "#a63a30",
  face: "#f7f4ec",
  ink: "#2a2a2a",
  red: "#c0392b",
  phone: "#1b1e24",
  cable: "#e4e2dc",
}

const r = (x, y, w, h, fill, rx = 0, opacity = 1) => `<rect x="${x}" y="${y}" width="${w}" height="${h}"${rx ? ` rx="${rx}"` : ""} fill="${fill}"${opacity < 1 ? ` opacity="${opacity}"` : ""}/>`
const shade = (x, y, w, h, rx = 0) => r(x, y, w, h, C.shadow, rx, 0.22)

export const cablePath = ([x, y]) => {
  const [ex, ey] = CABLE_END
  return `M${x} ${y} C${x} ${y + 60} ${ex + (x > ex ? 60 : -60)} ${ey} ${ex} ${ey}`
}

function walls(p) {
  const joints = Array.from({ length: 15 }, (_, i) => {
    const top = -320 + i * 320
    return `<line x1="${top}" y1="1720" x2="${Math.round(1920 + (top - 1920) * 1.55)}" y2="2160"/>`
  }).join("")
  return `<g id="${p}g-walls">
${r(0, 0, 3840, 1720, C.wall)}
${r(0, 0, 3840, 70, C.ceiling)}${r(0, 70, 3840, 10, C.wallShade)}
${r(0, 1690, 3840, 30, C.skirting)}
${r(0, 1720, 3840, 440, C.floor)}
<g stroke="${C.floorLine}" stroke-width="4">${joints}<line x1="0" y1="1880" x2="3840" y2="1880"/><line x1="0" y1="2060" x2="3840" y2="2060"/></g>
</g>`
}

function tube(p) {
  return `<g id="${p}g-tube">
${r(1520, 140, 760, 20, C.creamShade, 6)}
<rect id="${p}g-tube-lamp" x="1540" y="160" width="720" height="24" rx="12" fill="#f6f9fb"/>
${r(1520, 150, 30, 40, C.creamShade, 6)}${r(2250, 150, 30, 40, C.creamShade, 6)}
</g>`
}

function smoke(p) {
  return `<g id="${p}g-smoke-detector">
${r(990, 80, 20, 10, C.creamShade)}
<ellipse cx="1000" cy="102" rx="96" ry="20" fill="${C.creamShade}"/>
<ellipse cx="1000" cy="96" rx="96" ry="14" fill="${C.cream}"/>
<circle cx="1036" cy="100" r="5" fill="#7b2a22"/>
</g>`
}

function windowFrame(p) {
  const lights = [[3020, 820], [3170, 760], [3200, 840], [3470, 800], [3300, 870], [3530, 860]]
  return `<g id="${p}g-window">
${r(2960, 330, 680, 720, C.cream, 8)}
<g id="${p}g-window-sky">${r(2990, 360, 620, 660, C.sky)}${r(2990, 760, 620, 260, C.skyLow)}</g>
<circle cx="3470" cy="470" r="46" fill="${C.moon}"/>
<g id="${p}g-skyline">${r(2990, 780, 140, 240, C.city)}${r(3140, 700, 110, 320, C.city)}${r(3260, 820, 160, 200, C.city)}${r(3430, 740, 180, 280, C.city)}${lights.map(([x, y]) => r(x, y, 20, 24, C.lit)).join("")}</g>
${r(3290, 360, 20, 660, C.cream)}${r(2990, 680, 620, 20, C.cream)}
${r(2940, 1040, 720, 20, C.creamShade, 4)}${shade(2940, 1060, 720, 10)}
<g id="${p}g-curtain-left">${r(2900, 300, 150, 790, C.curtain)}${r(2930, 300, 20, 790, C.curtainShade)}${r(2990, 300, 20, 790, C.curtainShade)}</g>
<g id="${p}g-curtain-right">${r(3550, 300, 150, 790, C.curtain)}${r(3580, 300, 20, 790, C.curtainShade)}${r(3640, 300, 20, 790, C.curtainShade)}</g>
${r(2880, 290, 840, 20, C.woodShade, 10)}
</g>`
}

function mirror(p) {
  return `<g id="${p}g-mirror">
${shade(1710, 460, 340, 700, 170)}
${r(1690, 440, 340, 700, C.frame, 170)}
${r(1710, 460, 300, 660, C.glass, 150)}
<path d="M1760 660 L1890 500 L1910 520 L1780 680 Z M1780 760 L1950 560 L1960 570 L1790 770 Z" fill="#ffffff" opacity="0.3"/>
${r(1830, 420, 60, 24, C.woodShade, 6)}
</g>`
}

function shelf(p) {
  const books = ["#8b5d3b", "#3f6b5a", "#b98b3e", "#5a5f8f", "#9c4a3f", "#6e8f6a"].map((colour, i) => {
    const x = 440 + i * 60
    const top = 560 + (i % 2) * 20
    return `${r(x, top, 46, 190 - (i % 2) * 20, colour, 4)}${r(x + 8, top + 20, 30, 6, "#ffffff", 3, 0.25)}`
  }).join("")
  return `<g id="${p}g-shelf">${books}<g transform="rotate(-14 870 750)">${r(830, 560, 46, 190, "#7a6a4a", 4)}</g>
${r(400, 750, 760, 30, C.woodTop, 4)}${r(400, 770, 760, 10, C.woodShade)}${shade(410, 780, 740, 14)}
<path d="M440 780 l30 60 h20 l-20 -60 z M1100 780 l-30 60 h-20 l20 -60 z" fill="${C.woodShade}"/>
</g>`
}

function bed(p) {
  return `<g id="${p}g-bed">
${shade(140, 1700, 1440, 30, 15)}
${r(140, 1000, 110, 720, C.wood, 14)}${r(140, 1000, 30, 720, C.woodShade, 14)}
${r(140, 1440, 1420, 200, C.wood, 16)}${r(140, 1590, 1420, 50, C.woodShade, 16)}
${r(250, 1330, 1290, 140, C.sheet, 40)}${r(250, 1440, 1290, 30, C.sheetShade, 15)}
<path id="${p}g-blanket" d="M640 1310 C900 1290 1300 1300 1540 1330 L1540 1520 C1300 1500 900 1510 640 1530 Z" fill="${C.blanket}"/>
<path d="M640 1470 C900 1450 1300 1460 1540 1480 L1540 1520 C1300 1500 900 1510 640 1530 Z" fill="${C.blanketShade}"/>
<path d="M800 1330 C850 1400 900 1430 990 1440 M1120 1320 C1170 1390 1230 1420 1320 1430" stroke="${C.blanketShade}" stroke-width="10" fill="none" stroke-linecap="round"/>
<g id="${p}g-pillow">${r(280, 1250, 320, 120, "#f6f3ec", 56)}${r(280, 1330, 320, 40, C.sheetShade, 20)}</g>
${r(1480, 1620, 60, 100, C.woodShade)}${r(170, 1620, 60, 100, C.woodShade)}
</g>`
}

function desk(p) {
  return `<g id="${p}g-desk">
${shade(2200, 1700, 1420, 24, 12)}
${r(2230, 1340, 60, 380, C.woodShade)}${r(3530, 1340, 60, 380, C.woodShade)}
${r(2880, 1340, 560, 180, C.wood, 6)}${r(2900, 1360, 520, 140, C.woodShade, 4, 0.35)}
${r(3110, 1420, 100, 20, "#d9c7a8", 10)}
${r(2200, 1300, 1420, 40, C.woodTop, 6)}${r(2200, 1330, 1420, 14, C.woodShade, 4)}
${r(2830, 1276, 220, 24, C.phone, 10)}${r(2840, 1280, 200, 6, "#3a3f48", 3)}
</g>`
}

function clock(p) {
  const ticks = Array.from({ length: 12 }, (_, i) => {
    const a = (i / 12) * Math.PI * 2
    const [s, c] = [Math.sin(a), Math.cos(a)]
    return `<line x1="${(3350 + s * 54).toFixed(1)}" y1="${(1190 - c * 54).toFixed(1)}" x2="${(3350 + s * 64).toFixed(1)}" y2="${(1190 - c * 64).toFixed(1)}" stroke="${C.ink}" stroke-width="${i % 3 ? 3 : 7}" stroke-linecap="round"/>`
  }).join("")
  return `<g id="${p}g-clock">
<ellipse cx="3350" cy="1300" rx="110" ry="10" fill="${C.shadow}" opacity="0.22"/>
<path d="M3280 1296 l22 -34 M3420 1296 l-22 -34" stroke="${C.clockShade}" stroke-width="12" stroke-linecap="round"/>
<circle cx="3290" cy="1100" r="30" fill="${C.clockShade}"/><circle cx="3410" cy="1100" r="30" fill="${C.clockShade}"/>
<circle cx="3350" cy="1190" r="90" fill="${C.clock}"/>
<path d="M3264 1216 A90 90 0 0 0 3436 1216 A84 84 0 0 1 3264 1216 Z" fill="${C.clockShade}"/>
<circle cx="3350" cy="1190" r="70" fill="${C.face}"/>
${ticks}
<line x1="3350" y1="1190" x2="3350" y2="1144" stroke="${C.ink}" stroke-width="8" stroke-linecap="round"/>
<line x1="3350" y1="1190" x2="3384" y2="1208" stroke="${C.ink}" stroke-width="10" stroke-linecap="round"/>
<line id="${p}g-clock-second" x1="3350" y1="1190" x2="3350" y2="1130" stroke="${C.red}" stroke-width="4" stroke-linecap="round"/>
<circle cx="3350" cy="1190" r="7" fill="${C.ink}"/>
</g>`
}

function board(p) {
  return `<g id="${p}g-switchboard">
${shade(2360, 1020, 440, 200, 16)}
${r(2350, 1010, 440, 200, C.cream, 16)}${r(2350, 1190, 440, 20, C.creamShade, 10)}
<g id="${p}g-switch-light">${r(2420, 1050, 80, 120, C.white, 10)}${r(2420, 1156, 80, 14, C.creamShade, 7)}<rect id="${p}g-rocker" x="2430" y="1060" width="60" height="50" rx="8" fill="${C.creamShade}"/><circle id="${p}g-switch-dot" cx="2460" cy="1146" r="6" fill="${C.red}"/></g>
<g id="${p}g-switch-fan">${r(2510, 1050, 80, 120, C.white, 10)}${r(2510, 1156, 80, 14, C.creamShade, 7)}${r(2520, 1110, 60, 50, C.creamShade, 8)}</g>
<g id="${p}g-socket">${r(2630, 1040, 140, 140, "#f7f5ef", 14)}<circle cx="2700" cy="1070" r="9" fill="${C.hole}"/><circle cx="2680" cy="1140" r="7" fill="${C.hole}"/><circle cx="2720" cy="1140" r="7" fill="${C.hole}"/></g>
</g>`
}

function charger(p) {
  return `<path id="${p}g-cable" d="${cablePath(FOOT)}" stroke="${C.cable}" stroke-width="10" fill="none" stroke-linecap="round"/>
<g id="${p}g-charger">
${shade(2656, 1040, 120, 144, 18)}
${r(2650, 1030, 120, 144, "#f8f8f5", 18)}${r(2650, 1150, 120, 24, "#dedbd3", 12)}
${r(2664, 1040, 92, 8, "#ffffff", 4)}
<circle id="${p}g-lens" cx="2710" cy="1090" r="9" fill="#12161d"/>
<circle cx="2707" cy="1087" r="2.5" fill="#9aa5b5"/>
${r(2688, 1144, 44, 16, "#2b2b2b", 4)}
</g>`
}

function strip(p) {
  return `<g id="${p}g-power-strip">
<path d="M1560 1934 C1460 1950 1400 1990 1340 2060" stroke="#1d1f24" stroke-width="12" fill="none" stroke-linecap="round"/>
${shade(1560, 1960, 420, 14, 7)}
${r(1560, 1900, 420, 70, C.cream, 20)}${r(1560, 1950, 420, 20, C.creamShade, 10)}
<g fill="${C.hole}">${[1630, 1660, 1730, 1760, 1830, 1860].map((x) => `<circle cx="${x}" cy="1930" r="7"/>`).join("")}</g>
${r(1910, 1916, 44, 30, C.red, 6)}
</g>`
}

function rug(p) {
  return `<g id="${p}g-rug"><path d="M560 1820 L1500 1820 L1640 2100 L420 2100 Z" fill="#5d4f6e"/><path d="M600 1850 L1470 1850 L1590 2070 L470 2070 Z" fill="none" stroke="#7a6a8d" stroke-width="8"/></g>`
}

export function roomSvg(p) {
  return `<svg class="art" viewBox="0 0 3840 2160" shape-rendering="geometricPrecision" aria-label="A hostel room: bed, shelf, mirror, a switchboard with a charger in its socket, a desk with a clock, a window and a tube light">
${walls(p)}${tube(p)}${smoke(p)}${windowFrame(p)}${mirror(p)}${shelf(p)}${bed(p)}${rug(p)}${desk(p)}${board(p)}${clock(p)}${charger(p)}${strip(p)}
</svg>`
}

export function glowSvg(p) {
  return `<svg class="glow" viewBox="0 0 3840 2160" aria-hidden="true">
<g id="${p}g-moonlight">${r(2990, 360, 620, 660, C.sky, 0, 0.8)}${r(2990, 760, 620, 260, C.skyLow, 0, 0.8)}<circle cx="3470" cy="470" r="46" fill="${C.moon}"/>${r(3290, 360, 20, 660, "#263146")}${r(2990, 680, 620, 20, "#263146")}<path d="M2990 1060 L3610 1060 L3300 2160 L2300 2160 Z" fill="#9fb6e8" opacity="0.07"/></g>
<rect id="${p}g-tube-glow" x="1340" y="110" width="1120" height="130" rx="65" fill="#eef6ff" opacity="0.35"/>
<g id="${p}g-glint-move"><g transform="translate(2710 1090)"><g id="${p}g-glint" opacity="0"><path d="M0 -44 L7 -7 L44 0 L7 7 L0 44 L-7 7 L-44 0 L-7 -7 Z" fill="#fff3c6"/><circle r="11" fill="#ecb71c"/></g></g></g>
<circle id="${p}g-led" cx="1036" cy="100" r="7" fill="#ff5240" opacity="0"/>
</svg>`
}
