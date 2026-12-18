const r = (x, y, w, h, fill, rx = 0, opacity = 1) => `<rect x="${x}" y="${y}" width="${w}" height="${h}"${rx ? ` rx="${rx}"` : ""} fill="${fill}"${opacity < 1 ? ` opacity="${opacity}"` : ""}/>`

const COLUMN = 800
const callout = (p, id, [x, y], row, text) => {
  const ty = 190 + row * 130
  const elbow = COLUMN - 80
  return `<g id="${p}g-label-${id}" class="callout"><circle cx="${x}" cy="${y}" r="8"/><path d="M${x} ${y} H${elbow} V${ty} H${COLUMN - 16}"/><text x="${COLUMN}" y="${ty + 13}">${text}</text></g>`
}

export function chargerDiagram(p) {
  return `<svg class="diagram" viewBox="0 0 1300 900" role="img" aria-label="Cutaway of a phone charger with a hidden camera: pinhole lens, camera board, Wi-Fi chip, microSD card and a working USB port">
<g id="${p}g-inside">
${r(190, 200, 420, 530, "#2d6a4f", 24)}${r(190, 690, 420, 40, "#22533d", 20)}
<g stroke="#8fc9a3" stroke-opacity="0.45" stroke-width="5" fill="none"><path d="M220 260 H300 V320 H330"/><path d="M570 470 H540 V590 H480"/><path d="M240 700 H360"/></g>
<g id="${p}g-camera-board">${r(320, 250, 160, 160, "#14171d", 14)}<circle cx="400" cy="330" r="52" fill="#2a303a"/><circle cx="400" cy="330" r="34" fill="#0a0d12"/><circle cx="388" cy="318" r="9" fill="#9fb0c8"/></g>
<g id="${p}g-wifi-chip">${r(460, 460, 110, 110, "#c3c9ce", 8)}${r(460, 540, 110, 30, "#a2aab0", 8)}<path d="M470 600 l20 -20 l20 20 l20 -20 l20 20 l20 -20" stroke="#e6c46a" stroke-width="6" fill="none" stroke-linejoin="round"/></g>
<g id="${p}g-sd-card">${r(220, 560, 150, 90, "#2b2f36", 6)}<path d="M230 560 V536 H340 L370 560 Z" fill="#3a6fd8"/></g>
<g>${r(230, 430, 44, 86, "#1f4b8a", 12)}${r(230, 430, 44, 18, "#9fb3d6", 9)}${r(290, 430, 44, 86, "#1f4b8a", 12)}${r(290, 430, 44, 18, "#9fb3d6", 9)}</g>
<g id="${p}g-usb">${r(340, 690, 120, 46, "#c7cbce", 6)}${r(360, 704, 80, 12, "#2b2b2b", 3)}</g>
</g>
<g id="${p}g-shell">
${r(150, 160, 500, 610, "#f8f8f5", 56)}${r(150, 690, 500, 80, "#dedbd3", 40)}${r(190, 190, 420, 20, "#ffffff", 10)}
<circle cx="400" cy="330" r="14" fill="#12161d"/>
${r(340, 690, 120, 46, "#2b2b2b", 8)}
</g>
${callout(p, "lens", [400, 330], 0, "Pinhole lens")}
${callout(p, "board", [480, 380], 1, "Camera board")}
${callout(p, "wifi", [570, 515], 2, "Wi-Fi chip")}
${callout(p, "sd", [370, 610], 3, "microSD card")}
${callout(p, "usb", [460, 713], 4, "Working USB port")}
</svg>`
}

export function phoneDiagram(p) {
  const lens = (cx, cy) => `<circle cx="${cx}" cy="${cy}" r="44" fill="#0d0f13"/><circle cx="${cx}" cy="${cy}" r="38" fill="#3c434d"/><circle cx="${cx}" cy="${cy}" r="28" fill="#0a0c10"/><circle cx="${cx - 9}" cy="${cy - 9}" r="7" fill="#9fb0c8"/>`
  return `<svg class="diagram" viewBox="0 0 1300 900" role="img" aria-label="The back of a newer phone, opened up to show a better camera, a gyroscope and an AI chip">
${r(210, 70, 380, 780, "#2b3038", 64)}${r(210, 70, 40, 780, "#22262d", 64)}
<g id="${p}g-inside">
${r(250, 440, 300, 360, "#244537", 20)}
<g stroke="#8cc7a0" stroke-opacity="0.45" stroke-width="5" fill="none"><path d="M270 470 H360 V510"/><path d="M540 620 H480 V720 H390"/></g>
<g id="${p}g-npu">${r(300, 520, 130, 130, "#c3c9ce", 10)}${r(330, 550, 70, 70, "#2b3038", 6)}</g>
<g id="${p}g-gyro">${r(450, 690, 64, 64, "#1a1d22", 6)}<circle cx="482" cy="722" r="14" fill="none" stroke="#ecb71c" stroke-width="4"/></g>
</g>
<path id="${p}g-back" d="M250 440 H550 V780 Q550 800 530 800 H270 Q250 800 250 780 Z" fill="#2b3038"/>
<g id="${p}g-camera">${r(240, 104, 190, 300, "#1f2329", 48)}${lens(335, 180)}${lens(335, 300)}<circle cx="395" cy="250" r="12" fill="#f4e2a6"/></g>
${callout(p, "camera", [430, 240], 0, "Better camera")}
${callout(p, "npu", [430, 585], 2, "AI chip")}
${callout(p, "gyro", [514, 722], 4, "Gyroscope")}
</svg>`
}
