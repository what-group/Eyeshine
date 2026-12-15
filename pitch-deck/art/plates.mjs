import * as k from "./kit/iso-kit.mjs";
import * as G from "./kit/lathe.mjs";
import { tubePieces, tubeSvg } from "./kit/tube.mjs";
import { flatten } from "./flatten.mjs";

const YELLOW = "#ecb71c";
const PAPER = "#151516";
const DARK = "#070708";
const TILE = 58;
const STEP = 66;
const ENGRAVE = `--anatomy-shade-0:${PAPER};--anatomy-shade-1:${PAPER};--anatomy-shade-2:${PAPER};--anatomy-shade-3:${PAPER};--anatomy-top:${PAPER};--anatomy-face:${PAPER};--anatomy-lit-top:${PAPER};--anatomy-lit-shade:${PAPER};--anatomy-hi:#e9e6dc;--anatomy-mid:#8d8a80;--anatomy-lo:#4a4945;--anatomy-faint:#2e2e2c;--anatomy-dot:#e9e6dc`;

const at = (p, P) => k.iso(p, P);
const S = (paths, style = {}) => k.solidSvg(paths, { tone: "hi", crease: "lo", ...style });
const L = (d, style = {}) => k.lineSvg(d, { tone: "mid", ...style });
const D = (points, style = {}) => k.dotsSvg(points, { size: 0.45, tone: "mid", ...style });
const up = (o) => G.frameOf(o, [0, 0, 1], [1, 0, 0], [0, 1, 0]);
const facing = (o, axis) => (axis === "y" ? G.frameOf(o, [0, 1, 0], [1, 0, 0], [0, 0, 1]) : G.frameOf(o, [1, 0, 0], [0, -1, 0], [0, 0, 1]));
const rect = (w, h, r, steps = 4) => k.ringOf({ x: -w / 2, y: -h / 2, w, d: h, r }, steps);
const box = (x, y, w, d, r = 1) => ({ x: x - w / 2, y: y - d / 2, w, d, r });
const fill = (d, color = DARK, stroke = "#8d8a80") => `<path d="${d}" fill="${color}" stroke="${stroke}" stroke-width="0.45"/>`;
const pt = (p) => p.map((v) => v.toFixed(1)).join(" ");
const Z = 1.2;

const place = (c, r) => [(c + r) * STEP, (r - c) * STEP];

function tile(P, [x, y]) {
  const plan = box(x, y, TILE, TILE, 1);
  return S(k.slabOf(plan, 0, Z, P, 1), { tone: "lo", crease: "none" }) + L(k.planOutline(k.insetPlan(plan, 3), Z, P, 1), { tone: "faint" });
}

function lens(P, F, s, lit) {
  const out = [S(G.disc(s, s + 0.7, 3.6, F, P), { tone: "mid" })];
  out.push(fill(G.circleOf(F, s + 0.7, 2.2, P, 24)));
  const c = at(G.pointOf(F, s + 0.7, 0, 0), P);
  if (lit) {
    out.push(`<circle cx="${c[0].toFixed(1)}" cy="${c[1].toFixed(1)}" r="11" fill="url(#shine)"/>`);
    out.push(`<circle cx="${c[0].toFixed(1)}" cy="${c[1].toFixed(1)}" r="1.5" fill="${YELLOW}"/>`);
  } else {
    out.push(`<circle cx="${(c[0] - 0.6).toFixed(1)}" cy="${(c[1] - 0.6).toFixed(1)}" r="0.5" fill="#8d8a80"/>`);
  }
  return out.join("");
}

function charger(P, [x, y], { lit = false, z = Z, cable = true } = {}) {
  const out = [];
  const b = box(x, y, 22, 22, 3.4);
  if (cable) {
    const route = G.fillet([[x + 11.2, y + 1, z + 8], [x + 19, y + 1, z + 8], [x + 22, y + 9, Z + 1.3], [x + 26, y + 22, Z + 1.3]], 5, 8);
    out.push(tubePieces(route, 1.3, P, { maxLength: 400, caps: [false, true] }).map((piece) => tubeSvg(piece, { tone: "mid" })).join(""));
  }
  out.push(S(k.slabOf(b, z, 26, P, 4, 0.6), { lit, inner: L(k.sideSeam(b, z + 7, P, 4), { tone: "lo" }) }));
  out.push(L(k.planOutline(k.insetPlan(b, 3.2), z + 26, P, 4), { tone: "lo" }));
  out.push(L([-4, 0, 4].map((dy) => k.lineOnTop([x - 5, y + dy], [x + 5, y + dy], z + 26, P)).join(""), { tone: "lo" }));
  out.push(lens(P, facing([x + 3, y + 11, z + 18], "y"), 0, lit));
  out.push(L([0, 2.4, 4.8].map((dz) => k.segment([x - 8, y + 11, z + 4 + dz], [x - 2 + (dz ? 0 : 3), y + 11, z + 4 + dz], P)).join(""), { tone: "lo", free: true }));
  const port = facing([x + 11, y + 1, z + 8], "x");
  out.push(S(G.prismOf(port, rect(8, 2.8, 1.3), 0, 0.5, P), { tone: "mid", crease: "none" }));
  out.push(D([at([x + 11, y - 7, z + 21], P)], { size: 0.6, tone: "hi" }));
  return out.join("");
}

function clock(P, [x, y]) {
  const out = [];
  for (const dx of [-10, 10]) out.push(S(k.cylinder(x + dx, y - 2, 2.2, Z, 9, P, 16), { tone: "mid" }));
  for (const dx of [-8, 8]) {
    out.push(L(k.segment([x + dx * 0.6, y - 3, 37], [x + dx, y - 3, 41], P), { tone: "mid" }));
    out.push(S(G.sphereOf([x + dx, y - 3, 43], 5, P), { tone: "hi" }));
  }
  const F = facing([x, y - 7, 23], "y");
  out.push(S(G.disc(0, 9, 17, F, P), { tone: "hi" }));
  out.push(S(G.ringBand(9, 10.4, 14.2, 17.4, F, P), { tone: "hi" }));
  out.push(L(G.circleOf(F, 9.05, 14.2, P, 48), { tone: "lo" }));
  out.push(L(G.spokesOf(F, 9.05, 11.2, 13.4, 12, P), { tone: "mid" }));
  out.push(L(k.segment(G.pointOf(F, 9.1, 0, 0), G.pointOf(F, 9.1, 8.5, Math.PI / 2 + 0.5), P) + k.segment(G.pointOf(F, 9.1, 0, 0), G.pointOf(F, 9.1, 11, -0.4), P), { tone: "hi" }));
  out.push(D([at(G.pointOf(F, 9.1, 0, 0), P)], { size: 0.8, tone: "hi" }));
  const pin = at(G.pointOf(F, 9.1, 6.4, -Math.PI / 2), P);
  out.push(`<circle cx="${pin[0].toFixed(1)}" cy="${pin[1].toFixed(1)}" r="1.1" fill="${DARK}" stroke="#8d8a80" stroke-width="0.45"/>`);
  return out.join("");
}

function smoke(P, [x, y]) {
  const F = up([x, y, Z]);
  const out = [S(G.disc(0, 2, 21, F, P), { tone: "mid" })];
  out.push(S(G.solidOf([[2, 19], [7, 19], [11, 16, 1], [14, 9, 1], [15, 4]], F, P), { tone: "hi" }));
  out.push(L(G.ribsOf(F, 2.6, 6.4, 19, 44, P, { seams: true }), { tone: "lo" }));
  out.push(S(G.disc(15, 16.4, 4.2, F, P), { tone: "hi" }));
  out.push(L(G.circleOf(F, 16.4, 2.4, P, 20), { tone: "lo" }));
  out.push(D([at(G.pointOf(F, 13.6, 7, 0.6), P)], { size: 0.7, tone: "hi" }));
  return out.join("");
}

function strip(P, [x, y]) {
  const out = [];
  const route = G.fillet([[x - 27, y, Z + 4.4], [x - 33, y, Z + 1.6], [x - 29, y + 22, Z + 1.6]], 5, 8);
  out.push(tubePieces(route, 1.6, P, { maxLength: 400, caps: [false, true] }).map((piece) => tubeSvg(piece, { tone: "mid" })).join(""));
  const b = box(x, y, 54, 18, 6);
  out.push(S(k.slabOf(b, Z, 8, P, 6, 0.6), { inner: L(k.sideSeam(b, Z + 3, P, 6), { tone: "lo" }) }));
  const top = Z + 8;
  for (const sx of [-16, -2]) {
    const F = up([x + sx, y, top]);
    out.push(L(G.circleOf(F, 0, 5.6, P, 28), { tone: "mid" }));
    for (const [px, py, r] of [[-2, -1.6, 0.8], [2, -1.6, 0.8], [0, 2, 1.1]]) out.push(fill(G.circleOf(up([x + sx + px, y + py, top]), 0, r, P, 12)));
  }
  out.push(S(k.slabOf(box(x + 15, y, 9, 9, 1), top, 0.8, P, 2), { tone: "mid" }));
  out.push(S(k.extrude([[x + 12, y - 3], [x + 18, y - 3], [x + 18, y + 0.5], [x + 12, y + 0.5]], top + 0.8, 1.8, P), { tone: "hi" }));
  out.push(D([at([x - 24, y, top], P), at([x + 24, y, top], P)], { size: 0.5 }));
  return out.join("");
}

function mirror(P, [x, y]) {
  const out = [S(k.slabOf(box(x, y + 1, 22, 14, 2), Z, 3, P, 3, 0.4), { tone: "mid" })];
  out.push(S(k.slabOf(box(x, y - 2, 36, 5, 1), Z + 3, 46, P, 2, 0.5)));
  const F = facing([x, y + 0.5, Z + 26], "y");
  out.push(S(G.prismOf(F, rect(30, 40, 0.6), 0, 0.5, P), { tone: "mid", crease: "none" }));
  const g = (u, v) => G.pointOf(F, 0.5, 0, 0).map((c, i) => c + F.u[i] * u + F.v[i] * v);
  out.push(L(k.segment(g(-15, 4), g(-3, 20), P) + k.segment(g(-15, -6), g(5, 20), P), { tone: "lo" }));
  out.push(D([at([x - 15, y + 0.5, Z + 47], P), at([x + 15, y + 0.5, Z + 47], P)], { size: 0.55 }));
  return out.join("");
}

function phone(P, [x, y], { gone = false } = {}) {
  const b = box(x, y, 26, 50, 5);
  const top = Z + 3.2;
  const out = [S(k.slabOf(b, Z, 3.2, P, 6, 0.5))];
  out.push(L(k.planOutline(k.insetPlan(b, 1.8), top, P, 6), { tone: "lo" }));
  out.push(D([at([x, y - 22, top], P)], { size: 0.6, tone: "lo" }));
  [-12, -4, 4].forEach((dy, i) => {
    const row = box(x, y + dy, 18, 5.4, 1);
    const dashed = gone && i === 0;
    out.push(L(k.planOutline(row, top, P, 2), { tone: dashed ? "lo" : "mid", dashed }));
    if (!dashed) out.push(L(k.lineOnTop([x - 6.5, y + dy], [x + (i ? 0 : 3), y + dy], top, P), { tone: i ? "lo" : "hi", free: true }));
  });
  return out.join("");
}

function liftedCharger(P, [x, y]) {
  const out = [];
  const top = Z + 8;
  const b = box(x, y, 26, 18, 6);
  out.push(S(k.slabOf(b, Z, 8, P, 6, 0.6), { inner: L(k.sideSeam(b, Z + 3, P, 6), { tone: "lo" }) }));
  const pins = [[-2.6, -2, 0.9], [2.6, -2, 0.9], [0, 2.4, 1.2]];
  out.push(L(G.circleOf(up([x, y, top]), 0, 6.4, P, 28), { tone: "mid" }));
  for (const [px, py, r] of pins) out.push(fill(G.circleOf(up([x + px, y + py, top]), 0, r + 0.3, P, 12)));
  const lift = top + 14;
  out.push(L(pins.map(([px, py]) => k.rise([x + px, y + py], top, lift, P)).join(""), { tone: "lo", dashed: true }));
  for (const [px, py, r] of pins.sort((a, b2) => k.depthOf([a[0], a[1], 0], P) - k.depthOf([b2[0], b2[1], 0], P))) out.push(S(G.solidOf([[0, r * 0.6], [0.8, r, 1], [7, r]], up([x + px, y + py, lift]), P), { tone: "hi" }));
  out.push(charger(P, [x, y], { z: lift + 7, cable: false }));
  return out.join("");
}

function plugged(P, [x, y]) {
  const out = [];
  const top = Z + 8;
  const b = box(x, y, 26, 18, 6);
  out.push(S(k.slabOf(b, Z, 8, P, 6, 0.6), { inner: L(k.sideSeam(b, Z + 3, P, 6), { tone: "lo" }) }));
  out.push(L(G.circleOf(up([x, y, top]), 0, 6.4, P, 28), { tone: "mid" }));
  out.push(charger(P, [x, y], { lit: true, z: top, cable: false }));
  return out.join("");
}


function b2b(P, x, y, w, z = Z + 0.5) {
  const out = [S(k.slabOf(box(x, y, w, 4, 0.6), z, 1.6, P, 2, 0.3), { tone: "mid" })];
  const pins = [];
  for (let i = 0; i < Math.floor(w / 1.4) - 1; i++) pins.push(k.lineOnTop([x - w / 2 + 1.2 + i * 1.4, y - 1], [x - w / 2 + 1.2 + i * 1.4, y + 1], z + 1.6, P));
  out.push(L(pins.join(""), { tone: "lo" }));
  return out.join("");
}










const DEFS = `<defs><radialGradient id="shine"><stop offset="0" stop-color="${YELLOW}" stop-opacity=".8"/><stop offset=".3" stop-color="${YELLOW}" stop-opacity=".25"/><stop offset="1" stop-color="${YELLOW}" stop-opacity="0"/></radialGradient></defs>`;

function render({ name, width, points, pad = 18, azimuth = 45, dir = "../assets", backdrop = false, draw }) {
  const loose = k.fitProjection(points, width, 4000, { pad, azimuth });
  const ys = points.map((p) => at(p, loose)[1]);
  const top = Math.min(...ys) - pad;
  const height = Math.ceil(Math.max(...ys) + pad - top);
  const P = { ...loose, origin: [loose.origin[0], loose.origin[1] - top] };
  const back = backdrop ? `<rect width="${width}" height="${height}" rx="14" fill="#121213"/>` : "";
  const svg = k.figureSvg({ width, height, label: name, body: [DEFS, back, `<g style="${ENGRAVE}">${draw(P)}</g>`] });
  flatten(svg, new URL(`${dir}/${name}.svg`, import.meta.url).pathname);
}

function plate({ name, items, width, pad = 18, dir, backdrop }) {
  const corners = items.flatMap(({ at: [x, y] }) => k.boxCorners(box(x, y, TILE, TILE, 0), 0, 0));
  const tall = items.map(({ at: [x, y], h = 50 }) => [x, y, h]);
  render({
    name,
    width,
    pad,
    dir,
    backdrop,
    points: [...corners, ...tall],
    draw: (P) => {
      const sorted = [...items].sort((a, b) => k.depthOf([...a.at, 0], P) - k.depthOf([...b.at, 0], P));
      return sorted.map((it) => tile(P, it.at)).join("") + sorted.map((it) => it.draw(P, it.at)).join("");
    },
  });
}

const BODY = { x: -36, y: -76, w: 72, d: 152, r: 10 };
const LAYER = { display: 0, frame: 78, board: 156, back: 234 };

function guides(P, z0, z1) {
  const c = k.corners(BODY, 4);
  return L([c[0], c[1], c[3]].map(([x, y]) => k.rise([x, y], z0, z1, P)).join(""), { tone: "faint", dashed: true });
}

function display(P) {
  const z = LAYER.display;
  const out = [S(k.slabOf(BODY, z, 3, P, 8, 0.8), { tone: "mid" })];
  out.push(L(k.planOutline(k.insetPlan(BODY, 3), z + 3, P, 8), { tone: "lo" }));
  out.push(S(k.slabOf(box(0, -52, 22, 26, 1.5), z + 3, 0.5, P, 2), { tone: "lo", crease: "none" }));
  out.push(b2b(P, 0, -38, 12, z + 3.5));
  return out.join("");
}

function midframe(P) {
  const z = LAYER.frame;
  const out = [S(k.slabOf(BODY, z, 4, P, 8, 0.8), { tone: "mid" })];
  out.push(L(k.planOutline(k.insetPlan(BODY, 3.5), z + 4, P, 8) + k.planOutline({ x: -28, y: -8, w: 56, d: 76, r: 4 }, z + 4, P, 4), { tone: "lo" }));
  out.push(L(k.planOutline({ x: -28, y: -70, w: 56, d: 56, r: 4 }, z + 4, P, 4), { tone: "faint" }));
  const screws = [[-31, -71], [31, -71], [-31, -12], [31, -12], [-31, 71], [31, 71], [0, -71], [0, 71]];
  out.push(L(screws.map(([x, y]) => k.ring(x, y, 1.6, z + 4, P, 12)).join(""), { tone: "lo" }));
  out.push(D(screws.map(([x, y]) => at([x, y, z + 4], P)), { size: 0.45 }));
  return out.join("");
}

function board(P) {
  const z = LAYER.board;
  const t = z + 1.6;
  const out = [S(k.slabOf({ x: -32, y: -72, w: 64, d: 60, r: 3 }, z, 1.6, P, 3, 0.4), { tone: "mid" })];
  const traces = [];
  for (let i = 0; i < 5; i++) traces.push(k.onTop([[-6, -36 + i * 2.2], [4, -36 + i * 2.2], [8, -31 + i * 2.2], [28, -31 + i * 2.2]], t, P));
  out.push(L(traces.join(""), { tone: "faint" }));
  const parts = [];
  const add = (x, y, svg) => parts.push({ at: [x, y, t], svg });
  for (const y of [-62, -46]) {
    add(-20, y, () => {
      const F = up([-20, y, t + 3]);
      return S(k.slabOf(box(-20, y, 16, 15, 2), t, 3, P, 3, 0.4), { tone: "mid" }) + S(G.disc(0, 4, 6.6, F, P), { inner: L(G.ribsOf(F, 0.6, 3.4, 6.6, 36, P, { seams: true }), { tone: "lo" }) }) + fill(G.circleOf(F, 4, 4.2, P, 28)) + L(G.circleOf(F, 4, 2, P, 16), { tone: "mid" });
    });
  }
  add(-20, -28, () => S(k.slabOf(box(-20, -28, 16, 18, 1.5), t, 5, P, 2, 0.4)) + L(k.planOutline(box(-20, -32, 9, 7, 1), t + 5, P, 2), { tone: "mid" }) + L([-25, -22].map((y) => k.lineOnTop([-26, y], [-14, y], t + 5, P)).join(""), { tone: "lo" }));
  add(6, -52, () => {
    const die = box(6, -52, 18, 18, 1.2);
    const caps = [];
    for (let i = -2; i <= 2; i++) caps.push([6 + i * 4, -40.6], [17.4, -52 + i * 4], [6 + i * 4, -63.4], [-5.4, -52 + i * 4]);
    return S(k.slabOf(box(6, -52, 26, 26, 1.2), t, 1.2, P, 2, 0.3), { tone: "mid" }) + D(caps.map(([a, b]) => at([a, b, t + 1.2], P)), { size: 0.45, tone: "hi" }) + S(k.slabOf(die, t + 1.2, 2.2, P, 2, 0.4), { lit: true }) + L(k.planOutline(k.insetPlan(die, 2.4), t + 3.4, P, 2), { tone: "lit" }) + k.faceTextSvg(k.topMatrix([6, -50.5], t + 3.4, P, "x"), "NPU", { size: 4, tone: "hi", anchor: "middle" });
  });
  add(17, -23, () => S(k.slabOf(box(17, -23, 22, 12, 1), t, 2.6, P, 2, 0.4)) + D(k.dotGrid(9, -27, 8, 4, 2.4, t + 2.6, P), { size: 0.35, tone: "mid" }));
  add(-4, -21, () => S(k.slabOf(box(-4, -21, 7, 7, 0.6), t, 1.2, P, 2)) + D([at([-6, -23, t + 1.2], P)], { size: 0.5, tone: "hi" }));
  add(2, -68, () => S(k.slabOf(box(2, -68, 6, 4.4, 0.6), t, 1.2, P, 2)) + fill(G.circleOf(up([2, -68, t + 1.2]), 0, 1.2, P, 14), "#2a2615", "#e9e6dc"));
  add(25, -66, () => S(k.slabOf(box(25, -66, 10, 10, 0.8), t, 2, P, 2, 0.3)) + L(k.planOutline(box(25, -66, 6, 6, 0.4), t + 2, P, 1), { tone: "mid" }));
  for (const [x, y] of [[-10, -40], [-10, -36], [24, -40], [28, -50], [28, -55]]) add(x, y, () => S(k.slabOf(box(x, y, 2.8, 1.5, 0.2), t, 0.9, P, 1), { tone: "mid" }));
  add(0, 30, () => {
    const cell = { x: -30, y: -6, w: 60, d: 76, r: 4 };
    return S(k.slabOf(cell, z, 6, P, 4, 0.8), { inner: L(k.sideSeam(cell, z + 2.4, P, 4), { tone: "lo" }) }) + L(k.planOutline(k.insetPlan(cell, 5), z + 6, P, 4), { tone: "faint" }) + L([0, 4, 8].map((dy, i) => k.lineOnTop([-18, 22 + dy], [i ? 4 : 14, 22 + dy], z + 6, P)).join(""), { tone: "lo", free: true });
  });
  add(12, 73, () => {
    const m = { x: 2, y: 71, w: 22, d: 4.4, r: 1.2 };
    return S(k.slabOf(m, z, 4.4, P, 2, 0.4)) + D([at([6, 73.2, z + 4.4], P), at([20, 73.2, z + 4.4], P)], { size: 0.4 });
  });
  return out.join("") + parts.sort((a, b) => k.depthOf(a.at, P) - k.depthOf(b.at, P)).map((p) => p.svg()).join("");
}

function backCover(P) {
  const z = LAYER.back;
  const top = z + 2.6;
  const out = [S(k.slabOf(BODY, z, 2.6, P, 8, 1))];
  const island = { x: -31, y: -71, w: 22, d: 54, r: 7 };
  out.push(S(k.slabOf(island, top, 2.4, P, 6, 0.6)));
  for (const y of [-62, -46]) {
    const F = up([-20, y, top + 2.4]);
    out.push(S(G.disc(0, 1.4, 7.2, F, P), { tone: "mid" }));
    out.push(fill(G.circleOf(F, 1.4, 4.6, P, 28)));
    out.push(L(G.circleOf(F, 1.4, 2.2, P, 20), { tone: "mid" }));
  }
  out.push(S(k.slabOf(box(-20, -28, 13, 11, 1.5), top + 2.4, 1.2, P, 2), { tone: "mid" }));
  out.push(fill(G.circleOf(up([-20, -28, top + 3.6]), 0, 2.6, P, 18)));
  out.push(L(G.circleOf(up([-25, -21, top + 2.4]), 0, 1.6, P, 14), { tone: "mid" }));
  out.push(D([at([-14, -21, top + 2.4], P)], { size: 0.5 }));
  return out.join("");
}

render({
  name: "phone-layers",
  width: 420,
  pad: 12,
  azimuth: 40,
  points: k.boxCorners(BODY, 0, LAYER.back + 8),
  draw: (P) => [display(P), guides(P, 3, LAYER.frame), midframe(P), guides(P, LAYER.frame + 4, LAYER.board), board(P), guides(P, LAYER.board + 6, LAYER.back), backCover(P)].join(""),
});

const HIDING = [
  { at: place(0, 0), h: 40, draw: (P, o) => charger(P, o, { lit: true }) },
  { at: place(1, 0), h: 48, draw: clock },
  { at: place(2, 0), h: 50, draw: mirror },
  { at: place(0.5, 1), h: 12, draw: strip },
  { at: place(1.5, 1), h: 18, draw: smoke },
];

plate({ name: "hiding-spots", width: 640, items: HIDING });
plate({ name: "hiding-spots", width: 760, pad: 28, dir: "../../docs", backdrop: true, items: HIDING });
plate({
  name: "how-it-works",
  width: 900,
  pad: 26,
  dir: "../../docs",
  backdrop: true,
  items: [
    { at: place(0, 0), h: 48, draw: plugged },
    { at: place(1, 0), h: 6, draw: phone },
    { at: place(2, 0), h: 58, draw: liftedCharger },
    { at: place(3, 0), h: 6, draw: (P, o) => phone(P, o, { gone: true }) },
  ],
});

plate({
  name: "unplug-steps",
  width: 520,
  pad: 14,
  items: [
    { at: place(0, 0), h: 48, draw: plugged },
    { at: place(1, 0), h: 6, draw: phone },
    { at: place(0, 1.75), h: 58, draw: liftedCharger },
    { at: place(1, 1.75), h: 6, draw: (P, o) => phone(P, o, { gone: true }) },
  ],
});
