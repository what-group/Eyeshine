#let c = (
  board0: rgb("#0d0d0e"),
  board1: rgb("#121213"),
  board2: rgb("#161618"),
  block-top: rgb("#1d1d1f"),
  block-bot: rgb("#171718"),
  raised: rgb("#222224"),
  rim: rgb("#2c2c2e"),
  rim2: rgb("#3c3c3f"),
  rim3: rgb("#4a4a4d"),
  cell: rgb("#29292b"),
  text: rgb("#f3f2ee"),
  text2: rgb("#c9c9c6"),
  text3: rgb("#a09f9b"),
  faint: rgb("#8a8986"),
  yellow: rgb("#ecb71c"),
  yellow-hot: rgb("#f6c93f"),
)

#let wide(body, size: 1em, weight: 800, tracking: 0.005em, fill: c.text) = text(
  font: "Saira",
  stretch: 125%,
  weight: weight,
  size: size,
  tracking: tracking,
  fill: fill,
  body,
)

#let tag(body, size: 10.5pt, fill: c.text2, tracking: 0.18em) = wide(
  upper(body),
  size: size,
  weight: 700,
  tracking: tracking,
  fill: fill,
)

#let mono(body, size: 11pt, fill: c.text3, weight: 400) = text(
  font: "Space Mono",
  size: size,
  fill: fill,
  weight: weight,
  body,
)

#let hl(body) = text(fill: c.yellow, body)

#let dot = text(fill: c.yellow)[.]

#let headline(body, size: 46pt, width: 100%) = block(width: width, {
  set par(leading: 0.3em, justify: false)
  wide(upper(body), size: size)
})

#let lede(body, size: 17pt, width: 100%) = block(width: width, text(
  size: size,
  fill: c.text3,
  body,
))

#let glow(r, strength: 45%) = circle(radius: r, fill: gradient.radial(
  c.yellow.transparentize(100% - strength),
  c.yellow.transparentize(100%),
))

#let screw(r: 5pt) = box(width: 2 * r, height: 2 * r, {
  place(circle(
    radius: r,
    fill: gradient.radial(
      rgb("#3a3a3c"),
      rgb("#1c1c1d"),
      center: (35%, 30%),
      radius: 80%,
    ),
    stroke: 0.6pt + rgb("#0b0b0b"),
  ))
  place(center + horizon, rotate(-45deg, line(length: 1.3 * r, stroke: (
    paint: rgb("#0e0e0f"),
    thickness: 0.32 * r,
    cap: "round",
  ))))
})

#let corners = (
  (top + left, 1, 1),
  (top + right, -1, 1),
  (bottom + left, 1, -1),
  (bottom + right, -1, -1),
)

#let panel(
  body,
  inset: 20pt,
  lit: false,
  screws: true,
  width: 100%,
  height: auto,
  radius: 6pt,
) = block(
  width: width,
  height: height,
  inset: inset,
  radius: radius,
  fill: gradient.linear(c.block-top, c.block-bot, angle: 90deg),
  stroke: if lit { 1.2pt + c.yellow } else { 1pt + c.rim },
  {
    if screws {
      for (a, sx, sy) in corners {
        place(
          a,
          dx: sx * (7pt - inset),
          dy: sy * (7pt - inset),
          screw(r: 3.2pt),
        )
      }
    }
    body
  },
)

#let pill(body, solid: true, size: 10pt) = box(
  inset: (x: 1em, y: 0.62em),
  radius: 99pt,
  fill: if solid { c.yellow } else { none },
  stroke: if solid { none } else { 1.2pt + c.rim3 },
  wide(
    upper(body),
    size: size,
    weight: 800,
    tracking: 0.14em,
    fill: if solid { c.board1 } else { c.text2 },
  ),
)

#let chip-no(body) = box(
  width: 30pt,
  inset: (y: 0.4em),
  radius: 2pt,
  fill: c.cell,
  align(center, wide(body, size: 10pt, weight: 800, tracking: 0.08em)),
)

#let big(body, size: 96pt, fill: c.yellow, below: 8pt) = block(
  above: 8pt,
  below: below,
  wide(
    body,
    size: size,
    fill: fill,
    tracking: -0.01em,
  ),
)

#let marker(no, name) = grid(
  columns: 5,
  align: horizon,
  column-gutter: 9pt,
  circle(radius: 3.5pt, fill: c.text),
  box(width: 34pt, height: 2pt, radius: 1pt, fill: c.rim3),
  tag(no, fill: c.yellow, size: 11pt),
  box(width: 12pt, height: 1pt, fill: c.rim3),
  tag(name, size: 11pt),
)

#let cells(cols, rows, size: 13pt, gap: 4pt, lit: (), glows: true) = {
  let step = size + gap
  box(width: cols * step - gap, height: rows * step - gap, {
    if glows {
      for (x, y) in lit {
        place(
          dx: x * step + size / 2 - 5 * size,
          dy: y * step + size / 2 - 5 * size,
          glow(5 * size, strength: 38%),
        )
      }
    }
    for y in range(rows) {
      for x in range(cols) {
        let on = lit.contains((x, y))
        place(dx: x * step, dy: y * step, box(
          width: size,
          height: size,
          radius: 1.5pt,
          fill: if on { c.yellow } else { c.cell },
          stroke: if on { 0.8pt + c.yellow-hot } else { none },
        ))
      }
    }
  })
}

#let eye-mark(w: 60pt, stroke: 3pt, fill: c.yellow) = {
  let h = w * 0.56
  box(width: w, height: h, {
    place(curve(
      stroke: (paint: fill, thickness: stroke, join: "round"),
      curve.move((0pt, h / 2)),
      curve.quad((w / 2, -h * 0.42), (w, h / 2)),
      curve.quad((w / 2, h * 1.42), (0pt, h / 2)),
      curve.close(mode: "straight"),
    ))
    place(center + horizon, glow(h * 0.9, strength: 55%))
    place(center + horizon, circle(radius: h * 0.24, fill: fill))
    place(center + horizon, dx: -h * 0.08, dy: -h * 0.08, circle(
      radius: h * 0.06,
      fill: c.board1,
    ))
  })
}


#let backdrop = {
  let line-paint = white.transparentize(96.5%)
  place(rect(width: 100%, height: 100%, fill: c.board1))
  place(rect(width: 100%, height: 100%, fill: tiling(size: (16pt, 16pt), {
    place(line(start: (0pt, 0pt), end: (16pt, 0pt), stroke: 0.5pt + line-paint))
    place(line(start: (0pt, 0pt), end: (0pt, 16pt), stroke: 0.5pt + line-paint))
  })))
  place(rect(width: 100%, height: 100%, fill: gradient.radial(
    c.board1.transparentize(100%),
    c.board0.transparentize(15%),
    center: (55%, 40%),
    radius: 85%,
  )))
  place(dx: 20pt, dy: 20pt, rect(
    width: 100% - 40pt,
    height: 100% - 40pt,
    radius: 12pt,
    stroke: 1pt + c.rim,
  ))
  for (a, sx, sy) in corners {
    place(a, dx: sx * 27pt, dy: sy * 27pt, screw(r: 5pt))
  }
}

#let pad2(n) = if n < 10 { "0" + str(n) } else { str(n) }

#let footer(src) = context {
  let n = here().page()
  if n > 1 {
    let total = counter(page).final().first()
    grid(
      columns: (1fr, auto),
      column-gutter: 24pt,
      align: bottom,
      if src == none {
        tag("Eyeshine, iQOO Builders Cup", size: 8.5pt, fill: c.faint)
      } else {
        stack(
          spacing: 6pt,
          tag("Sources", size: 8pt, fill: c.faint),
          {
            show link: underline.with(offset: 1.6pt, stroke: 0.4pt + c.rim3)
            mono(src, size: 9pt, fill: c.faint)
          },
        )
      },
      mono(pad2(n) + " / " + pad2(total), size: 10pt, fill: c.text3),
    )
  }
}

#let deck(body) = {
  set document(
    title: "Eyeshine: check any room for hidden cameras",
  )
  set page(
    width: 1280pt,
    height: 720pt,
    margin: (x: 68pt, top: 58pt, bottom: 66pt),
    background: backdrop,
    footer-descent: 30%,
  )
  set text(
    font: "Saira",
    size: 17pt,
    fill: c.text,
    lang: "en",
    hyphenate: false,
  )
  set par(leading: 0.55em, spacing: 12pt)
  body
}

#let slide(no: none, name: none, src: none, body) = page(footer: footer(src), {
  if no != none {
    marker(no, name)
    v(20pt)
  }
  body
})
