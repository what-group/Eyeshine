import { execFileSync } from "node:child_process";
import { mkdtempSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { ISO_CSS } from "./kit/iso-kit.mjs";

const CHROME = process.env.CHROME ?? "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome";

const THEME = `
.iso{
  --anatomy-paper:#151516;--anatomy-face:#1e1e20;--anatomy-top:#232325;
  --anatomy-shade-0:#0d0d0e;--anatomy-shade-1:#121213;--anatomy-shade-2:#17171a;--anatomy-shade-3:#1c1c1e;
  --anatomy-lit-top:#2b2413;--anatomy-lit-shade:#1f1a0f;
  --anatomy-hi:#d6d4ce;--anatomy-mid:#6f6e6a;--anatomy-lo:#424244;--anatomy-faint:#2c2c2e;--anatomy-lit:#ecb71c;
  --anatomy-dot:#e6e4de;--anatomy-halo:#050505;--anatomy-halo-opacity:.55;
}
.iso-halo{filter:none;transform:none}
`;

const INLINE = `
const props = ["fill","fill-opacity","stroke","stroke-width","stroke-opacity","opacity","stroke-linecap","stroke-linejoin","stroke-dasharray","font-family","font-size","letter-spacing","text-anchor","fill-rule"];
const svg = document.querySelector("svg");
for (const el of svg.querySelectorAll("*")) {
  if (["defs","stop","linearGradient","radialGradient","clipPath","title"].includes(el.tagName)) continue;
  const cs = getComputedStyle(el);
  if (cs.display === "none") { el.remove(); continue; }
  for (const p of props) {
    const v = cs.getPropertyValue(p);
    if (!v || v === "normal") continue;
    el.setAttribute(p, v.replace(/url\\("?(#[^")]+)"?\\)/, "url($1)"));
  }
}
for (const el of [svg, ...svg.querySelectorAll("*")]) {
  for (const a of [...el.attributes]) if (a.name === "class" || a.name === "style" || a.name.startsWith("data-") || a.name === "role" || a.name === "vector-effect" || a.name === "aria-label") el.removeAttribute(a.name);
}
svg.querySelectorAll("style").forEach((s) => s.remove());
svg.querySelectorAll("text").forEach((t) => t.setAttribute("font-family", "Space Mono"));
svg.setAttribute("xmlns", "http://www.w3.org/2000/svg");
document.body.innerHTML = "<pre id=out></pre>";
document.getElementById("out").textContent = svg.outerHTML;
`;

const unescape = (s) => s.replace(/&lt;/g, "<").replace(/&gt;/g, ">").replace(/&quot;/g, '"').replace(/&#39;/g, "'").replace(/&amp;/g, "&");

export function flatten(svgMarkup, out) {
  const dir = mkdtempSync(join(tmpdir(), "eyeshine-art-"));
  const page = join(dir, "page.html");
  writeFileSync(page, `<!doctype html><html><head><meta charset="utf-8"><style>${ISO_CSS}${THEME}</style></head><body class="iso" data-theme="dark">${svgMarkup}<script>${INLINE}</script></body></html>`);
  const dom = execFileSync(CHROME, ["--headless=new", "--disable-gpu", "--no-sandbox", "--virtual-time-budget=2000", "--dump-dom", `file://${page}`], { encoding: "utf8", maxBuffer: 1 << 28, stdio: ["ignore", "pipe", "ignore"] });
  const match = dom.match(/<pre id="out">([\s\S]*?)<\/pre>/);
  if (!match) throw new Error("flatten: no svg in dumped DOM");
  writeFileSync(out, unescape(match[1]));
  console.log("wrote", out);
}
