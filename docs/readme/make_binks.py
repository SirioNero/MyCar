# The README's "Pour Binks a sake" card: Bitcoin and Lightning, each with its QR code. The same card is in the
# READMEs of myCar, Xonos, myGlass and Plancia: made here, copied there.
# Needs the qrcode package (pip install qrcode). Run: python3 docs/readme/make_binks.py docs/readme/pour-binks-a-sake.svg
# Check the codes after any change: decoded (e.g. with zxing-cpp), they must give bitcoin:<the address in capitals>
# and LIGHTNING:<the offer in capitals>.
import sys, math, random, qrcode
ADDR = "bc1qu8q2sc5kuccjj3zpzzfpj85xn7szp73nae9xlx"
# The Lightning offer (BOLT12): reusable, any amount. In full in the README's text; on the card only as a code.
OFFER = "lno1pgqppmsrse80qf0aara4slvcjxrvu6j2rp5ftmjy4yntlsmsutpkvkt6878s8qcdajhkvvql4u7uzy3kprze6scetxlelt6zsez7cvr9gu8r5hv8qgp5lxfp2qmwy5p2373s6v2uk3qhf37j7jswy4attxwv4guvjpwwlygqx0zjdyg56psvp2dp85030cva49xwpu2kzy42jv4qemts386yhdfe8673xfvhmv20c9pqq96lxfjht0gmjwrsx6lesqazfguy0w8d4py64upykyrhc9tp950tqlhmvej3xqcnet5pqqedmqpphys3at8e8tsj4sm6p0ejgm0q6h3sn8ha7gl6vqhxcp6e2n2ehz3qq2afrj9kmuych7gdjwkr4uvq"
CODES = [
    # BIP 21; a bech32 address in capitals makes a smaller code (BIP 173).
    ("Bitcoin", "bitcoin:" + ADDR.upper()),
    # The same for the offer: in capitals the whole text is alphanumeric, the densest mode a phone reads it in.
    ("Lightning \u00b7 BOLT12", "LIGHTNING:" + OFFER.upper()),
]

W, H = 1120, 300
QS = 212    # each code on the card
PAD = 14    # the white around a code: its quiet zone
BOX = QS + 2 * PAD
LABEL = 30  # room for the name under a code
QY = (H - BOX - LABEL) // 2
X2 = W - 30 - BOX
X1 = X2 - 26 - BOX


def code(data):
    """A code's dark modules as one path (so no seams between them), a run of a row at a time."""
    qr = qrcode.QRCode(border=0, error_correction=qrcode.constants.ERROR_CORRECT_M)
    qr.add_data(data)
    qr.make(fit=True)
    m = qr.get_matrix()
    n = len(m)
    cell = QS / n
    path = []
    for y, row in enumerate(m):
        x = 0
        while x < n:
            if not row[x]:
                x += 1
                continue
            start = x
            while x < n and row[x]:
                x += 1
            w = (x - start) * cell
            path.append(f"M{start*cell:.2f},{y*cell:.2f}h{w:.2f}v{cell:.2f}h-{w:.2f}z")
    return n, "".join(path)


# A sake bottle (tokkuri), drawn upright around its middle, then tipped to pour.
BOTTLE = ("M-9,-66 L9,-66 Q11,-61 6,-57 L6,-36 C6,-24 34,-14 34,12 C34,38 24,52 0,52 "
          "C-24,52 -34,38 -34,12 C-34,-14 -6,-24 -6,-36 L-6,-57 Q-11,-61 -9,-66 Z")
TILT = 104  # degrees: the mouth points right and a little down
# A skull for the label, upright around (0,0), about 22 units tall.
SKULL = ("M0,-11 C7,-11 11,-6 11,0 C11,4 9,6 7,7 L7,10 L-7,10 L-7,7 C-9,6 -11,4 -11,0 C-11,-6 -7,-11 0,-11 Z")
random.seed(7)
stars = "".join(
    f'<circle class="tw" cx="{random.uniform(186, X1 - 30):.0f}" cy="{random.uniform(16, 74):.0f}" r="{random.choice((1, 1.2, 1.5))}" '
    f'style="animation-delay:{random.uniform(0, 3):.2f}s"/>'
    for _ in range(16))
# Where the mouth ends up once the bottle is tipped, and the cup below it.
a = math.radians(TILT)
BS = .9                     # the bottle's size on the card
BX, BY = 80, 112            # its middle, on the card's icon area
MX = BX + 66 * BS * math.sin(a)  # the mouth (0,-66) after the turn
MY = BY + 66 * BS * math.cos(a) * -1
CX, CY = MX + 2, 196        # the cup's rim, centred under the stream
drops = "".join(
    f'<ellipse class="dr" cx="{MX + 1:.1f}" cy="{MY + 6:.1f}" rx="2.8" ry="3.9" style="animation-delay:{d:.2f}s"/>'
    for d in (0, .35, .7, 1.05))
boxes = []
for i, (name, data) in enumerate(CODES):
    n, path = code(data)
    print(name, "modules", n)
    boxes.append(f'''<g transform="translate({X1 if i == 0 else X2},{QY})">
<rect width="{BOX}" height="{BOX}" rx="14" fill="#fff"/>
<path transform="translate({PAD},{PAD})" d="{path}" fill="#0b1020"/>
<text x="{BOX / 2:.0f}" y="{BOX + 23}" text-anchor="middle" font-size="16" font-weight="700" fill="url(#gold)">{name}</text>
</g>''')
svg = f'''<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {W} {H}" width="{W}" height="{H}" role="img" aria-label="Pour Binks a sake: any amount in Bitcoin to {ADDR}, or with Lightning to a reusable BOLT12 offer">
<title>Pour Binks a sake, in Bitcoin or with Lightning</title>
<defs>
<linearGradient id="bg" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#1c0f2e"/><stop offset="1" stop-color="#0b1730"/></linearGradient>
<linearGradient id="gold" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#ffe08a"/><stop offset="1" stop-color="#f5a524"/></linearGradient>
<linearGradient id="clay" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#fff6e6"/><stop offset="1" stop-color="#d9c7a6"/></linearGradient>
<linearGradient id="sake" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#eaf3ff"/><stop offset="1" stop-color="#b9d3f5"/></linearGradient>
</defs>
<style>
text{{font-family:Inter,"Segoe UI",system-ui,-apple-system,Roboto,Helvetica,Arial,sans-serif}}
.tw{{fill:#fff;animation:tw 3s ease-in-out infinite;opacity:.15}}
@keyframes tw{{0%,100%{{opacity:.15}}50%{{opacity:.85}}}}
.dr{{fill:url(#sake);opacity:0;animation:dr 1.4s cubic-bezier(.55,0,1,.45) infinite}}
@keyframes dr{{0%{{transform:translateY(0);opacity:0}}12%{{opacity:.95}}88%{{opacity:.95}}100%{{transform:translateY({CY - MY - 8:.0f}px);opacity:0}}}}
.rp{{fill:none;stroke:#eaf3ff;stroke-width:1.6;opacity:0;transform-box:fill-box;transform-origin:center;animation:rp 1.4s ease-out infinite}}
@keyframes rp{{0%{{transform:scale(.3);opacity:.9}}100%{{transform:scale(1.25);opacity:0}}}}
@media (prefers-reduced-motion:reduce){{*{{animation:none!important}}.dr,.tw{{opacity:.6}}}}
</style>
<rect x="1" y="1" width="{W-2}" height="{H-2}" rx="28" fill="url(#bg)" stroke="url(#gold)" stroke-opacity=".7" stroke-width="2"/>
{stars}
<g transform="translate({BX},{BY}) rotate({TILT}) scale({BS})">
<path d="{BOTTLE}" fill="url(#clay)" stroke="url(#gold)" stroke-width="3"/>
<path d="M-6,-50 L6,-50" stroke="url(#gold)" stroke-width="4"/>
<circle cx="0" cy="14" r="20" fill="#0b1020" stroke="url(#gold)" stroke-width="2.5"/>
<g transform="translate(0,14) rotate(-90) scale(1.05)">
<path d="{SKULL}" fill="#f3ead8"/>
<circle cx="-4.2" cy="-1" r="2.9" fill="#0b1020"/><circle cx="4.2" cy="-1" r="2.9" fill="#0b1020"/>
<path d="M0,3 l-1.6,2.6 h3.2z" fill="#0b1020"/>
<path d="M-3.5,10 v-2.6 M0,10 v-2.6 M3.5,10 v-2.6" stroke="#0b1020" stroke-width="1.2"/>
</g>
</g>
{drops}
<g transform="translate({CX:.1f},{CY}) scale(1.1)">
<ellipse class="rp" cx="0" cy="0" rx="14" ry="3.2" style="animation-delay:.2s"/>
<path d="M-22,0 L22,0 L17,24 Q16,28 12,28 L-12,28 Q-16,28 -17,24 Z" fill="url(#gold)"/>
<ellipse cx="0" cy="0" rx="22" ry="5" fill="#f5a524"/>
<ellipse cx="0" cy="0.6" rx="18" ry="3.6" fill="url(#sake)"/>
<ellipse class="rp" cx="0" cy="0.6" rx="12" ry="2.6"/>
<rect x="-10" y="28" width="20" height="5" rx="2" fill="#d48a12"/>
</g>
<text x="186" y="128" font-size="38" font-weight="800" fill="#ffffff" letter-spacing="-.5">Pour Binks a sake</text>
<text x="188" y="164" font-size="20" font-weight="600" fill="url(#gold)">Bitcoin or Lightning, any amount</text>
<text x="188" y="204" font-size="14" fill="#8d97ab">No ads, no tracking:</text>
<text x="188" y="224" font-size="14" fill="#8d97ab">Binks' sake keeps the ship sailing.</text>
{"".join(boxes)}
</svg>'''
open(sys.argv[1], "w").write(svg)
print("mouth", round(MX), round(MY), "codes at", X1, X2, QY)
