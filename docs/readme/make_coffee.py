# The README's "Buy me a coffee" card, with the QR code of myCar's Bitcoin address.
# Needs the qrcode package (pip install qrcode). Run: python3 docs/readme/make_coffee.py docs/readme/buy-me-a-coffee.svg
# Check the code after any change: decoded, it must give bitcoin:<the address in capitals>.
import sys, qrcode
ADDR = "bc1qu8q2sc5kuccjj3zpzzfpj85xn7szp73nae9xlx"
qr = qrcode.QRCode(border=0, error_correction=qrcode.constants.ERROR_CORRECT_M)
qr.add_data("bitcoin:" + ADDR.upper())  # BIP 21; a bech32 address in capitals makes a smaller code (BIP 173)
qr.make(fit=True)
m = qr.get_matrix()
n = len(m)
QS = 168  # size of the code on the card
cell = QS / n
path = []
for y, row in enumerate(m):
    for x, v in enumerate(row):
        if v:
            path.append(f"M{x*cell:.2f},{y*cell:.2f}h{cell:.2f}v{cell:.2f}h-{cell:.2f}z")
W, H = 760, 232
cup = "M200-120q-17 0-28.5-11.5T160-160q0-17 11.5-28.5T200-200h560q17 0 28.5 11.5T800-160q0 17-11.5 28.5T760-120H200Zm120-160q-66 0-113-47t-47-113v-320q0-33 23.5-56.5T240-840h560q33 0 56.5 23.5T880-760v120q0 33-23.5 56.5T800-560h-80v120q0 66-47 113t-113 47H320Zm400-360h80v-120h-80v120Z"
svg = f'''<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {W} {H}" width="{W}" height="{H}" role="img" aria-label="Buy me a coffee: send any amount of Bitcoin to {ADDR}">
<title>Buy me a coffee, in Bitcoin</title>
<defs>
<linearGradient id="bg" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#2a1709"/><stop offset="1" stop-color="#0b1730"/></linearGradient>
<linearGradient id="gold" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#ffe08a"/><stop offset="1" stop-color="#f5a524"/></linearGradient>
</defs>
<style>
text{{font-family:Inter,"Segoe UI",system-ui,-apple-system,Roboto,Helvetica,Arial,sans-serif}}
.st{{animation:st 2.8s ease-in infinite;opacity:0}}
@keyframes st{{0%{{transform:translateY(0) scaleX(1);opacity:0}}25%{{opacity:.8}}100%{{transform:translateY(-26px) scaleX(1.3);opacity:0}}}}
.sh{{animation:sh 3.6s ease-in-out infinite}}
@keyframes sh{{0%,100%{{opacity:.0}}50%{{opacity:.5}}}}
@media (prefers-reduced-motion:reduce){{*{{animation:none!important}}.st{{opacity:.5}}}}
</style>
<rect x="1" y="1" width="{W-2}" height="{H-2}" rx="28" fill="url(#bg)" stroke="url(#gold)" stroke-opacity=".7" stroke-width="2"/>
<g transform="translate(46,58)">
<g fill="none" stroke="#f3e2c7" stroke-width="5" stroke-linecap="round">
<path class="st" d="M28,10 q-8,-10 0,-20 q8,-10 0,-20" style="animation-delay:0s"/>
<path class="st" d="M50,10 q-8,-10 0,-20 q8,-10 0,-20" style="animation-delay:.9s"/>
<path class="st" d="M72,10 q-8,-10 0,-20 q8,-10 0,-20" style="animation-delay:1.8s"/>
</g>
<g transform="translate(0,14) scale(.125)"><g transform="translate(0,960)"><path d="{cup}" fill="url(#gold)"/></g></g>
</g>
<text x="176" y="98" font-size="40" font-weight="800" fill="#ffffff" letter-spacing="-.5">Buy me a coffee</text>
<text x="178" y="132" font-size="19" font-weight="600" fill="url(#gold)">in Bitcoin, any amount</text>
<text x="178" y="172" font-size="14.5" font-weight="500" fill="#c9d2e3" font-family="ui-monospace,SFMono-Regular,Menlo,Consolas,monospace">{ADDR}</text>
<text x="178" y="198" font-size="13" fill="#8d97ab">No ads, no tracking: a coffee keeps myCar going.</text>
<g transform="translate({W-QS-32},{(H-QS)//2})">
<rect x="-10" y="-10" width="{QS+20}" height="{QS+20}" rx="14" fill="#fff"/>
<path d="{''.join(path)}" fill="#0b1020"/>
</g>
</svg>'''
open(sys.argv[1], "w").write(svg)
print("modules", n)
