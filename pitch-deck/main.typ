#import "theme.typ": *

#show: deck

#let team = (
  "Anish Shobith P S",
  "Santhsim Virile Dsouza",
  "Shawn Wren Saldanha",
)
#let photos = ("anish", "santhsim", "shawn")

#set document(author: team)

#let srcs = (
  asianet: (
    "Asianet News",
    "https://newsable.asianetnews.com/amp/india/tamil-nadu-shocker-spy-camera-found-in-tata-electronics-women-hostel-bathroom-articleshow-e6y5goh",
  ),
  outlook: (
    "Outlook India",
    "https://www.outlookindia.com/national/woman-male-friend-arrested-for-installing-spy-cam-in-womens-hostel-washroom",
  ),
  ttoday: (
    "Telangana Today",
    "https://telanganatoday.com/hidden-cameras-fixed-on-mobile-charger-found-jn-womens-hostel-in-ameenpur",
  ),
  etv: (
    "ETV Bharat",
    "https://etvbharat.com/en/!state/spy-cameras-in-hotel-rooms-and-trial-rooms-threats-enn24090203660",
  ),
  deccan: (
    "Deccan Chronicle",
    "https://www.deccanchronicle.com/southern-states/telangana/hidden-cameras-spark-safety-fears-among-women-1905047",
  ),
  eff: (
    "EFF, Dec 2026",
    "https://www.eff.org/deeplinks/2026/12/we-tested-20-apps-claim-find-hidden-cameras-they-were-confusing-often-unreliable",
  ),
  ucl: (
    "UCL, SOUPS 2026",
    "https://www.ucl.ac.uk/news/2026/aug/spy-device-detectors-fail-users-most-reliant-them",
  ),
  wifi: (
    "Android Wi-Fi scanning",
    "https://developer.android.com/develop/connectivity/wifi/wifi-scan",
  ),
  bt: (
    "Android Bluetooth permissions",
    "https://developer.android.com/develop/connectivity/bluetooth/bt-permissions",
  ),
  localnet: (
    "Android local network permission",
    "https://developer.android.com/privacy-and-security/local-network-permission",
  ),
  versions: (
    "Android versions, Oct 2026",
    "https://9to5google.com/2026/10/30/android-17-is-on-1-of-devices-after-four-months-android-16-on-over-25",
  ),
  camlevel: (
    "Camera2 hardware levels",
    "https://developer.android.com/reference/android/hardware/camera2/CameraCharacteristics#INFO_SUPPORTED_HARDWARE_LEVEL",
  ),
  perfclass: (
    "Android performance class",
    "https://developer.android.com/topic/performance/performance-class",
  ),
  litert: (
    "LiteRT on Qualcomm NPU",
    "https://developers.google.com/edge/litert/android/npu/qualcomm",
  ),
  litertlm: (
    "LiteRT-LM",
    "https://developers.google.com/edge/litert-lm/overview",
  ),
  opencv: (
    "OpenCV for Android",
    "https://docs.opencv.org/4.x/d5/df8/tutorial_dev_with_OCV_on_Android.html",
  ),
  onvif: (
    "ONVIF discovery",
    "https://www.smartrtsp.com/guides/onvif-discovery-port-3702",
  ),
  ir940: (
    "940 nm infrared",
    "https://cctvcamerapros.com/940nm-IR-LED-Camera-s/758.htm",
  ),
  ncw: ("NCW helplines", "https://www.ncw.gov.in/other-useful-helplines/"),
  lumos: (
    "Lumos, USENIX Security 2022",
    "https://www.usenix.org/conference/usenixsecurity22/presentation/sharma-rahul",
  ),
  dewicam: (
    "DeWiCam, Zhejiang University",
    "https://www.zju.edu.cn/english/2022/0427/c19573a2524516/page.htm",
  ),
)

#let via(..keys) = (
  keys.pos().map(k => link(srcs.at(k).at(1), srcs.at(k).at(0))).join(", ")
)

#let arrow(len: 30pt, paint: c.yellow) = box(
  width: len,
  height: 10pt,
  baseline: -1pt,
  {
    place(horizon, line(length: len - 6pt, stroke: 1.6pt + paint))
    place(right + horizon, polygon(
      fill: paint,
      (0pt, 0pt),
      (8pt, 5pt),
      (0pt, 10pt),
    ))
  },
)

#let bullet = box(
  width: 7pt,
  height: 7pt,
  baseline: -1pt,
  radius: 1pt,
  fill: c.yellow,
)

#let rows(..items, gap: 10pt) = stack(spacing: gap, ..items.pos())

#let bar-h(name, value, max: 70, lit: false) = grid(
  columns: (1fr,),
  row-gutter: 6pt,
  grid(
    columns: (1fr, auto),
    text(size: 14pt, fill: if lit { c.text } else { c.text2 }, name),
    wide(str(value) + "%", size: 15pt, fill: if lit {
      c.yellow
    } else {
      c.text
    }),
  ),
  box(width: 100%, height: 12pt, radius: 2pt, fill: c.cell, box(
    width: value / max * 100%,
    height: 12pt,
    radius: 2pt,
    fill: if lit { c.yellow } else { c.text3 },
  )),
)

#let flag-badge = box(
  inset: (x: 6pt, y: 4pt),
  radius: 2pt,
  fill: c.yellow,
  wide(upper("Flag"), size: 8pt, weight: 800, tracking: 0.12em, fill: c.board1),
)

#slide({
  v(1fr)
  grid(
    columns: (1fr, 1.2fr),
    column-gutter: 24pt,
    align: horizon,
    {
      stack(
        dir: ltr,
        spacing: 10pt,
        pill("Open Innovation"),
        pill("iQOO Builders Cup", solid: false),
      )
      v(44pt)
      wide([EYESHINE#dot], size: 76pt, tracking: 0em)
      v(20pt)
      block(width: 96%, text(
        size: 24pt,
        fill: c.text2,
      )[Use your phone to check a room for hidden cameras.])
      v(30pt)
      mono(
        "Wi-Fi and Bluetooth scan, infrared check, lens check and unplug test",
        size: 11.5pt,
      )
      v(8pt)
      mono("Works offline on the phone", size: 11.5pt)
      v(40pt)
      tag("Team", size: 10pt, fill: c.text3)
      v(8pt)
      stack(dir: ltr, spacing: 22pt, ..team.map(name => text(
        size: 14pt,
        fill: c.text,
        name,
      )))
    },
    {
      image("assets/hiding-spots.svg", width: 100%)
    },
  )
  v(1fr)
})

#slide(
  no: "01",
  src: via("asianet", "outlook", "ttoday", "etv", "deccan"),
  name: "The problem",
  {
    headline([Hidden cameras keep turning up in hostels and hotels])
    v(26pt)
    grid(
      columns: (1fr, 1.55fr),
      column-gutter: 22pt,
      panel(lit: true, inset: 26pt, height: 300pt, {
        tag("Krishnagiri, Tamil Nadu, Nov 2025", fill: c.yellow)
        v(10pt)
        big("10", size: 120pt, below: 18pt)
        text(
          size: 18pt,
        )[police teams searched a hostel of more than 6,000 women after a camera turned up in a washroom.]
      }),
      rows(gap: 14pt, ..(
        (
          "Ameenpur, Telangana",
          [A woman found a camera hidden inside a mobile charger in her hostel.],
        ),
        (
          "Shamshabad, Hyderabad",
          [A hotel owner secretly recorded guests in his own rooms.],
        ),
        (
          "Medchal, Telangana, Jan 2025",
          [Students at CMR Engineering College protested about hidden cameras in the women's hostel.],
        ),
      ).map(((place-name, what)) => panel(inset: 20pt, grid(
        columns: (250pt, 1fr),
        column-gutter: 18pt,
        align: horizon,
        tag(place-name, size: 10pt), text(size: 16.5pt, what),
      )))),
    )
    v(24pt)
    text(
      size: 21pt,
      fill: c.text2,
    )[Most people #hl[can't check a room] for cameras on their own.]
  },
)

#slide(
  no: "02",
  src: via("eff", "ucl"),
  name: "Existing apps",
  {
    headline([Most detector apps are unreliable])
    v(26pt)
    grid(
      columns: (1.25fr, 1fr),
      column-gutter: 22pt,
      panel(inset: 24pt, height: 392pt, {
        tag("EFF, Dec 2026: 20 apps against 2 hidden cameras")
        v(10pt)
        grid(
          columns: (auto, 1fr),
          column-gutter: 18pt,
          align: horizon,
          big("1/20", size: 64pt),
          text(
            size: 16pt,
            fill: c.text2,
          )[apps found both cameras, and it only caught the second one with a lens scan. Two apps said #hl["no camera"] with both cameras in plain view.],
        )
        v(14pt)
        for (m, found) in (
          (
            "Wi-Fi scan",
            [Long lists of "unknown" devices that didn't change when the cameras were unplugged],
          ),
          (
            "Bluetooth",
            [Device counts jumped every few seconds, and the distances were wrong],
          ),
          (
            "IR and lens",
            [Mostly missed the cameras, with a few false alarms],
          ),
          ("Magnetometer", [Didn't work in any app]),
        ) {
          line(length: 100%, stroke: 1pt + c.rim)
          v(8pt)
          grid(
            columns: (150pt, 1fr),
            column-gutter: 14pt,
            tag(m, size: 10pt, fill: c.text),
            text(size: 14.5pt, fill: c.text3, found),
          )
          v(6pt)
        }
      }),
      panel(inset: 24pt, height: 392pt, {
        tag("UCL, SOUPS 2026: 34 people in mock rooms")
        v(12pt)
        wide("Hidden devices missed", size: 20pt)
        v(18pt)
        rows(
          gap: 18pt,
          bar-h("Searching by eye", 66.7),
          bar-h("With a consumer detector", 58.8),
          bar-h("Bluetooth tracker apps", 27.6, lit: true),
        )
        v(18pt)
        text(
          size: 14.5pt,
          fill: c.text3,
        )[Tracker apps did best because people recognised the devices on the list and #hl[could go and find them].]
      }),
    )
  },
)

#slide(no: "03", name: "The product", {
  headline([Eyeshine checks a room in six steps])
  v(28pt)
  let steps = (
    (
      "01",
      "Pick the room",
      [Choose a hotel room, a hostel or PG room, a trial room or a washroom. Each comes with its own hiding spots.],
      "4 room types",
    ),
    (
      "02",
      "Radio check",
      [The app scans Wi-Fi hotspots and Bluetooth, and looks for cameras on the room's Wi-Fi.],
      "About 30 s",
    ),
    (
      "03",
      "Lights off",
      [The IR check only starts once the light sensor says the room is dark.],
      "Light sensor",
    ),
    (
      "04",
      "Lens check",
      [The torch blinks as you pan the phone, and anything that reflects like a lens gets marked.],
      "Camera + torch",
    ),
    (
      "05",
      "Unplug test",
      [Switch off a suspect object, scan again and see which device has gone.],
      "2 Wi-Fi scans",
    ),
    (
      "06",
      "Summary",
      [A record of what the app checked, plus the spots you should still look at by hand.],
      "PDF record",
    ),
  )
  box(width: 100%, {
    place(dy: 21pt, line(length: 100%, stroke: 1.5pt + c.rim2))
    grid(
      columns: (1fr,) * 6,
      column-gutter: 14pt,
      ..steps.map(((n, title, what, meta)) => {
        let lit = n == "05"
        stack(
          spacing: 14pt,
          box(
            inset: (x: 10pt, y: 9pt),
            radius: 3pt,
            fill: if lit { c.yellow } else { c.cell },
            stroke: 1pt + c.board1,
            wide(n, size: 15pt, fill: if lit { c.board1 } else { c.text }),
          ),
          panel(inset: 16pt, screws: false, lit: lit, height: 270pt, {
            wide(upper(title), size: 13.5pt, tracking: 0.04em)
            v(10pt)
            text(size: 17pt, fill: c.text2, what)
            place(bottom + left, mono(meta, size: 10pt, fill: if lit {
              c.yellow
            } else {
              c.text3
            }))
          }),
        )
      }),
    )
  })
  v(30pt)
  text(
    size: 17pt,
    fill: c.text3,
  )[Everything runs offline. On phones that can run one, a language model explains each result in the user's language.]
})

#slide(
  no: "04",
  src: via("wifi", "ucl"),
  name: "Unplug test",
  {
    headline(
      [The unplug test checks for a device inside an object],
      width: 92%,
    )
    v(22pt)
    let row(name, kind, dbm, flagged: false, gone: false) = box(
      width: 100%,
      inset: (x: 12pt, y: 8pt),
      radius: 3pt,
      fill: if flagged { c.yellow.transparentize(88%) } else { none },
      stroke: if flagged {
        1pt + c.yellow
      } else if gone {
        (paint: c.rim3, dash: "dashed")
      } else {
        none
      },
      grid(
        columns: (1fr, 40pt, 70pt, 54pt),
        align: (
          left + horizon,
          left + horizon,
          left + horizon,
          right + horizon,
        ),
        mono(name, size: 11.5pt, fill: if gone { c.faint } else { c.text }),
        mono(kind, size: 10.5pt),
        mono(dbm, size: 10.5pt),
        if flagged {
          flag-badge
        } else if gone {
          tag("Gone", size: 9pt, fill: c.yellow)
        },
      ),
    )
    grid(
      columns: (1.15fr, 1fr),
      column-gutter: 20pt,
      panel(inset: 20pt, height: 408pt, {
        tag("Four steps")
        v(1fr)
        align(center, image("assets/unplug-steps.svg", height: 286pt))
        v(1fr)
        grid(
          columns: (1fr, 1fr),
          column-gutter: 16pt,
          row-gutter: 10pt,
          ..(
            [Flag the charger],
            [Save the current scan],
            [Unplug it and wait 30–60 s],
            [Scan again: the device is gone],
          )
            .enumerate()
            .map(((i, s)) => grid(
              columns: (auto, 1fr),
              column-gutter: 10pt,
              align: horizon,
              chip-no("0" + str(i + 1)), text(size: 14.5pt, s),
            )),
        )
      }),
      rows(
        gap: 12pt,
        panel(inset: 16pt, screws: false, {
          tag("First Wi-Fi scan", size: 9.5pt)
          v(8pt)
          row("CAM-7F21", "AP", "−38 dBm", flagged: true)
          row("Guest-5G", "AP", "−61 dBm")
          row("TV-204", "BLE", "−66 dBm")
        }),
        panel(inset: 16pt, screws: false, lit: true, {
          tag("Second scan, charger unplugged", size: 9.5pt, fill: c.yellow)
          v(8pt)
          row("CAM-7F21", "", "", gone: true)
          row("Guest-5G", "AP", "−60 dBm")
          row("TV-204", "BLE", "−67 dBm")
        }),
        panel(inset: 16pt, screws: false, grid(
          columns: (auto, 1fr),
          column-gutter: 14pt,
          align: horizon,
          eye-mark(w: 40pt, stroke: 2.2pt),
          text(
            size: 15.5pt,
          )["A device disappeared when you unplugged this. Look closer at it."],
        )),
        mono(
          "Example screen. The test needs two scans, and Android allows four every two minutes.",
          size: 9.5pt,
          fill: c.faint,
        ),
      ),
    )
  },
)

#slide(
  no: "05",
  src: via("versions", "camlevel", "perfclass", "litertlm"),
  name: "Any phone",
  {
    headline([Runs on most phones, does more on better ones])
    v(6pt)
    lede[Eyeshine needs Android 10 or newer, which covers about 9 in 10 phones in use. On first run it checks what the phone has and switches on the extras it can.]
    v(10pt)
    let base = (
      ("Wi-Fi + Bluetooth", [Scan for camera hotspots and devices]),
      ("Rear camera + torch", [Infrared and lens checks]),
      ("Light sensor", [Starts the IR check only in a dark room]),
      ("Accelerometer", [Notices when the phone is held still for a scan]),
    )
    let extra = (
      ("GPU or NPU + 6 GB RAM", [A language model explains each result offline. Other phones get fixed sentences]),
      ("Manual camera control", [Longer exposures for the IR check on Camera2 FULL or LEVEL_3 phones]),
      ("Gyroscope", [A map of which directions you checked]),
      ("Telephoto or strong vibration", [Zoom on a suspect spot, and a buzz when you point at it]),
    )
    let card(name, role, lit) = panel(inset: 14pt, screws: false, lit: lit, {
      tag(name, size: 9.5pt, fill: if lit { c.yellow } else { c.text })
      v(2pt)
      text(size: 14pt, fill: c.text3, role)
    })
    let side(items, toward, lit) = rows(gap: 12pt, ..items.map((
      (name, role),
    ) => grid(
      columns: if toward == right { (1fr, 26pt) } else { (26pt, 1fr) },
      align: horizon,
      ..if toward == right {
        (card(name, role, lit), line(length: 26pt, stroke: 1pt + c.rim3))
      } else {
        (line(length: 26pt, stroke: 1pt + c.rim3), card(name, role, lit))
      },
    )))
    grid(
      columns: (1fr, 250pt, 1fr),
      column-gutter: 4pt,
      align: horizon,
      [#tag("Every phone, Android 10+", size: 10pt) #v(10pt) #side(base, right, false)],
      align(center, image("assets/phone-layers.svg", height: 400pt)),
      [#tag("If the phone has it", size: 10pt, fill: c.yellow) #v(10pt) #side(extra, left, true)],
    )
  },
)

#slide(
  no: "06",
  src: via("litertlm", "opencv", "onvif"),
  name: "Architecture",
  {
    headline(
      [Fixed rules decide what to flag],
      width: 92%,
    )
    v(24pt)
    let small(body) = box(
      width: 100%,
      inset: (x: 12pt, y: 10pt),
      radius: 3pt,
      fill: c.raised,
      stroke: 1pt + c.rim,
      mono(body, size: 11pt, fill: c.text2),
    )
    let col-head(t) = tag(t, size: 10pt)
    grid(
      columns: (0.85fr, auto, 1.35fr, auto, 0.95fr, auto, 1.1fr),
      column-gutter: 12pt,
      align: horizon,
      {
        col-head("Inputs")
        v(10pt)
        rows(
          gap: 7pt,
          ..(
            "Wi-Fi scan",
            "Bluetooth LE scan",
            "mDNS + WS-Discovery",
            "Camera frames + torch",
            "Light sensor",
            "Rotation vector",
          ).map(small),
        )
      },
      arrow(),
      panel(inset: 18pt, lit: true, {
        col-head("Rules engine")
        v(10pt)
        rows(gap: 9pt, ..(
          [Camera vendor prefix or SSID with a strong signal],
          [ONVIF reply or camera-like mDNS on the room Wi-Fi],
          [Small IR point that stays in the dark (OpenCV)],
          [Glint only with the torch on, fixed as you move],
          [A device vanishes after the unplug test],
        ).map(r => grid(
          columns: (auto, 1fr),
          column-gutter: 9pt,
          bullet, text(size: 13.5pt, r),
        )))
      }),
      arrow(),
      {
        col-head("Record")
        v(10pt)
        small("Sweep record in Room DB")
        v(7pt)
        small("Coverage map, 10° slices")
        v(7pt)
        small("PDF with time and place")
      },
      arrow(),
      panel(inset: 18pt, {
        col-head("Explain")
        v(10pt)
        block(below: 6pt, wide("Language model", size: 17pt))
        mono("on the phone, offline", size: 10.5pt)
        v(10pt)
        text(
          size: 13.5pt,
          fill: c.text3,
        )[It explains each result but is never allowed to say #hl["safe"], #hl["clear"] or #hl["no cameras"]. If it doesn't load, the app falls back to fixed sentences.]
        v(10pt)
        mono("Output: screen, voice, vibration", size: 10.5pt, fill: c.text)
      }),
    )
    v(52pt)
    grid(
      columns: (auto, 1fr),
      column-gutter: 16pt,
      align: horizon,
      tag("Planned stack", size: 10pt),
      stack(dir: ltr, spacing: 8pt, ..(
        "Kotlin",
        "Jetpack Compose",
        "CameraX",
        "OpenCV",
        "On-device language model",
        "Room",
        "Android TTS",
      ).map(s => pill(s, solid: false, size: 9pt))),
    )
    v(8pt)
    mono(
      "The planned libraries are Apache-2.0. Eyeshine never port-scans, and it won't connect to or interfere with anyone else's devices.",
      size: 10.5pt,
    )
  },
)

#slide(no: "07", src: via("eff", "ir940", "ncw"), name: "Limits", {
  headline([What Eyeshine can and can't find])
  v(24pt)
  let list-of(items) = rows(gap: 14pt, ..items.map(i => grid(
    columns: (auto, 1fr),
    column-gutter: 12pt,
    bullet, text(size: 17pt, i),
  )))
  grid(
    columns: (1fr, 1fr),
    column-gutter: 20pt,
    panel(inset: 24pt, lit: true, {
      tag("Can find", fill: c.yellow)
      v(16pt)
      list-of((
        [Cheap Wi-Fi cameras that broadcast their own hotspot],
        [Cameras on the room's Wi-Fi, once you've joined it],
        [Cameras with visible infrared night-vision LEDs],
        [Lenses in line of sight that throw back torchlight],
      ))
    }),
    panel(inset: 24pt, {
      tag("Can't find")
      v(16pt)
      list-of((
        [Wired cameras without infrared LEDs],
        [Cameras on a network you haven't joined],
        [940 nm "no-glow" infrared, which phone cameras barely pick up],
      ))
    }),
  )
  v(40pt)
  tag("Edge cases", size: 10pt)
  v(12pt)
  grid(
    columns: (1fr, 1fr, 1fr),
    column-gutter: 14pt,
    row-gutter: 10pt,
    ..(
      (
        "Room can't go dark",
        [The IR check won't start, and the summary notes it],
      ),
      (
        "Shiny surfaces",
        [Only points that stay put with the torch on get marked],
      ),
      ("Many networks", [Only strong, camera-like hotspots get flagged]),
      (
        "Scan limit reached",
        [A countdown appears, along with the last results],
      ),
      (
        "Permission refused",
        [The other checks still run, and the summary lists the skipped one],
      ),
      (
        "A camera is found",
        [Don't touch it. Take a photo and call 112, 181 or 1930.],
      ),
    ).map(((s, d)) => panel(inset: 15pt, screws: false, [#tag(
        s,
        size: 9pt,
        fill: c.text,
      ) \ #text(size: 14.5pt, fill: c.text3, d)])),
  )
})

#slide(
  no: "08",
  src: via("wifi", "bt", "localnet"),
  name: "First run",
  {
    headline([The user reads the limits first])
    v(22pt)
    let screen = box(
      width: 250pt,
      height: 470pt,
      radius: 30pt,
      stroke: 2pt + c.rim3,
      fill: c.board0,
      inset: (x: 18pt, top: 22pt, bottom: 18pt),
      {
        place(top + center, dy: -12pt, box(
          width: 46pt,
          height: 5pt,
          radius: 3pt,
          fill: c.rim,
        ))
        grid(
          columns: (auto, 1fr),
          column-gutter: 10pt,
          align: horizon,
          eye-mark(w: 30pt, stroke: 1.8pt),
          wide(
            upper("Before you start"),
            size: 11pt,
            tracking: 0.06em,
          ),
        )
        v(10pt)
        text(
          size: 12.5pt,
          fill: c.text2,
        )[Eyeshine helps you check a room, but it can't tell you a room is safe.]
        v(12pt)
        let list(title, items, on) = {
          tag(title, size: 8.5pt, fill: if on { c.yellow } else { c.text2 })
          v(6pt)
          rows(gap: 6pt, ..items.map(i => grid(
            columns: (auto, 1fr),
            column-gutter: 8pt,
            align: horizon,
            box(
              width: 6pt,
              height: 6pt,
              radius: 1pt,
              fill: if on { c.yellow } else { none },
              stroke: if on {
                none
              } else {
                1pt + c.rim3
              },
            ),
            text(size: 11.5pt, i),
          )))
        }
        list(
          "What it does",
          (
            [Scan nearby Wi-Fi and Bluetooth],
            [Use your camera and torch],
            [Keep every result on this phone],
          ),
          true,
        )
        v(12pt)
        list(
          "What it never does",
          (
            [Call a room safe],
            [Upload your photos or location],
          ),
          false,
        )
        place(bottom + center, stack(
          spacing: 8pt,
          box(
            width: 100%,
            inset: (y: 10pt),
            radius: 99pt,
            fill: c.yellow,
            align(center, wide(
              upper("I understand"),
              size: 10pt,
              tracking: 0.12em,
              fill: c.board1,
            )),
          ),
          align(center, mono("Next: permissions", size: 9pt)),
        ))
      },
    )
    let perm(name, why, refused) = (
      tag(name, size: 9.5pt, fill: c.text),
      text(size: 15.5pt, fill: c.text2, why),
      text(size: 15.5pt, fill: c.text3, refused),
    )
    grid(
      columns: (250pt, 1fr),
      column-gutter: 28pt,
      screen,
      panel(inset: 26pt, height: 470pt, {
        tag("Each permission and what happens if the user refuses it")
        v(16pt)
        table(
          columns: (160pt, 1.3fr, 1fr),
          stroke: (x, y) => if y > 0 { (top: 1pt + c.rim) },
          inset: (x: 6pt, y: 15pt),
          align: (x, y) => left + horizon,
          mono("Permission", size: 9.5pt),
          mono("Used for", size: 9.5pt),
          mono("If refused", size: 9.5pt),
          ..perm(
            "Location",
            [Android only shares Wi-Fi scan results with this permission, and it stamps the summary],
            [Wi-Fi scan marked "not run"],
          ),
          ..perm(
            "Nearby devices",
            [Bluetooth LE scan, never used for location],
            [Bluetooth check skipped],
          ),
          ..perm(
            "Camera",
            [Infrared and lens checks],
            [Both camera checks skipped],
          ),
          ..perm(
            "Local network",
            [Find cameras on the room's Wi-Fi (Android 17)],
            [Network check skipped],
          ),
          ..perm(
            "At install",
            [Wi-Fi state, multicast and vibration, granted without a prompt],
            [Not asked],
          ),
        )
        place(bottom + left, text(
          size: 15pt,
          fill: c.text2,
        )[Refusing a permission doesn't stop the sweep. The summary just #hl[lists the checks that didn't run].])
      }),
    )
  },
)

#slide(
  no: "09",
  src: via("lumos", "dewicam"),
  name: "Business",
  {
    headline([Possible business models])
    v(6pt)
    lede[We haven't tried any of these with customers yet.]
    v(20pt)
    grid(
      columns: (1fr, 1fr, 1fr),
      column-gutter: 18pt,
      ..(
        (
          "For individuals",
          "Free app",
          [For the people most at risk, like women in hostels and PGs. It works offline, without an account or subscription.],
          false,
        ),
        (
          "For hostels and hotels",
          "Paid sweeps",
          [Hostels, PGs, colleges and hotels pay to run regular sweeps and keep the PDF summaries on file.],
          false,
        ),
        (
          "For phone makers",
          "Built in",
          [A phone maker like iQOO could build it into its Android skin, with Wi-Fi access that regular apps don't get, the kind research systems like Lumos and DeWiCam rely on.],
          true,
        ),
      ).map(((who, model, d, lit)) => panel(
        inset: 24pt,
        lit: lit,
        height: 250pt,
        {
          tag(who, size: 10pt)
          v(18pt)
          wide(upper(model), size: 30pt, fill: if lit {
            c.yellow
          } else {
            c.text
          })
          v(10pt)
          text(size: 16.5pt, fill: c.text2, d)
        },
      )),
    )
  },
)

#slide(no: "10", name: "Team", {
  headline([Our team])
  v(28pt)
  grid(
    columns: (1fr,) * 3,
    column-gutter: 24pt,
    ..team
      .zip(photos)
      .map(((name, photo)) => panel(inset: 16pt, {
        box(
          width: 100%,
          height: 300pt,
          radius: 4pt,
          clip: true,
          fill: rgb("#e9e6dc"),
          image(
            "assets/team/" + photo + ".png",
            width: 100%,
            height: 300pt,
            fit: "contain",
            alt: "Sketch portrait of " + name,
          ),
        )
        v(14pt)
        wide(upper(name), size: 14pt, tracking: 0.04em)
      })),
  )
  v(1fr)
  text(
    size: 16pt,
    fill: c.text3,
  )[We built Eyeshine for the Open Innovation track of the iQOO Builders Cup, India Edition.]
  v(6pt)
})

#slide(no: "11", name: "Sources", {
  headline([Sources])
  v(22pt)
  show link: underline.with(offset: 1.8pt, stroke: 0.5pt + c.rim3)
  let entries = (
    (
      [Camera in a hostel washroom in Krishnagiri, and the police search],
      ("asianet", "outlook"),
    ),
    ([Camera in a mobile charger, Ameenpur], ("ttoday",)),
    ([Hotel owner who recorded guests, Shamshabad], ("etv",)),
    (
      [Student protest at CMR Engineering College, Medchal],
      ("deccan",),
    ),
    ([Test of 20 hidden-camera detector apps], ("eff",)),
    ([People with detectors missed 58.8% of devices], ("ucl",)),
    ([Limit of 4 Wi-Fi scans in 2 minutes], ("wifi",)),
    ([Bluetooth and local network permissions], ("bt", "localnet")),
    ([Android 10 and newer on about 9 in 10 phones], ("versions",)),
    ([Manual camera control and device performance class], ("camlevel", "perfclass")),
    ([Language models on the phone's GPU or NPU], ("litert", "litertlm")),
    ([Infrared and lens checks with OpenCV], ("opencv",)),
    ([Find cameras on the room's Wi-Fi], ("onvif",)),
    ([Phone cameras almost cannot see 940 nm infrared], ("ir940",)),
    ([Helplines 112, 181 and 1930], ("ncw",)),
    (
      [Research systems that need special Wi-Fi access],
      ("lumos", "dewicam"),
    ),
  )
  grid(
    columns: (1fr, 1fr),
    column-gutter: 40pt,
    row-gutter: 13pt,
    ..entries.map(((claim, keys)) => [#text(
        size: 13.5pt,
        fill: c.text2,
        claim,
      ) \ #mono(via(..keys), size: 10pt, fill: c.text3)]),
  )
})
